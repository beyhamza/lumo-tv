package tv.lumo.android.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import tv.lumo.android.core.data.ActiveSourceState
import tv.lumo.android.core.data.LumoResult
import tv.lumo.android.core.data.OnAirTracker
import tv.lumo.android.core.data.map
import tv.lumo.android.core.data.model.ContinueItem
import tv.lumo.android.core.data.model.HOME_RAIL_SIZE
import tv.lumo.android.core.data.repository.ActiveSourceRepository
import tv.lumo.android.core.data.repository.CatalogueRepository
import tv.lumo.android.core.data.repository.ContinueWatchingRepository
import tv.lumo.android.core.data.repository.EpgRepository
import tv.lumo.android.core.data.repository.FavoriteRepository
import tv.lumo.android.core.data.repository.RecentChannelRepository
import tv.lumo.android.core.data.repository.SeriesRepository
import tv.lumo.android.core.data.repository.VodRepository
import tv.lumo.android.core.data.repository.WatchlistRepository

/**
 * The home screen of both applications (US-017, US-020).
 *
 * <h2>One view model, two surfaces, no rule of its own</h2>
 *
 * Everything that has a right and a wrong answer is a pure function somewhere a
 * test can reach it: which favourites and in what order (`aggregatedFavorites`),
 * which cards and in what order (`continueWatchingOf`), which sections and when to
 * say "nothing yet" ([HomeState]). What is left here is plumbing — follow the
 * active source, read three lists, put them in the state.
 *
 * <h2>Two of the three rails come out of Room, and one cannot</h2>
 *
 * Favourites and recent channels are cache-first, like every catalogue read: they
 * are on screen within a frame and offline. The progress list lives on the server
 * and nowhere else — the argument is on `ProgressRepository` — so "Continue" is a
 * request, arrives after the two others, and is absent offline. That asymmetry is
 * why the rails render as they arrive instead of waiting for each other.
 *
 * <h2>The source is followed, not read once</h2>
 *
 * `LiveViewModel`'s rule (US-018). Changing source from the shell leaves this
 * screen where it is and reloads it for the new one; nothing here navigates.
 *
 * <h2>What is on the Live cards, in one request (US-16, S9-03)</h2>
 *
 * The Live rail holds at most twelve channels of the active source, and their
 * guide is asked for **once for the rail**, through [OnAirTracker] — the same
 * one-request-per-page rule as the television's grid, and never a request per
 * card. What is on is recomputed against the clock each time the screen is
 * shown again ([onShown]), over the window held. A card with nothing draws
 * nothing. The way into the TV guide is S9-04's, and is not drawn here.
 *
 * <h2>The catalogue, on the television only (S18-05)</h2>
 *
 * Under the account's rails the television draws the first films and series of the
 * source, and fills its Live rail with channels that have something on. One request
 * each, plus one for the guide of those channels, **once per source and per
 * import** — a catalogue does not change because somebody came back from a player.
 * The phone does not ask ([onShown]) and pays for none of it.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val activeSource: ActiveSourceRepository,
    private val continueWatching: ContinueWatchingRepository,
    private val favorites: FavoriteRepository,
    private val recentChannels: RecentChannelRepository,
    private val watchlist: WatchlistRepository,
    private val channels: CatalogueRepository,
    private val vod: VodRepository,
    private val series: SeriesRepository,
    epg: EpgRepository,
    clock: Clock,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state

    private val guide = OnAirTracker(epg, clock, viewModelScope)

    /** The reload in flight, so that a second trigger replaces it instead of racing it. */
    private var loading: Job? = null

    /** The catalogue read in flight, and the source it last read in full. */
    private var catalogueLoading: Job? = null
    private var catalogueOf: String? = null

    init {
        observeCache()
        observeActiveSource()
        observeGuide()
    }

    /**
     * The Live rail's channels, followed as a list of ids: the rail changes when
     * a channel is played, and the guide is asked for the new id only.
     */
    private fun observeGuide() {
        viewModelScope.launch {
            _state.map { it.sourceId to it.liveChannelIds }
                .distinctUntilChanged()
                .collect { (sourceId, ids) ->
                    if (sourceId != null && ids.isNotEmpty()) guide.show(sourceId, ids)
                }
        }
        // A request of its own, after the rail's: a watched channel the source has
        // since dropped refuses a whole batch, and must not take these with it.
        viewModelScope.launch {
            _state.map { it.sourceId to it.candidateChannelIds }
                .distinctUntilChanged()
                .collect { (sourceId, ids) ->
                    if (sourceId != null && ids.isNotEmpty()) guide.show(sourceId, ids)
                }
        }
        viewModelScope.launch {
            guide.onAir.collect { onAir -> _state.update { it.copy(onAir = onAir) } }
        }
    }

    /**
     * The two Room reads. They carry the **account's** lists; the state filters
     * them by source on the way out, which is what makes a change of source
     * instant for these two rails.
     */
    private fun observeCache() {
        viewModelScope.launch {
            favorites.groups().collect { groups -> _state.update { it.copy(groups = groups) } }
        }
        viewModelScope.launch {
            favorites.favorites().collect { rows ->
                _state.update { it.copy(favorites = rows, favoritesLoaded = true) }
            }
        }
        viewModelScope.launch {
            recentChannels.recent().collect { channels ->
                _state.update { it.copy(recent = channels, recentLoaded = true) }
            }
        }
    }

    /**
     * Follows the active source for as long as the screen lives.
     *
     * Reduced to [HomeSource] first, so that the rails reload when the source or
     * its status changes and not when a sibling source is renamed.
     */
    private fun observeActiveSource() {
        viewModelScope.launch {
            activeSource.state
                .map { it.asHomeSource() }
                .distinctUntilChanged()
                .collectLatest { source ->
                    _state.update { it.showing(source) }
                    // Also on a status change of the same source: an import that
                    // just finished is exactly when films this device could not
                    // resolve a moment ago become cards.
                    if (source.step == HomeStep.Browsing) {
                        reload()
                        loadCatalogue(again = true)
                    }
                }
        }
    }

    /**
     * The screen has come (back) into view.
     *
     * Called by both surfaces at each `ON_START` — on launch, on return from a
     * player or another section, and when the application comes back from the
     * background, which is when another device's changes are worth picking up
     * (S11-05). Everything is refreshed in place: nothing on screen is cleared
     * while the answers are on their way. A home screen is the
     * one place where what is shown goes stale by *using the application*: the
     * film just watched has a new position, the channel just played is the most
     * recent one. Reloading on the way back in is what keeps "Continue" honest.
     *
     * The source list is asked again as well, for the reason the grids give:
     * resolved a while ago, its status may have moved. Still loading means the
     * repository is already asking.
     *
     * @param catalogue the surface draws the catalogue rails: the television (S18-05).
     */
    fun onShown(catalogue: Boolean = false) {
        if (catalogue) _state.update { it.copy(withCatalogue = true) }
        refreshSource()
        if (_state.value.step == HomeStep.Browsing && loading?.isActive != true) reload()
        // What was on when the screen was left may have ended: recomputed over
        // the window held, no request.
        guide.tick()
        loadCatalogue(again = false)
    }

    /**
     * Asks for the list of sources again.
     *
     * Also what "Try again" does when nothing could be fetched, and what the
     * screens call every few seconds **while a synchronisation is on display** —
     * from the composition, not from here, so that the polling stops with the
     * screen instead of keeping a radio awake behind a film.
     */
    fun refreshSource() {
        if (activeSource.state.value is ActiveSourceState.Loading) return
        viewModelScope.launch { activeSource.refresh() }
    }

    /**
     * "Remove from Continue watching" on [item] (S12-04, CW-10).
     *
     * Not optimistic: the card leaves when the server confirms, because a removal
     * that silently came back on the next launch is worse than one that took a
     * moment. Either way the rail is read again — after a refusal, so that what is
     * drawn is what the server holds (CW-26).
     */
    fun removeFromContinue(item: ContinueItem) {
        val sourceId = _state.value.sourceId ?: return
        viewModelScope.launch {
            _state.update { it.copy(removeFailed = false) }
            val result = continueWatching.hide(item)
            _state.update { it.afterRemoval(sourceId, item.key, result) }
            reload()
        }
    }

    /**
     * The catalogue rails of the source on screen, when this surface draws them.
     *
     * @param again also when they were already read: the source or its status changed.
     */
    private fun loadCatalogue(again: Boolean) {
        val shown = _state.value
        val sourceId = shown.sourceId ?: return
        if (!shown.withCatalogue || shown.step != HomeStep.Browsing) return
        if (!again && (catalogueLoading?.isActive == true || catalogueOf == sourceId)) return

        catalogueLoading?.cancel()
        catalogueOf = null
        catalogueLoading = viewModelScope.launch {
            var complete = true
            // Each rail as it arrives: none waits for the slowest.
            joinAll(
                launch {
                    val answer = channels.firstOf(sourceId, LIVE_CANDIDATES)
                    if (answer is LumoResult.Failure) complete = false
                    _state.update { it.withChannels(sourceId, answer) }
                },
                launch {
                    val answer = vod.firstOf(sourceId, CATALOGUE_PAGE_SIZE)
                    if (answer is LumoResult.Failure) complete = false
                    _state.update { it.withFilms(sourceId, answer) }
                },
                launch {
                    val answer = series.firstOf(sourceId, CATALOGUE_PAGE_SIZE)
                    if (answer is LumoResult.Failure) complete = false
                    _state.update { it.withSeries(sourceId, answer) }
                },
            )
            // A failure is asked again the next time the screen is shown.
            if (complete) catalogueOf = sourceId
            _state.update { if (it.sourceId == sourceId) it.copy(catalogueLoaded = true) else it }
        }
    }

    private fun reload() {
        val sourceId = _state.value.sourceId ?: return

        loading?.cancel()
        loading = viewModelScope.launch {
            // Fill the cache behind the two Room reads. Their result is not
            // reported: a failure leaves the rails exactly as the device last knew
            // them, which is the behaviour offline is supposed to have.
            launch { favorites.refresh() }
            launch { recentChannels.refresh() }

            // My list, for the television's rail (S18-05): one page, the rail's
            // size. Its own coroutine, so a slow list never holds "Continue" back.
            launch {
                val saved = watchlist.page(sourceId, size = HOME_RAIL_SIZE).map { it.items }
                _state.update { it.withWatchlist(sourceId, saved) }
            }

            val cards = continueWatching.all(sourceId)

            // The answer belongs to the source that asked, which may no longer be
            // the one on screen; a failure keeps the cards (S11-05).
            _state.update { it.withContinue(sourceId, cards) }
        }
    }
}
