package com.tombad8900.mediaflow.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The server list of a real work page.
 *
 * `pages/mycima_watch_servers.html` is the watch block copied verbatim from
 * https://mycima.directory/فيلم-حدواة-2026/ : five labelled servers, each an
 * `<li data-watch="https://govid.live/play/=...">`, in the page's own order.
 */
class ServerListReaderTest {

    private val pageUrl = "https://mycima.directory/%d9%81%d9%8a%d9%84%d9%85-%d8%ad%d8%af%d9%88%d8%a7%d8%a9-2026/"

    private fun fixture(): String =
        checkNotNull(javaClass.classLoader?.getResourceAsStream("pages/mycima_watch_servers.html"))
            .bufferedReader().use { it.readText() }

    @Test
    fun `reads the five servers of the real page, in page order, with their labels`() {
        val scan = ServerListReader.read(fixture(), pageUrl)
        assertEquals(5, scan.servers.size)
        assertEquals(listOf("Vidsharing", "vidara", "Vinvo", "uqload", "voe"), scan.servers.map { it.label })
        assertTrue(scan.servers.all { it.url.startsWith("https://govid.live/play/") })
        assertTrue(scan.servers.all { it.url.length > 40 })
        assertEquals(scan.servers.map { it.url }.distinct().size, scan.servers.size)
        assertFalse(scan.isSeries)
        assertEquals(0, scan.episodes.size)
    }

    @Test
    fun `a page whose watch block is missing has no servers`() {
        val html = """<html><body><h1>Film</h1><a href="/x/">x</a></body></html>"""
        val scan = ServerListReader.read(html, pageUrl)
        assertEquals(0, scan.servers.size)
        assertFalse(scan.isSeries)
    }

    @Test
    fun `a series page lists its episodes instead of servers`() {
        // Episode slugs are percent-encoded Arabic on the real site, so the fixture is
        // encoded the same way rather than hand-typed.
        val first = java.net.URLEncoder.encode("مسلسل-الحلقة-1", "UTF-8")
        val second = java.net.URLEncoder.encode("مسلسل-الحلقة-2", "UTF-8")
        val html = """
            <html><body><h1>مسلسل تجريبي</h1>
              <a href="/$first/">الحلقة 1</a>
              <a href="/$second/">الحلقة 2</a>
              <a href="https://other.example/episode-3/">elsewhere</a>
              <a href="/about/">about</a>
            </body></html>
        """.trimIndent()
        val scan = ServerListReader.read(html, "https://mycima.directory/series/demo/")
        assertTrue(scan.isSeries)
        assertEquals(2, scan.episodes.size)
        assertTrue(scan.episodes[0].url.endsWith("/$first/"))
        assertTrue(scan.episodes.all { it.url.startsWith("https://mycima.directory/") })
    }

    @Test
    fun `an element outside the watch block does not become a server`() {
        val html = """
            <html><body>
              <div id="WatchList"><ul id="watch">
                <li data-watch="https://govid.live/play/=aaa/">Voe</li>
              </ul></div>
              <div class="ad"><span data-url="https://ads.example/track">ad</span></div>
            </body></html>
        """.trimIndent()
        val scan = ServerListReader.read(html, pageUrl)
        assertEquals(1, scan.servers.size)
        assertEquals("Voe", scan.servers[0].label)
    }

    @Test
    fun `the live DOM payload is parsed by the same rules`() {
        val payload = "\"{\\\"title\\\":\\\"فيلم حدوتة 2026\\\",\\\"servers\\\":[" +
            "{\\\"label\\\":\\\"Voe\\\",\\\"url\\\":\\\"https://govid.live/play/=a/\\\"}," +
            "{\\\"label\\\":\\\"Uqload\\\",\\\"url\\\":\\\"https://govid.live/play/=b/\\\"}]," +
            "\\\"episodes\\\":[]}\""
        val scan = ServerListReader.parseScriptScan(payload)
        assertEquals("فيلم حدوتة 2026", scan.title)
        assertEquals(listOf("Voe", "Uqload"), scan.servers.map { it.label })
        assertFalse(scan.isSeries)
    }

    @Test
    fun `an empty or failed payload is empty, not a crash`() {
        assertEquals(0, ServerListReader.parseScriptScan(null).servers.size)
        assertEquals(0, ServerListReader.parseScriptScan("null").servers.size)
        assertEquals(0, ServerListReader.parseScriptScan("\"not json\"").servers.size)
    }
}
