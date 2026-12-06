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

    @Test
    fun domCandidatesKeepFrameAndTopPageContextAndShareNetworkIdentity() {
        val frame = BrowserFrameContext(
            "child-frame", "top-frame", "https://embed.example/player", "https://embed.example", false
        )
        val dom = BrowserDomMediaCandidatePolicy.createRequest(
            "https://cdn.example/movie.mp4?token=dom", "video", frame,
            "https://site.example/watch", "MediaFlow test", "sid=abc"
        )!!
        val network = dom.copy(url = "https://cdn.example/movie.mp4?token=network")
        assertEquals("https://embed.example/player", dom.frameUrl)
        assertEquals("https://site.example/watch", dom.topPageUrl)
        assertEquals("child-frame", dom.frameId)
        assertEquals("mp4", dom.type)
        assertEquals(
            BrowserCapturedMediaPolicy.identity(network.frameId, network.frameUrl, network.url),
            BrowserCapturedMediaPolicy.identity(dom.frameId, dom.frameUrl, dom.url)
        )
    }

    @Test
    fun domIframeCandidateRequiresRecognizedMediaUrlAndRejectsBlobUrls() {
        val frame = BrowserFrameContext("top", null, "https://site.example/watch", "https://site.example", true)
        assertEquals("m3u8", BrowserDomMediaCandidatePolicy.createRequest(
            "https://cdn.example/master.m3u8", "iframe", frame,
            "https://site.example/watch", "agent", ""
        )?.type)
        assertEquals(null, BrowserDomMediaCandidatePolicy.createRequest(
            "https://embed.example/player", "iframe", frame,
            "https://site.example/watch", "agent", ""
        ))
        assertEquals(null, BrowserDomMediaCandidatePolicy.createRequest(
            "blob:https://cdn.example/video.mp4", "video", frame,
            "https://site.example/watch", "agent", ""
        ))
    }
}
