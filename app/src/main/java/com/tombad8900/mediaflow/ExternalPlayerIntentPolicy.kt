package com.tombad8900.mediaflow

import java.io.IOException
import java.net.BindException
import java.net.SocketException
import java.net.UnknownHostException
import java.net.URISyntaxException
import javax.net.ssl.SSLException

internal object ExternalPlayerIntentPolicy {
    const val HLS_MIME_TYPE = "application/x-mpegURL"
    const val VIDEO_MIME_TYPE = "video/*"

    fun mimeType(mediaType: String): String =
        if (mediaType.equals("m3u8", ignoreCase = true) ||
            mediaType.contains("hls", ignoreCase = true) ||
            mediaType.contains("mpegurl", ignoreCase = true)
        ) HLS_MIME_TYPE else VIDEO_MIME_TYPE

    fun isBrowserPackage(packageName: String, browserPackages: Set<String>): Boolean =
        packageName in browserPackages

    /** Short diagnostics only: never surface exception messages or signed URL data. */
    fun shortRelayFailure(error: Throwable): String = when (error) {
        is BindException -> "المنفذ المحلي مشغول"
        is UnknownHostException -> "تعذر العثور على خادم الوسائط"
        is SSLException -> "فشل الاتصال الآمن بخادم الوسائط"
        is SocketException -> "تعذر تشغيل خادم الرابط المحلي"
        is SecurityException -> "رفض النظام فتح خادم الرابط المحلي"
        is IllegalArgumentException, is URISyntaxException -> "رابط الوسائط غير صالح"
        is IOException -> "تعذر الاتصال بخادم الوسائط"
        else -> "خطأ " + error.javaClass.simpleName.take(32)
    }

    fun relayFailureMessage(error: Throwable): String =
        "فشل تجهيز الرابط المحلي: " + shortRelayFailure(error)

    fun intentBuildFailureMessage(): String = "فشل بناء طلب المشغل الخارجي"

    fun noPlayerLaunchFailureMessage(): String =
        "فشل إطلاق المشغل: لا يوجد مشغل وسائط مناسب مثبت"

    fun launchFailureMessage(): String = "فشل إطلاق المشغل الخارجي"
}
