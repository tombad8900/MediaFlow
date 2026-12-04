package com.tombad8900.mediaflow.data

import com.tombad8900.mediaflow.data.dao.EpisodeDao
import com.tombad8900.mediaflow.data.dao.MediaPlayerDao
import com.tombad8900.mediaflow.data.dao.MediaTitleDao
import com.tombad8900.mediaflow.data.dao.ScanHistoryDao
import com.tombad8900.mediaflow.data.dao.SourceTitleDao
import com.tombad8900.mediaflow.data.dao.WebsiteSourceDao

/**
 * App-facing data boundary. UI and scanning features should use this repository
 * instead of accessing Room directly.
 */
class MediaFlowRepository(database: MediaFlowDatabase) {
    val sources: WebsiteSourceDao = database.websiteSourceDao()
    val titles: MediaTitleDao = database.mediaTitleDao()
    val episodes: EpisodeDao = database.episodeDao()
    val sourceTitles: SourceTitleDao = database.sourceTitleDao()
    val players: MediaPlayerDao = database.mediaPlayerDao()
    val scanHistory: ScanHistoryDao = database.scanHistoryDao()
}
