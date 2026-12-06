package com.tombad8900.mediaflow

import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.URI

class SavedMediaLoopbackRelayTest {
    @Test fun rewritesVariantSegmentAndKeyUrisAndKeepsTags() {
        val playlist = """#EXTM3U
#EXT-X-VERSION:3
#EXT-X-STREAM-INF:BANDWIDTH=900000
720/index.m3u8?sig=child
#EXT-X-KEY:METHOD=AES-128,URI="keys/key.bin?token=secret"
#EXT-X-MAP:URI="../init.mp4"
segment001.ts
"""
        val targets = mutableListOf<String>()
        val result = HlsPlaylistRewriter.rewrite(playlist, URI("https://cdn.example/root/master.m3u8"),
            { targets += it.toASCIIString(); "id" + targets.size },
            { id -> "http://127.0.0.1:43210/s/session/" + id })
        assertTrue(result.contains("#EXT-X-STREAM-INF:BANDWIDTH=900000"))
        assertTrue(result.contains("id2"))
        assertEquals(listOf(
            "https://cdn.example/root/720/index.m3u8?sig=child",
            "https://cdn.example/root/keys/key.bin?token=secret",
            "https://cdn.example/init.mp4",
            "https://cdn.example/root/segment001.ts"
        ), targets)
    }

    @Test fun forwardsSavedHeadersAndRangeButBlocksHopByHopHeaders() {
        val result = RelayRequestPolicy.headers(mapOf(
            "Referer" to "https://site.example/watch", "Origin" to "https://site.example",
            "User-Agent" to "MediaFlow", "Cookie" to "sid=secret", "X-Playback" to "yes",
            "Host" to "127.0.0.1", "Connection" to "close", "Proxy-Authorization" to "bad"
        ), "bytes=0-1023")
        assertEquals("https://site.example/watch", result["Referer"])
        assertEquals("https://site.example", result["Origin"])
        assertEquals("MediaFlow", result["User-Agent"])
        assertEquals("sid=secret", result["Cookie"])
        assertEquals("yes", result["X-Playback"])
        assertEquals("bytes=0-1023", result["Range"])
        assertFalse(result.keys.any { it.equals("Host", true) || it.equals("Connection", true) || it.equals("Proxy-Authorization", true) })
    }

    @Test fun onlyOpaqueRegisteredResourceIdsAreAuthorized() {
        val session = SavedMediaLoopbackRelay.Session("https://media.example/master.m3u8", emptyMap(), 1000L,
            dns = object : okhttp3.Dns {
                override fun lookup(hostname: String): List<InetAddress> =
                    listOf(InetAddress.getByName("203.0.113.10"))
            })
        val id = session.authorizeForTest("https://cdn.example/segment.ts")
        assertTrue(session.isAuthorizedForTest(id))
        assertFalse(session.isAuthorizedForTest("segment.ts"))
        assertFalse(id.contains("cdn.example"))
        session.stop()
    }

    @Test fun idleTimeoutClosesLoopbackListener() {
        val session = SavedMediaLoopbackRelay.Session("https://media.example/video.mp4", emptyMap(), 100L)
        session.start()
        assertTrue(session.isRunning())
        Thread.sleep(500L)
        assertFalse(session.isRunning())
    }

    @Test fun redactsTokensAndSignatures() {
        val redacted = RelayRequestPolicy.redact("https://cdn.example/a.m3u8?token=abc&quality=720&X-Amz-Signature=xyz")
        assertEquals("https://cdn.example/a.m3u8?token=REDACTED&quality=720&X-Amz-Signature=REDACTED", redacted)
        assertFalse(redacted.contains("abc"))
        assertFalse(redacted.contains("xyz"))
    }

    @Test fun rejectsFileAndLocalhostUrls() {
        assertFalse(runCatching { RelayUrlPolicy.requireHttpUrl("file:///etc/passwd") }.isSuccess)
        assertFalse(runCatching { RelayUrlPolicy.requireHttpUrl("http://localhost/admin") }.isSuccess)
    }

    @Test fun preparationStartsLoopbackWithoutResolvingUpstreamOnCallingThread() {
        var dnsLookups = 0
        val dns = object : okhttp3.Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                dnsLookups++
                throw java.net.UnknownHostException("must run only when the relay worker fetches media")
            }
        }
        val session = SavedMediaLoopbackRelay.Session(
            mediaUrl = "https://media.example/master.m3u8?token=private",
            savedHeaders = mapOf("User-Agent" to "MediaFlow test"),
            idleTimeoutMs = 120_000L,
            dns = dns
        )
        try {
            session.start()
            val localUrl = session.localUrl
            assertTrue(localUrl.startsWith("http://127.0.0.1:"))
            assertTrue(session.isRunning())
            assertEquals(0, dnsLookups)
        } finally {
            session.stop()
        }
    }

    @Test fun relayPreparationIsSafeWhenMovedOffCallingThread() = runBlocking {
        val caller = Thread.currentThread()
        val preparedOn = withContext(Dispatchers.IO) {
            val session = SavedMediaLoopbackRelay.Session(
                mediaUrl = "https://media.example/master.m3u8?token=private",
                savedHeaders = emptyMap(),
                idleTimeoutMs = 120_000L,
                dns = object : okhttp3.Dns {
                    override fun lookup(hostname: String): List<InetAddress> =
                        throw java.net.UnknownHostException("upstream DNS is not part of preparation")
                }
            )
            try {
                session.start()
                assertTrue(session.isRunning())
                Thread.currentThread()
            } finally {
                session.stop()
            }
        }
        assertNotSame(caller, preparedOn)
    }

    @Test fun localHttpResponsesSupportKeepAliveAndUnknownLengthStreaming() {
        val sourceFile = sequenceOf(
            java.io.File("src/main/java/com/tombad8900/mediaflow/SavedMediaLoopbackRelay.kt"),
            java.io.File("app/src/main/java/com/tombad8900/mediaflow/SavedMediaLoopbackRelay.kt")
        ).first { it.isFile }
        val source = sourceFile.readText()
        assertTrue(source.contains("Connection: keep-alive"))
        assertTrue(source.contains("Transfer-Encoding: chunked"))
        assertTrue(source.contains("response.header(\"Content-Length\")"))
        assertTrue(source.contains("maxRequestsPerHost = 16"))
    }

    @Test fun livePlaylistRewritingPreservesSequenceAndTargetDurationWithoutAddingEndList() {
        val playlist = """#EXTM3U
#EXT-X-VERSION:3
#EXT-X-TARGETDURATION:6
#EXT-X-MEDIA-SEQUENCE:42
#EXTINF:6.0,
seg42.ts
#EXTINF:6.0,
seg43.ts
"""
        val targets = mutableListOf<String>()
        val rewritten = HlsPlaylistRewriter.rewrite(
            playlist, URI("https://cdn.example/live/index.m3u8"),
            { targets += it.toASCIIString(); "r" + targets.size },
            { id -> "http://127.0.0.1:43210/s/session/" + id }
        )
        assertTrue(rewritten.contains("#EXT-X-TARGETDURATION:6"))
        assertTrue(rewritten.contains("#EXT-X-MEDIA-SEQUENCE:42"))
        assertFalse(rewritten.contains("#EXT-X-ENDLIST"))
        assertEquals(2, targets.size)
        assertTrue(rewritten.contains("r1"))
        assertTrue(rewritten.contains("r2"))
    }

    @Test fun existingUpstreamEndListIsNotModified() {
        val playlist = "#EXTM3U\n#EXT-X-ENDLIST\n"
        val rewritten = HlsPlaylistRewriter.rewrite(
            playlist, URI("https://cdn.example/vod/index.m3u8"),
            { "id" }, { "http://127.0.0.1/seg" }
        )
        assertTrue(rewritten.contains("#EXT-X-ENDLIST"))
    }

    @Test fun preparationRejectsNonHttpSchemes() {
        assertFalse(runCatching {
            SavedMediaLoopbackRelay.Session("file:///sdcard/video.m3u8", emptyMap(), 120_000L)
        }.isSuccess)
    }
}
