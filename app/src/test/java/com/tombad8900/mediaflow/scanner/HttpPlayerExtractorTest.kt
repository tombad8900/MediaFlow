package com.tombad8900.mediaflow.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HttpPlayerExtractorTest {

    private val extractor = HttpPlayerExtractor()
    private val base = "https://example.com/title/abc"

    @Test
    fun `iframe and video sources are classified`() {
        val html = """
            <html><body>
              <iframe src="https://embed.example.net/watch/xyz"></iframe>
              <video src="https://cdn.example.net/movie.mp4"></video>
            </body></html>
        """.trimIndent()
        val result = extractor.parseCandidates(html, base)
        assertTrue(result.any { it.kind == "player_page" && it.url == "https://embed.example.net/watch/xyz" })
        assertTrue(result.any { it.kind == "media" && it.url == "https://cdn.example.net/movie.mp4" })
    }

    @Test
    fun `relative iframe src resolves against page url`() {
        val html = """<iframe src="/embed/55"></iframe>"""
        val result = extractor.parseCandidates(html, base)
        assertTrue(result.any { it.url == "https://example.com/embed/55" && it.kind == "player_page" })
    }

    @Test
    fun `media urls inside inline scripts are found`() {
        val html = """
            <script>
              var sources = [{file: "https:\/\/cdn.example.net\/hls\/master.m3u8?token=abc"}];
            </script>
        """.trimIndent()
        val result = extractor.parseCandidates(html, base)
        assertTrue(result.any { it.kind == "media" && it.url.startsWith("https://cdn.example.net/hls/master.m3u8") })
    }

    @Test
    fun `watch anchors to another page are navigation, not servers of this page`() {
        // A link to a different watch page is how sites navigate between titles.
        // It must not become a saved server for the title being read (layer 1 keeps it
        // in PageReadResult.relatedPlayerLinks instead).
        val html = """<a href="https://example.com/watch/99">مشاهدة</a>"""
        val result = extractor.parseCandidates(html, base)
        assertTrue(result.isEmpty())
        assertTrue(PageReader.read(html, base).relatedPlayerLinks.any { it.url == "https://example.com/watch/99" })
    }

    @Test
    fun `non http schemes and duplicates are dropped`() {
        val html = """
            <iframe src="javascript:alert(1)"></iframe>
            <iframe src="https://embed.example.net/watch/xyz"></iframe>
            <iframe data-src="https://embed.example.net/watch/xyz"></iframe>
        """.trimIndent()
        val result = extractor.parseCandidates(html, base)
        assertEquals(1, result.size)
        assertEquals("https://embed.example.net/watch/xyz", result[0].url)
    }

    @Test
    fun `script candidate parser reads evaluateJavascript payload`() {
        val payload = "\"[{\\\"url\\\":\\\"https://cdn.example.net/a.m3u8\\\",\\\"kind\\\":\\\"media\\\"}]\""
        val result = parseScriptCandidates(payload)
        assertEquals(1, result.size)
        assertEquals("media", result[0].kind)
        assertEquals("https://cdn.example.net/a.m3u8", result[0].url)
    }

    @Test
    fun `same site matching follows the scanner rules`() {
        assertTrue(sameSite("www.example.com", "example.com"))
        assertTrue(sameSite("cdn.example.com", "example.com"))
        assertTrue(!sameSite("other.net", "example.com"))
    }
}

class HttpPlayerExtractorWatchVariantTest {

    private val extractor = HttpPlayerExtractor()
    private val base = "https://wsflix.example/movie/some-title_732f77C/"

    @Test
    fun `same path anchor with added query is a watch variant`() {
        val html = """<a href="/movie/some-title_732f77C/?vod=1080p">1080p</a>"""
        val result = extractor.parseCandidates(html, base)
        assertTrue(result.any { it.kind == "player_page" && it.url == "https://wsflix.example/movie/some-title_732f77C/?vod=1080p" })
    }

    @Test
    fun `direct mp4 inside inline player script is media`() {
        val html = """
            <script>var player=videojs("my-video");player.src({src:"https://streamix.example/abc/def.mp4?some-title",type:"video/mp4"});</script>
        """.trimIndent()
        val result = extractor.parseCandidates(html, "https://wsflix.example/movie/some-title_732f77C/?vod=1080p")
        assertTrue(result.any { it.kind == "media" && it.url.startsWith("https://streamix.example/abc/def.mp4") })
    }
}
