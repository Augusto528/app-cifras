package com.augusto.cifras.data.sync

import java.io.BufferedInputStream
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/** Servidor local com o pedaço da API do Drive que o app usa. */
class FakeDrive : AutoCloseable {
    class Stored(val name: String, var bytes: ByteArray)

    val files = ConcurrentHashMap<String, Stored>()
    val uploads = mutableListOf<String>()
    private val sessions = ConcurrentHashMap<String, Pair<String?, String>>()
    private var next = 0
    private val server = ServerSocket(0)
    val url = "http://127.0.0.1:${server.localPort}"

    init {
        thread(isDaemon = true) { while (!server.isClosed) runCatching { server.accept().use(::answer) } }
    }

    fun names() = files.values.map { it.name }.sorted()

    private fun answer(socket: Socket) {
        val input = BufferedInputStream(socket.getInputStream())
        fun line(): String = buildString { while (true) { val c = input.read(); if (c < 0 || c == '\n'.code) break; if (c != '\r'.code) append(c.toChar()) } }
        val (verb, path) = line().split(' ')
        val headers = generateSequence { line().ifEmpty { null } }.associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() }
        val body = ByteArray(headers["content-length"]?.toInt() ?: 0).also { input.readNBytes(it, 0, it.size) }
        val method = headers["x-http-method-override"] ?: verb
        val id = path.substringBefore('?').substringAfter("files", "").trim('/')
        var extra = ""
        var status = "200 OK"
        var out = ByteArray(0)
        when {
            headers["authorization"] != "Bearer chave" -> status = "401 Unauthorized"
            path.startsWith("/session/") -> {
                val (existing, name) = sessions.remove(path.removePrefix("/session/"))!!
                synchronized(uploads) { uploads += name }
                if (existing != null) files.getValue(existing).bytes = body else files["f${next++}"] = Stored(name, body)
            }
            path.startsWith("/upload/") -> {
                check((method == "PATCH") == id.isNotEmpty())
                val session = "s${next++}"
                val name = Regex("\"name\":\"([^\"]+)\"").find(body.decodeToString())!!.groupValues[1]
                sessions[session] = id.ifEmpty { null } to name
                extra = "Location: $url/session/$session\r\n"
            }
            method == "DELETE" -> files.remove(id)
            id.isNotEmpty() -> out = files.getValue(id).bytes
            else -> out = files.entries.joinToString(",", "{\"files\":[", "]}") { (k, f) ->
                "{\"id\":\"$k\",\"name\":\"${f.name}\",\"md5Checksum\":\"${md5(f.bytes)}\"}"
            }.toByteArray()
        }
        socket.getOutputStream().apply {
            write("HTTP/1.1 $status\r\n${extra}Content-Length: ${out.size}\r\nConnection: close\r\n\r\n".toByteArray())
            write(out)
            flush()
        }
    }

    private fun md5(bytes: ByteArray) = MessageDigest.getInstance("MD5").digest(bytes).joinToString("") { "%02x".format(it) }

    override fun close() = server.close()
}
