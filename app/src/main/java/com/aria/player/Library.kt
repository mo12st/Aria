package com.aria.player

import android.content.Context
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object Library {
    private lateinit var ctx: Context
    fun init(c: Context) { ctx = c.applicationContext }

    var songs by mutableStateOf<List<Song>>(emptyList())
        private set
    var loaded by mutableStateOf(false)
        private set
    val byId = HashMap<Long, Song>()

    suspend fun refresh(minLenSec: Int, excluded: String = DEFAULT_EXCLUDED, showHidden: Boolean = false) {
        val ex = excluded.lines().map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val list = withContext(Dispatchers.IO) {
            val out = ArrayList<Song>()
            val proj = arrayOf(
                MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ID, MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA, MediaStore.Audio.Media.DATE_ADDED,
                MediaStore.Audio.Media.YEAR, MediaStore.Audio.Media.TRACK,
            ) + (if (android.os.Build.VERSION.SDK_INT >= 30) arrayOf(MediaStore.Audio.Media.GENRE) else emptyArray())
            val sel = if (showHidden) "${MediaStore.Audio.Media.DURATION} >= ?" else "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
            try {
                ctx.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, proj, sel,
                    arrayOf((if (showHidden) 0L else minLenSec * 1000L).toString()), null
                )?.use { c ->
                    while (c.moveToNext()) {
                        val path = (c.getString(6) ?: "").lowercase()
                        if (!showHidden && ex.any { k -> path.contains("/$k/") }) continue
                        out.add(
                            Song(
                                c.getLong(0), c.getString(1) ?: "?", c.getString(2)?.takeIf { it != "<unknown>" } ?: "Unknown",
                                c.getString(3) ?: "Unknown", c.getLong(4), c.getLong(5), c.getString(6) ?: "", c.getLong(7),
                                c.getInt(8).coerceAtLeast(0), if (c.columnCount > 10) (c.getString(10) ?: "") else "", c.getInt(9).coerceAtLeast(0),
                            )
                        )
                    }
                }
            } catch (_: Exception) {}
            out
        }
        byId.clear(); list.forEach { byId[it.id] = it }
        songs = list
        loaded = true
    }
}

fun List<Song>.sorted(mode: Int): List<Song> = when (mode) {
    1 -> sortedBy { it.artist.lowercase() }
    2 -> sortedBy { it.album.lowercase() }
    3 -> sortedByDescending { it.dateAdded }
    4 -> sortedByDescending { it.durationMs }
    else -> sortedBy { it.title.lowercase() }
}
