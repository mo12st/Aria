package com.aria.player

import android.net.Uri

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val path: String,
    val dateAdded: Long,
    val year: Int = 0,
    val genre: String = "",
    val track: Int = 0,
) {
    val uri: Uri get() = Uri.withAppendedPath(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id.toString())
}

data class LyricLine(val timeMs: Long, val text: String, val words: List<Pair<Long, String>>? = null)

data class Lyrics(val lines: List<LyricLine>, val synced: Boolean, val source: String)
