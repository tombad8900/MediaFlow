package com.tombad8900.mediaflow.ui.sources

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class BrowserCapturedMediaHeaderCodecTest {
    @Test
    fun storesRawUrlAndReplayHeadersWithoutRedactingSensitiveValues() {
        val media = CapturedMediaRequest(
            host = "cdn.example",
            url = "https://cdn.example/master.m3u8?token=Raw%2BValue",
            type = "m3u8",
            referer = "https://site.example/watch?id=1",
            userAgent = "Agent/1.0",
            cookies = "sid=Cookie%2BValue",
            origin = "https://site.example",
            frameId = "frame",
            frameIsMainFrame = false,
            parentFrameId = "top",
            frameUrl = "https://embed.example/player",
            frameOrigin = "https://embed.example",
            customHeaders = mapOf("Authorization" to "Bearer Raw.Token", "X-MB-Token" to "CaseSensitive")
        )
        val headers = JSONObject(BrowserCapturedMediaHeaderCodec.encode(media))
        assertEquals("https://site.example/watch?id=1", headers.getString("Referer"))
        assertEquals("https://site.example", headers.getString("Origin"))
        assertEquals("Agent/1.0", headers.getString("User-Agent"))
        assertEquals("sid=Cookie%2BValue", headers.getString("Cookie"))
        assertEquals("Bearer Raw.Token", headers.getString("Authorization"))
        assertEquals("CaseSensitive", headers.getString("X-MB-Token"))
        assertEquals("https://cdn.example/master.m3u8?token=Raw%2BValue", media.url)
    }
}
