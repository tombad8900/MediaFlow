package com.tombad8900.mediaflow.ui.sources

import org.junit.Assert.assertEquals
import org.junit.Test

class BrowserMediaRequestClassifierTest {
    @Test
    fun classifiesSupportedMediaExtensionsAndIgnoresQueryString() {
        assertEquals("m3u8", BrowserMediaRequestClassifier.mediaType("https://cdn.example/live/index.m3u8?token=abc"))
        assertEquals("mp4", BrowserMediaRequestClassifier.mediaType("https://cdn.example/video.mp4?range=0"))
        assertEquals("mpd", BrowserMediaRequestClassifier.mediaType("https://cdn.example/manifest.mpd?session=1"))
    }

    @Test
    fun ignoresUnsupportedExtensionsAndNonHttpSchemes() {
        assertEquals(null, BrowserMediaRequestClassifier.mediaType("https://cdn.example/segment.ts"))
        assertEquals(null, BrowserMediaRequestClassifier.mediaType("blob:https://cdn.example/video.mp4"))
        assertEquals(null, BrowserMediaRequestClassifier.mediaType("javascript:play()"))
    }

}
