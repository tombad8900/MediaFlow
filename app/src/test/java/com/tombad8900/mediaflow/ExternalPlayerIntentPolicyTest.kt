package com.tombad8900.mediaflow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test fun browserPackagesAreIdentifiedForChooserExclusion() {
        assertTrue(ExternalPlayerIntentPolicy.isBrowserPackage("com.android.chrome", setOf("com.android.chrome")))
        assertFalse(ExternalPlayerIntentPolicy.isBrowserPackage("org.videoplayer.app", setOf("com.android.chrome")))
    }

    @Test fun relayFailureNamesStageAndNeverExposesExceptionText() {
        val error = IllegalArgumentException("https://media.example/master.m3u8?token=secret")
        val message = ExternalPlayerIntentPolicy.relayFailureMessage(error)
        assertTrue(message.contains("تجهيز الرابط المحلي"))
        assertFalse(message.contains("secret"))
        assertFalse(message.contains("https://"))
    }

    @Test fun intentBuildFailureNamesStage() {
        assertTrue(ExternalPlayerIntentPolicy.intentBuildFailureMessage().contains("بناء"))
    }

    @Test fun launchFailuresNameStageAndDifferentiateMissingPlayer() {
        assertTrue(ExternalPlayerIntentPolicy.launchFailureMessage().contains("إطلاق"))
        assertTrue(ExternalPlayerIntentPolicy.noPlayerLaunchFailureMessage().contains("لا يوجد مشغل"))
    }
}
