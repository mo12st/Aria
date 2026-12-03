package com.aria.player

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import java.util.Calendar
import java.util.Random

object History {
    private lateinit var sp: SharedPreferences
    val counts = mutableStateMapOf<Long, Int>()
    val last = mutableStateMapOf<Long, Long>()
    var version by mutableIntStateOf(0)
        private set

    fun init(c: Context) {
        sp = c.getSharedPreferences("history", Context.MODE_PRIVATE)
        for (e in (sp.getString("d", "") ?: "").split(';')) {
            try {
                val p = e.split(',')
                if (p.size == 3) { counts[p[0].toLong()] = p[1].toInt(); last[p[0].toLong()] = p[2].toLong() }
            } catch (_: Exception) {}
        }
    }

    fun record(id: Long) {
        counts[id] = (counts[id] ?: 0) + 1
        last[id] = System.currentTimeMillis()
        save()
    }

    fun clear() { counts.clear(); last.clear(); save() }

    private fun save() {
        sp.edit().putString("d", counts.keys.joinToString(";") { "$it,${counts[it]},${last[it] ?: 0}" }).apply()
        version++
    }

    /** Debug-only sample data for screenshots. */
    fun seedDemo(songs: List<Song>) {
        if (counts.isNotEmpty() || songs.isEmpty()) return
        val now = System.currentTimeMillis()
        songs.forEachIndexed { i, s ->
            counts[s.id] = (songs.size - i) * 3
            last[s.id] = now - i * 3_600_000L
        }
        save()
    }

    fun recent(n: Int): List<Song> = last.entries.sortedByDescending { it.value }.mapNotNull { Library.byId[it.key] }.take(n)
    fun most(n: Int): List<Song> = counts.entries.filter { it.value > 0 }.sortedByDescending { it.value }.mapNotNull { Library.byId[it.key] }.take(n)
}

data class Shelf(val title: String, val subtitle: String, val songs: List<Song>, val c1: Color, val c2: Color, val playlistId: String? = null)


object Mixes {
    val gradients = listOf(
        Color(0xFF8E2DE2) to Color(0xFF3A1C71), Color(0xFF11998E) to Color(0xFF0B3B36), Color(0xFFFF512F) to Color(0xFF7A1F10),
        Color(0xFF2193B0) to Color(0xFF123B52), Color(0xFFF5C518) to Color(0xFF6B4E00), Color(0xFFEC407A) to Color(0xFF560B2B),
    )

    private fun seed(): Long {
        val c = Calendar.getInstance()
        return c.get(Calendar.YEAR) * 1000L + c.get(Calendar.DAY_OF_YEAR)
    }

    fun build(all: List<Song>, onRepeat: String, daily: String, discover: String, forgotten: String, fresh: String, plays: String): List<Shelf> {
        if (all.isEmpty()) return emptyList()
        val out = ArrayList<Shelf>()
        val rnd = { Random(seed()) }
        val counts = History.counts
        var g = 0
        fun grad() = gradients[g++ % gradients.size]

        val top = History.most(30)
        if (top.size >= 3) { val (a, b) = grad(); out.add(Shelf(onRepeat, plays, top, a, b)) }

        // Daily mixes: top artists by plays (or by library size when no history)
        val artistScore = all.groupBy { it.artist }.mapValues { (_, l) -> l.sumOf { (counts[it.id] ?: 0) * 10 + 1 } }
        val artists = artistScore.entries.sortedByDescending { it.value }.map { it.key }.filter { it != "Unknown" }.take(3)
        artists.forEachIndexed { i, ar ->
            val songs = all.filter { it.artist == ar }.shuffled(rnd()).take(35)
            if (songs.size >= 2) { val (a, b) = grad(); out.add(Shelf("$daily ${i + 1}", ar, songs, a, b)) }
        }

        val unplayed = all.filter { (counts[it.id] ?: 0) == 0 }
        if (unplayed.size >= 3) { val (a, b) = grad(); out.add(Shelf(discover, "${unplayed.size}", unplayed.shuffled(rnd()).take(40), a, b)) }

        val weekAgo = System.currentTimeMillis() - 7 * 86_400_000L
        val forg = all.filter { (counts[it.id] ?: 0) >= 2 && (History.last[it.id] ?: 0L) < weekAgo }.sortedByDescending { counts[it.id] }.take(40)
        if (forg.size >= 3) { val (a, b) = grad(); out.add(Shelf(forgotten, "", forg, a, b)) }

        val fresh30 = all.sortedByDescending { it.dateAdded }.take(30)
        val (a, b) = grad(); out.add(Shelf(fresh, "", fresh30, a, b))
        return out
    }
}
