package com.tombad8900.mediaflow.ui.sources

import org.json.JSONObject

/** Encodes replayable headers without changing their captured values. */
internal object BrowserCapturedMediaHeaderCodec {
    fun encode(media: CapturedMediaRequest): String {
        val headers = JSONObject()
        val names = mutableSetOf<String>()
        fun add(name: String, value: String) {
            if (value.isNotBlank() && names.add(name.lowercase())) headers.put(name, value)
        }
        add("Referer", media.referer)
        add("Origin", media.origin)
        add("User-Agent", media.userAgent)
        add("Cookie", media.cookies)
        media.customHeaders.forEach { (name, value) -> add(name, value) }
        val playlistMetadata = JSONObject()
        media.playlistParentUrl?.let { playlistMetadata.put("playlistParentUrl", it) }
        media.qualityLabel?.let { playlistMetadata.put("qualityLabel", it) }
        media.playlistRole?.let { playlistMetadata.put("playlistRole", it.name) }
        if (playlistMetadata.length() > 0) headers.put("_mediaflow", playlistMetadata)
        return headers.toString()
    }
}
