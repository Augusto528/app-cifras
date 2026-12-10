package com.augusto.cifras.domain.model

data class Setlist(
    val id: String,
    val name: String,
    val songCount: Int,
    val updatedAt: Long,
)

data class SetlistEntry(
    val entryId: Long,
    val position: Int,
    val songId: String,
    val title: String,
    val artist: String,
    val originalKey: String?,
)
