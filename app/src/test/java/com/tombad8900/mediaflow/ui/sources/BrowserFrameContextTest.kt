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
    fun filtersSensitiveHeadersAndRetainsNonSecretPlaybackContextHeaders() {
        assertEquals(
            mapOf("Accept" to "video/*", "Range" to "bytes=0-", "X-Playback-Mode" to "hls"),
            BrowserRequestHeaderPolicy.safeCustomHeaders(
                mapOf(
                    "Accept" to "video/*",
                    "Range" to "bytes=0-",
                    "X-Playback-Mode" to "hls",
                    "X-Session-Token" to "do-not-store",
                    "Authorization" to "Bearer secret",
                    "Cookie" to "secret=value"
                )
            )
        )
    }
}
