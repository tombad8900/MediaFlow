package com.tombad8900.mediaflow.data

import android.content.Context
import androidx.room.withTransaction
import com.tombad8900.mediaflow.data.dao.DiagnosticEventDao
import com.tombad8900.mediaflow.data.dao.EpisodeDao
import com.tombad8900.mediaflow.data.dao.MediaPlayerDao
import com.tombad8900.mediaflow.data.dao.MediaTitleDao
import com.tombad8900.mediaflow.data.dao.ScanHistoryDao
import com.tombad8900.mediaflow.data.dao.SourceTitleDao
import com.tombad8900.mediaflow.data.dao.WebsiteSourceDao
import com.tombad8900.mediaflow.data.dao.WorkDao
import com.tombad8900.mediaflow.data.entity.DiagnosticEventEntity
import com.tombad8900.mediaflow.data.entity.EpisodeEntity
import com.tombad8900.mediaflow.data.entity.MediaPlayerEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import com.tombad8900.mediaflow.data.entity.ScanHistoryEntity
import com.tombad8900.mediaflow.data.entity.SourceTitleCrossRef
import com.tombad8900.mediaflow.data.entity.WebsiteSourceEntity
import com.tombad8900.mediaflow.data.entity.WorkEntity
import com.tombad8900.mediaflow.data.entity.WorkEpisodeEntity
import com.tombad8900.mediaflow.data.entity.WorkServerEntity
import com.tombad8900.mediaflow.diagnostics.DiagnosticLogger
import com.tombad8900.mediaflow.scanner.PlayerCandidate
import com.tombad8900.mediaflow.scanner.PlayerExtractionEngine
import com.tombad8900.mediaflow.scanner.WorkExtraction
import com.tombad8900.mediaflow.scanner.WorkPageExtractor
import com.tombad8900.mediaflow.scanner.hostOf
import com.tombad8900.mediaflow.scanner.StaticWebsiteScanner
import com.tombad8900.mediaflow.scanner.WebsiteScanResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * App-facing data boundary. UI and scanning features use this repository
 * instead of accessing Room directly.
 */
class MediaFlowRepository(private val database: MediaFlowDatabase) {
    private val sourceDao: WebsiteSourceDao = database.websiteSourceDao()
    private val diagnosticDao: DiagnosticEventDao = database.diagnosticEventDao()
    private val diagnosticLogger = DiagnosticLogger(diagnosticDao)

    fun observeDiagnostics(): Flow<List<DiagnosticEventEntity>> = diagnosticDao.observeRecent()

    suspend fun logDiagnostic(level: String, category: String, event: String, details: String? = null) {
        runCatching { diagnosticLogger.log(level, category, event, details) }
    }

    suspend fun deleteDiagnostic(eventId: Long) = diagnosticDao.deleteById(eventId)

    suspend fun clearDiagnostics() = diagnosticDao.deleteAll()

    val titles: MediaTitleDao = database.mediaTitleDao()
    val episodes: EpisodeDao = database.episodeDao()
    val sourceTitles: SourceTitleDao = database.sourceTitleDao()
    val players: MediaPlayerDao = database.mediaPlayerDao()
    val scanHistory: ScanHistoryDao = database.scanHistoryDao()
    val works: WorkDao = database.workDao()

    fun observeSources(): Flow<List<WebsiteSourceEntity>> = sourceDao.observeAll()

    suspend fun findFirstTitleForSource(sourceId: Long): MediaTitleEntity? =
        titles.findLatestForSource(sourceId)

    /** Create or refresh one JSON artifact for every title discovered in this scan. */
    suspend fun exportTitleFiles(
        context: Context,
        pageUrls: List<String>
    ): Int {
        var exported = 0
        pageUrls.distinct().forEach { pageUrl ->
            val title = titles.findByPageUrl(pageUrl) ?: return@forEach
            val links = sourceTitles.findSourcesForTitle(title.id)
            val names = links.mapNotNull { sourceDao.findById(it.sourceId)?.name }
            withContext(Dispatchers.IO) {
                PublicTitleExporter(context).write(
                    title = title,
                    sourceNames = names,
                    episodes = episodes.findForTitle(title.id),
                    players = players.findForTitle(title.id)
                )
            }
            exported++
        }
        logDiagnostic("SUCCESS", "TITLE_FILES", "تم إنشاء أو تحديث ملفات الأعمال", "files=$exported; folder=Download/MediaFlow")
        return exported
    }

    /** What one save pass actually wrote, so callers can count honestly. */
    data class SaveSummary(
        val filePath: String?,
        val savedPlayers: Int,
        val directMediaSaved: Int,
        val savedPlayerPages: Int,
        /** References dropped because their link was temporary or signed. */
        val temporaryDropped: Int
    )

    /** Persist candidates for one saved title and regenerate its independent JSON file. */
    suspend fun savePlayerCandidates(
        context: Context,
        sourceId: Long,
        titlePageUrl: String,
        candidates: List<PlayerCandidate>
    ): SaveSummary? {
        val title = titles.findByPageUrl(titlePageUrl) ?: return null
        if (sourceDao.findById(sourceId) == null) return null
        var temporaryCount = 0
        database.withTransaction {
            candidates.distinctBy { "${it.kind}|${it.url}" }.forEach { candidate ->
                val temporary = hasSensitiveQuery(candidate.url)
                if (temporary) temporaryCount++
                val safeCandidateUrl = redactSensitiveQuery(candidate.url)
                val isMedia = candidate.kind == "media"
                val playerPageUrl = if (isMedia) title.pageUrl ?: safeCandidateUrl else safeCandidateUrl
                val mediaUrl = if (isMedia && !temporary) safeCandidateUrl else null
                val existing = players.findDuplicate(sourceId, title.id, playerPageUrl, mediaUrl)
                players.upsert(
                    MediaPlayerEntity(
                        id = existing?.id ?: 0,
                        sourceId = sourceId,
                        mediaTitleId = title.id,
                        playerPageUrl = playerPageUrl,
                        mediaUrl = mediaUrl,
                        format = if (isMedia) mediaFormat(candidate.url) else "embedded",
                        sizeBytes = candidate.sizeBytes
                    )
                )
            }
        }

        val sourceLinks = sourceTitles.findSourcesForTitle(title.id)
        val sourceNames = sourceLinks.mapNotNull { sourceDao.findById(it.sourceId)?.name }
        val titlePlayers = players.findForTitle(title.id)
        val exported = withContext(Dispatchers.IO) {
            PublicTitleExporter(context).write(
                title = title,
                sourceNames = sourceNames,
                episodes = episodes.findForTitle(title.id),
                players = titlePlayers
            )
        }
        val mediaCandidates = candidates.filter { it.kind == "media" }
        val playerPageCandidates = candidates.filter { it.kind == "player_page" }
        val sampleCount = mediaCandidates.count { SampleHeuristic.isLikelySample(mediaFormat(it.url), it.sizeBytes) }
        val allSamples = mediaCandidates.isNotEmpty() && sampleCount == mediaCandidates.size
        val directMediaSaved = titlePlayers.count { it.mediaUrl != null }
        val savedPlayerPages = titlePlayers.count { it.format == "embedded" }
        val safeMediaCandidates = mediaCandidates.count { !hasSensitiveQuery(it.url) }
        logDiagnostic(
            if (directMediaSaved == 0 || allSamples) "WARNING" else "SUCCESS",
            "PLAYER",
            when {
                candidates.isEmpty() -> "فحص مشغلات عمل واحد: بلا نتائج"
                directMediaSaved == 0 -> "عُثر على صفحات مشغلات فقط دون رابط وسائط مباشر صالح للاختبار"
                allSamples -> "فحص مشغلات عمل واحد: الروابط المستخرجة تبدو مقاطع قصيرة (عينات) وليست العمل الكامل"
                else -> "اكتمل استخراج روابط وسائط مباشرة"
            },
            "titleId=${title.id}; candidates=${candidates.size}; mediaCandidates=${mediaCandidates.size}; playerPageCandidates=${playerPageCandidates.size}; safeMediaCandidates=$safeMediaCandidates; directMediaSaved=$directMediaSaved; savedPlayerPages=$savedPlayerPages; savedPlayers=${titlePlayers.size}; likelySamples=$sampleCount; temporaryReferencesRedacted=$temporaryCount; file=${exported.displayPath}; privateFallback=${exported.privateFallback}"
        )
        return SaveSummary(
            filePath = exported.displayPath,
            savedPlayers = titlePlayers.size,
            directMediaSaved = directMediaSaved,
            savedPlayerPages = savedPlayerPages,
            temporaryDropped = temporaryCount
        )
    }

    /** Per-title extraction metrics for the acceptance log line. */
    data class TitleExtractionSummary(
        val titleId: Long,
        val titleName: String,
        val candidates: Int,
        val mediaCandidates: Int,
        val playerPageCandidates: Int,
        val directMediaSaved: Int,
        val savedPlayerPages: Int,
        val savedPlayers: Int,
        /** References dropped because their link was temporary or signed. */
        val temporaryReferences: Int,
        val durationSec: Double,
        val filePath: String?,
        val method: String
    )

    /**
     * Runs the headless engine for one saved title, persists the players,
     * refreshes the public JSON file and records the acceptance log line
     * (titleId, candidates, savedPlayers, durationSec, method, file path).
     */
    suspend fun extractPlayersForTitle(
        context: Context,
        engine: PlayerExtractionEngine,
        title: MediaTitleEntity,
        sourceId: Long
    ): TitleExtractionSummary {
        val startedAt = System.currentTimeMillis()
        val result = engine.extractPlayers(title.pageUrl.orEmpty())
        val save = savePlayerCandidates(
            context = context,
            sourceId = sourceId,
            titlePageUrl = title.pageUrl.orEmpty(),
            candidates = result.candidates
        )
        val filePath = save?.filePath
        val savedPlayers = save?.savedPlayers ?: players.findForTitle(title.id).size
        val durationSec = (System.currentTimeMillis() - startedAt) / 1000.0
        logDiagnostic(
            if (players.findForTitle(title.id).none { it.mediaUrl != null }) "WARNING" else "SUCCESS",
            "PLAYER_EXTRACT",
            "سطر قبول استخراج عمل",
            "titleId=${title.id}; candidates=${result.candidates.size}; mediaCandidates=${result.candidates.count { it.kind == "media" }}; " +
                "playerPageCandidates=${result.candidates.count { it.kind == "player_page" }}; directMediaSaved=${players.findForTitle(title.id).count { it.mediaUrl != null }}; savedPlayers=$savedPlayers; " +
                "savedPlayerPages=${save?.savedPlayerPages ?: 0}; temporaryDropped=${save?.temporaryDropped ?: 0}; " +
                "durationSec=${"%.1f".format(java.util.Locale.US, durationSec)}; method=${result.method}; " +
                "file=${filePath ?: "none"}; ${result.detail}"
        )
        return TitleExtractionSummary(
            titleId = title.id,
            titleName = title.title,
            candidates = result.candidates.size,
            mediaCandidates = result.candidates.count { it.kind == "media" },
            playerPageCandidates = result.candidates.count { it.kind == "player_page" },
            directMediaSaved = players.findForTitle(title.id).count { it.mediaUrl != null },
            savedPlayerPages = save?.savedPlayerPages ?: 0,
            savedPlayers = savedPlayers,
            temporaryReferences = save?.temporaryDropped ?: 0,
            durationSec = durationSec,
            filePath = filePath,
            method = result.method
        )
    }

    /**
     * The direct route: one work page URL in, that page's own servers out.
     *
     * Reads the server list the page itself carries (label and address, in the page's
     * order), opens the servers one by one, and records for each one whether a stream
     * request was actually seen. A server is never marked as working on a guess.
     */
    suspend fun extractWorkByUrl(
        extractor: WorkPageExtractor,
        url: String
    ): WorkExtraction {
        val normalized = url.trim()
        val extraction = extractor.extract(normalized)
        val existing = works.findByUrl(normalized)
        val contentType = if (extraction.episodes.isNotEmpty() || extraction.extractedFromEpisode != null) {
            "series"
        } else {
            "movie"
        }
        val workId = works.upsertWork(
            WorkEntity(
                id = existing?.id ?: 0,
                url = normalized,
                title = extraction.title.ifBlank { existing?.title ?: normalized },
                contentType = contentType,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                lastExtractAt = System.currentTimeMillis()
            )
        )
        val temporary = extraction.streamUrl?.let { hasSensitiveQuery(it) } == true
        val safeStream = extraction.streamUrl?.let { redactSensitiveQuery(it) }
        database.withTransaction {
            works.clearServers(workId)
            if (extraction.servers.isNotEmpty()) {
                works.insertServers(
                    extraction.servers.mapIndexed { index, server ->
                        val attempt = extraction.attempts.firstOrNull { it.url == server.url }
                        WorkServerEntity(
                            workId = workId,
                            position = index + 1,
                            label = server.label,
                            url = server.url,
                            played = attempt?.played == true,
                            streamUrl = if (attempt?.played == true) safeStream else null,
                            detail = attempt?.detail
                        )
                    }
                )
            }
            works.clearEpisodes(workId)
            if (extraction.episodes.isNotEmpty()) {
                works.insertEpisodes(
                    extraction.episodes.mapIndexed { index, episode ->
                        WorkEpisodeEntity(
                            workId = workId,
                            position = index + 1,
                            label = episode.label,
                            url = episode.url
                        )
                    }
                )
            }
        }
        val playedHost = hostOf(extraction.playedServer?.url.orEmpty())
        val playedText = if (extraction.playedPosition > 0) {
            "${extraction.playedPosition}:${extraction.playedLabel}:$playedHost"
        } else {
            "none"
        }
        val streamText = when {
            extraction.streamUrl == null -> "none"
            temporary -> "captured-temporary"
            else -> "saved"
        }
        logDiagnostic(
            if (extraction.streamUrl != null) "SUCCESS" else "WARNING",
            "WORK_EXTRACT",
            if (extraction.streamUrl != null) "تم العثور على بث لرابط عمل" else "لم يُعثر على بث لرابط عمل",
            "url=$normalized; title=${extraction.title.take(80)}; type=$contentType; " +
                "servers=${extraction.serversFound}; tried=${extraction.serversTried}; played=$playedText; " +
                "stream=$streamText; episodes=${extraction.episodes.size}; " +
                "fromEpisode=${extraction.extractedFromEpisode?.url ?: "none"}; " +
                "method=${extraction.method}; ${extraction.detail}"
        )
        return extraction
    }

    suspend fun titlesWithPageUrl(): List<MediaTitleEntity> = titles.findAllWithPageUrl()

    suspend fun firstSourceIdForTitle(titleId: Long): Long? =
        sourceTitles.findSourcesForTitle(titleId).firstOrNull()?.sourceId

    private fun hasSensitiveQuery(value: String): Boolean {
        val sensitive = setOf("token", "access_token", "auth", "authorization", "key", "signature", "sig", "jwt", "session", "password", "expires", "expires_at", "hdnea", "policy", "key-pair-id", "auth_key", "verify")
        val query = value.substringAfter("?", "").substringBefore("#")
        return query.split("&").any { part -> isSensitiveParameter(part.substringBefore("=").lowercase(), sensitive) }
    }

    private fun redactSensitiveQuery(value: String): String {
        val noUserInfo = value.replace(Regex("^(https?://)[^/@]+@"), "\$1")
        val base = noUserInfo.substringBefore("?").substringBefore("#")
        val rawQuery = noUserInfo.substringAfter("?", "").substringBefore("#")
        if (rawQuery.isBlank()) return base
        val sensitive = setOf("token", "access_token", "auth", "authorization", "key", "signature", "sig", "jwt", "session", "password", "expires")
        val safeQuery = rawQuery.split("&").joinToString("&") { part ->
            val key = part.substringBefore("=")
            if (isSensitiveParameter(key.lowercase(), sensitive)) "$key=REDACTED" else part
        }
        return "$base?$safeQuery"
    }

    private fun isSensitiveParameter(key: String, exact: Set<String>): Boolean =
        key in exact ||
            key.startsWith("x-amz-") ||
            key.startsWith("x-goog-") ||
            key.contains("token") ||
            key.contains("signature") ||
            key.contains("auth") ||
            key.contains("session")

    private fun mediaFormat(value: String): String {
        val path = value.substringBefore("?").substringBefore("#").lowercase()
        return when {
            path.endsWith(".m3u8") -> "hls"
            path.endsWith(".mp4") || path.endsWith(".m4v") -> "mp4"
            path.endsWith(".mpd") -> "dash"
            path.endsWith(".webm") -> "webm"
            else -> "unknown"
        }
    }

    /** Returns false when another source already uses the same URL. */
    suspend fun saveSource(source: WebsiteSourceEntity): Boolean {
        val existing = sourceDao.findByUrl(source.url)
        if (existing != null && existing.id != source.id) {
            logDiagnostic("WARNING", "SOURCES", "رفض إضافة موقع مكرر", "url=${source.url}")
            return false
        }
        sourceDao.upsert(source)
        logDiagnostic("SUCCESS", "SOURCES", "تم حفظ الموقع", "sourceId=${source.id}; name=${source.name}; url=${source.url}")
        return true
    }

    suspend fun setSourceEnabled(sourceId: Long, enabled: Boolean) {
        sourceDao.setEnabled(sourceId, enabled)
        logDiagnostic("INFO", "SOURCES", if (enabled) "تم تفعيل الموقع" else "تم تعطيل الموقع", "sourceId=$sourceId")
    }

    suspend fun deleteSource(sourceId: Long) {
        sourceDao.deleteSourceAndOrphanedTitles(sourceId)
        logDiagnostic("WARNING", "SOURCES", "تم حذف الموقع", "sourceId=$sourceId")
    }

    /**
     * Runs one bounded static scan and stores discovered title pages and source links.
     * A failed scan is recorded before the original exception is rethrown to the UI.
     */
    suspend fun scanSource(
        sourceId: Long,
        scanner: StaticWebsiteScanner = StaticWebsiteScanner()
    ): WebsiteScanResult {
        val source = sourceDao.findById(sourceId)
            ?: throw IllegalArgumentException("الموقع غير موجود.")
        if (!source.isEnabled) throw IllegalStateException("فعّل الموقع قبل بدء الفحص.")

        logDiagnostic("INFO", "SCAN", "بدأ فحص الموقع", "sourceId=$sourceId; name=${source.name}; url=${source.url}")
        val startedAt = System.currentTimeMillis()
        val historyId = scanHistory.insert(
            ScanHistoryEntity(
                sourceId = sourceId,
                startedAt = startedAt,
                status = "running"
            )
        )
        sourceDao.updateScanState(sourceId, startedAt, "running", null)

        try {
            logDiagnostic("INFO", "SCAN", "بدء طلب الصفحة الرئيسية", "url=${source.url}")
            val result = withContext(Dispatchers.IO) {
                scanner.scan(source.url)
            }
            logDiagnostic("INFO", "SCAN", "انتهى جمع صفحات الموقع", "pagesVisited=${result.pagesVisited}; linksFound=${result.linksFound}; linksQueued=${result.linksQueued}; pagesSkipped=${result.pagesSkipped}; discovered=${result.discovered.size}")
            result.pageDiagnostics.forEachIndexed { index, detail ->
                val level = if (detail.startsWith("تم تحليل الصفحة")) "INFO" else "WARNING"
                logDiagnostic(level, "SCAN_PAGE", "تفاصيل صفحة الفحص #${index + 1}", detail)
            }

            database.withTransaction {
                result.discovered.forEach { item ->
                    val existing = titles.findByPageUrl(item.pageUrl)
                    titles.upsert(
                        MediaTitleEntity(
                            id = existing?.id ?: 0,
                            title = item.title,
                            normalizedTitle = item.normalizedTitle,
                            contentType = item.contentType,
                            pageUrl = item.pageUrl,
                            posterUrl = item.posterUrl ?: existing?.posterUrl,
                            description = item.description ?: existing?.description,
                            releaseYear = item.releaseYear ?: existing?.releaseYear,
                            createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    // @Upsert's returned row ID is not a reliable relationship key
                    // for both inserts and updates. Read the persisted entity ID.
                    val persistedTitle = titles.findByPageUrl(item.pageUrl)
                        ?: error("تعذر استرجاع العنوان بعد حفظه: ${item.pageUrl}")
                    sourceTitles.link(
                        SourceTitleCrossRef(
                            sourceId = sourceId,
                            mediaTitleId = persistedTitle.id
                        )
                    )
                }
            }

            logDiagnostic("SUCCESS", "DATABASE", "اكتمل حفظ نتائج الفحص", "sourceId=$sourceId; savedTitles=${result.discovered.size}")
            val refusedAll = result.pagesForbidden > 0 && result.discovered.isEmpty()
            val refusalNote = "الموقع رفض ${result.pagesForbidden} صفحة برمز HTTP 403 (حماية ضد الطلبات الآلية)؛ لم يُكتشف أي عمل."
            val status = when {
                refusedAll -> "failed"
                result.pagesSkipped > 0 -> "partial"
                else -> "success"
            }
            if (result.pagesForbidden > 0) {
                logDiagnostic(
                    "WARNING", "SCAN", "الموقع رفض طلبات برمز 403",
                    "sourceId=$sourceId; forbidden=${result.pagesForbidden}; pages=${result.pagesVisited}"
                )
            }
            val finishedAt = System.currentTimeMillis()
            val errorNote = when {
                refusedAll -> refusalNote
                result.pagesSkipped > 0 -> "تعذر فحص بعض الصفحات أو تم تجاوزها." +
                    if (result.pagesForbidden > 0) " رفض الموقع ${result.pagesForbidden} صفحة برمز 403." else ""
                else -> null
            }
            scanHistory.finish(historyId, finishedAt, status, result.discovered.size, errorNote)
            sourceDao.updateScanState(sourceId, finishedAt, status, errorNote)
            logDiagnostic(if (status == "success") "SUCCESS" else "WARNING", "SCAN", "اكتملت عملية الفحص", "status=$status; pages=${result.pagesVisited}; linksFound=${result.linksFound}; linksQueued=${result.linksQueued}; skipped=${result.pagesSkipped}; discovered=${result.discovered.size}")
            return result
        } catch (error: Exception) {
            val finishedAt = System.currentTimeMillis()
            val message = error.message?.take(500) ?: "حدث خطأ غير معروف أثناء الفحص."
            logDiagnostic("ERROR", "SCAN", "فشلت عملية الفحص", "sourceId=$sourceId; exception=${error::class.java.name}; message=$message")
            scanHistory.finish(historyId, finishedAt, "failed", 0, message)
            sourceDao.updateScanState(sourceId, finishedAt, "failed", message)
            throw error
        }
    }
}
