package com.tombad8900.mediaflow

import android.net.Uri
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URI
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Per-item loopback relay. No arbitrary URL or proxy endpoint exists. */
internal object SavedMediaLoopbackRelay {
    private var active: Session? = null

    @Synchronized
    fun start(mediaUrl: String, headers: Map<String, String>): Uri {
        stop()
        val session = Session(mediaUrl, headers, 120_000L)
        return try {
            session.start()
            val local = Uri.parse(session.localUrl)
            check(session.isRunning()) { "Loopback server did not start" }
            active = session
            local
        } catch (error: Exception) {
            session.stop()
            throw error
        }
    }

    @Synchronized fun stop() {
        active?.stop()
        active = null
    }

    internal class Session(
        mediaUrl: String,
        savedHeaders: Map<String, String>,
        private val idleTimeoutMs: Long,
        private val maxLifetimeMs: Long = 2 * 60 * 60 * 1000L,
        private val dns: Dns = PublicInternetDns
    ) {
        private val root = RelayUrlPolicy.requireHttpUrl(mediaUrl)
        private val headers = savedHeaders.filterKeys { RelayHeaders.allowed(it) }
        private val started = System.currentTimeMillis()
        private val lastActivity = AtomicLong(started)
        private val stopped = AtomicBoolean(false)
        private val resources = java.util.concurrent.ConcurrentHashMap<String, URI>()
        private val reverse = java.util.concurrent.ConcurrentHashMap<String, String>()
        private val token = UUID.randomUUID().toString().replace("-", "")
        private val server = ServerSocket()
        private val workers = ThreadPoolExecutor(12, 16, 30L, TimeUnit.SECONDS,
            ArrayBlockingQueue(128),
            { r -> Thread(r, "MediaFlow-relay-worker").apply { isDaemon = true } },
            ThreadPoolExecutor.AbortPolicy())
        private val watchdog = java.util.concurrent.Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "MediaFlow-relay-watchdog").apply { isDaemon = true }
        }
        private val client = OkHttpClient.Builder().dns(dns)
            .dispatcher(okhttp3.Dispatcher().apply {
                maxRequests = 64
                maxRequestsPerHost = 16
            })
            .connectionPool(okhttp3.ConnectionPool(32, 5, TimeUnit.MINUTES))
            .connectTimeout(10, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS).callTimeout(10, TimeUnit.MINUTES)
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(true).build()

        val localUrl: String get() = localUrl(register(root))

        fun start() {
            check(!stopped.get())
            server.reuseAddress = false
            server.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 64)
            val period = (idleTimeoutMs / 4).coerceIn(25L, 1000L)
            watchdog.scheduleWithFixedDelay({
                val now = System.currentTimeMillis()
                if (now - lastActivity.get() >= idleTimeoutMs || now - started >= maxLifetimeMs) stop()
            }, period, period, TimeUnit.MILLISECONDS)
            Thread({ acceptLoop() }, "MediaFlow-loopback-relay").apply { isDaemon = true }.start()
        }

        fun isRunning() = !stopped.get() && server.isBound && !server.isClosed
        fun stop() {
            if (!stopped.compareAndSet(false, true)) return
            runCatching { server.close() }
            watchdog.shutdownNow()
            workers.shutdownNow()
            resources.clear()
            reverse.clear()
            client.dispatcher.cancelAll()
            client.connectionPool.evictAll()
        }

        internal fun authorizeForTest(url: String) = register(RelayUrlPolicy.requireHttpUrl(url))
        internal fun isAuthorizedForTest(id: String) = resources.containsKey(id)
        private fun localUrl(id: String) = "http://127.0.0.1:" + server.localPort + "/s/" + token + "/" + id

        private fun register(uri: URI): String {
            RelayUrlPolicy.requireHttpUrl(uri.toString())
            val key = uri.normalize().toASCIIString()
            reverse[key]?.let { return it }
            check(resources.size < 8192) { "Playlist reference limit reached" }
            val id = UUID.randomUUID().toString().replace("-", "")
            val previous = reverse.putIfAbsent(key, id)
            if (previous != null) return previous
            resources[id] = uri
            return id
        }

        private fun acceptLoop() {
            while (!stopped.get()) {
                try {
                    val socket = server.accept()
                    try { workers.execute { handle(socket) } }
                    catch (_: RejectedExecutionException) {
                        runCatching { simple(socket, 503, "Busy") }
                        runCatching { socket.close() }
                    }
                } catch (_: SocketException) {
                    if (!stopped.get()) stop()
                    return
                } catch (_: IOException) {
                    if (!stopped.get()) stop()
                    return
                }
            }
        }

        private fun handle(socket: Socket) {
            socket.use { s ->
                s.soTimeout = 60_000
                val input = BufferedInputStream(s.getInputStream())
                val output = BufferedOutputStream(s.getOutputStream())
                try {
                    while (!stopped.get()) {
                        val request = readLine(input, 4096) ?: return
                        val parts = request.split(' ')
                        if (parts.size != 3 || parts[0] !in setOf("GET", "HEAD") || parts[2] != "HTTP/1.1") {
                            simple(output, 405, "Method Not Allowed"); return
                        }
                        val incoming = LinkedHashMap<String, String>()
                        var total = 0
                        while (true) {
                            val line = readLine(input, 8192) ?: throw IOException("Bad headers")
                            total += line.length
                            if (total > 16_384) throw IOException("Headers too large")
                            if (line.isEmpty()) break
                            val at = line.indexOf(':')
                            if (at <= 0) throw IOException("Bad header")
                            val name = line.substring(0, at).trim()
                            val value = line.substring(at + 1).trim()
                            if (name.any { it == '\r' || it == '\n' } || value.any { it == '\r' || it == '\n' }) throw IOException("Bad header")
                            incoming[name.lowercase()] = value
                        }
                        val keepAlive = incoming["connection"]?.split(',')?.none { it.trim().equals("close", true) } ?: true
                        if (incoming["host"] != "127.0.0.1:" + server.localPort) {
                            simple(output, 403, "Forbidden"); return
                        }
                        val match = Regex("^/s/([a-f0-9]{32})/([a-f0-9]{32})$").matchEntire(parts[1].substringBefore('?'))
                        if (match == null || match.groupValues[1] != token) {
                            simple(output, 404, "Not Found"); return
                        }
                        val upstreamUri = resources[match.groupValues[2]]
                        if (upstreamUri == null) { simple(output, 404, "Not Found"); return }
                        lastActivity.set(System.currentTimeMillis())
                        fetch(upstreamUri, parts[0], incoming).use { response ->
                            val body = response.body
                            val type = response.header("Content-Type").orEmpty()
                            val playlist = parts[0] == "GET" && body != null &&
                                (type.contains("mpegurl", true) || upstreamUri.path.lowercase().endsWith(".m3u8"))
                            if (playlist) {
                                val bytes = readBounded(body!!.byteStream(), 2 * 1024 * 1024)
                                val playlistText = String(bytes, StandardCharsets.UTF_8)
                                require(playlistText.trimStart().startsWith("#EXTM3U")) { "Invalid HLS playlist" }
                                val rewritten = HlsPlaylistRewriter.rewrite(
                                    playlistText, response.request.url.toUri(),
                                    { register(it) }, { id -> localUrl(id) }
                                ).toByteArray(StandardCharsets.UTF_8)
                                writeBytes(output, response, rewritten, keepAlive)
                            } else streamResponse(output, response, parts[0] == "HEAD", keepAlive)
                        }
                        if (!keepAlive) return
                    }
                } catch (_: Exception) {
                    runCatching { simple(output, 502, "Bad Gateway") }
                }
            }
        }

        private fun fetch(uri: URI, method: String, incoming: Map<String, String>): Response {
            var current = uri
            repeat(6) { count ->
                RelayUrlPolicy.requireHttpUrl(current.toString())
                val builder = Request.Builder().url(current.toASCIIString()).method(method, null)
                val sameOrigin = current.scheme.equals(uri.scheme, true) &&
                    current.host.equals(uri.host, true) && effectivePort(current) == effectivePort(uri)
                val replayHeaders = if (sameOrigin) headers else headers.filterKeys { name ->
                    !name.equals("Cookie", true) && !name.equals("Authorization", true) &&
                        !name.contains("token", true) && !name.contains("secret", true)
                }
                RelayRequestPolicy.headers(replayHeaders, incoming["range"]).forEach { (k, v) -> builder.header(k, v) }
                incoming["if-range"]?.let { builder.header("If-Range", it) }
                incoming["if-none-match"]?.let { builder.header("If-None-Match", it) }
                incoming["if-modified-since"]?.let { builder.header("If-Modified-Since", it) }
                val response = client.newCall(builder.build()).execute()
                if (response.code in 300..399) {
                    val location = response.header("Location")
                    response.close()
                    if (location.isNullOrBlank() || count == 5) throw IOException("Redirect denied")
                    current = current.resolve(location)
                    RelayUrlPolicy.requireHttpUrl(current.toString())
                } else return response
            }
            throw IOException("Redirect limit")
        }

        private fun effectivePort(uri: URI) = if (uri.port >= 0) uri.port else if (uri.scheme.equals("https", true)) 443 else 80

        private fun streamResponse(
            out: BufferedOutputStream,
            response: Response,
            head: Boolean,
            keepAlive: Boolean
        ) {
            val body = response.body
            val length = body?.contentLength()
                ?.takeIf { it >= 0L }
                ?: response.header("Content-Length")?.toLongOrNull()?.takeIf { it >= 0L }
                ?: -1L
            val hasNoBody = head || response.code == 204 || response.code == 304
            val chunked = length < 0L && !hasNoBody
            writeHeaders(
                out, response, length,
                response.header("Content-Type") ?: "application/octet-stream",
                keepAlive, chunked
            )
            if (!hasNoBody && body != null) {
                val buffer = ByteArray(32 * 1024)
                body.byteStream().use { stream ->
                    while (true) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        if (chunked) {
                            out.write(Integer.toHexString(count).toByteArray(StandardCharsets.US_ASCII))
                            out.write("\r\n".toByteArray(StandardCharsets.US_ASCII))
                        }
                        out.write(buffer, 0, count)
                        if (chunked) out.write("\r\n".toByteArray(StandardCharsets.US_ASCII))
                        out.flush()
                        lastActivity.set(System.currentTimeMillis())
                    }
                }
                if (chunked) {
                    out.write("0\r\n\r\n".toByteArray(StandardCharsets.US_ASCII))
                    out.flush()
                }
            }
        }

        private fun writeBytes(
            out: BufferedOutputStream,
            response: Response,
            bytes: ByteArray,
            keepAlive: Boolean
        ) {
            writeHeaders(out, response, bytes.size.toLong(), "application/vnd.apple.mpegurl", keepAlive, false)
            out.write(bytes)
            out.flush()
        }

        private fun writeHeaders(
            out: BufferedOutputStream,
            response: Response,
            length: Long,
            type: String,
            keepAlive: Boolean,
            chunked: Boolean
        ) {
            val reason = response.message.replace(Regex("[\\r\\n]"), " ").take(80)
            out.write(("HTTP/1.1 " + response.code + " " + reason + "\r\n").toByteArray(StandardCharsets.US_ASCII))
            out.write((if (keepAlive) "Connection: keep-alive\r\nKeep-Alive: timeout=60, max=100\r\n" else "Connection: close\r\n").toByteArray(StandardCharsets.US_ASCII))
            out.write(("Content-Type: " + type.replace(Regex("[\\r\\n]"), "") + "\r\n").toByteArray(StandardCharsets.US_ASCII))
            if (length >= 0L) out.write(("Content-Length: " + length + "\r\n").toByteArray(StandardCharsets.US_ASCII))
            else if (chunked) out.write("Transfer-Encoding: chunked\r\n".toByteArray(StandardCharsets.US_ASCII))
            listOf("Content-Range", "Accept-Ranges", "Cache-Control", "ETag", "Last-Modified").forEach { key ->
                response.header(key)?.takeIf { it.length < 2048 && !it.contains('\r') && !it.contains('\n') }?.let {
                    out.write(("$key: $it\r\n").toByteArray(StandardCharsets.US_ASCII))
                }
            }
            out.write("\r\n".toByteArray(StandardCharsets.US_ASCII))
            out.flush()
        }

        private fun simple(socket: Socket, code: Int, reason: String) =
            simple(BufferedOutputStream(socket.getOutputStream()), code, reason)
        private fun simple(out: BufferedOutputStream, code: Int, reason: String) {
            val bytes = reason.toByteArray(StandardCharsets.UTF_8)
            val header = "HTTP/1.1 " + code + " " + reason + "\r\nConnection: close\r\nContent-Type: text/plain\r\nContent-Length: " + bytes.size + "\r\n\r\n"
            out.write(header.toByteArray(StandardCharsets.US_ASCII))
            out.write(bytes); out.flush()
        }

        private fun readBounded(input: java.io.InputStream, limit: Int): ByteArray {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (out.size() + count > limit) throw IOException("Playlist too large")
                out.write(buffer, 0, count)
            }
            return out.toByteArray()
        }

        private fun readLine(input: BufferedInputStream, limit: Int): String? {
            val out = ByteArrayOutputStream()
            while (out.size() <= limit) {
                val ch = input.read()
                if (ch < 0) return if (out.size() == 0) null else out.toString("US-ASCII")
                if (ch == 10) break
                if (ch != 13) out.write(ch)
            }
            if (out.size() > limit) throw IOException("Line too long")
            return out.toString("US-ASCII")
        }
    }
}

internal object HlsPlaylistRewriter {
    private val uriAttribute = Regex("""(?i)(URI\s*=\s*")([^"]+)(")""")
    fun rewrite(playlist: String, base: URI, register: (URI) -> String, local: (String) -> String): String {
        require(playlist.length <= 2 * 1024 * 1024)
        return playlist.lineSequence().joinToString("\n") { line ->
            if (line.startsWith("#")) uriAttribute.replace(line) { match ->
                val target = RelayUrlPolicy.requireHttpUrl(base.resolve(match.groupValues[2].trim()).normalize().toString())
                match.groupValues[1] + local(register(target)) + match.groupValues[3]
            } else if (line.isBlank()) line else {
                val target = RelayUrlPolicy.requireHttpUrl(base.resolve(line.trim()).normalize().toString())
                local(register(target))
            }
        }
    }
}

internal object RelayUrlPolicy {
    fun requireHttpUrl(value: String): URI {
        val uri = URI(value).normalize()
        require(uri.scheme.equals("http", true) || uri.scheme.equals("https", true))
        require(!uri.host.isNullOrBlank() && uri.rawUserInfo == null)
        require(uri.port == -1 || uri.port in 1..65535)
        require(uri.fragment == null)
        require(!uri.host.equals("localhost", true))
        return uri
    }
}

internal object RelayHeaders {
    private val blocked = setOf("host", "connection", "proxy-connection", "keep-alive", "transfer-encoding", "content-length", "te", "trailer", "upgrade", "proxy-authorization")
    fun allowed(name: String) = name.matches(Regex("[A-Za-z0-9!#$%&'*+.^_|~-]+")) && name.lowercase() !in blocked
}

internal object RelayRequestPolicy {
    fun headers(saved: Map<String, String>, range: String?): Map<String, String> = buildMap {
        saved.forEach { (name, value) ->
            if (RelayHeaders.allowed(name) && value.length <= 16_384 && !value.contains('\r') && !value.contains('\n')) put(name, value)
        }
        if (!range.isNullOrBlank() && range.length <= 256 && !range.contains('\r') && !range.contains('\n')) put("Range", range)
        put("Accept-Encoding", "identity")
    }

    fun redact(url: String): String {
        val base = url.substringBefore("?").substringBefore("#")
        val query = url.substringAfter("?", "").substringBefore("#")
        if (query.isBlank()) return base
        val safe = query.split("&").joinToString("&") { item ->
            val key = item.substringBefore("=").lowercase()
            if (key.contains("token") || key.contains("auth") || key.contains("signature") ||
                key.contains("cookie") || key.contains("key") || key.contains("session") ||
                key.startsWith("x-amz-") || key.startsWith("x-goog-")) item.substringBefore("=") + "=REDACTED" else item
        }
        return "$base?$safe"
    }
}

internal object PublicInternetDns : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val found = Dns.SYSTEM.lookup(hostname)
        require(found.isNotEmpty() && found.all(::publicAddress)) { "Private or reserved upstream address rejected" }
        return found
    }

    private fun publicAddress(ip: InetAddress): Boolean {
        if (ip.isAnyLocalAddress || ip.isLoopbackAddress || ip.isLinkLocalAddress || ip.isSiteLocalAddress || ip.isMulticastAddress) return false
        val b = ip.address
        if (ip is Inet4Address) {
            val a = b[0].toInt() and 255; val second = b[1].toInt() and 255
            return when {
                a == 0 || a == 10 || a == 127 || a >= 224 -> false
                a == 100 && second in 64..127 -> false
                a == 169 && second == 254 -> false
                a == 172 && second in 16..31 -> false
                a == 192 && (second == 0 || second == 168) -> false
                a == 198 && second in 18..19 -> false
                a == 198 && second == 51 && (b[2].toInt() and 255) == 100 -> false
                a == 203 && second == 0 && (b[2].toInt() and 255) == 113 -> false
                else -> true
            }
        }
        if (ip is Inet6Address) {
            val first = b[0].toInt() and 255
            if ((first and 0xFE) == 0xFC || first !in 0x20..0x3F) return false
            if (first == 0x20 && (b[1].toInt() and 255) == 1 && (b[2].toInt() and 255) == 0x0D && (b[3].toInt() and 255) == 0xB8) return false
            return true
        }
        return false
    }
}
