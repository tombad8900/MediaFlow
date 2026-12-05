package com.tombad8900.mediaflow.scanner

import java.io.IOException
import java.util.Locale
import okhttp3.HttpUrl.Companion.toHttpUrl

/** Explicit result vocabulary used in UI/exports; a player page is never a direct-media success. */
object ExtractionStatus {
    const val DIRECT_MEDIA = "direct_media"
    const val PLAYER_PAGE = "player_page"
    const val UNPLAYABLE = "unplayable"
}

data class MediaProbeEvidence(
    val httpStatus: Int,
    val contentType: String?,
    val finalUrl: String,
    val prefix: ByteArray
)

data class MediaAssessment(
    val status: String,
    val format: String? = null,
    val reason: String? = null
)

/** Pure HTTP evidence classifier so supported stream types and failure states can be unit-tested. */
object MediaSourceClassifier {
    fun assess(url: String, evidence: MediaProbeEvidence?, failureReason: String? = null): MediaAssessment {
        val format = formatFrom(url, evidence?.contentType)
        if (evidence == null) {
            val reason = if (format == null) "unsupported_media_type" else failureReason ?: "probe_failed"
            return MediaAssessment(ExtractionStatus.UNPLAYABLE, format, reason)
        }
        if (format == null) return MediaAssessment(ExtractionStatus.UNPLAYABLE, reason = "unsupported_media_type")
        if (evidence.httpStatus != 200 && evidence.httpStatus != 206) {
            return MediaAssessment(ExtractionStatus.UNPLAYABLE, format, "http_${evidence.httpStatus}")
        }
        if (!isExpectedContent(format, evidence.contentType, evidence.prefix)) {
            return MediaAssessment(ExtractionStatus.UNPLAYABLE, format, "response_not_${format}")
        }
        return MediaAssessment(ExtractionStatus.DIRECT_MEDIA, format)
    }

    private fun formatFrom(url: String, contentType: String?): String? {
        val path = runCatching { java.net.URI(url).path.orEmpty() }
            .getOrDefault(url.substringBefore('?'))
            .lowercase(Locale.ROOT)
        val type = contentType.orEmpty().substringBefore(';').trim().lowercase(Locale.ROOT)
        return when {
            path.endsWith(".m3u8") || type.contains("mpegurl") -> "hls"
            path.endsWith(".mpd") || type == "application/dash+xml" -> "dash"
            path.endsWith(".mp4") || path.endsWith(".m4v") || type == "video/mp4" -> "mp4"
            path.endsWith(".webm") || type == "video/webm" -> "webm"
            else -> null
        }
    }

    private fun isExpectedContent(format: String, contentType: String?, prefix: ByteArray): Boolean {
        val type = contentType.orEmpty().substringBefore(';').trim().lowercase(Locale.ROOT)
        val text = prefix.toString(Charsets.UTF_8).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        return when (format) {
            "hls" -> type.contains("mpegurl") || text.startsWith("#EXTM3U")
            "dash" -> type == "application/dash+xml" || text.contains("<MPD", ignoreCase = true)
            "mp4" -> type == "video/mp4" ||
                (prefix.size >= 8 && String(prefix, 4, 4, Charsets.US_ASCII) == "ftyp")
            "webm" -> type == "video/webm" || (prefix.size >= 4 &&
                prefix[0] == 0x1a.toByte() && prefix[1] == 0x45.toByte() &&
                prefix[2] == 0xdf.toByte() && prefix[3] == 0xa3.toByte())
            else -> false
        }
    }
}

/** Makes a bounded range request and validates the response rather than trusting a filename/URL suffix. */
internal class MediaSourceVerifier(
    private val client: okhttp3.OkHttpClient = SharedHttp.client(callTimeoutSeconds = 12)
) {
    fun verify(candidate: PlayerCandidate, referer: String?): Pair<PlayerCandidate, MediaAssessment> {
        return try {
            val httpUrl = runCatching { candidate.url.toHttpUrl() }.getOrNull()
                ?: return candidate.copy(
                    status = ExtractionStatus.UNPLAYABLE,
                    failureReason = "invalid_url"
                ) to MediaAssessment(ExtractionStatus.UNPLAYABLE, reason = "invalid_url")

            val request = SharedHttp.browserRequest(httpUrl, referer)
                .newBuilder()
                .header("Accept", "*/*")
                .header("Range", "bytes=0-8191")
                .build()

            client.newCall(request).execute().use { response ->
                val prefix = response.body?.byteStream()?.use { input ->
                    val bytes = ByteArray(8192)
                    var count = 0
                    while (count < bytes.size) {
                        val read = input.read(bytes, count, bytes.size - count)
                        if (read <= 0) break
                        count += read
                    }
                    bytes.copyOf(count)
                } ?: ByteArray(0)

                val evidence = MediaProbeEvidence(
                    httpStatus = response.code,
                    contentType = response.header("Content-Type"),
                    finalUrl = response.request.url.toString(),
                    prefix = prefix
                )
                val assessment = MediaSourceClassifier.assess(candidate.url, evidence)
                val finalHost = response.request.url.host
                val refererHost = runCatching { referer?.let { java.net.URI(it).host } }.getOrNull()
                val finalAssessment = if (
                    finalHost != httpUrl.host &&
                    (refererHost == null || finalHost != refererHost) &&
                    (refererHost == null || !finalHost.endsWith(".$refererHost"))
                ) {
                    MediaAssessment(
                        ExtractionStatus.UNPLAYABLE,
                        assessment.format,
                        "cross_host_redirect"
                    )
                } else {
                    assessment
                }

                val totalBytes = response.header("Content-Range")
                    ?.substringAfterLast('/')
                    ?.toLongOrNull()
                    ?: response.header("Content-Length")?.toLongOrNull()

                candidate.copy(
                    status = finalAssessment.status,
                    format = finalAssessment.format,
                    failureReason = finalAssessment.reason,
                    sizeBytes = candidate.sizeBytes ?: totalBytes
                ) to finalAssessment
            }
        } catch (error: IOException) {
            val assessment = MediaSourceClassifier.assess(
                candidate.url,
                null,
                "network_${error.javaClass.simpleName.lowercase(Locale.ROOT)}"
            )
            candidate.copy(
                status = assessment.status,
                format = assessment.format,
                failureReason = assessment.reason
            ) to assessment
        } catch (_: Exception) {
            val assessment = MediaSourceClassifier.assess(candidate.url, null, "probe_failed")
            candidate.copy(
                status = assessment.status,
                format = assessment.format,
                failureReason = assessment.reason
            ) to assessment
        }
    }
}
