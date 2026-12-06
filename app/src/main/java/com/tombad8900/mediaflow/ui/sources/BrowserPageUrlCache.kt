package com.tombad8900.mediaflow.ui.sources

/**
 * Main-frame URL snapshot for callbacks that may run away from the UI thread.
 * Updates are made only from WebViewClient main-thread navigation callbacks.
 */
internal class BrowserPageUrlCache {
    @Volatile
    var currentUrl: String? = null
        private set

    fun update(url: String?) {
        currentUrl = url
    }
}
