package com.aria.player

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class PL(val id: String, val name: String, val ids: List<Long>)

object Playlists {
    const val LIKED = "liked"
    private lateinit var sp: SharedPreferences
    val liked = mutableStateListOf<Long>() // newest first
    val lists = mutableStateListOf<PL>()

    fun init(c: Context) {
        sp = c.getSharedPreferences("playlists", Context.MODE_PRIVATE)
        try {
            val o = JSONObject(sp.getString("d", "{}") ?: "{}")
            o.optJSONArray("liked")?.let { a -> for (i in 0 until a.length()) liked.add(a.getLong(i)) }
            o.optJSONArray("lists")?.let { a ->
                for (i in 0 until a.length()) {
                    val p = a.getJSONObject(i)
                    val ids = p.getJSONArray("ids").let { x -> (0 until x.length()).map { x.getLong(it) } }
                    lists.add(PL(p.getString("id"), p.getString("name"), ids))
                }
            }
        } catch (_: Exception) {}
    }

    private fun save() {
        val o = JSONObject()
        o.put("liked", JSONArray(liked.toList()))
        o.put("lists", JSONArray().apply {
            lists.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("ids", JSONArray(it.ids))) }
        })
        sp.edit().putString("d", o.toString()).apply()
    }

    fun isLiked(id: Long) = liked.contains(id)
    fun toggleLike(id: Long) { if (!liked.remove(id)) liked.add(0, id); save() }

    fun create(name: String, firstSong: Long? = null): PL {
        val p = PL(UUID.randomUUID().toString(), name.trim().ifBlank { "Playlist" }, listOfNotNull(firstSong))
        lists.add(p); save(); return p
    }
    private fun update(id: String, f: (PL) -> PL) {
        val i = lists.indexOfFirst { it.id == id }
        if (i >= 0) { lists[i] = f(lists[i]); save() }
    }
    fun rename(id: String, name: String) = update(id) { it.copy(name = name.trim().ifBlank { it.name }) }
    fun delete(id: String) { lists.removeAll { it.id == id }; save() }
    fun add(id: String, song: Long) = update(id) { if (song in it.ids) it else it.copy(ids = it.ids + song) }
    fun remove(id: String, song: Long) {
        if (id == LIKED) { liked.remove(song); save() } else update(id) { it.copy(ids = it.ids - song) }
    }
    fun move(id: String, from: Int, to: Int) {
        if (id == LIKED) return
        update(id) {
            if (from !in it.ids.indices || to !in it.ids.indices) it
            else it.copy(ids = it.ids.toMutableList().also { l -> l.add(to, l.removeAt(from)) })
        }
    }

    fun songs(id: String): List<Song> {
        val ids = if (id == LIKED) liked.toList() else lists.firstOrNull { it.id == id }?.ids ?: emptyList()
        return ids.mapNotNull { Library.byId[it] }
    }
    fun name(id: String) = lists.firstOrNull { it.id == id }?.name

    /** Replace liked songs and playlists (used by restore). */
    fun replaceAll(newLiked: List<Long>, newLists: List<PL>) {
        liked.clear(); liked.addAll(newLiked)
        lists.clear(); lists.addAll(newLists)
        save()
    }
}
