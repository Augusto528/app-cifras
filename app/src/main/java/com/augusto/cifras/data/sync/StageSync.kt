package com.augusto.cifras.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import com.augusto.cifras.data.repository.SongContentJson
import com.augusto.cifras.domain.model.SongContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList

/** O que o aparelho que conduz está mostrando agora; os que seguem desenham igual. */
@Serializable
data class StageMessage(
    val title: String = "",
    val artist: String = "",
    /** Tom em que está sendo tocada. */
    val key: String? = null,
    /** "Capo 2" e parecidos. */
    val info: String? = null,
    /** Cifra já no tom e capo de quem conduz; nula quando é partitura. */
    val content: SongContent? = null,
    /** Partitura: título e página aberta (a partir de 0). */
    val scoreTitle: String? = null,
    val page: Int? = null,
    /** Quanto da música já rolou, de 0 a 1. */
    val scroll: Float = 0f,
    /** "3/12 · Culto de domingo" quando é um repertório. */
    val position: String? = null,
)

enum class SyncRole { IDLE, LEADING, FOLLOWING }

/** Aparelho conduzindo, achado na rede. */
data class FoundLeader(val name: String, val service: NsdServiceInfo)

/**
 * Palco sincronizado pela rede Wi-Fi, sem internet: um aparelho conduz e publica o que mostra
 * (música, tom, rolagem, página); os outros acham ele na rede (NSD) e acompanham. Mensagens são
 * linhas de JSON por uma conexão TCP.
 */
class StageSync(context: Context) {
    private val app = context.applicationContext
    private val nsd = app.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = kotlinx.serialization.json.Json(from = SongContentJson.json) { encodeDefaults = false }

    private val _role = MutableStateFlow(SyncRole.IDLE)
    val role: StateFlow<SyncRole> = _role.asStateFlow()
    private val _followers = MutableStateFlow(0)
    val followers: StateFlow<Int> = _followers.asStateFlow()
    private val _address = MutableStateFlow<String?>(null)
    /** Endereço deste aparelho (para digitar no outro, se ele não aparecer sozinho). */
    val address: StateFlow<String?> = _address.asStateFlow()
    private val _leaders = MutableStateFlow<List<FoundLeader>>(emptyList())
    val leaders: StateFlow<List<FoundLeader>> = _leaders.asStateFlow()
    private val _received = MutableStateFlow<StageMessage?>(null)
    val received: StateFlow<StageMessage?> = _received.asStateFlow()
    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status.asStateFlow()

    private var server: ServerSocket? = null
    internal val port: Int? get() = server?.localPort
    /** Quem segue. Só interessa a mensagem mais nova, então cada um guarda uma. */
    private class Client(val socket: Socket) {
        val next = Channel<String>(Channel.CONFLATED)
    }
    private val clients = CopyOnWriteArrayList<Client>()
    @Volatile private var last: StageMessage? = null
    private var registration: NsdManager.RegistrationListener? = null
    private var discovery: NsdManager.DiscoveryListener? = null
    private var followJob: Job? = null
    @Volatile private var followSocket: Socket? = null

    // ---------- Conduzir ----------

    fun startLeading() {
        stop()
        val socket = runCatching { ServerSocket(0) }.getOrElse {
            _status.value = "Não foi possível abrir a conexão neste aparelho."
            return
        }
        server = socket
        _role.value = SyncRole.LEADING
        _status.value = null
        _address.value = localIp()?.let { "$it:${socket.localPort}" }
        register(socket.localPort)
        scope.launch {
            while (isActive && !socket.isClosed) {
                val client = Client(runCatching { socket.accept() }.getOrNull() ?: break)
                clients += client
                _followers.value = clients.size
                last?.let { client.next.trySend(encode(it)) }
                scope.launch { serve(client) }
            }
        }
    }

    /** Publica o que está na tela; só vale enquanto este aparelho conduz. */
    fun publish(message: StageMessage) {
        if (_role.value != SyncRole.LEADING || message == last) return
        last = message
        val line = encode(message)
        clients.forEach { it.next.trySend(line) }
    }

    private fun encode(message: StageMessage) = json.encodeToString(StageMessage.serializer(), message) + "\n"

    /**
     * Manda as mensagens a um aparelho; um que sumiu da rede não atrasa os outros. Sem novidade, vão uma
     * linha vazia e a última mensagem de tempos em tempos, para quem segue saber que a conexão continua viva.
     */
    private suspend fun serve(client: Client) {
        runCatching {
            client.socket.use { socket ->
                val out = OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8)
                while (true) {
                    out.write(withTimeoutOrNull(HEARTBEAT_MS) { client.next.receive() } ?: ("\n" + last?.let(::encode).orEmpty()))
                    out.flush()
                }
            }
        }
        clients.remove(client)
        _followers.value = clients.size
    }

    private fun register(port: Int) {
        val info = NsdServiceInfo().apply {
            serviceName = "Cifras · ${Build.MODEL}"
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {}
            override fun onRegistrationFailed(info: NsdServiceInfo, code: Int) {
                _status.value = "Os outros aparelhos podem não achar este sozinhos; use o endereço."
            }
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, code: Int) {}
        }
        registration = listener
        runCatching { nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }
    }

    // ---------- Seguir ----------

    /** Procura aparelhos conduzindo na mesma rede. */
    fun startDiscovery() {
        if (discovery != null) return
        _leaders.value = emptyList()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) {}
            override fun onDiscoveryStopped(type: String) {}
            override fun onStartDiscoveryFailed(type: String, code: Int) {
                discovery = null
                _status.value = "Não foi possível procurar na rede. Confira se o Wi-Fi está ligado."
            }
            override fun onStopDiscoveryFailed(type: String, code: Int) {}
            override fun onServiceFound(info: NsdServiceInfo) {
                if (_leaders.value.none { it.name == info.serviceName }) _leaders.value += FoundLeader(info.serviceName, info)
            }
            override fun onServiceLost(info: NsdServiceInfo) {
                _leaders.value = _leaders.value.filter { it.name != info.serviceName }
            }
        }
        discovery = listener
        runCatching { nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener) }
            .onFailure { discovery = null }
    }

    fun stopDiscovery() {
        discovery?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        discovery = null
    }

    /** Segue um aparelho achado na rede. */
    @Suppress("DEPRECATION")
    fun follow(leader: FoundLeader) {
        _status.value = "Conectando a ${leader.name}…"
        nsd.resolveService(leader.service, object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, code: Int) {
                _status.value = "Não consegui conectar. Tente de novo ou use o endereço."
            }
            override fun onServiceResolved(info: NsdServiceInfo) {
                val host = info.host?.hostAddress ?: return
                follow(host, info.port)
            }
        })
    }

    /** Segue pelo endereço mostrado no aparelho que conduz ("192.168.0.12:41234"). */
    fun follow(host: String, port: Int) {
        stopLeading()
        stopFollowing()
        _role.value = SyncRole.FOLLOWING
        followJob = scope.launch {
            while (isActive) {
                val ok = runCatching {
                    Socket().use { socket ->
                        followSocket = socket
                        socket.connect(InetSocketAddress(host, port), 5_000)
                        _status.value = null
                        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                        while (isActive) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) {
                                // Quem conduz manda sinal de vida: se ele parar, a conexão caiu.
                                socket.soTimeout = 3 * HEARTBEAT_MS.toInt()
                                continue
                            }
                            runCatching { json.decodeFromString(StageMessage.serializer(), line) }
                                .onSuccess { if (isActive) _received.value = it }
                        }
                    }
                }.isSuccess
                if (!isActive) break
                _status.value = if (ok) "A conexão caiu. Tentando de novo…" else "Sem conexão com o aparelho que conduz. Tentando de novo…"
                delay(3_000)
            }
        }
    }

    // ---------- Parar ----------

    /** Fechar a conexão solta a leitura, que fica parada esperando a próxima linha. */
    private fun stopFollowing() {
        followJob?.cancel()
        followJob = null
        runCatching { followSocket?.close() }
        followSocket = null
    }

    private fun stopLeading() {
        registration?.let { runCatching { nsd.unregisterService(it) } }
        registration = null
        runCatching { server?.close() }
        server = null
        clients.forEach { runCatching { it.socket.close() } }
        clients.clear()
        _followers.value = 0
        _address.value = null
        last = null
    }

    fun stop() {
        stopLeading()
        stopDiscovery()
        stopFollowing()
        _received.value = null
        _status.value = null
        _role.value = SyncRole.IDLE
    }

    private fun localIp(): String? = runCatching {
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        cm.getLinkProperties(cm.activeNetwork)?.linkAddresses
            ?.map { it.address }?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }?.hostAddress
    }.getOrNull()

    companion object {
        const val SERVICE_TYPE = "_cifraspalco._tcp."
        private const val HEARTBEAT_MS = 5_000L
        fun parseAddress(text: String): Pair<String, Int>? {
            val parts = text.trim().split(':')
            if (parts.size != 2) return null
            val port = parts[1].toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            val host = parts[0].takeIf { it.matches(Regex("\\d{1,3}(\\.\\d{1,3}){3}")) } ?: return null
            return host to port
        }
    }
}
