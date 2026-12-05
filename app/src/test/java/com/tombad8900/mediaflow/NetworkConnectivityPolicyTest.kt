package com.tombad8900.mediaflow

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkConnectivityPolicyTest {
    @Test fun `requires internet capability and validated connectivity`() {
        assertTrue(NetworkConnectivityPolicy.isOnline(true, true))
        assertFalse(NetworkConnectivityPolicy.isOnline(true, false))
        assertFalse(NetworkConnectivityPolicy.isOnline(false, true))
        assertFalse(NetworkConnectivityPolicy.isOnline(false, false))
    }
}
