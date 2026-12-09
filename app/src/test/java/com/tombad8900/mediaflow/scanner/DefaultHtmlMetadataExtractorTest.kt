package com.tombad8900.mediaflow.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class DefaultHtmlMetadataExtractorTest {

    private val extractor = DefaultHtmlMetadataExtractor()

    /** The shape mycima-style sites serve: every title lives at `watch.php?vid=...`. */
    private fun watchPage(title: String) = """
        <html><head>
          <meta property="og:title" content="$title" />
          <meta property="og:type" content="video" />
          <meta property="og:video:secure_url" content="https://maycima.example/embed.php?vid=abc" />
          <script type="application/ld+json">{"@type":"WebSite","url":"https://maycima.example"}</script>
        </head><body><h1 itemprop="name">$title</h1></body></html>
    """.trimIndent()

    @Test
    fun `a movie page without a type in the path is still a title`() {
        val url = "https://maycima.example/watch.php?vid=009b547500"
        val item = extractor.extract(watchPage("فيلم C.O.G. 2025 مترجم كامل HD"), url)
        assertNotNull(item)
        assertEquals("movie", item!!.contentType)
        assertEquals(url, item.pageUrl)
        assertEquals("فيلم C.O.G. 2025 مترجم كامل HD", item.title)
    }

    @Test
    fun `an episode page is typed as an episode`() {
        val url = "https://maycima.example/watch.php?vid=1b38281265"
        val item = extractor.extract(watchPage("انمي سولو ليفلينغ الموسم الثاني الحلقة 13 الثالثة عشر"), url)
        assertNotNull(item)
        assertEquals("episode", item!!.contentType)
    }

    @Test
    fun `a series page is typed as a series`() {
        val url = "https://maycima.example/watch.php?vid=55"
        val item = extractor.extract(watchPage("مسلسل الهيبة الجزء الخامس"), url)
        assertNotNull(item)
        assertEquals("series", item!!.contentType)
    }

    @Test
    fun `a listing page with an ad frame is not a title`() {
        val html = """
            <html><head><meta property="og:title" content="أفلام أجنبية" /></head>
            <body>
              <noscript><iframe src="https://www.googletagmanager.com/ns.html?id=GTM-ABC"></iframe></noscript>
              <a href="/watch.php?vid=1">one</a><a href="/watch.php?vid=2">two</a>
            </body></html>
        """.trimIndent()
        assertNull(extractor.extract(html, "https://maycima.example/category.php?cat=aflam-ajnbyh"))
    }

    @Test
    fun `a listing route is never a title`() {
        assertNull(extractor.extract(watchPage("فيلم X 2025"), "https://maycima.example/category/aflam-ajnbyh"))
    }
}
