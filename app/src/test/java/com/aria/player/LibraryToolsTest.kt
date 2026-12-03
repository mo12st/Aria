package com.aria.player

import org.junit.Assert.*
import org.junit.Test

class LibraryToolsTest {
    private fun s(id: Long, t: String, a: String = "A", al: String = "Al", d: Long = 200_000, y: Int = 2020, g: String = "Pop") = Song(id, t, a, al, 1, d, "/m/$t.mp3", 0, y, g, 1)

    @Test fun csvEscapesCommasAndQuotes() {
        val out = LibraryTools.csv(listOf(s(1, "Hello, \"World\"")))
        assertTrue(out.contains("\"Hello, \"\"World\"\"\""))
        assertTrue(out.startsWith("title,artist"))
    }

    @Test fun m3uHasHeaderAndEntries() {
        val out = LibraryTools.m3u8(listOf(s(1, "One"), s(2, "Two")))
        assertTrue(out.startsWith("#EXTM3U"))
        assertEquals(2, out.lines().count { it.startsWith("#EXTINF") })
        assertTrue(out.contains("/m/Two.mp3"))
    }

    @Test fun jsonEscapes() {
        val out = LibraryTools.json(listOf(s(1, "a\"b\nc")))
        assertTrue(out.contains("a\\\"b\\nc"))
    }

    @Test fun healthFindsDuplicatesAndMissing() {
        val h = LibraryTools.health(listOf(s(1, "Song X"), s(2, "song x!", d = 200_500), s(3, "Other", a = "Unknown", y = 0), s(4, "Tiny", d = 10_000)))
        assertEquals(1, h.duplicates.size)
        assertEquals(1, h.missingArtist.size)
        assertEquals(1, h.missingYear.size)
        assertEquals(1, h.veryShort.size)
    }
}
