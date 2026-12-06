package com.tombad8900.mediaflow.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.tombad8900.mediaflow.data.dao.BrowserCaptureDao
import com.tombad8900.mediaflow.data.dao.DiagnosticEventDao
import com.tombad8900.mediaflow.data.dao.EpisodeDao
import com.tombad8900.mediaflow.data.dao.MediaPlayerDao
import com.tombad8900.mediaflow.data.dao.MediaTitleDao
import com.tombad8900.mediaflow.data.dao.ScanHistoryDao
import com.tombad8900.mediaflow.data.dao.SourceTitleDao
import com.tombad8900.mediaflow.data.dao.WebsiteSourceDao
import com.tombad8900.mediaflow.data.entity.BrowserCaptureEntity
import com.tombad8900.mediaflow.data.entity.DiagnosticEventEntity
import com.tombad8900.mediaflow.data.entity.EpisodeEntity
import com.tombad8900.mediaflow.data.entity.MediaPlayerEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import com.tombad8900.mediaflow.data.entity.ScanHistoryEntity
import com.tombad8900.mediaflow.data.entity.SourceTitleCrossRef
import com.tombad8900.mediaflow.data.entity.WebsiteSourceEntity

@Database(
    entities = [
        WebsiteSourceEntity::class,
        MediaTitleEntity::class,
        EpisodeEntity::class,
        SourceTitleCrossRef::class,
        MediaPlayerEntity::class,
        ScanHistoryEntity::class,
        DiagnosticEventEntity::class,
        BrowserCaptureEntity::class
    ],
    version = 6,
    exportSchema = true
)
abstract class MediaFlowDatabase : RoomDatabase() {
    abstract fun browserCaptureDao(): BrowserCaptureDao
    abstract fun diagnosticEventDao(): DiagnosticEventDao
    abstract fun websiteSourceDao(): WebsiteSourceDao
    abstract fun mediaTitleDao(): MediaTitleDao
    abstract fun episodeDao(): EpisodeDao
    abstract fun sourceTitleDao(): SourceTitleDao
    abstract fun mediaPlayerDao(): MediaPlayerDao
    abstract fun scanHistoryDao(): ScanHistoryDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("CREATE TABLE IF NOT EXISTS diagnostic_events (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, timestamp INTEGER NOT NULL, level TEXT NOT NULL, category TEXT NOT NULL, event TEXT NOT NULL, details TEXT)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_diagnostic_events_timestamp ON diagnostic_events(timestamp)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_diagnostic_events_level ON diagnostic_events(level)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_diagnostic_events_category ON diagnostic_events(category)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE media_players ADD COLUMN sizeBytes INTEGER")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE media_players ADD COLUMN extractionStatus TEXT NOT NULL DEFAULT 'player_page'")
                database.execSQL("ALTER TABLE media_players ADD COLUMN failureReason TEXT")
                database.execSQL("UPDATE media_players SET extractionStatus = CASE WHEN mediaUrl IS NOT NULL THEN 'unplayable' WHEN format = 'embedded' THEN 'player_page' ELSE 'unplayable' END")
                database.execSQL("UPDATE media_players SET failureReason = CASE WHEN extractionStatus = 'unplayable' THEN 'legacy_media_not_verified' ELSE NULL END")
            }
        }

        internal const val MIGRATION_5_6_SQL = "ALTER TABLE browser_captures ADD COLUMN previousMediaUrl TEXT"

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(MIGRATION_5_6_SQL)
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("CREATE TABLE IF NOT EXISTS browser_captures (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, host TEXT NOT NULL, mediaType TEXT NOT NULL, mediaUrl TEXT NOT NULL, sourcePageUrl TEXT NOT NULL, headersJson TEXT NOT NULL, savedAt INTEGER NOT NULL)")
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_browser_captures_mediaUrl_sourcePageUrl ON browser_captures(mediaUrl, sourcePageUrl)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_browser_captures_savedAt ON browser_captures(savedAt)")
            }
        }

        @Volatile
        private var INSTANCE: MediaFlowDatabase? = null

        fun getInstance(context: Context): MediaFlowDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MediaFlowDatabase::class.java,
                    "mediaflow.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6).build().also { INSTANCE = it }
            }
    }
}
