package com.tombad8900.mediaflow.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RequestClassifierTest {

    private val page = "https://site.example/film/hadota-2026/"

    @Test
    fun `media files are media, with or without a query`() {
        assertEquals(RequestClassifier.KIND_MEDIA, RequestClassifier.classify("https://cdn.example/a/master.m3u8", null, page))
        assertEquals(RequestClassifier.KIND_MEDIA, RequestClassifier.classify("https://cdn.example/a/movie.mp4?token=1&x=2", null, page))
        assertEquals(RequestClassifier.KIND_MEDIA, RequestClassifier.classify("https://cdn.example/a/stream.MPD", null, page))
        assertEquals(
            RequestClassifier.KIND_MEDIA,
            RequestClassifier.classify("https://govid.live/video-230773.m3u8?tokenbaseip=a5f3&expire=1796830430", null, page)
        )
    }

    @Test
    fun `a document request is a player page`() {
        assertEquals(
            RequestClassifier.KIND_PLAYER_PAGE,
            RequestClassifier.classify("https://govid.live/play/=abc/", "text/html,application/xhtml+xml", page)
        )
        assertEquals(
            RequestClassifier.KIND_PLAYER_PAGE,
            RequestClassifier.classify("https://host.example/embed.php?vid=42", null, page)
        )
        // A frame's fetch destination is evidence even when the address has no extension.
        assertEquals(
            RequestClassifier.KIND_PLAYER_PAGE,
            RequestClassifier.classify("https://govid.live/e/230773/?pic=x", null, page, "iframe")
        )
    }

    @Test
    fun `a stylesheet with no extension in its path is not a page`() {
        // The real address this site loads on every page; it is what filled the list.
        assertNull(
            RequestClassifier.classify(
                "https://fonts.googleapis.com/css2?family=Changa:wght@200;300;400&display=swap",
                "text/css,*/*;q=0.1",
                page
            )
        )
        assertNull(
            RequestClassifier.classify(
                "https://fonts.googleapis.com/css?family=Roboto:300,400,700&display=swap",
                "text/css,*/*;q=0.1",
                page
            )
        )
        assertNull(RequestClassifier.classify("https://cdn.example/style.css", "text/css", page))
    }

    @Test
    fun `a script, a beacon or an avatar with no extension is not a page`() {
        // The ad script the wrapper page loads first.
        assertNull(
            RequestClassifier.classify(
                "https://jw.amselragman.com/rl19eKtRzoPKZJh/114552",
                "*/*",
                page,
                "script"
            )
        )
        // Cloudflare's analytics beacon, which the old rule kept.
        assertNull(
            RequestClassifier.classify(
                "https://static.cloudflareinsights.com/beacon.min.js/vce701823e78c4301a35b7e07294d87301792088814092",
                "*/*",
                page
            )
        )
        // A gravatar avatar, which the old rule kept.
        assertNull(
            RequestClassifier.classify(
                "https://secure.gravatar.com/avatar/655d85ef2fafdb3a254153a3f76f5b26e93e89abc65f985e507373675e3b4e03?s=100&d=mm",
                "image/avif,image/webp,image/*,*/*;q=0.8",
                page
            )
        )
        // An ad pixel with no extension and no document evidence.
        assertNull(
            RequestClassifier.classify("https://createlouisville.org/pixel/sbls?bv=2026.12.5&tmpl=942", "*/*", page)
        )
    }

    @Test
    fun `assets and data files are never sources`() {
        assertNull(RequestClassifier.classify("https://cdn.example/app.js", "text/javascript", page))
        assertNull(RequestClassifier.classify("https://cdn.example/poster.jpg", "image/jpeg", page))
        assertNull(RequestClassifier.classify("https://cdn.example/font.woff2", null, page))
        assertNull(RequestClassifier.classify("https://cdn.example/data.json", "application/json", page))
    }

    @Test
    fun `the page itself and non http requests are skipped`() {
        assertNull(RequestClassifier.classify(page, "text/html", page))
        assertNull(RequestClassifier.classify("data:text/html,<b>x</b>", "text/html", page))
        assertNull(RequestClassifier.classify("blob:https://site.example/1234", "video/mp4", page))
    }

    @Test
    fun `an image with a media-looking query is still an image`() {
        assertNull(RequestClassifier.classify("https://cdn.example/thumb.png?file=movie.mp4", "image/png", page))
    }
}
