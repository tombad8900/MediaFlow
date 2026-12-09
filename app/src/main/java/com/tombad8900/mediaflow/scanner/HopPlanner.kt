package com.tombad8900.mediaflow.scanner

/**
 * Chooses the next page the hidden WebView should open when a page carries a
 * player reference instead of playable media.
 *
 * A server page frequently holds one more layer: its own iframe to the host that
 * finally serves the file. Following those references is what makes a chain of
 * three pages reachable from one title, so the rule lives here, unit-tested,
 * instead of inside the WebView callback.
 *
 * The order comes from [CandidateRanker]: a frame the page loads first, then a
 * document on the same host family as the site's server links, then anything
 * else. Pages already tried are never opened twice.
 */
internal object HopPlanner {

    /** How many pages one attempt may open after the title page before it gives up. */
    const val MAX_HOPS = 3

    /** How many pages one server attempt may open before moving to the next server. */
    const val MAX_HOPS_PER_SERVER = 2

    fun nextHop(
        candidates: List<PlayerCandidate>,
        pageUrl: String,
        currentUrl: String?,
        serverHosts: Set<String> = emptySet(),
        visited: Set<String> = emptySet(),
        isBlocked: (String) -> Boolean = { false }
    ): String? = CandidateRanker.rankForHop(candidates, serverHosts).firstOrNull { candidate ->
        candidate.url != pageUrl &&
            candidate.url != currentUrl &&
            candidate.url !in visited &&
            !isBlocked(hostOf(candidate.url))
    }?.url
}
