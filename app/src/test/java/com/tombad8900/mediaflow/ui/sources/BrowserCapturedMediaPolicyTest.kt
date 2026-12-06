package com.tombad8900.mediaflow.ui.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserCapturedMediaPolicyTest {
    @Test fun deduplicatesRefreshUrlsIgnoringFragmentsAndEphemeralQueryValues() {
        assertEquals(
            BrowserCapturedMediaPolicy.normalizedUrl("https://CDN.example:443/live/index.m3u8?token=one&quality=hd#part"),
            BrowserCapturedMediaPolicy.normalizedUrl("https://cdn.example/live/index.m3u8?quality=hd&token=two")
        )
    }

    @Test fun keepsFrameIdentitySeparate() {
        assertFalse(BrowserCapturedMediaPolicy.identity("frame-a", null, "https://cdn.example/live.m3u8") ==
            BrowserCapturedMediaPolicy.identity("frame-b", null, "https://cdn.example/live.m3u8"))
    }

    @Test fun groupsVariantPlaylistsUnderTheirMasterWithinTheSameFrame() {
        val master = CapturedMediaRequest(host="cdn.example", url="https://cdn.example/master.m3u8", type="m3u8", referer="https://site.example/watch", userAgent="", cookies="", origin="", frameId="frame-a", frameIsMainFrame=false, parentFrameId=null, frameUrl="https://site.example/watch", frameOrigin="https://site.example", customHeaders=emptyMap())
        val otherFrameMaster = master.copy(frameId="frame-b", url="https://cdn.example/other.m3u8")
        assertEquals(master.url, BrowserCapturedMediaPolicy.playlistParentUrl("frame-a", master.url, listOf(master, otherFrameMaster)))
        assertEquals(null, BrowserCapturedMediaPolicy.playlistParentUrl("frame-c", master.url, listOf(master)))
    }

    @Test fun neverListsMediaSegments() {
        assertFalse(BrowserCapturedMediaPolicy.isListable("segment"))
        assertFalse(BrowserCapturedMediaPolicy.isListable("audio"))
        assertTrue(BrowserCapturedMediaPolicy.isListable("m3u8"))
        assertTrue(BrowserCapturedMediaPolicy.isListable("mp4"))
    }

    @Test fun foldsChildAndVariantPlaylistsIntoTheirMasterUsingNormalizedUrlsAndFrameIdentity() {
        val master = CapturedMediaRequest(host="cdn.example", url="https://cdn.example/master.m3u8?token=rotated",
            type="m3u8", referer="https://site.example/watch", userAgent="", cookies="", origin="",
            frameId="frame-a", frameIsMainFrame=false, parentFrameId=null, frameUrl="https://site.example/watch",
            frameOrigin="https://site.example", customHeaders=emptyMap())
        val variant = master.copy(url="https://cdn.example/720p.m3u8?token=variant",
            referer="https://cdn.example/master.m3u8?token=old",
            playlistParentUrl="https://cdn.example/master.m3u8?token=old")
        val unrelated = master.copy(frameId="frame-b", url="https://cdn.example/other.m3u8")
        val groups = BrowserCapturedMediaPolicy.groups(listOf(master, variant, unrelated))
        assertEquals(2, groups.size)
        assertEquals(master.url, groups.first().master.url)
        assertEquals(listOf(variant.url), groups.first().variants.map { it.url })
        assertTrue(groups.last().variants.isEmpty())
    }

    @Test fun groupsDeduplicateRepeatedMasterUrlsWithinTheSameFrameAndCountsUseUniqueGroups() {
        val master = CapturedMediaRequest(host="cdn.example", url="https://cdn.example/master.m3u8?token=one",
            type="m3u8", referer="https://site.example/watch", userAgent="", cookies="", origin="",
            frameId="frame-a", frameIsMainFrame=false, parentFrameId=null, frameUrl="https://site.example/watch",
            frameOrigin="https://site.example", customHeaders=emptyMap())
        val duplicateMaster = master.copy(url="https://cdn.example/master.m3u8?token=rotated#fragment")
        val variant = master.copy(url="https://cdn.example/720.m3u8", playlistParentUrl=master.url, qualityLabel="720p")
        val duplicateVariant = variant.copy(url="https://cdn.example/720.m3u8?token=rotated",
            playlistParentUrl=duplicateMaster.url)
        val groups = BrowserCapturedMediaPolicy.groups(listOf(master, duplicateMaster, variant, duplicateVariant))
        assertEquals(1, groups.size)
        assertEquals(master.url, groups.single().master.url)
        assertEquals(1, groups.single().variants.size)
        assertEquals(CapturedMediaCounts(mediaCount=1, qualityCount=1), BrowserCapturedMediaPolicy.counts(groups))
    }

    @Test fun groupsHlsAndDashSegmentsAsHiddenCountedChildrenButKeepsDirectMp4Listable() {
        val page = "https://site.example/watch"
        val dash = CapturedMediaRequest(host="cdn.example", url="https://cdn.example/live/MBC_2HD.mpd",
            type="mpd", referer=page, userAgent="", cookies="", origin="", frameId="frame-a",
            frameIsMainFrame=false, parentFrameId=null, frameUrl=page, frameOrigin="https://site.example",
            customHeaders=emptyMap())
        val dashInit = dash.copy(url="https://cdn.example/live/init.mp4", type="mp4",
            referer=page, customHeaders=mapOf("Range" to "bytes=0-999"))
        val dashFragment = dash.copy(url="https://cdn.example/live/00042.mp4", type="mp4",
            referer=page, customHeaders=mapOf("Range" to "bytes=1000-1999"))
        val dashM4s = dash.copy(url="https://cdn.example/live/chunk-43.m4s", type="segment", referer=page)
        val hls = dash.copy(url="https://cdn.example/live/index.m3u8", type="m3u8")
        val hlsSegment = hls.copy(url="https://cdn.example/live/part-1.ts", type="segment",
            referer=hls.url, playlistParentUrl=null)
        val directMp4 = dash.copy(url="https://cdn.example/trailers/movie.mp4", type="mp4",
            referer=page, customHeaders=emptyMap())
        val orphanSegment = dash.copy(url="https://other.example/orphan.m4s", type="segment",
            frameId="unmatched-frame", referer="https://other.example/player",
            frameUrl="https://other.example/player")

        val groups = BrowserCapturedMediaPolicy.groups(
            listOf(dash, dashInit, dashFragment, dashM4s, hls, hlsSegment, directMp4, orphanSegment)
        )

        assertEquals(listOf(dash.url, hls.url, directMp4.url), groups.map { it.master.url })
        assertEquals(4, groups.sumOf { it.segments.size })
        assertEquals(CapturedMediaCounts(mediaCount=3, qualityCount=0, segmentCount=4),
            BrowserCapturedMediaPolicy.counts(groups))
    }

    @Test fun countsOneThousandSegmentsPerManifestWithoutRetainingTheirRequests() {
        val page = "https://site.example/watch"
        val hls = CapturedMediaRequest(host="cdn.example", url="https://cdn.example/live/index.m3u8",
            type="m3u8", referer=page, userAgent="", cookies="", origin="", frameId="frame-a",
            frameIsMainFrame=false, parentFrameId=null, frameUrl=page, frameOrigin="https://site.example",
            customHeaders=emptyMap())
        val dash = hls.copy(url="https://cdn.example/live/stream.mpd", type="mpd")
        val counter = CapturedMediaSegmentCounter()
        counter.registerManifest(hls)
        counter.registerManifest(dash)

        repeat(1_000) { index ->
            val segment = if (index % 2 == 0) {
                hls.copy(url="https://cdn.example/live/segment-$index.ts", type="segment", referer=hls.url)
            } else {
                dash.copy(url="https://cdn.example/live/chunk-$index.m4s", type="segment", referer=dash.url)
            }
            assertTrue(counter.record(segment))
        }

        assertEquals(500, counter.countFor(hls))
        assertEquals(500, counter.countFor(dash))
        assertEquals(1_000, counter.totalCount())
        assertEquals(2, counter.retainedManifestCount())
        assertEquals(CapturedMediaCounts(mediaCount=2, qualityCount=0, segmentCount=1_000),
            BrowserCapturedMediaPolicy.counts(BrowserCapturedMediaPolicy.groups(listOf(hls, dash)), counter.totalCount()))
    }

    @Test fun directMp4IsNotCountedAsSegmentWithoutManifestCorrelation() {
        val direct = CapturedMediaRequest(host="cdn.example", url="https://cdn.example/movie.mp4",
            type="mp4", referer="https://site.example/watch", userAgent="", cookies="", origin="",
            frameId="frame-a", frameIsMainFrame=false, parentFrameId=null,
            frameUrl="https://site.example/watch", frameOrigin="https://site.example", customHeaders=emptyMap())
        val counter = CapturedMediaSegmentCounter()
        assertFalse(counter.record(direct))
        assertEquals(0, counter.totalCount())
    }

    @Test fun dashMp4FragmentsCanBeRecognizedByInitNameWithoutRangeHeader() {
        val page = "https://site.example/watch"
        val manifest = CapturedMediaRequest(host="cdn.example", url="https://cdn.example/live.mpd",
            type="mpd", referer=page, userAgent="", cookies="", origin="", frameId="frame-a",
            frameIsMainFrame=false, parentFrameId=null, frameUrl=page, frameOrigin="https://site.example",
            customHeaders=emptyMap())
        val init = manifest.copy(url="https://cdn.example/live/init.mp4", type="mp4")
        val groups = BrowserCapturedMediaPolicy.groups(listOf(manifest, init))
        assertEquals(1, groups.size)
        assertEquals(listOf(init.url), groups.single().segments.map { it.url })
    }

    @Test fun recognizesDashTemplateSegmentNamesAndByteRanges() {
        val page = "https://site.example/watch"
        val manifest = CapturedMediaRequest(host="cdn.example", url="https://cdn.example/live.mpd",
            type="mpd", referer=page, userAgent="", cookies="", origin="", frameId="frame-a",
            frameIsMainFrame=false, parentFrameId=null, frameUrl=page, frameOrigin="https://site.example",
            customHeaders=emptyMap())
        val numberTemplate = manifest.copy(url="https://cdn.example/live/\$Number\$.mp4", type="mp4")
        val timeTemplate = manifest.copy(url="https://cdn.example/live/\$Time\$.mp4", type="mp4")
        val groups = BrowserCapturedMediaPolicy.groups(listOf(manifest, numberTemplate, timeTemplate))
        assertEquals(1, groups.size)
        assertEquals(listOf(numberTemplate.url, timeTemplate.url), groups.single().segments.map { it.url })
    }

    @Test fun expandedDetailsIdentitySurvivesRotatingQueryTokens() {
        val first = BrowserCapturedMediaPolicy.identity("frame-a", "https://site.example/watch", "https://cdn.example/master.m3u8?token=first")
        val refreshed = BrowserCapturedMediaPolicy.identity("frame-a", "https://site.example/watch", "https://cdn.example/master.m3u8?token=second")
        assertEquals(first, refreshed)
    }

    @Test fun exportContainsPlaybackHeadersAndReadyFfplayCommand() {
        val media = CapturedMediaRequest(
            host="cdn.example", url="https://cdn.example/live.m3u8?token=url-secret", type="m3u8",
            referer="https://site.example/watch", userAgent="MediaFlow Test", cookies="sid=abc",
            origin="https://site.example", frameId="frame-1", frameIsMainFrame=false,
            parentFrameId="frame-0", frameUrl="https://embed.example/player",
            frameOrigin="https://embed.example", customHeaders=mapOf("X-Playback-Mode" to "hls",
                "X-MB-Token" to "header-token-raw", "Authorization" to "Bearer authorization-raw")
        )
        val result = CapturedMediaExportFormatter.format(media)
        assertTrue(result.contains("Referer: https://site.example/watch"))
        assertTrue(result.contains("Origin: https://site.example"))
        assertTrue(result.contains("User-Agent: MediaFlow Test"))
        assertTrue(result.contains("Cookie: sid=abc"))
        assertTrue(result.contains("X-Playback-Mode: hls"))
        assertTrue(result.contains("X-MB-Token: header-token-raw"))
        assertTrue(result.contains("Authorization: Bearer authorization-raw"))
        assertTrue(result.contains("https://cdn.example/live.m3u8?token=url-secret"))
        assertTrue(result.contains("ffplay -headers"))
        assertTrue(result.contains("External players vary"))
    }

    @Test fun parsesMasterManifestVariantsAndResolvesRelativePaths() {
        assertEquals(listOf(HlsVariant("https://cdn.example/live/720.m3u8", "720p"),
            HlsVariant("https://cdn.example/480.m3u8", "480p")),
            BrowserHlsManifestParser.parse("https://cdn.example/live/master.m3u8",
                """#EXTM3U
#EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1280x720
720.m3u8
#EXT-X-STREAM-INF:BANDWIDTH=1000000,RESOLUTION=854x480
../480.m3u8
"""))
    }

    @Test fun numericNameUsesResolutionHeightInsteadOfBareNumber() {
        val parsed = BrowserHlsManifestParser.parse("https://cdn.example/master.m3u8",
            """#EXTM3U
#EXT-X-STREAM-INF:NAME="720",BANDWIDTH=2500000,RESOLUTION=1280x720
720.m3u8
""")
        assertEquals("720p", parsed.single().label)
    }

    @Test fun numericNameWithoutResolutionFallsBackToBandwidthKbps() {
        val parsed = BrowserHlsManifestParser.parse("https://cdn.example/master.m3u8",
            """#EXTM3U
#EXT-X-STREAM-INF:NAME="480",BANDWIDTH=1250000
480.m3u8
""")
        assertEquals("1250 kbps", parsed.single().label)
    }

    @Test fun descriptiveNameIsKeptWhenResolutionIsMissing() {
        val parsed = BrowserHlsManifestParser.parse("https://cdn.example/master.m3u8",
            """#EXTM3U
#EXT-X-STREAM-INF:NAME="Full HD",BANDWIDTH=2500000
full.m3u8
""")
        assertEquals("Full HD", parsed.single().label)
    }

    @Test fun countsMediaGroupsAndVariantQualitiesSeparately() {
        val master = CapturedMediaRequest(host="cdn.example", url="https://cdn.example/master.m3u8",
            type="m3u8", referer="", userAgent="", cookies="", origin="", frameId="frame-a",
            frameIsMainFrame=false, parentFrameId=null, frameUrl=null, frameOrigin=null, customHeaders=emptyMap())
        val variants = listOf(
            master.copy(url="https://cdn.example/720.m3u8", playlistParentUrl=master.url, qualityLabel="720p"),
            master.copy(url="https://cdn.example/480.m3u8", playlistParentUrl=master.url, qualityLabel="480p")
        )
        val other = master.copy(url="https://cdn.example/movie.mp4", type="mp4")
        val groups = BrowserCapturedMediaPolicy.groups(listOf(master) + variants + other)
        assertEquals(CapturedMediaCounts(2, 2), BrowserCapturedMediaPolicy.counts(groups))
    }

    @Test fun ignoresSegmentsAndDeduplicatesHlsVariantUris() {
        val parsed = BrowserHlsManifestParser.parse("https://cdn.example/master.m3u8",
            """#EXTM3U
#EXTINF:5,
segment.ts
#EXT-X-STREAM-INF:BANDWIDTH=1000000
low.m3u8
#EXT-X-STREAM-INF:BANDWIDTH=1000000
low.m3u8
""")
        assertEquals(1, parsed.size)
    }

    @Test fun clearsCapturedItemsOnlyWhenRegistrableSiteChanges() {
        val current = BrowserNavigationPolicy.registrableDomain("https://www.example.com/watch")
        val sameSite = BrowserNavigationPolicy.registrableDomain("https://cdn.example.com/player")
        val otherSite = BrowserNavigationPolicy.registrableDomain("https://video.test/watch")
        assertFalse(BrowserNavigationPolicy.shouldClearCapturedMedia(current, sameSite))
        assertTrue(BrowserNavigationPolicy.shouldClearCapturedMedia(current, otherSite))
        assertFalse(BrowserNavigationPolicy.shouldClearCapturedMedia(null, otherSite))
    }

    @Test fun normalizesEnteredUrlAndChecksRegistrableDomainsAndGestures() {
        assertEquals("https://example.com/watch", BrowserNavigationPolicy.normalizeUrl("example.com/watch"))
        assertEquals("example.co.uk", BrowserNavigationPolicy.registrableDomain("https://cdn.example.co.uk/a"))
        assertFalse(BrowserNavigationPolicy.shouldBlockMainFrameNavigation("https://www.example.com/a", "https://ads.example.com", false))
        assertTrue(BrowserNavigationPolicy.shouldBlockMainFrameNavigation("https://www.example.com/a", "https://ad.test", false))
        assertFalse(BrowserNavigationPolicy.shouldBlockMainFrameNavigation("https://www.example.com/a", "https://ad.test", true))
    }
    @Test fun masterPlaylistIsTheOnlyPlayItemAndIncludesVariantAndAudioRenditions() {
        val url = "https://cdn.example/live/master.m3u8"
        val parsed = BrowserHlsManifestParser.parseManifest(url, """#EXTM3U
#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="audio",NAME="English",URI="audio/en.m3u8"
#EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1280x720,AUDIO="audio"
720p/index.m3u8
""")
        assertTrue(parsed.isMaster)
        assertEquals(listOf(HlsVariant("https://cdn.example/live/audio/en.m3u8", "Audio: English"),
            HlsVariant("https://cdn.example/live/720p/index.m3u8", "720p")), parsed.children)
        val master = CapturedMediaRequest(host="cdn.example", url=url, type="m3u8", referer="https://site.example/watch",
            userAgent="", cookies="", origin="", frameId="frame-a", frameIsMainFrame=false, parentFrameId=null,
            frameUrl="https://site.example/watch", frameOrigin="https://site.example", customHeaders=emptyMap(),
            playlistRole=HlsPlaylistRole.MASTER)
        val children = parsed.children.map { child -> master.copy(url=child.url, playlistParentUrl=url,
            qualityLabel=child.label, playlistRole=HlsPlaylistRole.CHILD) }
        val groups = BrowserCapturedMediaPolicy.groups(listOf(master) + children)
        assertEquals(1, groups.size)
        assertEquals(url, groups.single().master.url)
        assertEquals(2, groups.single().variants.size)
    }

    @Test fun unlistedMediaPlaylistRemainsPlayableAfterHigherPriorityItems() {
        val page = "https://site.example/watch"
        val mediaUrl = "https://cdn.example/live/standalone.m3u8"
        val parsed = BrowserHlsManifestParser.parseManifest(mediaUrl, "#EXTM3U\n#EXTINF:6,\nsegment.ts")
        assertFalse(parsed.isMaster)
        val media = CapturedMediaRequest(host="cdn.example", url=mediaUrl,
            type="m3u8", referer=page, userAgent="", cookies="", origin="", frameId="frame-a",
            frameIsMainFrame=false, parentFrameId=null, frameUrl=page, frameOrigin="https://site.example",
            customHeaders=emptyMap(), playlistRole=HlsPlaylistRole.MEDIA)
        val direct = media.copy(url="https://cdn.example/trailer.mp4", type="mp4", playlistRole=null)
        val groups = BrowserCapturedMediaPolicy.groups(listOf(media, direct))
        assertEquals(listOf(direct.url, media.url), groups.map { it.master.url })
        assertEquals(2, groups.size)
    }

    @Test fun linkedMediaPlaylistIsHiddenUnderItsCapturedMaster() {
        val page = "https://site.example/watch"
        val master = CapturedMediaRequest(host="cdn.example", url="https://cdn.example/master.m3u8",
            type="m3u8", referer=page, userAgent="", cookies="", origin="", frameId="frame-a",
            frameIsMainFrame=false, parentFrameId=null, frameUrl=page, frameOrigin="https://site.example",
            customHeaders=emptyMap(), playlistRole=HlsPlaylistRole.MASTER)
        val linkedParent = BrowserCapturedMediaPolicy.playlistParentUrl("frame-a", master.url, listOf(master))
        assertEquals(master.url, linkedParent)
        val linked = master.copy(url="https://cdn.example/audio.m3u8", playlistParentUrl=linkedParent,
            playlistRole=HlsPlaylistRole.CHILD)
        val groups = BrowserCapturedMediaPolicy.groups(listOf(linked, master))
        assertEquals(1, groups.size)
        assertEquals(master.url, groups.single().master.url)
        assertEquals(listOf(linked.url), groups.single().variants.map { it.url })
    }

}
