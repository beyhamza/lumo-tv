package tv.lumo.androidtv.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import tv.lumo.android.core.designsystem.component.LumoTvGridContentStart
import tv.lumo.android.core.designsystem.component.LumoTvTab
import tv.lumo.android.core.designsystem.component.LumoTvTabRow
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.tv.TvTopLevelBackHandler
import tv.lumo.android.core.designsystem.tv.tvOverscanEdges
import tv.lumo.android.feature.favorites.FavoritesTvDestination
import tv.lumo.android.feature.favorites.FavoritesTvScreen
import tv.lumo.android.feature.favorites.FavoritesViewModel
import tv.lumo.android.feature.history.HistoryActions
import tv.lumo.android.feature.history.HistoryTvScreen
import tv.lumo.android.feature.watchlist.WatchlistTvScreen
import tv.lumo.android.feature.watchlist.WatchlistViewModel
import tv.lumo.android.feature.watchlist.navigation.WatchlistActions
import tv.lumo.androidtv.R

/** The tabs of the television's library, in the prototype's order. */
enum class LibraryTab {
    List,
    Favorites,
    History,
    ;

    companion object {
        /** Null for a name this version does not know. */
        fun fromStored(name: String?): LibraryTab? = entries.firstOrNull { it.name == name }
    }
}

/** On the library's entry: the tab the home screen's "See all" asked for. One-shot. */
internal const val KEY_REQUESTED_TAB = "requestedLibraryTab"

/**
 * « Ma bibliothèque » (S21-02, prototype `tv/lib.js`): three tabs rather than three
 * entries of the rail — everything somebody keeps is in one place.
 *
 * It lives in the application because its tabs are three features, and a feature
 * never depends on another: the phone's Library is assembled the same way.
 */
internal fun NavGraphBuilder.libraryTvScreen(
    onPlayChannel: (channelId: String, name: String?) -> Unit,
    onOpenLive: () -> Unit,
    onOpenFilm: (filmId: String) -> Unit,
    onOpenSeries: (seriesId: String) -> Unit,
    onOpenFilms: () -> Unit,
    onOpenSeriesCatalogue: () -> Unit,
) {
    composable(route = FavoritesTvDestination.route) { entry ->
        // First, so that a panel's own BACK ranks above it (S18-06).
        TvTopLevelBackHandler()
        val handle = entry.savedStateHandle
        val requested by handle.getStateFlow<String?>(KEY_REQUESTED_TAB, null).collectAsState()

        LibraryTvScreen(
            requested = LibraryTab.fromStored(requested),
            onRequestHandled = { handle.remove<String>(KEY_REQUESTED_TAB) },
            list = { focusOnArrival, _ ->
                WatchlistTvScreen(
                    actions = WatchlistActions(onOpenFilm, onOpenSeries, onOpenFilms, onOpenSeriesCatalogue),
                    focusOnArrival = focusOnArrival,
                )
            },
            favorites = { focusOnArrival, tabs ->
                FavoritesTvScreen(
                    onPlay = onPlayChannel,
                    onOpenLive = onOpenLive,
                    focusOnArrival = focusOnArrival,
                    upTarget = tabs,
                )
            },
            history = { focusOnArrival, _ ->
                HistoryTvScreen(
                    actions = HistoryActions(onOpenFilm, onOpenSeries, onPlayChannel),
                    focusOnArrival = focusOnArrival,
                )
            },
        )
    }
}

private typealias TabContent = @Composable (focusOnArrival: Boolean, tabs: FocusRequester) -> Unit

@Composable
private fun LibraryTvScreen(
    requested: LibraryTab?,
    onRequestHandled: () -> Unit,
    list: TabContent,
    favorites: TabContent,
    history: TabContent,
    // The tabs' own view models, for the counts beside their labels.
    watchlistViewModel: WatchlistViewModel = hiltViewModel(),
    favoritesViewModel: FavoritesViewModel = hiltViewModel(),
) {
    var stored by rememberSaveable { mutableStateOf(LibraryTab.List) }
    // `OK` on a tab, since this screen came up: the focus then stays on the tabs.
    // Not saved: back from a sheet, the content takes it again.
    var chosenHere by remember { mutableStateOf(false) }
    val tabFocus = remember { FocusRequester() }
    val saved = rememberSaveableStateHolder()

    // Read at once, before the effect below stores it: the previous tab must not
    // be drawn for a frame, and take the focus.
    val tab = requested ?: stored
    LaunchedEffect(requested) {
        if (requested == null) return@LaunchedEffect
        stored = requested
        chosenHere = false
        onRequestHandled()
    }

    val watchlist by watchlistViewModel.state.collectAsStateWithLifecycle()
    val channels by favoritesViewModel.state.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LumoColors.Ink)
            // Neither the leading edge, the rail's, nor the end one: the tabs' content
            // draws the prototype's own.
            .tvOverscanEdges(top = true),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LumoTvTabRow(
                tabs = listOf(
                    LumoTvTab(stringResource(R.string.app_tv_library_list), watchlist.total?.toInt()),
                    LumoTvTab(
                        stringResource(R.string.app_tv_library_favorites),
                        channels.aggregated.size.takeUnless { channels.loading },
                    ),
                    LumoTvTab(stringResource(R.string.app_tv_library_history)),
                ),
                selectedIndex = tab.ordinal,
                onSelect = {
                    chosenHere = true
                    stored = LibraryTab.entries[it]
                },
                selectedFocus = tabFocus,
                modifier = Modifier.padding(start = LumoTvGridContentStart),
            )
            Spacer(Modifier.height(TABS_GAP))
            saved.SaveableStateProvider(tab.name) {
                when (tab) {
                    LibraryTab.List -> list(!chosenHere, tabFocus)
                    LibraryTab.Favorites -> favorites(!chosenHere, tabFocus)
                    LibraryTab.History -> history(!chosenHere, tabFocus)
                }
            }
        }
    }
}

/** `.lib-bar` at 144 px, under tabs that end at 114. */
private val TABS_GAP = 15.dp
