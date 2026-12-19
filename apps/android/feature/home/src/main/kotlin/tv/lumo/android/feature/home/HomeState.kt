package tv.lumo.android.feature.home

import tv.lumo.android.core.data.ActiveSourceState
import tv.lumo.android.core.data.LumoResult
import tv.lumo.android.core.data.SourceNotice
import tv.lumo.android.core.data.aggregatedFavorites
import tv.lumo.android.core.data.channelsOfSource
import tv.lumo.android.core.data.model.Channel
import tv.lumo.android.core.data.model.ContinueItem
import tv.lumo.android.core.data.model.EpgProgramme
import tv.lumo.android.core.data.model.FavoriteChannel
import tv.lumo.android.core.data.model.FavoriteGroup
import tv.lumo.android.core.data.model.HOME_RAIL_SIZE
import tv.lumo.android.core.data.model.WatchlistEntry
import tv.lumo.android.core.data.notice

/**
 * Which of its faces the home screen is showing (US-017, design S8-E01 and S8-E02).
 *
 * <h2>[Unavailable] is kept apart from [NoSource], unlike on the catalogue grids</h2>
 *
 * `CatalogueSource` folds the two together and says why: a grid has nothing to
 * draw either way. The home screen is where somebody *lands*, and the two send
 * them to opposite places — one to a form, the other to "try again". Telling an
 * account that has three sources to add one, because the network was down at
 * launch, is the mistake `ActiveSourceState.Unavailable` exists to prevent.
 */
sealed interface HomeStep {

    /** The session or the list of sources is still being read. */
    data object Loading : HomeStep

    /** The account has no source. The way forward is adding one. */
    data object NoSource : HomeStep

    /** Several sources and none chosen on this device. The shell is asking (US-018). */
    data object NeedsChoice : HomeStep

    /** Nothing could be fetched and this device holds no choice. Worth retrying. */
    data object Unavailable : HomeStep

    /** A source is being browsed: rails, or the invitation to explore. */
    data object Browsing : HomeStep
}

/**
 * What the home screen makes of [ActiveSourceState], reduced to what it reads.
 *
 * Narrow on purpose, for the reason `CatalogueSource` gives: `Selected` carries a
 * whole `Source` and the whole list, and those change for reasons this screen does
 * not care about — a sync date, a counter, a sibling renamed. Reducing to a step, an
 * identifier and a notice is what lets `distinctUntilChanged` keep three rails from
 * reloading because another source finished importing.
 */
data class HomeSource(
    val step: HomeStep,
    val sourceId: String? = null,
    /**
     * What is said about the source above the rails, or nothing.
     *
     * `SourceNotice` lives in `core:data` since the catalogue grids say the same
     * thing about the same source (US-024, lot C4) — it used to be a type of this
     * module. A notice and not a step: a source that is refreshing, or whose last
     * attempt failed, keeps its rails.
     */
    val notice: SourceNotice? = null,
)

/**
 * <h2>A choice without a list is browsable, and says the server was not reached</h2>
 *
 * `Selected` with a null `Source` is a device that knows which source it browses
 * and could not reach the server. Favourites and recent channels are in Room, so
 * there are rails to draw; there is no status to report about the source — an
 * unreachable server proves nothing about it (US-018) — so what the notice says
 * is about the server: what is on screen may be out of date, try again or change
 * source (US-024, "Indisponibilité et hors ligne"). `core:data` decides that, for
 * the three grids and this screen alike.
 */
fun ActiveSourceState.asHomeSource(): HomeSource = when (this) {
    ActiveSourceState.Loading -> HomeSource(HomeStep.Loading)
    ActiveSourceState.None -> HomeSource(HomeStep.NoSource)
    ActiveSourceState.Unavailable -> HomeSource(HomeStep.Unavailable)
    is ActiveSourceState.NeedsChoice -> HomeSource(HomeStep.NeedsChoice)
    is ActiveSourceState.Selected -> HomeSource(
        step = HomeStep.Browsing,
        sourceId = sourceId,
        notice = notice(),
    )
}

/**
 * One rail of the home screen.
 *
 * A sealed type rather than three nullable lists, so that "which sections, in
 * which order" is a value a test can read — and so that a screen cannot render a
 * title over an empty row: a section with nothing in it is not in the list at all.
 */
sealed interface HomeSection {

    /** Films and episodes in progress, one card per series. Press to resume. */
    data class Continue(val items: List<ContinueItem>) : HomeSection

    /**
     * The favourites of the active source, each channel once.
     *
     * Always comes with a "See all" action: the rail is capped, and the library is
     * where the groups and their organisation live (US-020).
     */
    data class Favorites(val channels: List<FavoriteChannel>) : HomeSection {

        /**
         * The channels a favourite whose channel this device could not resolve is
         * drawn as: its ids, named [unavailable] (S11-05). Kept in the rail, never
         * dropped; pressing it leads to the library, where it can be removed.
         */
        fun railChannels(unavailable: String): List<Channel> =
            channels.map { if (it.resolved) it.channel else it.channel.copy(name = unavailable) }

        /** The channel ids of the favourites [railChannels] names "unavailable". */
        val unresolvedIds: Set<String>
            get() = channels.filterNot { it.resolved }.mapTo(HashSet()) { it.channel.id }
    }

    /**
     * The films and series saved to My list (US-022), for the source on screen:
     * the television's way to the list since it left the rail (S18-05). Comes with
     * "See all", the list's own screen. The phone keeps My list in its library and
     * draws no such rail.
     */
    data class Watchlist(val entries: List<WatchlistEntry>) : HomeSection

    /** Recently watched channels. Comes with "All channels", the way into the catalogue. */
    data class Live(val channels: List<Channel>) : HomeSection

    /**
     * The two explicit ways into Direct — *Toutes les chaînes* and *Guide TV* —
     * drawn when the Live rail has no card to carry them (S9-04-04).
     *
     * A section of its own rather than an empty [Live]: it holds no channel and
     * no card, so it must not be counted when the screen decides whether an
     * account has anything to show ([HomeState.blank]).
     */
    data object LiveEntries : HomeSection
}

/**
 * Everything the two home screens draw (US-017).
 *
 * The account's lists are kept whole — [groups], [favorites], [recent] — and
 * everything drawn reads them through the active source. That is what makes a
 * change of source instant here, the argument `FavoritesState` already makes.
 */
data class HomeState(
    val step: HomeStep = HomeStep.Loading,
    val sourceId: String? = null,
    val notice: SourceNotice? = null,
    /** Already scoped to [sourceId], merged, ordered and capped by `core:data`. */
    val continueWatching: List<ContinueItem> = emptyList(),
    val groups: List<FavoriteGroup> = emptyList(),
    val favorites: List<FavoriteChannel> = emptyList(),
    val recent: List<Channel> = emptyList(),
    /** The first page of My list for [sourceId] (S18-05). Kept on a failed read. */
    val watchlist: List<WatchlistEntry> = emptyList(),
    /**
     * Whether each of the three reads has answered at least once for [sourceId].
     *
     * Three flags and not one, because they settle at different speeds: the two
     * Room reads answer within a frame, the progress list is a request. What they
     * guard is [blank] — "nothing to show" may only be said once all three have
     * had their say, or a new account sees the invitation to explore flash before
     * its rails arrive.
     */
    val continueLoaded: Boolean = false,
    /**
     * The last read of the progress list failed (S11-05). What [continueWatching]
     * holds is the previous answer — possibly nothing — and the screen says it may
     * be out of date. Never an empty rail for an outage.
     */
    val continueFailed: Boolean = false,
    /**
     * The last "Remove from Continue watching" was not confirmed by the server
     * (CW-26). The card is still there, and the screen says the removal did not go
     * through rather than leaving somebody to wonder.
     */
    val removeFailed: Boolean = false,
    val favoritesLoaded: Boolean = false,
    val recentLoaded: Boolean = false,
    /** My list has answered for [sourceId], or failed to: either way, it has had its say. */
    val watchlistLoaded: Boolean = false,
    /**
     * The programme on air per channel id of the Live rail (US-16, S9-03), from
     * one request for the rail. Absent for a channel with nothing on, and the
     * card then draws no line for it — no placeholder, no "unavailable".
     */
    val onAir: Map<String, EpgProgramme> = emptyMap(),
) {

    /**
     * The rails, in the order of the TV prototype — **Continue, My list,
     * Favourites, Live** (S18-05; the first layout, validated on 19 September
     * 2026, had no My list) — and only those with something in them.
     *
     * No title over an empty row and no reserved space: a heading over nothing on
     * a first visit is a promise about a feature nobody has used yet.
     */
    val sections: List<HomeSection>
        get() = buildList {
            if (step != HomeStep.Browsing) return@buildList

            if (continueWatching.isNotEmpty()) add(HomeSection.Continue(continueWatching))

            val saved = watchlist.filter { it.sourceId == sourceId }.take(HOME_RAIL_SIZE)
            if (saved.isNotEmpty()) add(HomeSection.Watchlist(saved))

            val starred = aggregatedFavorites(groups, favorites, sourceId).take(HOME_RAIL_SIZE)
            if (starred.isNotEmpty()) add(HomeSection.Favorites(starred))

            val watched = recent.channelsOfSource(sourceId).take(HOME_RAIL_SIZE)
            if (watched.isNotEmpty()) {
                add(HomeSection.Live(watched))
            } else if (settled) {
                // The two explicit ways into Direct do not depend on the rail
                // (S9-04-04): a fresh account, or one with favourites and nothing
                // watched, still gets *Toutes les chaînes* and *Guide TV*. Only
                // once the reads have settled, so a first frame does not offer
                // doors over a spinner.
                add(HomeSection.LiveEntries)
            }
        }

    /** The channel ids of the Live rail, in rail order — what the guide is asked for. */
    val liveChannelIds: List<String>
        get() = sections.filterIsInstance<HomeSection.Live>().firstOrNull()
            ?.channels?.map { it.id }.orEmpty()

    /** Every read has answered for the source on screen. */
    val settled: Boolean
        get() = continueLoaded && favoritesLoaded && recentLoaded && watchlistLoaded

    /**
     * A source, and nothing in any of the three sections.
     *
     * What replaces the rails is an invitation to explore with the three
     * catalogues one press away — never three empty rows (US-017) — and the two
     * explicit ways into Direct, which [sections] carries as [HomeSection.LiveEntries]
     * and the blank screen draws with the invitation (S9-04-04). False until
     * [settled], so the invitation is a conclusion and not a first frame.
     */
    val blank: Boolean
        get() = step == HomeStep.Browsing && settled && !continueFailed &&
            sections.all { it is HomeSection.LiveEntries }

    /**
     * The progress list's answer for [asked], put on screen (S11-05).
     *
     * A success replaces the cards. A failure **keeps** them and says so: the
     * rail used to be emptied by any outage, and "nothing in progress" is a claim
     * an unreachable server cannot support. An answer for a source no longer on
     * screen changes nothing.
     */
    fun withContinue(asked: String, result: LumoResult<List<ContinueItem>>): HomeState =
        if (asked != sourceId) {
            this
        } else {
            when (result) {
                is LumoResult.Success ->
                    copy(continueWatching = result.value, continueLoaded = true, continueFailed = false)
                is LumoResult.Failure -> copy(continueLoaded = true, continueFailed = true)
            }
        }

    /**
     * My list's answer for [asked] (S18-05). A success replaces the rail; a
     * failure keeps what was there — an outage is not an empty list — and counts
     * as an answer, so that the screen can still conclude. An answer for a source
     * no longer on screen changes nothing.
     */
    fun withWatchlist(asked: String, result: LumoResult<List<WatchlistEntry>>): HomeState =
        if (asked != sourceId) {
            this
        } else {
            when (result) {
                is LumoResult.Success -> copy(watchlist = result.value, watchlistLoaded = true)
                is LumoResult.Failure -> copy(watchlistLoaded = true)
            }
        }

    /**
     * The server's answer to removing the card [key] for [asked] (S12-04).
     *
     * Confirmed: the card goes now, before the re-read that follows confirms it —
     * a re-read that fails must not bring it back. Not confirmed: the card stays and
     * [removeFailed] says so (CW-26). An answer for another source changes nothing.
     */
    fun afterRemoval(asked: String, key: String, result: LumoResult<Unit>): HomeState =
        if (asked != sourceId) {
            this
        } else {
            when (result) {
                is LumoResult.Success ->
                    copy(continueWatching = continueWatching.filterNot { it.key == key }, removeFailed = false)
                is LumoResult.Failure -> copy(removeFailed = true)
            }
        }

    /** Still waiting for the first answers, with nothing to draw in the meantime. */
    val waiting: Boolean
        get() = step == HomeStep.Browsing && !settled && sections.isEmpty()

    /**
     * This screen, pointed at [source] (US-018).
     *
     * The same source keeps its rails: a status moving from importing to ready
     * must not blank the screen while the reload it triggers is in flight. Another
     * source drops the two rails that were scoped to the old one — the progress
     * cards and My list — and waits for the new one's; the account's lists stay, because they
     * are filtered on the way out and were never the old source's alone.
     */
    fun showing(source: HomeSource): HomeState =
        if (source.sourceId == sourceId) {
            copy(step = source.step, notice = source.notice)
        } else {
            copy(
                step = source.step,
                sourceId = source.sourceId,
                notice = source.notice,
                continueWatching = emptyList(),
                continueLoaded = false,
                continueFailed = false,
                removeFailed = false,
                watchlist = emptyList(),
                watchlistLoaded = false,
                // The old source's guide under the new source's cards would be
                // the GD-03 failure; the tracker answers again for the new one.
                onAir = emptyMap(),
            )
        }
}
