package com.tombad8900.mediaflow.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.tombad8900.mediaflow.data.entity.EpisodeEntity
import com.tombad8900.mediaflow.data.entity.MediaPlayerEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import java.io.File

class PublicTitleExporter(private val context: Context) {
    data class ExportedTitleFile(
        val displayName: String,
        val displayPath: String,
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

    /**
     * Keep one stable public file per title. Repeated scans overwrite the
     * existing Downloads/MediaFlow entry instead of inserting duplicate rows.
     */
    private fun writeViaMediaStore(displayName: String, json: String): ExportedTitleFile {
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} = ?"
        val selectionArgs = arrayOf(displayName, "Download/MediaFlow/")

        val existingUri = resolver.query(
            collection,
            arrayOf(MediaStore.Downloads._ID),
            selection,
            selectionArgs,
            "${MediaStore.Downloads.DATE_MODIFIED} DESC"
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                ContentUris.withAppendedId(collection, cursor.getLong(0))
            } else {
                null
            }
        }

        if (existingUri != null) {
            resolver.openOutputStream(existingUri, "wt")?.use { output ->
                output.write(json.toByteArray(Charsets.UTF_8))
                output.flush()
            } ?: throw IllegalStateException("تعذر تحديث ملف العمل في Downloads/MediaFlow.")
            return ExportedTitleFile(displayName, "Download/MediaFlow/$displayName", false)
        }

        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, "application/json")
            put(MediaStore.Downloads.RELATIVE_PATH, "Download/MediaFlow/")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values)
            ?: throw IllegalStateException("تعذر إنشاء ملف العمل في Downloads/MediaFlow.")
        try {
            resolver.openOutputStream(uri, "w")?.use { output ->
                output.write(json.toByteArray(Charsets.UTF_8))
                output.flush()
            } ?: throw IllegalStateException("تعذر كتابة ملف العمل في Downloads/MediaFlow.")
            check(
                resolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) },
                    null,
                    null
                ) == 1
            ) { "تعذر إتاحة ملف العمل في Downloads/MediaFlow." }
            return ExportedTitleFile(displayName, "Download/MediaFlow/$displayName", false)
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private fun writeLegacy(displayName: String, json: String): ExportedTitleFile = try {
        val directory = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "MediaFlow"
        )
        check(directory.exists() || directory.mkdirs()) { "mkdir failed" }
        val target = File(directory, displayName)
        val temp = File(directory, "$displayName.tmp")
        temp.writeText(json, Charsets.UTF_8)
        check(temp.renameTo(target)) { "atomic export rename failed" }
        ExportedTitleFile(displayName, target.absolutePath, false)
    } catch (_: Exception) {
        val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val target = File(directory, displayName)
        val temp = File(directory, "$displayName.tmp")
        temp.writeText(json, Charsets.UTF_8)
        check(temp.renameTo(target)) { "atomic fallback export rename failed" }
        ExportedTitleFile(displayName, target.absolutePath, true)
    }
}
