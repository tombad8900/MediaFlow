package com.tombad8900.mediaflow.scanner

/**
 * Chooses the next page the hidden WebView should open when a page carries a
 * player reference instead of playable media.
 *
 * A server page frequently holds one more layer: its own iframe to the host that
 * finally serves the file. Following those references is what makes a chain of
 * three pages reachable from one title, so the rule lives here, unit-tested,
 * instead of inside the WebView callback.
 */
internal object HopPlanner {

    /** How many pages the fallback may open after the title page before it gives up. */
    const val MAX_HOPS = 3

    fun nextHop(
        candidates: List<PlayerCandidate>,
        pageUrl: String,
        currentUrl: String?,
        isBlocked: (String) -> Boolean
    ): String? = candidates.firstOrNull { candidate ->
        candidate.kind == "player_page" &&
            candidate.url != pageUrl &&
            candidate.url != currentUrl &&
            !isBlocked(hostOf(candidate.url))
    }?.url
}
