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
import com.tombad8900.mediaflow.data.entity.DiagnosticEventEntity
import com.tombad8900.mediaflow.data.entity.EpisodeEntity
import com.tombad8900.mediaflow.data.entity.MediaPlayerEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import com.tombad8900.mediaflow.data.entity.ScanHistoryEntity
import com.tombad8900.mediaflow.data.entity.SourceTitleCrossRef
import com.tombad8900.mediaflow.data.entity.WebsiteSourceEntity
import com.tombad8900.mediaflow.diagnostics.DiagnosticLogger
import com.tombad8900.mediaflow.scanner.PlayerCandidate
import com.tombad8900.mediaflow.scanner.PlayerExtractionEngine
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

    fun observeSources(): Flow<List<WebsiteSourceEntity>> = sourceDao.observeAll()

    suspend fun findFirstTitleForSource(sourceId: Long): MediaTitleEntity? = titles.findLatestForSource(sourceId)

    /** Create or refresh one JSON artifact for every title discovered in this scan. */
    suspend fun exportTitleFiles(context: Context, pageUrls: List<String>): Int {
        var exported = 0
        pageUrls.distinct().forEach { pageUrl ->
            val title = titles.findByPageUrl(pageUrl) ?: return@forEach
            val links = sourceTitles.findSourcesForTitle(title.id)
            val names = links.mapNotNull { sourceDao.findById(it.sourceId)?.name }
            withContext(Dispatchers.IO) {
                PublicTitleExporter(context).write(title, names, episodes.findForTitle(title.id), players.findForTitle(title.id))
            }
            exported++
        }
        logDiagnostic("SUCCESS", "TITLE_FILES", "تم إنشاء أو تحديث ملفات الأعمال", "files=$exported; folder=Download/MediaFlow")
        return exported
    }

    /** Persist candidates for one saved title and regenerate its independent JSON file. */
    suspend fun savePlayerCandidates(context: Context, sourceId: Long, titlePageUrl: String, candidates: List<PlayerCandidate>): String? {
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
                val isVerified = candidate.status == "direct_media" && !temporary
                val mediaUrl = if (isMedia && isVerified) safeCandidateUrl else null
                val existing = players.findDuplicate(sourceId, title.id, playerPageUrl, mediaUrl)
                players.upsert(MediaPlayerEntity(
                    id = existing?.id ?: 0,
                    sourceId = sourceId,
                    mediaTitleId = title.id,
                    playerPageUrl = playerPageUrl,
                    mediaUrl = mediaUrl,
                    format = if (isMedia) (candidate.format ?: mediaFormat(candidate.url)) else "embedded",
                    sizeBytes = candidate.sizeBytes,
                    extractionStatus = when {
                        !isMedia -> "player_page"
                        isVerified -> "direct_media"
                        else -> "unplayable"
                    },
                    failureReason = when {
                        temporary && isMedia -> "temporary_reference_not_stored"
                        isMedia -> candidate.failureReason ?: "not_verified"
                        else -> null
                    }
                ))
            }
        }
        val sourceLinks = sourceTitles.findSourcesForTitle(title.id)
        val sourceNames = sourceLinks.mapNotNull { sourceDao.findById(it.sourceId)?.name }
        val titlePlayers = players.findForTitle(title.id)
        val exported = withContext(Dispatchers.IO) {
            PublicTitleExporter(context).write(title, sourceNames, episodes.findForTitle(title.id), titlePlayers)
        }
        val mediaCandidates = candidates.filter { it.kind == "media" }
        val playerPageCandidates = candidates.filter { it.kind == "player_page" }
        val sampleCount = mediaCandidates.count { SampleHeuristic.isLikelySample(it.format ?: mediaFormat(it.url), it.sizeBytes) }
        val allSamples = mediaCandidates.isNotEmpty() && sampleCount == mediaCandidates.size
        val directMediaSaved = titlePlayers.count { it.extractionStatus == "direct_media" && it.mediaUrl != null }
        val savedPlayerPages = titlePlayers.count { it.extractionStatus == "player_page" }
        val safeMediaCandidates = mediaCandidates.count { !hasSensitiveQuery(it.url) }
        logDiagnostic(
            if (directMediaSaved == 0 || allSamples) "WARNING" else "SUCCESS", "PLAYER",
            when {
                candidates.isEmpty() -> "فحص مشغلات عمل واحد: بلا نتائج"
                directMediaSaved == 0 && playerPageCandidates.isNotEmpty() -> "عُثر على صفحات مشغلات فقط دون رابط وسائط مباشر صالح للاختبار"
                directMediaSaved == 0 -> "لم يتم التحقق من رابط وسائط مباشر قابل للتشغيل"
                allSamples -> "فحص مشغلات عمل واحد: الروابط المستخرجة تبدو مقاطع قصيرة (عينات) وليست العمل الكامل"
                else -> "اكتمل استخراج روابط وسائط مباشرة"
            },
            "titleId=${title.id}; candidates=${candidates.size}; mediaCandidates=${mediaCandidates.size}; playerPageCandidates=${playerPageCandidates.size}; verifiedMediaCandidates=${mediaCandidates.count { it.status == "direct_media" }}; safeMediaCandidates=$safeMediaCandidates; directMediaSaved=$directMediaSaved; savedPlayerPages=$savedPlayerPages; savedPlayers=${titlePlayers.size}; likelySamples=$sampleCount; temporaryReferencesRedacted=$temporaryCount; file=${exported.displayPath}; privateFallback=${exported.privateFallback}"
        )
        return exported.displayPath
    }

    data class TitleExtractionSummary(
        val titleId: Long,
        val titleName: String,
        val candidates: Int,
        val mediaCandidates: Int,
        val playerPageCandidates: Int,
        val directMediaSaved: Int,
        val savedPlayers: Int,
        val durationSec: Double,
        val filePath: String?,
        val method: String,
        val unplayable: Int = 0,
        val failureReasons: List<String> = emptyList()
    )

    suspend fun extractPlayersForTitle(context: Context, engine: PlayerExtractionEngine, title: MediaTitleEntity, sourceId: Long): TitleExtractionSummary {
        val startedAt = System.currentTimeMillis()
        val result = engine.extractPlayers(title.pageUrl.orEmpty())
        val filePath = savePlayerCandidates(context, sourceId, title.pageUrl.orEmpty(), result.candidates)
        val savedPlayers = players.findForTitle(title.id).size
        val durationSec = (System.currentTimeMillis() - startedAt) / 1000.0
        val persisted = players.findForTitle(title.id)
        logDiagnostic(
            if (persisted.none { it.extractionStatus == "direct_media" && it.mediaUrl != null }) "WARNING" else "SUCCESS",
            "PLAYER_EXTRACT", "سطر قبول استخراج عمل",
            "titleId=${title.id}; candidates=${result.candidates.size}; mediaCandidates=${result.candidates.count { it.kind == "media" }}; playerPageCandidates=${result.candidates.count { it.kind == "player_page" }}; directMediaSaved=${persisted.count { it.extractionStatus == "direct_media" && it.mediaUrl != null }}; savedPlayers=$savedPlayers; durationSec=${"%.1f".format(java.util.Locale.US, durationSec)}; method=${result.method}; file=${filePath ?: "none"}; ${result.detail}"
        )
        return TitleExtractionSummary(title.id, title.title, result.candidates.size,
            result.candidates.count { it.kind == "media" }, result.candidates.count { it.kind == "player_page" },
            persisted.count { it.extractionStatus == "direct_media" && it.mediaUrl != null }, savedPlayers,
            durationSec, filePath, result.method, result.candidates.count { it.status == "unplayable" },
            result.candidates.mapNotNull { it.failureReason }.distinct())
    }

    suspend fun titlesWithPageUrl(): List<MediaTitleEntity> = titles.findAllWithPageUrl()

    suspend fun firstSourceIdForTitle(titleId: Long): Long? = sourceTitles.findSourcesForTitle(titleId).firstOrNull()?.sourceId

    private fun hasSensitiveQuery(value: String): Boolean {
        val sensitive = setOf("token", "access_token", "auth", "authorization", "key", "signature", "sig", "jwt", "session", "password", "expires", "expires_at", "hdnea", "policy", "key-pair-id", "auth_key", "verify")
        val query = value.substringAfter("?", "").substringBefore("#")
        return query.split("&").any { part -> isSensitiveParameter(part.substringBefore("=").lowercase(), sensitive) }
    }

    private fun redactSensitiveQuery(value: String): String {
        val noUserInfo = value.replace(Regex("^(https?://)[^/@]+@"), "\u00241")
        val base = noUserInfo.substringBefore("?").substringBefore("#")
        val rawQuery = noUserInfo.substringAfter("?", "").substringBefore("#")
        if (rawQuery.isBlank()) return base
        val sensitive = setOf("token", "access_token", "auth", "authorization", "key", "signature", "sig", "jwt", "session", "password", "expires", "expires_at", "hdnea", "policy", "key-pair-id", "auth_key", "verify")
        val safeQuery = rawQuery.split("&").joinToString("&") { part ->
            val key = part.substringBefore("=")
            if (isSensitiveParameter(key.lowercase(), sensitive)) "$key=REDACTED" else part
        }
        return "$base?$safeQuery"
    }

    private fun isSensitiveParameter(key: String, exact: Set<String>): Boolean =
        key in exact || key.startsWith("x-amz-") || key.startsWith("x-goog-") || key.contains("token") || key.contains("signature") || key.contains("auth") || key.contains("session")

    private fun mediaFormat(url: String): String? {
        val path = runCatching { java.net.URI(url).path.orEmpty() }.getOrDefault(url.substringBefore('?')).lowercase()
        return when {
            path.endsWith(".m3u8") -> "hls"
            path.endsWith(".mpd") -> "dash"
            path.endsWith(".mp4") || path.endsWith(".m4v") -> "mp4"
            path.endsWith(".webm") -> "webm"
            else -> null
        }
    }

    suspend fun saveSource(name: String, url: String): Long = sourceDao.upsert(WebsiteSourceEntity(name = name.trim(), url = url.trim()))
    suspend fun setSourceEnabled(sourceId: Long, enabled: Boolean) = sourceDao.setEnabled(sourceId, enabled)
    suspend fun deleteSource(sourceId: Long) = sourceDao.deleteById(sourceId)

    /** Scan source pages and persist discovered titles with source links and complete history. */
    suspend fun scanSource(sourceId: Long, scanner: StaticWebsiteScanner): WebsiteScanResult {
        val source = sourceDao.findById(sourceId) ?: throw IllegalArgumentException("المصدر غير موجود.")
        val startedAt = System.currentTimeMillis()
        val historyId = scanHistory.insert(ScanHistoryEntity(sourceId = sourceId, startedAt = startedAt, status = "running"))
        sourceDao.updateScanState(sourceId, startedAt, "running", null)
        try {
            logDiagnostic("INFO", "SCAN", "بدء طلب الصفحة الرئيسية", "url=${source.url}")
            val result = withContext(Dispatchers.IO) { scanner.scan(source.url) }
            logDiagnostic("INFO", "SCAN", "انتهى جمع صفحات الموقع", "pagesVisited=${result.pagesVisited}; linksFound=${result.linksFound}; linksQueued=${result.linksQueued}; pagesSkipped=${result.pagesSkipped}; discovered=${result.discovered.size}")
            result.pageDiagnostics.forEachIndexed { index, detail ->
                logDiagnostic(if (detail.startsWith("تم تحليل الصفحة")) "INFO" else "WARNING", "SCAN_PAGE", "تفاصيل صفحة الفحص #${index + 1}", detail)
            }
            database.withTransaction {
                result.discovered.forEach { item ->
                    val existing = titles.findByPageUrl(item.pageUrl)
                    titles.upsert(MediaTitleEntity(id = existing?.id ?: 0, title = item.title, normalizedTitle = item.normalizedTitle,
                        contentType = item.contentType, pageUrl = item.pageUrl, posterUrl = item.posterUrl ?: existing?.posterUrl,
                        description = item.description ?: existing?.description, releaseYear = item.releaseYear ?: existing?.releaseYear,
                        createdAt = existing?.createdAt ?: System.currentTimeMillis(), updatedAt = System.currentTimeMillis()))
                    val persistedTitle = titles.findByPageUrl(item.pageUrl) ?: error("تعذر استرجاع العنوان بعد حفظه: ${item.pageUrl}")
                    sourceTitles.link(SourceTitleCrossRef(sourceId = sourceId, mediaTitleId = persistedTitle.id))
                }
            }
            val refusedAll = result.pagesForbidden > 0 && result.discovered.isEmpty()
            val refusalNote = "الموقع رفض ${result.pagesForbidden} صفحة برمز HTTP 403 (حماية ضد الطلبات الآلية)؛ لم يُكتشف أي عمل."
            val status = when { refusedAll -> "failed"; result.pagesSkipped > 0 -> "partial"; else -> "success" }
            val finishedAt = System.currentTimeMillis()
            val errorNote = when {
                refusedAll -> refusalNote
                result.pagesSkipped > 0 -> "تعذر فحص بعض الصفحات أو تم تجاوزها." + if (result.pagesForbidden > 0) " رفض الموقع ${result.pagesForbidden} صفحة برمز 403." else ""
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
