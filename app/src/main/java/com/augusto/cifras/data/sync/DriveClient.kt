package com.augusto.cifras.data.sync

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.putJsonArray

class DriveHttpException(val code: Int, val body: String) : IOException("Drive HTTP $code")

@Serializable
data class DriveFile(val id: String, val name: String, val md5Checksum: String? = null)

/**
 * API do Google Drive, só na pasta reservada do app (appDataFolder): ele não vê nem mexe nos outros
 * arquivos do Drive. Chamadas bloqueantes: usar fora da thread principal.
 */
class DriveClient(
    private val api: String = "https://www.googleapis.com",
    private val token: () -> String,
) {
    /** Conta do Google em uso, para mostrar nas Configurações. */
    fun accountEmail(): String? =
        json.decodeFromString<About>(request("GET", "$api/drive/v3/about?fields=user(emailAddress)").text()).user.emailAddress

    fun list(): List<DriveFile> = buildList {
        var page: String? = null
        do {
            val next = page?.let { "&pageToken=" + URLEncoder.encode(it, "UTF-8") }.orEmpty()
            val url = "$api/drive/v3/files?spaces=appDataFolder&pageSize=1000&fields=nextPageToken,files(id,name,md5Checksum)$next"
            val result = json.decodeFromString<FileList>(request("GET", url).text())
            addAll(result.files)
            page = result.nextPageToken
        } while (page != null)
    }

    fun <T> download(id: String, read: (InputStream) -> T): T {
        val connection = request("GET", "$api/drive/v3/files/$id?alt=media")
        return try {
            connection.inputStream.use(read)
        } finally {
            connection.disconnect()
        }
    }

    /** Baixa para um arquivo; só aparece com o nome final depois de completo. */
    fun download(id: String, target: File) {
        val partial = File(target.path + ".parcial")
        try {
            download(id) { input -> partial.outputStream().use { input.copyTo(it) } }
            if (!partial.renameTo(target)) throw IOException("sem espaço para ${target.name}")
        } finally {
            partial.delete()
        }
    }

    /** Cria o arquivo, ou troca o conteúdo do que já existe ([existingId]). */
    fun upload(name: String, existingId: String?, size: Long, content: () -> InputStream) {
        val metadata = buildJsonObject {
            put("name", JsonPrimitive(name))
            // A pasta só pode ser dita ao criar.
            if (existingId == null) putJsonArray("parents") { add(JsonPrimitive("appDataFolder")) }
        }.toString().toByteArray()
        val path = if (existingId == null) "files" else "files/$existingId"
        val session = request("POST", "$api/upload/drive/v3/$path?uploadType=resumable") {
            // HttpURLConnection não tem PATCH; o Google aceita o método neste cabeçalho.
            if (existingId != null) setRequestProperty("X-HTTP-Method-Override", "PATCH")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            send(metadata.size.toLong()) { metadata.inputStream() }
        }
        val location = session.getHeaderField("Location") ?: throw IOException("Drive sem endereço de envio")
        session.disconnect()
        request("PUT", location) { send(size, content) }.text()
    }

    fun delete(id: String) {
        request("DELETE", "$api/drive/v3/files/$id").disconnect()
    }

    private fun HttpURLConnection.send(size: Long, content: () -> InputStream) {
        doOutput = true
        setFixedLengthStreamingMode(size)
        content().use { input -> outputStream.use { input.copyTo(it) } }
    }

    private fun HttpURLConnection.text(): String = try {
        inputStream.use { it.readBytes().decodeToString() }
    } finally {
        disconnect()
    }

    private fun request(method: String, url: String, prepare: HttpURLConnection.() -> Unit = {}): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("Authorization", "Bearer ${token()}")
        connection.prepare()
        val code = connection.responseCode
        if (code !in 200..299) {
            val body = runCatching { connection.errorStream?.use { it.readBytes().decodeToString() } }.getOrNull().orEmpty()
            connection.disconnect()
            throw DriveHttpException(code, body)
        }
        return connection
    }

    companion object {
        private const val TIMEOUT_MS = 30_000
        private val json = Json { ignoreUnknownKeys = true }
    }
}

// Nomes iguais aos da API do Drive.
@Serializable
private data class FileList(val files: List<DriveFile> = emptyList(), val nextPageToken: String? = null)

@Serializable
private data class About(val user: User)

@Serializable
private data class User(val emailAddress: String? = null)
