package com.tombad8900.mediaflow.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What one title's list looks like after the classifier and the ranking.
 *
 * The requests below are the ones actually captured on the live pages for
 * `mycima.directory` on 2026-12-09: the title page's font stylesheet, the five
 * requests of a `govid.live/play/` wrapper, and the ten of its embed page.
 * The expected result is the site's own five servers plus the one embed page,
 * and nothing else.
 */
class WorkPageListTest {

    private val workPage = "https://mycima.directory/%d9%81%d9%8a%d9%84%d9%85-%d8%ad%d8%af%d9%88%d8%a7%d8%a9-2026/"
    private val wrapperPage = "https://govid.live/play/=0TPnNjcstGbJxEOFtWdtFFOSpld2lDb3g0MsBzSh9ie2wGZQ9icEFXTTZTcMRDdnp1Q3MDTQ9kWaFzbYhXaQdDaVFEbZNHOi9Ed0oER5RDUyV1T1NVTrMWR1iQLSl1DZcevJ1yvm8rG/"

    /** url, Accept header, Sec-Fetch-Dest, and whether the page hides the frame. */
    private data class Captured(val url: String, val accept: String, val dest: String, val hidden: Boolean = false)

    private val capturedOnTitlePage = listOf(
        Captured(
            "https://fonts.googleapis.com/css2?family=Changa:wght@200;300;400;500;600;700;800&display=swap",
            "text/css,*/*;q=0.1",
            "style"
        ),
        Captured("https://static.cloudflareinsights.com/beacon.min.js/vce7018", "*/*", "script"),
        Captured("https://secure.gravatar.com/avatar/655d85ef2fafdb3a?s=100&d=mm", "image/avif,image/webp,*/*;q=0.8", "image")
    )

    private val capturedOnWrapper = listOf(
        Captured("https://jw.amselragman.com/rl19eKtRzoPKZJh/114552", "*/*", "script"),
        Captured("https://www.googletagmanager.com/gtag/js?id=G-HG7VQRN0KD", "*/*", "script"),
        Captured("https://govid.live/e/230773/?pic=aHR0cHM6Ly9teWNpbWEucGFnZS8=", "text/html,application/xhtml+xml", "iframe"),
        Captured("https://mycima.help/", "text/html,application/xhtml+xml", "iframe", hidden = true),
        Captured("https://unpkg.com/disable-devtool@0.3.9/disable-devtool.min.js", "*/*", "script")
    )

    private val capturedOnEmbed = listOf(
        Captured("https://govid.live/js/jquery.min.js", "*/*", "script"),
        Captured("https://govid.live/css/main.css", "text/css,*/*;q=0.1", "style"),
        Captured("https://govid.live/players/jw8/jwplayer.js?v=6", "*/*", "script"),
        Captured("https://govid.live/vidhide/images/favicon/favicon-32x32.png", "image/*", "image")
    )

    private fun classifyAll(pageUrl: String, requests: List<Captured>): List<PlayerCandidate> =
        requests.mapNotNull { request ->
            val kind = RequestClassifier.classify(request.url, request.accept, pageUrl, request.dest)
                ?: return@mapNotNull null
            PlayerCandidate(request.url, kind, origin = PlayerCandidate.ORIGIN_NETWORK)
        }

    @Test
    fun `the kept list for one title is its five servers plus the embed page, and nothing else`() {
        val fromNetwork = classifyAll(workPage, capturedOnTitlePage) +
            classifyAll(wrapperPage, capturedOnWrapper) +
            classifyAll("https://govid.live/e/230773/", capturedOnEmbed)

        // What survives the classifier: the embed document and the tracker frame, which is
        // a real document too. No fonts, no ad scripts, no beacon, no avatar, no assets.
        assertEquals(
            listOf(
                "https://govid.live/e/230773/?pic=aHR0cHM6Ly9teWNpbWEucGFnZS8=",
                "https://mycima.help/"
            ),
            fromNetwork.map { it.url }
        )
        // The tracker is dropped because the page hides it, not because of its address.
        val visible = fromNetwork.filterNot { candidate ->
            capturedOnWrapper.any { it.hidden && it.url == candidate.url }
        }
        assertEquals(listOf("https://govid.live/e/230773/?pic=aHR0cHM6Ly9teWNpbWEucGFnZS8="), visible.map { it.url })

        // The five servers come from the page's own markup, not from the wire.
        val domServers = listOf(
            "https://govid.live/play/=0TPn/",
            "https://govid.live/play/=MHca/",
            "https://govid.live/play/=kGVs/",
            "https://govid.live/play/=wUTx/",
            "https://govid.live/play/=9UER/"
        ).map { PlayerCandidate(it, RequestClassifier.KIND_PLAYER_PAGE, origin = PlayerCandidate.ORIGIN_SERVER_LINK) }

        val list = CandidateRanker.rankForList(domServers + visible)
        assertEquals(6, list.size)
        assertEquals(domServers.map { it.url }, list.take(5).map { it.url })
        assertEquals("https://govid.live/e/230773/?pic=aHR0cHM6Ly9teWNpbWEucGFnZS8=", list.last().url)
    }

    @Test
    fun `a hidden frame is dropped from the servers even when the network saw it`() {
        val hidden = setOf("https://mycima.help/")
        val candidates = classifyAll(wrapperPage, capturedOnWrapper) +
            listOf(PlayerCandidate("https://govid.live/play/=0TPn/", RequestClassifier.KIND_PLAYER_PAGE, origin = PlayerCandidate.ORIGIN_SERVER_LINK))
        val servers = CandidateRanker.serverLinks(candidates, hidden)
        assertTrue(servers.contains("https://govid.live/play/=0TPn/"))
        assertTrue(servers.none { it == "https://mycima.help/" })
    }

    @Test
    fun `the servers of the page are tried before a captured document on another host`() {
        val candidates = listOf(
            PlayerCandidate("https://cdn.ads.example/landing", RequestClassifier.KIND_PLAYER_PAGE, origin = PlayerCandidate.ORIGIN_NETWORK),
            PlayerCandidate("https://govid.live/play/=one/", RequestClassifier.KIND_PLAYER_PAGE, origin = PlayerCandidate.ORIGIN_SERVER_LINK)
        )
        val ranked = CandidateRanker.rankForList(candidates)
        assertEquals("https://govid.live/play/=one/", ranked.first().url)
    }
}
