package com.aria.player

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Backup and restore of settings, playlists and liked songs as one JSON file. Audio files are never copied.
 * Songs are stored with title, artist and duration so they can be matched again on another device or after a rescan.
 */
object Backup {
    class Result(val ok: Boolean, val settings: Int = 0, val lists: Int = 0, val songsMatched: Int = 0, val songsMissing: Int = 0, val error: String = "")

    private fun songJson(id: Long): JSONObject? {
        val s = Library.byId[id] ?: return JSONObject().put("id", id)
        return JSONObject().put("id", id).put("title", s.title).put("artist", s.artist).put("dur", s.durationMs)
    }

    suspend fun export(ctx: Context, uri: Uri, includeSettings: Boolean, includePlaylists: Boolean): Result = withContext(Dispatchers.IO) {
        try {
            val o = JSONObject().put("app", "Bocchi").put("format", 1).put("created", System.currentTimeMillis())
            if (includeSettings) o.put("settings", Prefs.dump())
            if (includePlaylists) {
                o.put("liked", JSONArray().apply { Playlists.liked.forEach { songJson(it)?.let { j -> put(j) } } })
                o.put("playlists", JSONArray().apply {
                    Playlists.lists.forEach { pl -> put(JSONObject().put("name", pl.name).put("songs", JSONArray().apply { pl.ids.forEach { songJson(it)?.let { j -> put(j) } } })) }
                })
            }
            ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(o.toString(1).toByteArray()) }
            Result(true, settings = if (includeSettings) o.getJSONObject("settings").length() else 0, lists = Playlists.lists.size)
        } catch (e: Exception) { Result(false, error = e.message ?: "failed") }
    }

    private fun match(j: JSONObject): Long? {
        val id = j.optLong("id", -1)
        val title = j.optString("title"); val artist = j.optString("artist"); val dur = j.optLong("dur", -1)
        Library.byId[id]?.let { if (title.isBlank() || (it.title == title && it.artist == artist)) return it.id }
        if (title.isBlank()) return null
        val c = Library.songs.filter { it.title.equals(title, true) && it.artist.equals(artist, true) }
        return (c.firstOrNull { dur < 0 || kotlin.math.abs(it.durationMs - dur) < 3000 } ?: c.firstOrNull())?.id
    }

    suspend fun import(ctx: Context, uri: Uri, withSettings: Boolean, withPlaylists: Boolean): Result = withContext(Dispatchers.IO) {
        try {
            val text = ctx.contentResolver.openInputStream(uri)!!.use { String(it.readBytes()) }
            val o = JSONObject(text)
            if (o.optString("app") != "Bocchi") return@withContext Result(false, error = "not a Bocchi backup")
            var sets = 0; var matched = 0; var missing = 0; var nl = 0
            if (withPlaylists && (o.has("playlists") || o.has("liked"))) {
                fun ids(a: JSONArray?): List<Long> = if (a == null) emptyList() else (0 until a.length()).mapNotNull { i ->
                    val id = match(a.getJSONObject(i)); if (id == null) missing++ else matched++; id
                }
                val liked = ids(o.optJSONArray("liked"))
                val pa = o.optJSONArray("playlists") ?: JSONArray()
                val lists = (0 until pa.length()).map { i -> val p = pa.getJSONObject(i); PL(java.util.UUID.randomUUID().toString(), p.optString("name", "Playlist"), ids(p.optJSONArray("songs"))) }
                nl = lists.size
                withContext(Dispatchers.Main) { Playlists.replaceAll(liked, lists) }
            }
            if (withSettings && o.has("settings")) sets = Prefs.restore(o.getJSONObject("settings"))
            Result(true, sets, nl, matched, missing)
        } catch (e: Exception) { Result(false, error = e.message ?: "failed") }
    }
}
