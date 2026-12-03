package com.aria.player

/** Rule-based playlists. Pure logic: evaluated against the live library and listening stats, so they update when either changes. */
enum class Field { ARTIST, ALBUM, GENRE, YEAR, DURATION_SEC, PLAY_COUNT, DAYS_SINCE_PLAYED, DAYS_SINCE_ADDED, FAVORITE, MISSING_METADATA }
enum class Op { EQ, CONTAINS, GT, LT }

data class Rule(val field: Field, val op: Op, val value: String = "")

data class SmartPlaylist(val id: String, val rules: List<Rule>, val matchAll: Boolean = true, val limit: Int = 0, val sort: Sort = Sort.ADDED)
enum class Sort { ADDED, PLAYS, LAST_PLAYED, TITLE }

/** Listening stats and favorites the rules can look at. */
class Stats(val counts: Map<Long, Int>, val last: Map<Long, Long>, val liked: Set<Long>, val now: Long)

object SmartEngine {
    private const val DAY = 86_400_000L

    private fun num(s: String) = s.toDoubleOrNull() ?: Double.NaN

    private fun cmp(v: Double, op: Op, target: String): Boolean {
        val t = num(target)
        return when (op) { Op.GT -> v > t; Op.LT -> v < t; Op.EQ -> v == t; else -> false }
    }

    private fun text(v: String, op: Op, target: String) = when (op) {
        Op.EQ -> v.equals(target, true)
        Op.CONTAINS -> v.contains(target, true)
        else -> false
    }

    fun matches(r: Rule, s: Song, st: Stats): Boolean = when (r.field) {
        Field.ARTIST -> text(s.artist, r.op, r.value)
        Field.ALBUM -> text(s.album, r.op, r.value)
        Field.GENRE -> text(s.genre, r.op, r.value)
        Field.YEAR -> cmp(s.year.toDouble(), r.op, r.value)
        Field.DURATION_SEC -> cmp(s.durationMs / 1000.0, r.op, r.value)
        Field.PLAY_COUNT -> cmp((st.counts[s.id] ?: 0).toDouble(), r.op, r.value)
        // Never played songs have no "days since played"; they do not match date rules.
        Field.DAYS_SINCE_PLAYED -> st.last[s.id]?.takeIf { it > 0 }?.let { cmp((st.now - it) / DAY.toDouble(), r.op, r.value) } ?: false
        Field.DAYS_SINCE_ADDED -> cmp((st.now - s.dateAdded * 1000L) / DAY.toDouble(), r.op, r.value)
        Field.FAVORITE -> (s.id in st.liked) == (r.value != "false")
        Field.MISSING_METADATA -> (s.artist == "Unknown" || s.album == "Unknown" || s.title == "?") == (r.value != "false")
    }

    fun eval(p: SmartPlaylist, songs: List<Song>, st: Stats): List<Song> {
        val hit = songs.filter { s -> if (p.rules.isEmpty()) true else if (p.matchAll) p.rules.all { matches(it, s, st) } else p.rules.any { matches(it, s, st) } }
        val sorted = when (p.sort) {
            Sort.ADDED -> hit.sortedByDescending { it.dateAdded }
            Sort.PLAYS -> hit.sortedByDescending { st.counts[it.id] ?: 0 }
            Sort.LAST_PLAYED -> hit.sortedByDescending { st.last[it.id] ?: 0L }
            Sort.TITLE -> hit.sortedBy { it.title.lowercase() }
        }
        return if (p.limit > 0) sorted.take(p.limit) else sorted
    }

    /** Built-in smart playlists. Thresholds are plain numbers, documented here. */
    val builtin = listOf(
        SmartPlaylist("recently_added", listOf(Rule(Field.DAYS_SINCE_ADDED, Op.LT, "30")), limit = 100),
        SmartPlaylist("most_played", listOf(Rule(Field.PLAY_COUNT, Op.GT, "0")), sort = Sort.PLAYS, limit = 50),
        SmartPlaylist("never_played", listOf(Rule(Field.PLAY_COUNT, Op.LT, "1"))),
        SmartPlaylist("recently_played", listOf(Rule(Field.DAYS_SINCE_PLAYED, Op.LT, "7")), sort = Sort.LAST_PLAYED),
        // played at least 3 times, but not for 30+ days
        SmartPlaylist("forgotten_gems", listOf(Rule(Field.PLAY_COUNT, Op.GT, "2"), Rule(Field.DAYS_SINCE_PLAYED, Op.GT, "30")), sort = Sort.PLAYS),
        SmartPlaylist("short_tracks", listOf(Rule(Field.DURATION_SEC, Op.LT, "120")), sort = Sort.TITLE),
        SmartPlaylist("long_tracks", listOf(Rule(Field.DURATION_SEC, Op.GT, "360")), sort = Sort.TITLE),
        SmartPlaylist("favorites", listOf(Rule(Field.FAVORITE, Op.EQ, "true")), sort = Sort.TITLE),
        SmartPlaylist("missing_metadata", listOf(Rule(Field.MISSING_METADATA, Op.EQ, "true")), sort = Sort.TITLE),
    )
}
