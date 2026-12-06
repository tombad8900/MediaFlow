package com.tombad8900.mediaflow

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedCaptureRefreshPolicyTest {
    @Test fun refreshesExpiredAndUnauthorizedResponses() {
        listOf(400, 401, 403, 404, 410).forEach { assertTrue(SavedCaptureRefreshPolicy.shouldRefresh(it)) }
    }
    @Test fun ignoresUnrelatedResponsesAndMissingStatus() {
        listOf(null, 200, 206, 301, 500).forEach { assertFalse(SavedCaptureRefreshPolicy.shouldRefresh(it)) }
    }
}
