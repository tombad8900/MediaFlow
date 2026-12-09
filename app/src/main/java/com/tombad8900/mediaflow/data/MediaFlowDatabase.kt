package com.tombad8900.mediaflow.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.tombad8900.mediaflow.data.dao.DiagnosticEventDao
import com.tombad8900.mediaflow.data.dao.EpisodeDao
import com.tombad8900.mediaflow.data.dao.MediaPlayerDao
import com.tombad8900.mediaflow.data.dao.MediaTitleDao
import com.tombad8900.mediaflow.data.dao.ScanHistoryDao
import com.tombad8900.mediaflow.data.dao.SourceTitleDao
import com.tombad8900.mediaflow.data.dao.WebsiteSourceDao
import com.tombad8900.mediaflow.data.dao.WorkDao
import com.tombad8900.mediaflow.data.entity.DiagnosticEventEntity
import com.tombad8900.mediaflow.data.entity.EpisodeEntity
import com.tombad8900.mediaflow.data.entity.MediaPlayerEntity
import com.tombad8900.mediaflow.data.entity.MediaTitleEntity
import com.tombad8900.mediaflow.data.entity.ScanHistoryEntity
import com.tombad8900.mediaflow.data.entity.SourceTitleCrossRef
import com.tombad8900.mediaflow.data.entity.WebsiteSourceEntity
import com.tombad8900.mediaflow.data.entity.WorkEntity
import com.tombad8900.mediaflow.data.entity.WorkEpisodeEntity
import com.tombad8900.mediaflow.data.entity.WorkServerEntity

@Database(
    entities = [
        WebsiteSourceEntity::class,
        MediaTitleEntity::class,
        EpisodeEntity::class,
        SourceTitleCrossRef::class,
        MediaPlayerEntity::class,
        ScanHistoryEntity::class,
        DiagnosticEventEntity::class,
        WorkEntity::class,
        WorkServerEntity::class,
        WorkEpisodeEntity::class
    ],
    version = 4,
    exportSchema = true
)
abstract class MediaFlowDatabase : RoomDatabase() {
    abstract fun diagnosticEventDao(): DiagnosticEventDao
    abstract fun websiteSourceDao(): WebsiteSourceDao
    abstract fun mediaTitleDao(): MediaTitleDao
    abstract fun episodeDao(): EpisodeDao
    abstract fun sourceTitleDao(): SourceTitleDao
    abstract fun mediaPlayerDao(): MediaPlayerDao
    abstract fun scanHistoryDao(): ScanHistoryDao
    abstract fun workDao(): WorkDao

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

        @Volatile
        private var INSTANCE: MediaFlowDatabase? = null

        fun getInstance(context: Context): MediaFlowDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MediaFlowDatabase::class.java,
                    "mediaflow.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    // This build adds the direct work-by-URL route; nothing saved by an
                    // older build is carried forward, so an old database is rebuilt.
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
