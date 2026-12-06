package com.tombad8900.mediaflow.ui.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserCapturedMediaPolicyTest {
    @Test fun deduplicatesRefreshUrlsIgnoringFragmentsAndEphemeralQueryValues() {
        assertEquals(
            BrowserCapturedMediaPolicy.normalizedUrl("https://CDN.example:443/live/index.m3u8?token=one&quality=hd#part"),
            BrowserCapturedMediaPolicy.normalizedUrl("https://cdn.example/live/index.m3u8?quality=hd&token=two")
        )
    }

    @Test fun keepsFrameIdentitySeparate() {
        assertFalse(BrowserCapturedMediaPolicy.identity("frame-a", null, "https://cdn.example/live.m3u8") ==
            BrowserCapturedMediaPolicy.identity("frame-b", null, "https://cdn.example/live.m3u8"))
    }

    @Test fun groupsVariantPlaylistsUnderTheirMasterWithinTheSameFrame() {
        val master = CapturedMediaRequest(host="cdn.example", url="https://cdn.example/master.m3u8", type="m3u8", referer="https://site.example/watch", userAgent="", cookies="", origin="", frameId="frame-a", frameIsMainFrame=false, parentFrameId=null, frameUrl="https://site.example/watch", frameOrigin="https://site.example", customHeaders=emptyMap())
        val otherFrameMaster = master.copy(frameId="frame-b", url="https://cdn.example/other.m3u8")
        assertEquals(master.url, BrowserCapturedMediaPolicy.playlistParentUrl("frame-a", master.url, listOf(master, otherFrameMaster)))
        assertEquals(null, BrowserCapturedMediaPolicy.playlistParentUrl("frame-c", master.url, listOf(master)))
    }

    @Test fun neverListsMediaSegments() {
        assertFalse(BrowserCapturedMediaPolicy.isListable("segment"))
        assertFalse(BrowserCapturedMediaPolicy.isListable("audio"))
        assertTrue(BrowserCapturedMediaPolicy.isListable("m3u8"))
        assertTrue(BrowserCapturedMediaPolicy.isListable("mp4"))
    }

    @Test fun foldsChildAndVariantPlaylistsIntoTheirMasterUsingNormalizedUrlsAndFrameIdentity() {
        val master = CapturedMediaRequest(host="cdn.example", url="https://cdn.example/master.m3u8?token=rotated",
            type="m3u8", referer="https://site.example/watch", userAgent="", cookies="", origin="",
            frameId="frame-a", frameIsMainFrame=false, parentFrameId=null, frameUrl="https://site.example/watch",
            frameOrigin="https://site.example", customHeaders=emptyMap())
        val variant = master.copy(url="https://cdn.example/720p.m3u8?token=variant",
            referer="https://cdn.example/master.m3u8?token=old",
            playlistParentUrl="https://cdn.example/master.m3u8?token=old")
        val unrelated = master.copy(frameId="frame-b", url="https://cdn.example/other.m3u8")
        val groups = BrowserCapturedMediaPolicy.groups(listOf(master, variant, unrelated))
        assertEquals(2, groups.size)
        assertEquals(master.url, groups.first().master.url)
        assertEquals(listOf(variant.url), groups.first().variants.map { it.url })
        assertTrue(groups.last().variants.isEmpty())
    }

    @Test fun expandedDetailsIdentitySurvivesRotatingQueryTokens() {
        val first = BrowserCapturedMediaPolicy.identity("frame-a", "https://site.example/watch", "https://cdn.example/master.m3u8?token=first")
        val refreshed = BrowserCapturedMediaPolicy.identity("frame-a", "https://site.example/watch", "https://cdn.example/master.m3u8?token=second")
        assertEquals(first, refreshed)
    }

    @Test fun exportContainsPlaybackHeadersAndReadyFfplayCommand() {
        val media = CapturedMediaRequest(
            host="cdn.example", url="https://cdn.example/live.m3u8?token=url-secret", type="m3u8",
            referer="https://site.example/watch", userAgent="MediaFlow Test", cookies="sid=abc",
            origin="https://site.example", frameId="frame-1", frameIsMainFrame=false,
            parentFrameId="frame-0", frameUrl="https://embed.example/player",
            frameOrigin="https://embed.example", customHeaders=mapOf("X-Playback-Mode" to "hls",
                "X-MB-Token" to "header-token-raw", "Authorization" to "Bearer authorization-raw")
        )
        val result = CapturedMediaExportFormatter.format(media)
        assertTrue(result.contains("Referer: https://site.example/watch"))
        assertTrue(result.contains("Origin: https://site.example"))
        assertTrue(result.contains("User-Agent: MediaFlow Test"))
        assertTrue(result.contains("Cookie: sid=abc"))
        assertTrue(result.contains("X-Playback-Mode: hls"))
        assertTrue(result.contains("X-MB-Token: header-token-raw"))
        assertTrue(result.contains("Authorization: Bearer authorization-raw"))
        assertTrue(result.contains("https://cdn.example/live.m3u8?token=url-secret"))
        assertTrue(result.contains("ffplay -headers"))
        assertTrue(result.contains("External players vary"))
    }
}
