package com.tombad8900.mediaflow.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.tombad8900.mediaflow.data.entity.EpisodeEntity
import com.tombad8900.mediaflow.data.entity.MediaPlayerEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import java.io.File

/**
 * Writes one JSON file per title into the user-visible Downloads/MediaFlow folder,
 * so the file can be opened from any file manager outside the app.
 * API 29+ uses MediaStore (no permission needed); older versions use the public
 * Downloads directory with WRITE_EXTERNAL_STORAGE, falling back to app-specific
 * external storage when the permission is missing.
 */
class PublicTitleExporter(private val context: Context) {

    data class ExportedTitleFile(
        val displayName: String,
        /** Human-readable path or content reference recorded in the diagnostic log. */
        val displayPath: String,
        /** True when the file fell back to app-specific storage and is not publicly visible. */
        val privateFallback: Boolean
    )

    fun write(
        title: MediaTitleEntity,
        sourceNames: List<String>,
        episodes: List<EpisodeEntity>,
        players: List<MediaPlayerEntity>
    ): ExportedTitleFile {
        val json = TitleJsonBuilder.build(title, sourceNames, episodes, players)
        val displayName = "title-${title.id}.json"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            writeViaMediaStore(displayName, json)
        } else {
            writeLegacy(displayName, json)
        }
    }

    private fun writeViaMediaStore(displayName: String, json: String): ExportedTitleFile {
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        // Keep exactly one current file per title.
        runCatching {
            resolver.delete(
                collection,
                "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} = ?",
                arrayOf(displayName, "Download/MediaFlow/")
            )
        }
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, "application/json")
            put(MediaStore.Downloads.RELATIVE_PATH, "Download/MediaFlow/")
        }
        val uri = resolver.insert(collection, values)
            ?: throw IllegalStateException("تعذر إنشاء ملف العمل في Downloads/MediaFlow.")
        resolver.openOutputStream(uri, "wt")?.use { output ->
            output.write(json.toByteArray(Charsets.UTF_8))
        } ?: throw IllegalStateException("تعذر كتابة ملف العمل في Downloads/MediaFlow.")
        return ExportedTitleFile(displayName, "Download/MediaFlow/$displayName", privateFallback = false)
    }

    private fun writeLegacy(displayName: String, json: String): ExportedTitleFile {
        return try {
            val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val directory = File(downloads, "MediaFlow")
            check(directory.exists() || directory.mkdirs()) { "mkdir failed" }
            val target = File(directory, displayName)
            target.writeText(json, Charsets.UTF_8)
            ExportedTitleFile(displayName, target.absolutePath, privateFallback = false)
        } catch (error: Exception) {
            val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            val target = File(directory, displayName)
            target.writeText(json, Charsets.UTF_8)
            ExportedTitleFile(displayName, target.absolutePath, privateFallback = true)
        }
    }
}
