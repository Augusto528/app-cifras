package com.augusto.cifras.data.update

import android.content.Context
import android.net.ConnectivityManager
import android.os.SystemClock
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Versão publicada no GitHub (release "versao-N" com o arquivo cifras-N.apk). */
data class AppUpdate(val version: Long, val url: String, val size: Long, val sha256: String?)

data class UpdateState(
    val checking: Boolean = false,
    /** Versão mais nova que a instalada; nulo quando não há (ou ainda não se sabe). */
    val update: AppUpdate? = null,
    /** De 0 a 1 enquanto baixa. */
    val progress: Float? = null,
    /** APK baixado e conferido, pronto para instalar. */
    val file: File? = null,
    val message: String? = null,
    /** Abrir a tela de atualização assim que o usuário estiver na tela inicial. */
    val prompt: Boolean = false,
)

/** Procura, baixa e confere as versões novas do app. Sem internet, a busca ao abrir falha em silêncio. */
class AppUpdater(private val context: Context, private val scope: CoroutineScope) {
    val currentVersion: Long = PackageInfoCompat.getLongVersionCode(
        context.packageManager.getPackageInfo(context.packageName, 0)
    )

    private val _state = MutableStateFlow(UpdateState())
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val dir = File(context.cacheDir, "updates")
    private val busy get() = _state.value.run { checking || progress != null }
    private var lastCheck: Long? = null

    /** Chamado sempre que o app vem para a frente; a pausa evita repetir ao girar a tela ou voltar de outro app. */
    fun checkOnOpen() {
        val now = SystemClock.elapsedRealtime()
        if (lastCheck?.let { now - it < CHECK_INTERVAL_MS } == true) return
        check(silent = true)
    }

    fun check(silent: Boolean = false) {
        if (busy) return
        lastCheck = SystemClock.elapsedRealtime()
        _state.update { it.copy(checking = true, message = null) }
        scope.launch(Dispatchers.IO) {
            try {
                val latest = parseLatestRelease(fetch(LATEST_URL))?.takeIf { it.version > currentVersion }
                val apk = latest?.let(::apkFile)
                // Sobras de versões já instaladas ou de downloads interrompidos.
                dir.listFiles()?.forEach { if (it != apk) it.delete() }
                val ready = apk?.takeIf { it.exists() && matches(it, latest) }
                _state.value = UpdateState(
                    update = latest,
                    file = ready,
                    prompt = silent && latest != null,
                    message = if (!silent && latest == null) "Você já está na versão mais nova." else null,
                )
            } catch (e: Exception) {
                lastCheck = null
                _state.update {
                    it.copy(checking = false, message = if (silent) null else "Não deu para buscar. Confira a internet e tente de novo.")
                }
            }
        }
    }

    // shortcut: o download recomeça do zero se o Android fechar o app, trocar por DownloadManager se isso incomodar
    fun download() {
        val update = _state.value.update ?: return
        if (busy || _state.value.file != null) return
        _state.update { it.copy(progress = 0f, message = null) }
        scope.launch(Dispatchers.IO) {
            val part = File(dir, "download.part")
            try {
                dir.mkdirs()
                open(update.url).use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                            done += n
                            _state.update { it.copy(progress = (done.toFloat() / update.size).coerceIn(0f, 1f)) }
                        }
                    }
                }
                val apk = apkFile(update)
                if (!matches(part, update) || !part.renameTo(apk)) throw IOException("arquivo incompleto")
                _state.update { it.copy(progress = null, file = apk) }
            } catch (e: Exception) {
                part.delete()
                _state.update {
                    it.copy(progress = null, message = "O download não terminou. Confira a internet e o espaço livre e tente de novo.")
                }
            }
        }
    }

    fun promptShown() = _state.update { it.copy(prompt = false) }

    /** Wi-Fi sem limite de dados: dá para baixar sem perguntar. */
    fun onFreeNetwork(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return cm.activeNetwork != null && !cm.isActiveNetworkMetered
    }

    private fun apkFile(update: AppUpdate) = File(dir, "cifras-${update.version}.apk")

    private fun matches(file: File, update: AppUpdate): Boolean =
        file.length() == update.size && (update.sha256 == null || sha256(file) == update.sha256)

    private fun fetch(url: String): String = open(url).use { it.readBytes().decodeToString() }

    private fun open(url: String): java.io.InputStream {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        if (connection.responseCode != HttpURLConnection.HTTP_OK) {
            connection.disconnect()
            throw IOException("HTTP ${connection.responseCode}")
        }
        return connection.inputStream
    }

    companion object {
        private const val LATEST_URL = "https://api.github.com/repos/augusto528/app-cifras/releases/latest"
        private const val CHECK_INTERVAL_MS = 10 * 60 * 1000L
        private const val TIMEOUT_MS = 15_000

        private val json = Json { ignoreUnknownKeys = true }

        /** Nulo se a release não for uma versão do app com APK. */
        fun parseLatestRelease(body: String): AppUpdate? {
            val release = json.decodeFromString<Release>(body)
            val version = release.tag_name.removePrefix("versao-").toLongOrNull() ?: return null
            val apk = release.assets.firstOrNull { it.name == "cifras-$version.apk" } ?: return null
            return AppUpdate(
                version = version,
                url = apk.browser_download_url,
                size = apk.size,
                sha256 = apk.digest?.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"),
            )
        }

        fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}

// Nomes iguais aos da API do GitHub.
@Serializable
private data class Release(val tag_name: String, val assets: List<Asset> = emptyList())

@Serializable
private data class Asset(val name: String, val size: Long, val browser_download_url: String, val digest: String? = null)
