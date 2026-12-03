package com.aria.player

import org.junit.Assert.*
import org.junit.Test

class LrcParserTest {
    @Test fun parsesSyncedLines() {
        val l = LrcParser.parse("[00:01.50]Hello\n[00:03.00]World", "t")!!
        assertTrue(l.synced)
        assertEquals(listOf(1500L, 3000L), l.lines.map { it.timeMs })
        assertEquals("Hello", l.lines[0].text)
    }
    @Test fun fractionIsPaddedNotScaled() {
        val l = LrcParser.parse("[00:12.5]a\n[00:13.05]b", "t")!!
        assertEquals(12500L, l.lines[0].timeMs)
        assertEquals(13050L, l.lines[1].timeMs)
    }
    @Test fun multipleStampsOnOneLineAreSorted() {
        val l = LrcParser.parse("[00:10.00][00:02.00]Chorus\n[00:05.00]Verse", "t")!!
        assertEquals(listOf(2000L, 5000L, 10000L), l.lines.map { it.timeMs })
    }
    @Test fun enhancedWordTimes() {
        val l = LrcParser.parse("[00:01.00]<00:01.00>Hi <00:01.50>there\n[00:03.00]x", "t")!!
        val w = l.lines[0].words!!
        assertEquals(2, w.size)
        assertEquals(1500L, w[1].first)
        assertEquals("Hi there", l.lines[0].text)
    }
    @Test fun plainLyricsAreUnsyncedAndTagsDropped() {
        val l = LrcParser.parse("[ar:Someone]\nline one\nline two", "t")!!
        assertFalse(l.synced)
        assertEquals(listOf("line one", "line two"), l.lines.map { it.text })
    }
    @Test fun blankReturnsNull() { assertNull(LrcParser.parse("  \n ", "t")) }
}
