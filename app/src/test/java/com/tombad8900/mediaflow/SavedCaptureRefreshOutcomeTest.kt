package com.tombad8900.mediaflow

import org.junit.Assert.assertEquals
import org.junit.Test

class SavedCaptureRefreshOutcomeTest {
    @Test fun differentUrlMeansUpdated() {
        val result = SavedCaptureRefreshOutcomePolicy.decide("https://media.example/old.m3u8", "https://media.example/new.m3u8", null)
        assertEquals(SavedCaptureRefreshOutcome.Kind.DIFFERENT, result.kind)
        assertEquals("تم تحديث الرابط", result.message)
    }

    @Test fun identicalUrlMeansUnchanged() {
        val url = "https://media.example/video.m3u8"
        val result = SavedCaptureRefreshOutcomePolicy.decide(url, url, null)
        assertEquals(SavedCaptureRefreshOutcome.Kind.SAME, result.kind)
        assertEquals("الرابط نفسه لم يتغير", result.message)
    }

    @Test fun missingUrlOrFailureMeansFailed() {
        val timeout = SavedCaptureRefreshOutcomePolicy.decide("saved", null, "انتهت المهلة")
        assertEquals(SavedCaptureRefreshOutcome.Kind.FAILED, timeout.kind)
        assertEquals("فشل التحديث: انتهت المهلة", timeout.message)

        val missing = SavedCaptureRefreshOutcomePolicy.decide("saved", "", null)
        assertEquals(SavedCaptureRefreshOutcome.Kind.FAILED, missing.kind)
    }
}
