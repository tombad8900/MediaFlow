package com.tombad8900.mediaflow

/** HTTP responses that commonly indicate a stale or expired saved media URL. */
internal object SavedCaptureRefreshPolicy {
    fun shouldRefresh(statusCode: Int?): Boolean = statusCode in setOf(400, 401, 403, 404, 410)
}
