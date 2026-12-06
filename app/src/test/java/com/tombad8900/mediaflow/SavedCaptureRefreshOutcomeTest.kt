package com.tombad8900.mediaflow

import com.tombad8900.mediaflow.data.MediaFlowDatabase
import org.junit.Assert.assertEquals
import org.junit.Test

class SavedCaptureRefreshOutcomeTest {
    @Test fun queryAndTokenChangesDoNotBreakSameHostPathIdentity() {
        val saved = "https://cdn.example/video/123456/master.m3u8?token=old"
        val fresh = "https://CDN.example/video/123456/master.m3u8?token=new"
        assertEquals(
            SavedCaptureRefreshIdentityPolicy.Candidate.MATCH,
            SavedCaptureRefreshIdentityPolicy.classify(saved, fresh)
        )
        assertEquals(SavedCaptureRefreshOutcome.Kind.UPDATED,
            SavedCaptureRefreshOutcomePolicy.decide(saved, fresh, null).kind)
    }

    @Test fun pathPatternAllowsDynamicNumericSegmentButRejectsDifferentAssetPath() {
        assertEquals(
            SavedCaptureRefreshIdentityPolicy.Candidate.MATCH,
            SavedCaptureRefreshIdentityPolicy.classify(
                "https://cdn.example/watch/12345/master.m3u8",
                "https://cdn.example/watch/98765/master.m3u8"
            )
        )
        assertEquals(
            SavedCaptureRefreshIdentityPolicy.Candidate.DIFFERENT,
            SavedCaptureRefreshIdentityPolicy.classify(
                "https://cdn.example/watch/master.m3u8",
                "https://cdn.example/other/master.m3u8"
            )
        )
    }

    @Test fun adAndTrackerHostsAreSkippedIncludingSubdomains() {
        assertEquals(true, SavedCaptureRefreshIdentityPolicy.isAdOrTrackerHost("ads.doubleclick.net"))
        assertEquals(
            SavedCaptureRefreshIdentityPolicy.Candidate.SKIP,
            SavedCaptureRefreshIdentityPolicy.classify(
                "https://cdn.example/video/master.m3u8",
                "https://securepubads.g.doubleclick.net/video/master.m3u8"
            )
        )
    }

    @Test fun differentCandidateIsNotApprovedAndOldUrlIsRetainedAsBackup() {
        val saved = "https://cdn.example/video/master.m3u8?token=old"
        val different = "https://other.example/ad/master.m3u8"
        val outcome = SavedCaptureRefreshOutcomePolicy.decide(saved, different, null)
        assertEquals(SavedCaptureRefreshOutcome.Kind.DIFFERENT, outcome.kind)
        assertEquals("وجدت رابط مختلف، لم أستبدل القديم", outcome.message)
        assertEquals(saved, SavedCaptureRefreshIdentityPolicy.previousUrlForUpdate(saved, different, null))
    }

    @Test fun sameUrlPreservesExistingBackupAndChangedUrlBacksUpCurrent() {
        assertEquals("older", SavedCaptureRefreshIdentityPolicy.previousUrlForUpdate("current", "current", "older"))
        assertEquals("current", SavedCaptureRefreshIdentityPolicy.previousUrlForUpdate("current", "fresh", "older"))
    }

    @Test fun failuresRemainSafeAndMigrationStatementIsExplicit() {
        val failed = SavedCaptureRefreshOutcomePolicy.failed("انتهت المهلة")
        assertEquals(SavedCaptureRefreshOutcome.Kind.FAILED, failed.kind)
        assertEquals("فشل التحديث: انتهت المهلة", failed.message)
        assertEquals("ALTER TABLE browser_captures ADD COLUMN previousMediaUrl TEXT",
            MediaFlowDatabase.MIGRATION_5_6_SQL)
    }
}
