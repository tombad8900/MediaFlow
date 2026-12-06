package com.tombad8900.mediaflow.ui.sources

import java.net.URI

internal object BrowserDomMediaCandidatePolicy {
    fun createRequest(
        url: String,
        elementType: String,
        frame: BrowserFrameContext?,
        topPageUrl: String?,
        userAgent: String,
        cookies: String
    ): CapturedMediaRequest? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (!uri.scheme.equals("http", true) && !uri.scheme.equals("https", true)) return null
        val kind = elementType.lowercase()
        if (kind !in setOf("video", "audio", "source", "iframe")) return null
        val classified = BrowserMediaRequestClassifier.mediaType(url)
        val type = when {
            classified == "audio" && kind != "iframe" -> "media"
            classified != null -> classified
            kind in setOf("video", "audio", "source") -> "media"
            else -> return null
        }
        if (type == "segment") return null
        val originFrame = frame ?: return null
        val host = uri.host ?: return null
        return CapturedMediaRequest(
            host = host, url = url, type = type, referer = originFrame.documentUrl,
            userAgent = userAgent, cookies = cookies, origin = originFrame.documentOrigin,
            frameId = originFrame.frameId, frameIsMainFrame = originFrame.isMainFrame,
            parentFrameId = originFrame.parentFrameId, frameUrl = originFrame.documentUrl,
            frameOrigin = originFrame.documentOrigin, customHeaders = emptyMap(),
            topPageUrl = topPageUrl
        )
    }
}
