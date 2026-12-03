package com.aria.player

/** Built-in tools: library export and library health. Pure functions, no Android dependencies, so they are unit tested. */
object LibraryTools {
    private fun csvCell(s: String): String = if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    fun csv(songs: List<Song>): String = buildString {
        append("title,artist,album,year,genre,track,duration_sec,path\r\n")
        songs.forEach { append(listOf(csvCell(it.title), csvCell(it.artist), csvCell(it.album), if (it.year > 0) it.year.toString() else "", csvCell(it.genre), if (it.track > 0) it.track.toString() else "", (it.durationMs / 1000).toString(), csvCell(it.path)).joinToString(",")).append("\r\n") }
    }

    /** Extended M3U8 with UTF-8 text. Paths are the device paths MediaStore reports. */
    fun m3u8(songs: List<Song>, name: String = "Bocchi"): String = buildString {
        append("#EXTM3U\n#PLAYLIST:").append(name.replace('\n', ' ')).append('\n')
        songs.forEach { append("#EXTINF:").append(it.durationMs / 1000).append(',').append((it.artist + " - " + it.title).replace('\n', ' ')).append('\n').append(it.path).append('\n') }
    }

    private fun js(s: String): String = buildString {
        append('"')
        s.forEach { c -> when {
            c == '"' -> append("\\\""); c == '\\' -> append("\\\\"); c == '\n' -> append("\\n"); c == '\r' -> append("\\r"); c == '\t' -> append("\\t")
            c < ' ' -> append("\\u%04x".format(c.code)); else -> append(c)
        } }
        append('"')
    }

    fun json(songs: List<Song>): String = songs.joinToString(",\n", "[\n", "\n]\n") {
        "  {\"title\":${js(it.title)},\"artist\":${js(it.artist)},\"album\":${js(it.album)},\"year\":${it.year},\"genre\":${js(it.genre)},\"track\":${it.track},\"durationSec\":${it.durationMs / 1000},\"path\":${js(it.path)}}"
    }

    class Health(val missingArtist: List<Song>, val missingAlbum: List<Song>, val missingYear: List<Song>, val missingGenre: List<Song>, val duplicates: List<List<Song>>, val veryShort: List<Song>) {
        val issueCount get() = missingArtist.size + missingAlbum.size + duplicates.sumOf { it.size - 1 } + veryShort.size
    }

    private fun unknown(s: String) = s.isBlank() || s.equals("Unknown", true) || s.equals("<unknown>", true)
    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    fun health(songs: List<Song>): Health {
        val dup = songs.filter { norm(it.title).isNotEmpty() }.groupBy { norm(it.title) + "|" + norm(it.artist) + "|" + (it.durationMs / 3000) }.values.filter { it.size > 1 }
        return Health(
            songs.filter { unknown(it.artist) }, songs.filter { unknown(it.album) }, songs.filter { it.year <= 0 }, songs.filter { it.genre.isBlank() },
            dup, songs.filter { it.durationMs in 1..29_999 },
        )
    }
}
