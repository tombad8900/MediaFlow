package com.tombad8900.mediaflow.ui.sources

import org.junit.Assert.assertEquals
import org.junit.Test

class BrowserMediaRequestClassifierTest {
    @Test
    fun classifiesManifestsDirectFilesAndCommonMediaSegments() {
        assertEquals("m3u8", BrowserMediaRequestClassifier.mediaType("https://cdn.example/live/index.m3u8?token=abc"))
        assertEquals("mp4", BrowserMediaRequestClassifier.mediaType("https://cdn.example/video.mp4?range=0"))
        assertEquals("mpd", BrowserMediaRequestClassifier.mediaType("https://cdn.example/manifest.mpd?session=1"))
        assertEquals("segment", BrowserMediaRequestClassifier.mediaType("https://cdn.example/chunk-1.m4s"))
        assertEquals("segment", BrowserMediaRequestClassifier.mediaType("https://cdn.example/chunk-1.ts"))
        assertEquals("audio", BrowserMediaRequestClassifier.mediaType("https://cdn.example/audio.aac"))
    }

    @Test
    fun classifiesExtensionlessManifestAndMediaRequestsFromAcceptHeader() {
        assertEquals(
            "m3u8",
            BrowserMediaRequestClassifier.mediaType(
                "https://cdn.example/live?id=1",
                mapOf("Accept" to "application/vnd.apple.mpegurl")
            )
        )
        assertEquals(
            "mpd",
            BrowserMediaRequestClassifier.mediaType(
                "https://cdn.example/manifest?id=1",
                mapOf("Accept" to "application/dash+xml")
            )
        )
        assertEquals(
            "video",
            BrowserMediaRequestClassifier.mediaType(
                "https://cdn.example/chunk?id=1",
                mapOf("Accept" to "video/mp4")
            )
        )
    }

    @Test
    fun ignoresUnsupportedAndNonHttpRequests() {
        assertEquals(null, BrowserMediaRequestClassifier.mediaType("https://cdn.example/key.bin"))
        assertEquals(null, BrowserMediaRequestClassifier.mediaType("blob:https://cdn.example/video.mp4"))
        assertEquals(null, BrowserMediaRequestClassifier.mediaType("javascript:play()"))
    }
}
