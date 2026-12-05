package com.tombad8900.mediaflow.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleHeuristicTest {

    @Test
    fun `small mp4 is a likely sample`() {
        assertTrue(SampleHeuristic.isLikelySample("mp4", 3_726_262L))
    }

    @Test
    fun `movie sized mp4 is not a sample`() {
        assertFalse(SampleHeuristic.isLikelySample("mp4", 700_000_000L))
    }

    @Test
    fun `playlists are never flagged by manifest size`() {
        assertFalse(SampleHeuristic.isLikelySample("m3u8", 2_000L))
        assertFalse(SampleHeuristic.isLikelySample("mpd", 2_000L))
    }

    @Test
    fun `unknown size stays unflagged`() {
        assertFalse(SampleHeuristic.isLikelySample("mp4", null))
    }
}
