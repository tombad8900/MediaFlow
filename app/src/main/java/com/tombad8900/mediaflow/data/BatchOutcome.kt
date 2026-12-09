package com.tombad8900.mediaflow.data

/**
 * What one finished title counted as in a batch run, decided only by what was
 * actually saved for it. The batch used to report one number called "with
 * players" that meant "has a direct media link", so a title with twenty saved
 * player pages read as having none. Three honest outcomes replace it.
 */
enum class BatchOutcome {
    /** At least one saved player row carries a direct media link. */
    DIRECT_MEDIA,

    /** Player pages were saved, but none of them is a direct link yet. */
    PLAYER_PAGES_ONLY,

    /** Nothing usable was saved for this title. */
    NOTHING;

    companion object {
        fun of(directMediaSaved: Int, savedPlayerPages: Int): BatchOutcome = when {
            directMediaSaved > 0 -> DIRECT_MEDIA
            savedPlayerPages > 0 -> PLAYER_PAGES_ONLY
            else -> NOTHING
        }
    }
}
