package com.tombad8900.mediaflow.scanner

/**
 * Puts the references one page carries in the order they should be tried and
 * shown, and builds the server list of a title.
 *
 * Pure Kotlin with no Android and no network, so the order is unit-tested. Two
 * different orders matter:
 *
 * - the order the app *tries* pages in: a document the page loads in a frame is
 *   the closest thing to the player, so frames come first, then documents on the
 *   same host family as the site's own server links, then everything else;
 * - the order the app *shows* servers in: the site's own server list, primary
 *   server first, because that is the one that usually works.
 */
internal object CandidateRanker {

    /** How many server links one title may carry into an attempt run. */
    const val MAX_SERVERS = 12

    private const val FRAME_GROUP = 0
    private const val SERVER_FAMILY_GROUP = 1
    private const val OTHER_GROUP = 2

    /** True when both hosts are the same site family (`a.example` and `b.a.example`). */
    fun sameFamily(first: String, second: String): Boolean =
        sameSite(first, second) || sameSite(second, first)

    fun onServerHost(url: String, serverHosts: Set<String>): Boolean {
        val host = hostOf(url)
        if (host.isBlank()) return false
        return serverHosts.any { it.isNotBlank() && sameFamily(host, it) }
    }

    /** The order the player-page list is shown in: the site's servers first, in page order. */
    fun rankForList(candidates: List<PlayerCandidate>): List<PlayerCandidate> =
        candidates.sortedWith(compareBy { listGroup(it) })

    private fun listGroup(candidate: PlayerCandidate): Int = when (candidate.origin) {
        PlayerCandidate.ORIGIN_SERVER_LINK -> 0
        PlayerCandidate.ORIGIN_IFRAME -> 1
        PlayerCandidate.ORIGIN_DOM -> 2
        else -> 3
    }

    /** The order pages are tried in: frames, then the server links' own host family, then the rest. */
    fun rankForHop(candidates: List<PlayerCandidate>, serverHosts: Set<String>): List<PlayerCandidate> =
        candidates
            .filter { it.kind == RequestClassifier.KIND_PLAYER_PAGE }
            .sortedWith(compareBy { hopGroup(it, serverHosts) })

    private fun hopGroup(candidate: PlayerCandidate, serverHosts: Set<String>): Int = when {
        candidate.origin == PlayerCandidate.ORIGIN_IFRAME -> FRAME_GROUP
        onServerHost(candidate.url, serverHosts) -> SERVER_FAMILY_GROUP
        else -> OTHER_GROUP
    }

    /** Hosts named by the site's own server links, which define the family worth trying. */
    fun serverHosts(candidates: List<PlayerCandidate>): Set<String> =
        candidates
            .filter { it.kind == RequestClassifier.KIND_PLAYER_PAGE && it.origin == PlayerCandidate.ORIGIN_SERVER_LINK }
            .map { hostOf(it.url) }
            .filter { it.isNotBlank() }
            .toSet()

    /**
     * The real servers of one title, primary first.
     *
     * Order: the site's own server links in page order (the primary server is the
     * first one), then any frame the page loads, then documents captured on the
     * server links' host family. Hidden frames are dropped even when the network
     * saw them, because a zero-size frame is a tracker, not a server.
     */
    fun serverLinks(
        candidates: List<PlayerCandidate>,
        hidden: Set<String> = emptySet(),
        isBlocked: (String) -> Boolean = { false },
        max: Int = MAX_SERVERS
    ): List<String> {
        val playerPages = candidates.filter { it.kind == RequestClassifier.KIND_PLAYER_PAGE }
        val hosts = serverHosts(playerPages)
        val ordered = rankForList(playerPages).filter { candidate ->
            candidate.origin != PlayerCandidate.ORIGIN_NETWORK || onServerHost(candidate.url, hosts)
        }
        return ordered
            .map { it.url }
            .filter { it !in hidden }
            .filter { !isBlocked(hostOf(it)) }
            .distinct()
            .take(max)
    }
}
