package com.aria.player

import org.junit.Assert.*
import org.junit.Test

class SmartEngineTest {
    private val now = 100L * 86_400_000L
    private fun song(id: Long, dur: Long = 200_000, artist: String = "A", album: String = "B", added: Long = 0, year: Int = 2000, genre: String = "") =
        Song(id, "t$id", artist, album, 0, dur, "", added, year, genre)
    private fun pl(id: String) = SmartEngine.builtin.first { it.id == id }
    private fun st(counts: Map<Long, Int> = emptyMap(), last: Map<Long, Long> = emptyMap(), liked: Set<Long> = emptySet()) = Stats(counts, last, liked, now)

    @Test fun neverPlayed() {
        val r = SmartEngine.eval(pl("never_played"), listOf(song(1), song(2)), st(counts = mapOf(1L to 2)))
        assertEquals(listOf(2L), r.map { it.id })
    }
    @Test fun shortAndLong() {
        val l = listOf(song(1, 60_000), song(2, 200_000), song(3, 400_000))
        assertEquals(listOf(1L), SmartEngine.eval(pl("short_tracks"), l, st()).map { it.id })
        assertEquals(listOf(3L), SmartEngine.eval(pl("long_tracks"), l, st()).map { it.id })
    }
    @Test fun forgottenGemsNeedPlaysAndAge() {
        val day = 86_400_000L
        val l = listOf(song(1), song(2), song(3))
        val r = SmartEngine.eval(pl("forgotten_gems"), l, st(counts = mapOf(1L to 5, 2L to 5, 3L to 1), last = mapOf(1L to now - 60 * day, 2L to now - 2 * day, 3L to now - 90 * day)))
        assertEquals(listOf(1L), r.map { it.id })
    }
    @Test fun recentlyPlayedIgnoresNeverPlayed() {
        val day = 86_400_000L
        val r = SmartEngine.eval(pl("recently_played"), listOf(song(1), song(2)), st(last = mapOf(1L to now - day)))
        assertEquals(listOf(1L), r.map { it.id })
    }
    @Test fun favoritesAndMissingMetadata() {
        val l = listOf(song(1), song(2, artist = "Unknown"))
        assertEquals(listOf(1L), SmartEngine.eval(pl("favorites"), l, st(liked = setOf(1L))).map { it.id })
        assertEquals(listOf(2L), SmartEngine.eval(pl("missing_metadata"), l, st()).map { it.id })
    }
    @Test fun orConditionsAndCustomRules() {
        val l = listOf(song(1, genre = "Rock"), song(2, year = 1995), song(3))
        val p = SmartPlaylist("x", listOf(Rule(Field.GENRE, Op.CONTAINS, "rock"), Rule(Field.YEAR, Op.LT, "2000")), matchAll = false)
        assertEquals(setOf(1L, 2L), SmartEngine.eval(p, l, st()).map { it.id }.toSet())
        val q = SmartPlaylist("y", p.rules, matchAll = true)
        assertTrue(SmartEngine.eval(q, l, st()).isEmpty())
    }
    @Test fun recentlyAddedUsesSeconds() {
        // dateAdded is in seconds (MediaStore)
        val l = listOf(song(1, added = now / 1000 - 5 * 86_400), song(2, added = now / 1000 - 90 * 86_400))
        assertEquals(listOf(1L), SmartEngine.eval(pl("recently_added"), l, st()).map { it.id })
    }
}
