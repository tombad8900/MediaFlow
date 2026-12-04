package com.tombad8900.mediaflow.diagnostics

import com.tombad8900.mediaflow.data.dao.DiagnosticEventDao
import com.tombad8900.mediaflow.data.entity.DiagnosticEventEntity

/**
 * Central local-only diagnostic logger. Sensitive values are redacted before persistence.
 */
class DiagnosticLogger(private val dao: DiagnosticEventDao) {
    suspend fun log(
        level: String,
        category: String,
        event: String,
        details: String? = null
    ) {
        val safeLevel = level.uppercase().take(16)
        val safeCategory = category.take(80)
        val safeEvent = redact(event).take(300)
        val safeDetails = details?.let { redact(it).take(4000) }
        dao.insert(
            DiagnosticEventEntity(
                level = safeLevel,
                category = safeCategory,
                event = safeEvent,
                details = safeDetails
            )
        )
        dao.trimToLatest5000()
    }

    private fun redact(value: String): String {
        var safe = value
        val sensitiveKeys = "(?i)(authorization|cookie|set-cookie|token|password|passwd|api[_-]?key|secret)(\\s*[:=]\\s*)([^\\s,;]+)"
        safe = safe.replace(Regex(sensitiveKeys), "$1$2[REDACTED]")
        safe = safe.replace(
            Regex("(?i)([?&](?:token|key|password|auth|session|cookie)=)[^&#\\s]+"),
            "$1[REDACTED]"
        )
        return safe
    }
}
