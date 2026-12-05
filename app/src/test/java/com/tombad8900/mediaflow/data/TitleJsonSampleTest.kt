package com.tombad8900.mediaflow.data

import com.tombad8900.mediaflow.data.entity.MediaPlayerEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleJsonSampleTest {

    private val title = MediaTitleEntity(
        id = 1,
        title = "Sample Title",
        normalizedTitle = "sample title",
        contentType = "movie",
        pageUrl = "https://example.com/title/"
    )

    @Test
    fun `player json carries sizeBytes and likelySample`() {
        val player = MediaPlayerEntity(
            id = 1, sourceId = 1, mediaTitleId = 1,
            playerPageUrl = "https://example.com/title/",
            mediaUrl = "https://cdn.example.com/clip.mp4",
            format = "mp4", sizeBytes = 3_726_262L
        )
        val json = JSONObject(TitleJsonBuilder.build(title, listOf("src"), emptyList(), listOf(player)))
        val p0 = json.getJSONArray("players").getJSONObject(0)
        assertEquals(3_726_262L, p0.getLong("sizeBytes"))
        assertTrue(p0.getBoolean("likelySample"))
    }
}
