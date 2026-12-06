package com.tombad8900.mediaflow

/** Safe user-facing result of one saved-media refresh attempt. */
internal data class SavedCaptureRefreshOutcome(
    val kind: Kind,
    val cause: String? = null
) {
    enum class Kind { DIFFERENT, SAME, FAILED }

    val message: String
        get() = when (kind) {
            Kind.DIFFERENT -> "تم تحديث الرابط"
            Kind.SAME -> "الرابط نفسه لم يتغير"
            Kind.FAILED -> "فشل التحديث: ${cause ?: "تعذر تحديث الرابط"}"
        }
}

/** Pure decision logic; callers supply only a fixed, non-sensitive failure cause. */
internal object SavedCaptureRefreshOutcomePolicy {
    fun decide(savedUrl: String, freshUrl: String?, failureCause: String?): SavedCaptureRefreshOutcome {
        if (failureCause != null || freshUrl.isNullOrBlank()) {
            return SavedCaptureRefreshOutcome(
                SavedCaptureRefreshOutcome.Kind.FAILED,
                failureCause ?: "لم يصل رابط وسائط صالح"
            )
        }
        return SavedCaptureRefreshOutcome(
            if (freshUrl == savedUrl) SavedCaptureRefreshOutcome.Kind.SAME
            else SavedCaptureRefreshOutcome.Kind.DIFFERENT
        )
    }
}
