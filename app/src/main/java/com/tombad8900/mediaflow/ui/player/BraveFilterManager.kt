package com.tombad8900.mediaflow.ui.player

import android.content.Context
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.mlm.adblock.AdblockEngine
import org.mlm.adblock.BlockDecision
import java.io.File
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.Locale

/**
 * Loads Brave's published default filter subscriptions and applies them through
 * Brave adblock-rust. The browser itself is not included.
 */
object BraveFilterManager {
    private const val CATALOG_URL =
        "https://raw.githubusercontent.com/brave/adblock-resources/master/filter_lists/list_catalog.json"
    private const val MAX_LIST_BYTES = 12 * 1024 * 1024
    private const val MAX_TOTAL_BYTES = 96 * 1024 * 1024
    private const val REFRESH_AFTER_MS = 7L * 24 * 60 * 60 * 1000

    private val mutex = Mutex()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var activeEngine: AdblockEngine? = null

    @Volatile private var lastInitSource: String = "not_started"
    @Volatile private var lastInitError: String = ""
    @Volatile private var lastSourceCount: Int = 0
    @Volatile private var lastRulesBytes: Int = 0

    fun diagnosticSnapshot(): String =
        "source=$lastInitSource; subscriptionSources=$lastSourceCount; rulesBytes=$lastRulesBytes; error=$lastInitError"

    suspend fun ensureReady(context: Context): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (activeEngine != null) { lastInitSource = "already_ready"; return@withLock true }

            val directory = File(context.filesDir, "brave-filter-cache").apply { mkdirs() }
            val rulesFile = File(directory, "default-rules.txt")
            val engineFile = File(directory, "compiled-engine.bin")
            val engine = try {
                AdblockEngine.create()
            } catch (error: Throwable) {
                lastInitSource = "engine_create_failed"
                lastInitError = error::class.java.simpleName
                return@withLock false
            }

            try {
                val resources = context.assets.open("adblock/resources.json")
                    .bufferedReader().use { it.readText() }

                val hasCompiledCache = engineFile.isFile &&
                    engine.deserializeFrom(engineFile) &&
                    engine.loadResources(resources)

                val cacheAge = if (rulesFile.exists()) {
                    System.currentTimeMillis() - rulesFile.lastModified()
                } else Long.MAX_VALUE
                val shouldRefresh = cacheAge > REFRESH_AFTER_MS

                if (hasCompiledCache && !shouldRefresh) {
                    lastInitSource = "compiled_cache"
                    lastRulesBytes = rulesFile.length().coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                    activeEngine = engine
                    return@withLock true
                }

                val downloadedRules = if (shouldRefresh) downloadBraveDefaultRules() else null
                val rules = downloadedRules ?: rulesFile.takeIf { it.isFile }?.readText()
                    ?: if (hasCompiledCache) null else downloadBraveDefaultRules()
                if (downloadedRules != null) lastInitSource = "downloaded"
                else if (rules != null) lastInitSource = "rules_cache"

                if (rules != null) {
                    if (!engine.loadFilterList(rules)) {
                        if (hasCompiledCache) {
                            activeEngine = engine
                            return@withLock true
                        }
                        engine.close()
                        return@withLock false
                    }
                    if (!engine.loadResources(resources)) {
                        engine.close()
                        return@withLock false
                    }
                    lastRulesBytes = rules.toByteArray(StandardCharsets.UTF_8).size
                    rulesFile.writeText(rules)
                    engine.serializeTo(engineFile)
                    activeEngine = engine
                    return@withLock true
                }

                if (hasCompiledCache) {
                    activeEngine = engine
                    return@withLock true
                }

                engine.close()
                false
            } catch (error: Throwable) {
                lastInitSource = "initialization_failed"
                lastInitError = error::class.java.simpleName
                runCatching { engine.close() }
                false
            }
        }
    }

    fun check(url: String, sourceUrl: String, requestType: String): BlockDecision? {
        if (isMediaRequest(url, requestType)) return null
        return activeEngine?.checkNetworkRequest(url, sourceUrl, requestType)
    }

    fun cosmeticResources(pageUrl: String) = activeEngine?.cosmeticResources(pageUrl)

    private fun isMediaRequest(url: String, requestType: String): Boolean {
        if (requestType == "media") return true
        val path = runCatching { Uri.parse(url).path.orEmpty().lowercase() }.getOrDefault("")
        return listOf(".m3u8", ".mpd", ".mp4", ".m4v", ".webm", ".mp3", ".m4a", ".aac", ".ts")
            .any(path::endsWith)
    }

    private fun downloadBraveDefaultRules(): String? {
        val catalogText = downloadText(CATALOG_URL, 2 * 1024 * 1024) ?: return null
        val catalog = runCatching { JSONArray(catalogText) }.getOrNull() ?: return null
        val urls = linkedSetOf<String>()
        val deviceLanguage = Locale.getDefault().language.lowercase(Locale.ROOT)
        val wantedLanguages = setOf(deviceLanguage, "ar")

        for (index in 0 until catalog.length()) {
            val group = catalog.optJSONObject(index) ?: continue
            val title = group.optString("title")
            val isIosOnly = title.contains("IOS-Specific", ignoreCase = true)
            val langs = group.optJSONArray("langs") ?: JSONArray()
            val isRegionalMatch = (0 until langs.length()).any {
                langs.optString(it).lowercase(Locale.ROOT) in wantedLanguages
            }
            val shouldLoad = (group.optBoolean("default_enabled") && !isIosOnly) || isRegionalMatch
            if (!shouldLoad) continue
            val sources = group.optJSONArray("sources") ?: JSONArray()
            for (sourceIndex in 0 until sources.length()) {
                val url = sources.optJSONObject(sourceIndex)?.optString("url").orEmpty()
                if (url.startsWith("https://")) urls += url
            }
        }
        if (urls.isEmpty()) return null
        lastSourceCount = urls.size

        val executor = Executors.newFixedThreadPool(10)
        return try {
            val futures = urls.map { url ->
                executor.submit(Callable { downloadText(url, MAX_LIST_BYTES) })
            }
            val results = futures.mapNotNull { future ->
                runCatching { future.get(40, TimeUnit.SECONDS) }.getOrNull()
            }
            val combined = results.joinToString("\n")
            lastRulesBytes = combined.toByteArray(StandardCharsets.UTF_8).size
            if (combined.isBlank() || combined.toByteArray(StandardCharsets.UTF_8).size > MAX_TOTAL_BYTES) {
                null
            } else {
                combined
            }
        } finally {
            executor.shutdownNow()
        }
    }

    private fun downloadText(url: String, maxBytes: Int): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "MediaFlow/0.2.0 (Brave filter subscriptions)")
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body ?: return null
                if (body.contentLength() > maxBytes) return null
                val bytes = body.byteStream().use { input ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(16 * 1024)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > maxBytes) return null
                        output.write(buffer, 0, count)
                    }
                    output.toByteArray()
                }
                bytes.toString(StandardCharsets.UTF_8)
            }
        }.getOrNull()
    }

    fun redirectResponse(decision: BlockDecision): android.webkit.WebResourceResponse? {
        val dataUrl = decision.redirect ?: return null
        if (!dataUrl.startsWith("data:")) return null
        return runCatching {
            val comma = dataUrl.indexOf(',')
            require(comma > 5)
            val metadata = dataUrl.substring(5, comma)
            val payload = dataUrl.substring(comma + 1)
            val isBase64 = metadata.endsWith(";base64", ignoreCase = true)
            val mime = metadata.substringBefore(';').ifBlank { "text/plain" }
            val charset = Regex("charset=([^;]+)", RegexOption.IGNORE_CASE)
                .find(metadata)?.groupValues?.getOrNull(1) ?: "utf-8"
            val bytes = if (isBase64) {
                Base64.decode(payload, Base64.DEFAULT)
            } else {
                URLDecoder.decode(payload, "UTF-8").toByteArray(StandardCharsets.UTF_8)
            }
            android.webkit.WebResourceResponse(
                mime,
                charset,
                200,
                "OK",
                emptyMap(),
                bytes.inputStream()
            )
        }.getOrNull()
    }
}
