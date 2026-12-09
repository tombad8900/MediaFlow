package com.tombad8900.mediaflow.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageReaderTest {

    private val page = "https://example.com/movie/abc"

    @Test
    fun `reads iframes, media tags and data-embed-url containers`() {
        val html = """
            <html><body>
              <div class="server" data-server="سيرفر 1"><iframe src="//embed.example.net/watch/xyz" title="Server One"></iframe></div>
              <div class="server" data-embed-url="https://vid.example.com/embed/88?token=zz" data-name="VidFast"></div>
              <video controls><source src="https://cdn.example.net/videos/movie.mp4" type="video/mp4"></video>
            </body></html>
        """.trimIndent()
        val result = PageReader.read(html, page)
        assertTrue(result.sources.any { it.kind == PageSource.KIND_EMBED && it.url == "https://embed.example.net/watch/xyz" })
        assertTrue(result.sources.any { it.kind == PageSource.KIND_EMBED && it.url == "https://vid.example.com/embed/88?token=zz" })
        assertTrue(result.sources.any { it.kind == PageSource.KIND_MEDIA && it.url == "https://cdn.example.net/videos/movie.mp4" })
        assertEquals("Server One", result.sources.first { it.url.contains("embed.example.net") }.label)
        assertEquals("VidFast", result.sources.first { it.url.contains("vid.example.com") }.label)
        assertEquals(PageSource.KIND_MEDIA, result.sources.first().kind)
    }

    @Test
    fun `reads the player endpoint from video meta and ignores its type and size`() {
        val html = """
            <head>
              <meta property="og:video:url" content="https://example.com/movie/abc">
              <meta property="og:video:secure_url" content="https://example.com/embed.php?vid=42">
              <meta property="og:video:type" content="text/html">
              <meta property="og:video:width" content="1280">
              <meta property="og:video:height" content="720">
              <meta name="twitter:player" content="https://example.com/embed.php?vid=42">
              <meta name="twitter:player:width" content="1280">
            </head>
        """.trimIndent()
        val result = PageReader.read(html, page)
        assertEquals(1, result.sources.size)
        assertEquals("https://example.com/embed.php?vid=42", result.sources[0].url)
        assertEquals(PageSource.KIND_EMBED, result.sources[0].kind)
    }

    @Test
    fun `reads JSON escaped media urls from inline scripts`() {
        val html = """
            <script>
              var player = videojs("v");
              player.src({src:"https:\/\/cdn.example.net\/hls\/index.m3u8?token=abc", type:"application/x-mpegURL"});
            </script>
        """.trimIndent()
        val result = PageReader.read(html, page)
        assertTrue(result.sources.any { it.kind == PageSource.KIND_MEDIA && it.url.startsWith("https://cdn.example.net/hls/index.m3u8") })
    }

    @Test
    fun `reads a quoted player url that follows an embed key`() {
        val html = """
            <script>
              var player_data = { embed_url: "https://example.com/embed.php?vid=42", thumb_url: "https://example.com/thumbs/42.jpg" };
            </script>
        """.trimIndent()
        val result = PageReader.read(html, page)
        assertTrue(result.sources.any { it.kind == PageSource.KIND_EMBED && it.url == "https://example.com/embed.php?vid=42" })
        assertFalse(result.sources.any { it.url.contains("thumbs") })
    }

    @Test
    fun `navigation to other titles is not a server of this page`() {
        val watchPage = "https://maycima.example/watch.php?vid=009b547500"
        val html = """
            <div class="related">
              <a href="https://maycima.example/watch.php?vid=0bd7a79519" title="other film">other film</a>
              <a href="https://maycima.example/watch.php?vid=60baf2ce47" title="another film">another film</a>
            </div>
        """.trimIndent()
        val result = PageReader.read(html, watchPage)
        assertTrue(result.sources.isEmpty())
        assertEquals(2, result.relatedPlayerLinks.size)
    }

    @Test
    fun `an added query on the same path is a player variant`() {
        val titlePage = "https://wsflix.example/movie/some-title_732f77C/"
        val html = """<a href="/movie/some-title_732f77C/?vod=1080p">1080p</a>"""
        val result = PageReader.read(html, titlePage)
        assertTrue(result.sources.any { it.kind == PageSource.KIND_PLAYER_PAGE && it.url == "https://wsflix.example/movie/some-title_732f77C/?vod=1080p" })
    }

    @Test
    fun `a changed value for an existing query key is a different page`() {
        val titlePage = "https://wsflix.example/watch.php?vid=111"
        val html = """<a href="/watch.php?vid=222">next</a>"""
        val result = PageReader.read(html, titlePage)
        assertTrue(result.sources.isEmpty())
        assertEquals(1, result.relatedPlayerLinks.size)
    }

    @Test
    fun `reads an iframe inside noscript`() {
        val html = """<noscript><iframe src="https://embed.example.net/watch/fallback"></iframe></noscript>"""
        val result = PageReader.read(html, page)
        assertTrue(result.sources.any { it.url == "https://embed.example.net/watch/fallback" })
    }

    @Test
    fun `drops images stylesheets scripts and fragments`() {
        val html = """
            <img data-src="https://cdn.example.net/poster.jpg">
            <link rel="stylesheet" href="https://cdn.example.net/app.css">
            <script src="https://cdn.example.net/app.js"></script>
            <a href="https://example.com/watch/9#comments">comments</a>
        """.trimIndent()
        val result = PageReader.read(html, page)
        assertTrue(result.sources.none { it.url.contains("poster.jpg") || it.url.contains("app.css") || it.url.contains("app.js") })
        assertTrue(result.sources.none { it.url.contains("#") })
    }

    @Test
    fun `resolves relative and protocol relative urls`() {
        val html = """
            <iframe src="/embed/55"></iframe>
            <iframe data-src="//player.example.net/e/77"></iframe>
        """.trimIndent()
        val result = PageReader.read(html, page)
        assertTrue(result.sources.any { it.url == "https://example.com/embed/55" })
        assertTrue(result.sources.any { it.url == "https://player.example.net/e/77" })
    }

    @Test
    fun `non http schemes and duplicates are dropped`() {
        val html = """
            <iframe src="javascript:alert(1)"></iframe>
            <iframe src="https://embed.example.net/watch/xyz"></iframe>
            <iframe data-src="https://embed.example.net/watch/xyz"></iframe>
        """.trimIndent()
        val result = PageReader.read(html, page)
        assertEquals(1, result.sources.size)
        assertEquals("https://embed.example.net/watch/xyz", result.sources[0].url)
    }

    @Test
    fun `summary counts every kind`() {
        val html = """
            <video src="https://cdn.example.net/a.mp4"></video>
            <iframe src="https://embed.example.net/watch/1"></iframe>
            <div data-embed-url="https://embed.example.net/watch/2"></div>
        """.trimIndent()
        val summary = PageReader.read(html, page).summary
        assertTrue(summary.contains("sources=3"))
        assertTrue(summary.contains("media=1"))
        assertTrue(summary.contains("embed=2"))
    }

    @Test
    fun `reads a trimmed real maycima watch page`() {
        val html = javaClass.getResourceAsStream("/pages/maycima_watch_trimmed.html")!!
            .bufferedReader().readText()
        val pageUrl = "https://maycima.co/watch.php?vid=009b547500"
        val result = PageReader.read(html, pageUrl)
        assertEquals(1, result.sources.size)
        assertEquals("https://maycima.co/embed.php?vid=009b547500", result.sources[0].url)
        assertEquals(PageSource.KIND_EMBED, result.sources[0].kind)
        assertTrue(result.relatedPlayerLinks.size == 2)
    }
}
