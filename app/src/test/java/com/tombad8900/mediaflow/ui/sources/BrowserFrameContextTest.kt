package com.tombad8900.mediaflow.ui.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowserFrameContextTest {
    @Test
    fun resolvesNestedFrameContextByItsOwnRefererAndKeepsParentIdentity() {
        val registry = BrowserFrameContextRegistry()
        registry.record(BrowserFrameContext("top", null, "https://site.example/watch", "https://site.example", true))
        registry.record(BrowserFrameContext("child", "top", "https://embed.example/player", "https://embed.example", false))
        registry.record(BrowserFrameContext("grandchild", "child", "https://cdn.example/frame", "https://cdn.example", false))

        val resolved = registry.resolve("https://cdn.example/frame#section", requestOrigin = null, isMainFrame = false)

        assertEquals("grandchild", resolved?.frameId)
        assertEquals("child", resolved?.parentFrameId)
        assertEquals("https://cdn.example", resolved?.documentOrigin)
        assertEquals(false, resolved?.isMainFrame)
    }

    @Test
    fun doesNotMisattributeUnknownChildRequestsToTheTopDocument() {
        val registry = BrowserFrameContextRegistry()
        registry.record(BrowserFrameContext("top", null, "https://site.example/watch", "https://site.example", true))
        assertNull(registry.resolve("https://unknown.example/frame", null, false))
    }

    @Test
    fun usesLatestMainFrameOnlyWhenMainFrameRequestHasNoReferer() {
        val registry = BrowserFrameContextRegistry()
        registry.record(BrowserFrameContext("top", null, "https://site.example/watch", "https://site.example", true))
        assertEquals("top", registry.resolve(null, null, true)?.frameId)
    }

    @Test
    fun fallsBackToCurrentPageUrlWhenRefererAndFrameMatchAreMissing() {
        assertEquals(
            "https://site.example/watch",
            BrowserFrameContextRegistry.fallbackDocumentUrl(null, "https://site.example/watch")
        )
        val known = BrowserFrameContext("child", null, "https://embed.example/player",
            "https://embed.example", false)
        assertEquals(
            "https://embed.example/player",
            BrowserFrameContextRegistry.fallbackDocumentUrl(known, "https://site.example/watch")
        )
        assertNull(BrowserFrameContextRegistry.fallbackDocumentUrl(null, null))
    }

    @Test
    fun rejectsDocumentUrlsThatDoNotMatchTheBridgeSourceOrigin() {
        val registry = BrowserFrameContextRegistry()
        registry.record(BrowserFrameContext("spoofed", null, "https://attacker.example/frame", "https://trusted.example", false))
        assertNull(registry.resolve("https://attacker.example/frame", null, false))
    }

    @Test
    fun resolvesAnOriginOnlyRefererOnlyWhenThereIsOneMatchingFrame() {
        val registry = BrowserFrameContextRegistry()
        registry.record(BrowserFrameContext("top", null, "https://site.example/watch", "https://site.example", true))
        assertEquals("top", registry.resolve("https://site.example", null, false)?.frameId)

        registry.record(BrowserFrameContext("second", null, "https://site.example/other", "https://site.example", true))
        assertNull(registry.resolve("https://site.example", null, false))
    }

    @Test
    fun retainsRawSensitiveAndCustomHeadersButExcludesNonReplayableTransportHeaders() {
        assertEquals(
            mapOf("Accept" to "video/*", "Range" to "bytes=0-", "X-Playback-Mode" to "hls",
                "X-Session-Token" to "session-raw", "X-MB-Token" to "mb-token-raw",
                "Authorization" to "Bearer raw-secret", "Cookie" to "sid=raw-cookie",
                "Referer" to "https://site.example/watch", "Origin" to "https://site.example",
                "User-Agent" to "raw-agent", "X-Other-Header" to "raw-value"),
            BrowserRequestHeaderPolicy.safeCustomHeaders(
                mapOf("Accept" to "video/*", "Range" to "bytes=0-", "X-Playback-Mode" to "hls",
                    "X-Session-Token" to "session-raw", "X-MB-Token" to "mb-token-raw",
                    "Authorization" to "Bearer raw-secret", "Cookie" to "sid=raw-cookie",
                    "Referer" to "https://site.example/watch", "Origin" to "https://site.example",
                    "User-Agent" to "raw-agent", "X-Other-Header" to "raw-value",
                    "Host" to "cdn.example", "Connection" to "keep-alive", "Content-Length" to "123",
                    "Transfer-Encoding" to "chunked", "Accept-Encoding" to "gzip", "sec-fetch-site" to "cross-site")
            )
        )
    }
    @Test
    fun browserPageUrlCachePublishesTheLatestMainFrameUrl() {
        val cache = BrowserPageUrlCache()

        cache.update("https://site.example/first")
        assertEquals("https://site.example/first", cache.currentUrl)

        cache.update("https://site.example/second")
        assertEquals("https://site.example/second", cache.currentUrl)

        cache.update(null)
        assertNull(cache.currentUrl)
    }

}
