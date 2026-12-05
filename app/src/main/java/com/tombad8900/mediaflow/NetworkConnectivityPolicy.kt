package com.tombad8900.mediaflow

/** Mirrors Web Hook's connected-network check using Android's INTERNET capability. */
internal object NetworkConnectivityPolicy {
    fun isOnline(hasInternetCapability: Boolean): Boolean = hasInternetCapability
}
