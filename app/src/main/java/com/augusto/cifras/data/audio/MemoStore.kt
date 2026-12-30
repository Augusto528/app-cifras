package com.augusto.cifras.data.audio

import java.io.File

/** Gravação curta de um trecho da música (voz ou instrumento), para lembrar como era. */
data class Memo(val file: File, val createdAt: Long)

/** Gravações de cada música, em <pasta>/<id da música>/memo-<hora>.m4a. */
class MemoStore(private val root: File) {

    fun list(songId: String): List<Memo> =
        dirOf(songId).listFiles().orEmpty().filter { it.isFile && it.length() > 0 }
            .map { Memo(it, it.lastModified()) }
            .sortedByDescending { it.createdAt }

    /** Todas as gravações do aparelho, pelo id da música. */
    fun all(): Map<String, List<Memo>> =
        root.listFiles().orEmpty().filter { it.isDirectory }.associate { it.name to list(it.name) }.filterValues { it.isNotEmpty() }

    /** Arquivo novo para gravar agora. */
    fun newFile(songId: String, now: Long = System.currentTimeMillis()): File =
        File(dirOf(songId).apply { mkdirs() }, "memo-$now.m4a")

    fun delete(memo: Memo) {
        memo.file.delete()
    }

    private fun dirOf(songId: String) = File(root, songId.filter { it.isLetterOrDigit() || it == '-' })
}
