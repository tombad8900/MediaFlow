package com.tombad8900.mediaflow

import org.junit.Assert.assertEquals
import org.junit.Test

class ExternalPlayerIntentPolicyTest {
    @Test fun usesHlsMimeTypeForHlsCaptures() {
        listOf("m3u8", "M3U8", "hls", "application/vnd.apple.mpegurl").forEach {
            assertEquals(ExternalPlayerIntentPolicy.HLS_MIME_TYPE, ExternalPlayerIntentPolicy.mimeType(it))
        }
    }

    @Test fun usesVideoWildcardForOtherMedia() {
        listOf("mp4", "mpd", "dash", "video/mp4", "unknown").forEach {
            assertEquals(ExternalPlayerIntentPolicy.VIDEO_MIME_TYPE, ExternalPlayerIntentPolicy.mimeType(it))
        }
    }

    @Test fun relayFailureMessagesNeverExposeExceptionText() {
        val error = IllegalArgumentException("https://media.example/master.m3u8?token=secret")
        val message = ExternalPlayerIntentPolicy.shortRelayFailure(error)
        assertEquals("رابط الوسائط غير صالح", message)
        org.junit.Assert.assertFalse(message.contains("secret"))
        org.junit.Assert.assertFalse(message.contains("https://"))
    }

    @Test fun excludesPackagesRecognizedAsBrowsers() {
        assertEquals(
            setOf("org.videoplayer.app"),
            ExternalPlayerIntentPolicy.nonBrowserPackages(
                listOf("org.videoplayer.app", "com.android.chrome", "org.mozilla.firefox"),
                setOf("com.android.chrome", "org.mozilla.firefox")
            )
        )
    }
}
