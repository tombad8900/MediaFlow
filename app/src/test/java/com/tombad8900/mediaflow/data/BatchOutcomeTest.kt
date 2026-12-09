package com.tombad8900.mediaflow.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BatchOutcomeTest {

    @Test
    fun `a saved direct link wins over player pages`() {
        assertEquals(BatchOutcome.DIRECT_MEDIA, BatchOutcome.of(directMediaSaved = 1, savedPlayerPages = 20))
    }

    @Test
    fun `player pages alone are counted as player pages, not as nothing`() {
        assertEquals(BatchOutcome.PLAYER_PAGES_ONLY, BatchOutcome.of(directMediaSaved = 0, savedPlayerPages = 20))
    }

    @Test
    fun `nothing saved is nothing`() {
        assertEquals(BatchOutcome.NOTHING, BatchOutcome.of(directMediaSaved = 0, savedPlayerPages = 0))
    }

    @Test
    fun `a temporary link that was dropped leaves the title without a direct link`() {
        // A signed media URL is redacted on purpose, so nothing direct is saved.
        assertEquals(BatchOutcome.NOTHING, BatchOutcome.of(directMediaSaved = 0, savedPlayerPages = 0))
    }
}
