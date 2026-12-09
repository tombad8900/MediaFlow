package com.tombad8900.mediaflow.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HopPlannerTest {

    private val page = "https://site.example/film/hadota-2026/"

    @Test
    fun `opens the first player page that is not this page and not blocked`() {
        val candidates = listOf(
            PlayerCandidate("https://ads.example/banner.php", "player_page"),
            PlayerCandidate("https://govid.live/play/=abc/", "player_page"),
            PlayerCandidate("https://other.example/embed/2", "player_page")
        )
        val next = HopPlanner.nextHop(candidates, page, page) { it.contains("ads.example") }
        assertEquals("https://govid.live/play/=abc/", next)
    }

    @Test
    fun `a hop is allowed from a page we opened ourselves`() {
        val candidates = listOf(PlayerCandidate("https://host2.example/embed/inner", "player_page"))
        val next = HopPlanner.nextHop(candidates, page, "https://govid.live/play/=abc/") { false }
        assertEquals("https://host2.example/embed/inner", next)
    }

    @Test
    fun `never hops to the title page or the page already open`() {
        val candidates = listOf(
            PlayerCandidate(page, "player_page"),
            PlayerCandidate("https://govid.live/play/=abc/", "player_page")
        )
        assertNull(HopPlanner.nextHop(candidates, page, "https://govid.live/play/=abc/") { false })
    }

    @Test
    fun `media candidates are not hops`() {
        val candidates = listOf(PlayerCandidate("https://cdn.example/a/master.m3u8", "media"))
        assertNull(HopPlanner.nextHop(candidates, page, page) { false })
    }

    @Test
    fun `the hop budget is small and fixed`() {
        assertEquals(3, HopPlanner.MAX_HOPS)
    }
}
