package tv.lumo.android.core.data.repository

import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import tv.lumo.android.core.data.LumoResult
import tv.lumo.android.core.data.model.Channel
import tv.lumo.android.core.data.model.ContinueItem
import tv.lumo.android.core.data.model.VodItem
import tv.lumo.android.core.data.model.WatchProgress

/**
 * What the History tab of the television's library shows (S21-02): what helps to
 * pick something up again, not a journal.
 *
 * Nothing here is new to the contract. The titles in progress and the finished
 * films are both read from `GET /me/progress`, the channels from
 * `GET /me/recent-channels`. **There is no operation that erases any of it**, so
 * the prototype's « Effacer l'historique » has nothing to call and is not offered.
 */
interface WatchHistoryRepository {

    /** The account's recent channels, every source, most recent first. Cache-first. */
    fun recentChannels(): Flow<List<Channel>>

    /** Pulls the window of recent channels; its failure leaves the cache as it was. */
    suspend fun refreshRecentChannels(): LumoResult<Unit>

    /**
     * The titles in progress and the finished films of one source.
     *
     * Either read failing is a failure of the whole, as on the home screen
     * (S11-05): an outage is not "nothing watched".
     */
    suspend fun watched(sourceId: String): LumoResult<WatchedTitles>
}

data class WatchedTitles(
    /** Films and series one can carry on with. Titles gone from the catalogue are left out. */
    val inProgress: List<ContinueItem>,
    /** Films watched to the end, the last one first. */
    val finishedFilms: List<VodItem>,
)

internal class DefaultWatchHistoryRepository @Inject constructor(
    private val continueWatching: ContinueWatchingRepository,
    private val progress: ProgressRepository,
    private val vod: VodRepository,
    private val recent: RecentChannelRepository,
) : WatchHistoryRepository {

    override fun recentChannels(): Flow<List<Channel>> = recent.recent()

    override suspend fun refreshRecentChannels(): LumoResult<Unit> = recent.refresh()

    override suspend fun watched(sourceId: String): LumoResult<WatchedTitles> = coroutineScope {
        val started = async { continueWatching.all(sourceId) }
        val finished = async { finishedFilms(sourceId) }

        val inProgress = started.await()
        val films = finished.await()
        when {
            inProgress is LumoResult.Failure -> inProgress
            films is LumoResult.Failure -> films
            else -> LumoResult.Success(
                WatchedTitles(
                    // A gone title is the home rail's business: it is the one that
                    // offers to remove it (CW-28).
                    inProgress = (inProgress as LumoResult.Success).value
                        .filterNot { it is ContinueItem.Unavailable },
                    finishedFilms = (films as LumoResult.Success).value,
                ),
            )
        }
    }

    private suspend fun finishedFilms(sourceId: String): LumoResult<List<VodItem>> {
        val read = progress.finishedFilms(sourceId)
        if (read is LumoResult.Failure) return read
        val rows = (read as LumoResult.Success).value

        val lookup = vod.resolveFilms(sourceId, rows.map { it.filmId })
        // The cache answers a failed lookup; what it cannot answer is a failure,
        // never a shorter list passed off as the whole.
        lookup.failure?.let { failure ->
            val known = lookup.found.mapTo(HashSet()) { it.id }
            if (rows.any { it.filmId !in known }) return failure
        }
        return LumoResult.Success(finishedFilmsOf(rows, lookup.found, sourceId))
    }
}

/**
 * The finished films of [sourceId], **in the order of the rows** — the server's,
 * most recently watched first. A film the catalogue no longer has drops out.
 *
 * A film hidden from "Continue watching" stays: hiding a card says nothing about
 * having watched the film.
 */
internal fun finishedFilmsOf(
    rows: List<WatchProgress>,
    films: List<VodItem>,
    sourceId: String,
): List<VodItem> {
    val byId = films.associateBy { it.id }
    return rows
        .filter { it.sourceId == sourceId && it.finished }
        .distinctBy { it.filmId }
        .mapNotNull { byId[it.filmId] }
}
