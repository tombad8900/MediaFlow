package com.tombad8900.mediaflow

/** Pure connectivity gate shared by Android network callbacks and JVM tests. */
internal object NetworkConnectivityPolicy {
    fun isOnline(hasInternetCapability: Boolean, isValidated: Boolean): Boolean =
        hasInternetCapability && isValidated
}
