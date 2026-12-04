package com.tombad8900.mediaflow.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.tombad8900.mediaflow.data.dao.EpisodeDao
import com.tombad8900.mediaflow.data.dao.MediaPlayerDao
import com.tombad8900.mediaflow.data.dao.MediaTitleDao
import com.tombad8900.mediaflow.data.dao.ScanHistoryDao
import com.tombad8900.mediaflow.data.dao.SourceTitleDao
import com.tombad8900.mediaflow.data.dao.WebsiteSourceDao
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
        ScanHistoryEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class MediaFlowDatabase : RoomDatabase() {
    abstract fun websiteSourceDao(): WebsiteSourceDao
    abstract fun mediaTitleDao(): MediaTitleDao
    abstract fun episodeDao(): EpisodeDao
    abstract fun sourceTitleDao(): SourceTitleDao
    abstract fun mediaPlayerDao(): MediaPlayerDao
    abstract fun scanHistoryDao(): ScanHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: MediaFlowDatabase? = null

        fun getInstance(context: Context): MediaFlowDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MediaFlowDatabase::class.java,
                    "mediaflow.db"
                ).build().also { INSTANCE = it }
            }
    }
}
