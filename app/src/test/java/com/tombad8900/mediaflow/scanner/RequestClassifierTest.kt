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
        assertEquals(
            RequestClassifier.KIND_PLAYER_PAGE,
            RequestClassifier.classify("https://api.example/get/sources/42", "application/json", page)
        )
    }

    @Test
    fun `assets and data files are never sources`() {
        assertNull(RequestClassifier.classify("https://cdn.example/app.js", "text/javascript", page))
        assertNull(RequestClassifier.classify("https://cdn.example/style.css", "text/css", page))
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
