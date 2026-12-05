package com.tombad8900.mediaflow.scanner

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaSourceClassifierTest {
    private fun evidence(type: String, prefix: String, code: Int = 206) =
        MediaProbeEvidence(code, type, "https://cdn.example.test/object", prefix.toByteArray())

    @Test fun `valid mp4 is direct media`() {
        assertEquals("direct_media", MediaSourceClassifier.assess("https://cdn.example.test/movie.mp4", evidence("video/mp4", "....ftypisom")).status)
    }

    @Test fun `valid hls is direct media`() {
        assertEquals("direct_media", MediaSourceClassifier.assess("https://cdn.example.test/master.m3u8", evidence("application/vnd.apple.mpegurl", "#EXTM3U\n#EXT-X-VERSION:3")).status)
    }

    @Test fun `valid dash is direct media`() {
        assertEquals("direct_media", MediaSourceClassifier.assess("https://cdn.example.test/manifest.mpd", evidence("application/dash+xml", "<MPD></MPD>")).status)
    }

    @Test fun `media extension returning html is unplayable`() {
        val result = MediaSourceClassifier.assess("https://cdn.example.test/movie.mp4", evidence("text/html", "<html>login</html>", 200))
        assertEquals("unplayable", result.status)
        assertEquals("response_not_mp4", result.reason)
    }

    @Test fun `failed media probe records reason`() {
        val result = MediaSourceClassifier.assess("https://cdn.example.test/master.m3u8", null, "http_403")
        assertEquals("unplayable", result.status)
        assertEquals("http_403", result.reason)
    }

    @Test fun `non media page is not mislabeled direct`() {
        val result = MediaSourceClassifier.assess("https://example.test/embed/1", null)
        assertEquals("unplayable", result.status)
        assertEquals("unsupported_media_type", result.reason)
    }
}
