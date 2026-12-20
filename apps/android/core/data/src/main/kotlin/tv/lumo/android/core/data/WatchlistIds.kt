package tv.lumo.android.core.data

import tv.lumo.android.core.data.model.WatchlistType
import tv.lumo.android.core.data.repository.WatchlistRepository

/**
 * The content ids of [sourceId]'s list of [type], for a grid's ✓ (S20-01).
 *
 * The contract has no membership lookup for many items at once, so this walks the
 * list at the largest page the server accepts. A list is counted in tens, rarely
 * in hundreds: a handful of calls. [maxPages] keeps a runaway list from turning
 * into hundreds of them; past it, the cards beyond simply carry no ✓.
 *
 * An item that is no longer available has no content id and is left out: there
 * is no card for it in the grid.
 */
suspend fun WatchlistRepository.contentIds(
    sourceId: String,
    type: WatchlistType,
    maxPages: Int = WATCHLIST_ID_PAGES,
): LumoResult<Set<String>> {
    val ids = mutableSetOf<String>()
    var page = 0
    while (page < maxPages) {
        val slice = when (val read = page(sourceId, type, page, WatchlistRepository.MAX_PAGE_SIZE)) {
            is LumoResult.Failure -> return read
            is LumoResult.Success -> read.value
        }
        slice.items.mapNotNullTo(ids) { it.contentId }
        if (!slice.hasMore) break
        page++
    }
    return LumoResult.Success(ids)
}

/** Ten pages of 200: two thousand titles in one list is already past any real use. */
const val WATCHLIST_ID_PAGES = 10

/**
 * [this] with [contentId] added or removed as [toggle] last learnt; unchanged
 * while the membership is unknown.
 */
fun Set<String>.withMembership(contentId: String, toggle: WatchlistToggleState): Set<String> =
    when (toggle.membership) {
        WatchlistMembership.Unknown -> this
        WatchlistMembership.Out -> this - contentId
        is WatchlistMembership.In -> this + contentId
    }
