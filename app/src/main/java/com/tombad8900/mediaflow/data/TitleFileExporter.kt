package com.tombad8900.mediaflow.data

import com.tombad8900.mediaflow.data.entity.EpisodeEntity
import com.tombad8900.mediaflow.data.entity.MediaPlayerEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Writes one versioned, independently readable JSON file per title. */
class TitleFileExporter(private val filesDir: File) {
    fun write(
        title: MediaTitleEntity,
        sourceNames: List<String>,
        episodes: List<EpisodeEntity>,
        players: List<MediaPlayerEntity>
    ): File {
        val root = JSONObject()
            .put("schemaVersion", 1)
            .put("generatedAt", System.currentTimeMillis())
            .put("title", JSONObject()
                .put("id", title.id)
                .put("name", title.title)
                .put("normalizedName", title.normalizedTitle)
                .put("type", title.contentType)
                .put("pageUrl", safeUrl(title.pageUrl))
                .put("posterUrl", safeUrl(title.posterUrl))
                .put("description", title.description)
                .put("releaseYear", title.releaseYear))
            .put("sources", JSONArray(sourceNames.distinct()))
        val episodeArray = JSONArray()
        episodes.forEach { episode ->
            episodeArray.put(JSONObject()
                .put("id", episode.id)
                .put("season", episode.seasonNumber)
                .put("episode", episode.episodeNumber)
                .put("name", episode.title)
                .put("pageUrl", safeUrl(episode.pageUrl))
                .put("description", episode.description))
        }
        val playerArray = JSONArray()
        players.forEach { player ->
            playerArray.put(JSONObject()
                .put("id", player.id)
                .put("sourceId", player.sourceId)
                .put("episodeId", player.episodeId)
                .put("playerPageUrl", safeUrl(player.playerPageUrl))
                .put("mediaUrl", safeUrl(player.mediaUrl))
                .put("format", player.format)
                .put("discoveredAt", player.discoveredAt))
        }
        root.put("episodes", episodeArray)
        root.put("players", playerArray)

        val directory = File(filesDir, "title-files")
        check(directory.exists() || directory.mkdirs()) { "تعذر إنشاء مجلد ملفات الأعمال." }
        val target = File(directory, "title-${title.id}.json")
        val temporary = File(directory, "title-${title.id}.json.tmp")
        temporary.writeText(root.toString(2), Charsets.UTF_8)
        if (!temporary.renameTo(target)) {
            temporary.copyTo(target, overwrite = true)
            check(temporary.delete()) { "تعذر تنظيف ملف العمل المؤقت." }
        }
        return target
    }

    private fun safeUrl(value: String?): String? {
        if (value.isNullOrBlank()) return null
        return runCatching {
            val uri = java.net.URI(value)
            val query = uri.rawQuery?.split("&")?.joinToString("&") { part ->
                val key = part.substringBefore("=")
                if (key.lowercase() in sensitiveParameters) "$key=REDACTED" else part
            }
            java.net.URI(uri.scheme, uri.rawAuthority, uri.rawPath, query, null).toASCIIString()
        }.getOrDefault("[invalid-url]")
    }

    private companion object {
        val sensitiveParameters = setOf(
            "token", "access_token", "auth", "authorization", "key",
            "signature", "sig", "jwt", "session", "password", "expires"
        )
    }
}
