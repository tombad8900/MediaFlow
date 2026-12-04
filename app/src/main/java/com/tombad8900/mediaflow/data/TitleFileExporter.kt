package com.tombad8900.mediaflow.data

import com.tombad8900.mediaflow.data.entity.EpisodeEntity
import com.tombad8900.mediaflow.data.entity.MediaPlayerEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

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
                .put("temporary", player.mediaUrl == null && player.format != "embedded")
                .put("discoveredAt", player.discoveredAt))
        }
        root.put("episodes", episodeArray)
        root.put("players", playerArray)

        val directory = File(filesDir, "title-files")
        check(directory.exists() || directory.mkdirs()) { "تعذر إنشاء مجلد ملفات الأعمال." }
        val target = File(directory, "title-${title.id}.json")
        val temporary = File(directory, "title-${title.id}.json.tmp")
        temporary.writeText(root.toString(2), Charsets.UTF_8)
        try {
            Files.move(
                temporary.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            )
        } catch (_: Exception) {
            Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        return target
    }

    private fun safeUrl(value: String?): String? {
        if (value.isNullOrBlank()) return null
        return runCatching {
            val uri = java.net.URI(value)
            val authority = uri.rawAuthority?.substringAfterLast("@") ?: return@runCatching "[invalid-url]"
            val rawQuery = uri.rawQuery.orEmpty()
            val safeQuery = rawQuery.split("&").filter { it.isNotBlank() }.joinToString("&") { part ->
                val key = part.substringBefore("=").lowercase()
                if (isSensitiveParameter(key)) "${part.substringBefore("=")}=REDACTED" else part
            }
            buildString {
                append(uri.scheme)
                append("://")
                append(authority)
                append(uri.rawPath.orEmpty())
                if (safeQuery.isNotBlank()) append("?").append(safeQuery)
            }
        }.getOrDefault("[invalid-url]")
    }

    private fun isSensitiveParameter(key: String): Boolean =
        key in sensitiveParameters ||
            key.startsWith("x-amz-") ||
            key.startsWith("x-goog-") ||
            key.contains("token") ||
            key.contains("signature") ||
            key.contains("auth") ||
            key.contains("session")

    private companion object {
        val sensitiveParameters = setOf(
            "token", "access_token", "auth", "authorization", "key",
            "signature", "sig", "jwt", "session", "password", "expires", "expires_at",
            "hdnea", "policy", "key-pair-id", "auth_key", "verify"
        )
    }
}
