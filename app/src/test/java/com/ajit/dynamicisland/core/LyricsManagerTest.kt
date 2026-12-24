package com.ajit.dynamicisland.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LyricsManagerTest {
    @Test fun parsesMultipleTimestampsAndFractions() {
        val lines = LyricsManager.parseLrc("[00:01.2]First\n[00:02.34][00:03.5]Second")
        assertEquals(listOf(
            SyncedLyricLine(1_200L, "First"),
            SyncedLyricLine(2_340L, "Second"),
            SyncedLyricLine(3_500L, "Second")
        ), lines)
    }

    @Test fun stripsInlineWordTimestamps() {
        val lines = LyricsManager.parseLrc("[01:02.345]Hello <01:02.500>there")
        assertEquals("Hello there", lines.single().text)
        assertEquals(62_345L, lines.single().timeMs)
    }

    @Test fun resolvesCurrentLineByPlaybackPosition() {
        val lines = listOf(
            SyncedLyricLine(1_000L, "First"),
            SyncedLyricLine(2_000L, "Second")
        )
        assertEquals("First", LyricsManager.currentLine(lines, 1_000L)?.text)
        assertEquals("Second", LyricsManager.currentLine(lines, 2_000L)?.text)
        assertNull(LyricsManager.currentLine(emptyList(), 5_000L))
    }
}
