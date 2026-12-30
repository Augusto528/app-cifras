package com.augusto.cifras.data.sync

import com.augusto.cifras.data.backup.BackupException
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import kotlin.concurrent.thread

/**
 * Entrega um arquivo a outro aparelho da mesma rede Wi-Fi. O QR code leva só o endereço e uma senha
 * que vale enquanto ele está na tela; as cifras e partituras vão pela rede, sem passar pela internet.
 */
class SetlistShare(private val file: File, host: String) : AutoCloseable {
    private val server = ServerSocket(0)
    private val secret = UUID.randomUUID().toString()

    /** Texto do QR code. */
    val code = "$PREFIX|$host|${server.localPort}|$secret"

    init {
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { runCatching { socket.use(::send) } }
            }
        }
    }

    private fun send(socket: Socket) {
        socket.soTimeout = TIMEOUT_MS
        if (DataInputStream(socket.getInputStream()).readUTF() != secret) return
        DataOutputStream(socket.getOutputStream()).apply {
            writeLong(file.length())
            file.inputStream().use { it.copyTo(this) }
            flush()
        }
    }

    override fun close() = server.close()

    companion object {
        private const val PREFIX = "CIFRAS-REPERTORIO-1"
        private const val TIMEOUT_MS = 10_000
        private const val MAX_BYTES = 1L shl 30

        /** Baixa para [target] o que o QR code [code] oferece. */
        fun receive(code: String, target: File) {
            val parts = code.split('|')
            val port = parts.getOrNull(2)?.toIntOrNull()?.takeIf { it in 1..65535 }
            if (parts.size != 4 || parts[0] != PREFIX || port == null) throw BackupException("Este QR code não é de um repertório do app.")
            try {
                Socket().use { socket ->
                    socket.soTimeout = TIMEOUT_MS
                    socket.connect(InetSocketAddress(parts[1], port), TIMEOUT_MS)
                    DataOutputStream(socket.getOutputStream()).writeUTF(parts[3])
                    val input = DataInputStream(socket.getInputStream())
                    val size = input.readLong()
                    if (size !in 1..MAX_BYTES) throw IOException("tamanho $size")
                    val copied = target.outputStream().use { input.copyTo(it) }
                    if (copied != size) throw IOException("veio $copied de $size")
                }
            } catch (e: IOException) {
                target.delete()
                throw BackupException("Não deu para receber. Deixe os dois aparelhos no mesmo Wi-Fi e o QR code aberto no outro.")
            }
        }

        /** Endereço deste aparelho no Wi-Fi, ou no ponto de acesso que ele mesmo criou. */
        fun wifiAddress(): String? = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback && WIFI_NAMES.containsMatchIn(it.name) }
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
        }.getOrNull()

        private val WIFI_NAMES = Regex("^(wlan|swlan|ap|softap|eth)")
    }
}
