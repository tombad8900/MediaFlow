package com.tombad8900.mediaflow.data

import com.tombad8900.mediaflow.data.entity.EpisodeEntity
import com.tombad8900.mediaflow.data.entity.MediaPlayerEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import org.json.JSONArray
import org.json.JSONObject

/** Builds the versioned, independently readable JSON document for one title. Pure logic, JVM-testable. */
object TitleJsonBuilder {

    fun build(
        title: MediaTitleEntity,
        sourceNames: List<String>,
        episodes: List<EpisodeEntity>,
        players: List<MediaPlayerEntity>
    ): String {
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
                .put("status", player.extractionStatus)
                .put("failureReason", player.failureReason)
                .put("sizeBytes", player.sizeBytes)
                .put("likelySample", SampleHeuristic.isLikelySample(player.format, player.sizeBytes))
                .put("temporary", player.failureReason == "temporary_reference_not_stored")
                .put("discoveredAt", player.discoveredAt))
        }
        root.put("episodes", episodeArray)
        root.put("players", playerArray)
        return root.toString(2)
    }

    fun safeUrl(value: String?): String? {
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

    private val sensitiveParameters = setOf(
        "token", "access_token", "auth", "authorization", "key",
        "signature", "sig", "jwt", "session", "password", "expires", "expires_at",
        "hdnea", "policy", "key-pair-id", "auth_key", "verify"
    )
}
