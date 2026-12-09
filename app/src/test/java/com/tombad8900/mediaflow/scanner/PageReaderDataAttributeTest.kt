package com.tombad8900.mediaflow.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A server list does not have to be anchors, iframes or metadata: this site family
 * keeps it in `data-watch` attributes on plain list items. The reader must find it
 * from the attribute alone, and must not turn share or image attributes into servers.
 */
class PageReaderDataAttributeTest {

    private val page = "https://mycima.directory/%D9%81%D9%8A%D9%84%D9%85-%D8%AD%D8%AF%D9%88%D8%AA%D8%A9-2026/"

    private fun fixture(name: String): String =
        PageReaderDataAttributeTest::class.java.getResourceAsStream(name)!!.readBytes().decodeToString()

    @Test
    fun `reads the real server list carried only in data-watch attributes`() {
        val result = PageReader.read(fixture("/pages/mycima_watch_servers.html"), page)
        assertEquals(5, result.sources.size)
        assertTrue(result.sources.all { it.kind == PageSource.KIND_EMBED })
        assertTrue(result.sources.all { it.host == "govid.live" })
        assertEquals(
            listOf("Vidsharing", "vidara", "Vinvo", "uqload", "voe"),
            result.sources.map { it.label }
        )
        assertEquals("li[data-watch]", result.sources.first().origin)
        assertTrue(result.media.isEmpty())
    }

    @Test
    fun `a data attribute holding a media file is a media source`() {
        val html = """
            <html><body>
              <div class="row" data-file="https://cdn.example.net/films/abc.mp4"></div>
              <div class="row" data-source="https://cdn.example.net/films/abc/master.m3u8"></div>
            </body></html>
        """.trimIndent()
        val result = PageReader.read(html, page)
        assertEquals(2, result.media.size)
        assertTrue(result.media.any { it.url.endsWith("abc.mp4") })
        assertTrue(result.media.any { it.url.endsWith("master.m3u8") })
    }

    @Test
    fun `share links and images in data attributes are not servers`() {
        val html = """
            <html><body>
              <a class="share" data-share="https://www.facebook.com/sharer.php?u=https%3A%2F%2Fexample.com%2Fx" href="#">share</a>
              <img data-src="https://mycima.directory/wp-content/uploads/poster.jpg">
              <div data-lazy="https://cdn.example.net/img/poster.webp"></div>
              <div data-nonce="9f8a7b6c5d4e3f2a1b0c"></div>
            </body></html>
        """.trimIndent()
        val result = PageReader.read(html, page)
        assertTrue(result.sources.isEmpty())
    }

    @Test
    fun `an unrelated data attribute with a page url on the same host is ignored`() {
        val html = """
            <html><body>
              <div class="crumb" data-tracking="https://mycima.directory/page/2/"></div>
            </body></html>
        """.trimIndent()
        val result = PageReader.read(html, page)
        assertFalse(result.sources.any { it.url.contains("/page/2/") })
    }
}
