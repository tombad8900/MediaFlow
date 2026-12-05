package com.tombad8900.mediaflow

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkConnectivityPolicyTest {
    @Test fun `internet capability means connected for the original offline-routing contract`() {
        assertTrue(NetworkConnectivityPolicy.isOnline(true))
        assertFalse(NetworkConnectivityPolicy.isOnline(false))
    }
}
