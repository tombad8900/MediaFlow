package com.tombad8900.mediaflow.data

import com.tombad8900.mediaflow.data.entity.MediaPlayerEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleJsonBuilderTest {

    private val title = MediaTitleEntity(
        id = 44,
        title = "حيث تشرق الشمس",
        normalizedTitle = "حيث تشرق الشمس",
        contentType = "episode",
        pageUrl = "https://example.com/episode/44"
    )

    @Test
    fun `json contains title source url and players`() {
        val players = listOf(
            MediaPlayerEntity(
                id = 7,
                sourceId = 2,
                mediaTitleId = 44,
                playerPageUrl = "https://embed.example.net/watch/xyz",
                mediaUrl = null,
                format = "embedded"
            )
        )
        val json = JSONObject(TitleJsonBuilder.build(title, listOf("ماي سيما"), emptyList(), players))
        assertEquals(1, json.getInt("schemaVersion"))
        val titleObject = json.getJSONObject("title")
        assertEquals("حيث تشرق الشمس", titleObject.getString("name"))
        assertEquals("https://example.com/episode/44", titleObject.getString("pageUrl"))
        val playerArray = json.getJSONArray("players")
        assertEquals(1, playerArray.length())
        assertEquals("https://embed.example.net/watch/xyz", playerArray.getJSONObject(0).getString("playerPageUrl"))
        assertEquals("ماي سيما", json.getJSONArray("sources").getString(0))
    }

    @Test
    fun `sensitive query parameters are redacted`() {
        val safe = TitleJsonBuilder.safeUrl("https://cdn.example.net/v/master.m3u8?token=secret123&quality=hd&expires=999")
        assertTrue(safe != null && safe.contains("token=REDACTED"))
        assertTrue(!safe!!.contains("secret123"))
        assertTrue(safe.contains("expires=REDACTED"))
    }

    @Test
    fun `userinfo is stripped from urls`() {
        val safe = TitleJsonBuilder.safeUrl("https://user:pass@example.net/page")
        assertEquals("https://example.net/page", safe)
    }

    @Test
    fun `blank urls stay null`() {
        assertEquals(null, TitleJsonBuilder.safeUrl(null))
        assertEquals(null, TitleJsonBuilder.safeUrl("  "))
    }
}
