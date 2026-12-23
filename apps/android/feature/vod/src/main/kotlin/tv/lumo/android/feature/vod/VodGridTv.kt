package tv.lumo.android.feature.vod

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import kotlinx.coroutines.delay
import tv.lumo.android.core.data.EmptyGrid
import tv.lumo.android.core.data.R as DataR
import tv.lumo.android.core.data.emptyGridOf
import tv.lumo.android.core.data.model.Category
import tv.lumo.android.core.data.model.DataOrigin
import tv.lumo.android.core.data.model.ResumableFilm
import tv.lumo.android.core.data.model.VodItem
import tv.lumo.android.core.data.wording
import tv.lumo.android.core.designsystem.R as DesignR
import tv.lumo.android.core.designsystem.component.LumoTvGridContentEnd
import tv.lumo.android.core.designsystem.component.LumoTvGridContentStart
import tv.lumo.android.core.designsystem.component.LumoTvGridHeader
import tv.lumo.android.core.designsystem.component.LumoTvGridInfo
import tv.lumo.android.core.designsystem.component.LumoTvGridMenu
import tv.lumo.android.core.designsystem.component.LumoTvGridPoster
import tv.lumo.android.core.designsystem.component.LumoTvPanelFocus
import tv.lumo.android.core.designsystem.component.LumoTvPanelItem
import tv.lumo.android.core.designsystem.component.LumoTvPosterGridLayout
import tv.lumo.android.core.designsystem.component.lumoTvGridScrollTarget
import tv.lumo.android.core.designsystem.component.LumoTvSidePanel
import tv.lumo.android.core.designsystem.component.LumoTvSourceNotice
import tv.lumo.android.core.designsystem.component.LumoTvStateMessage
import tv.lumo.android.core.designsystem.tv.tvKeyHints
import tv.lumo.android.core.designsystem.tv.tvMenuHint
import tv.lumo.android.core.designsystem.tv.tvOkHint

/**
 * The films grid of the television (S20-01, prototype `tv/vod.js` `gridScreen`).
 *
 * Seven posters a row; the focused row stays second, the one before it visible
 * above. The header carries the title, the category pill and the count; the
 * line under it the title and facts of the poster under the focus. ▲ from the
 * first row reaches the pill, ▼ from the pill the poster that had the focus.
 *
 * **One filter, the category.** The prototype's genre is the source's category
 * here (the contract has no genre), and its sort is not drawn: there is no sort
 * in the contract (S20-00, US-029). The filter survives leaving the screen and
 * coming back, as the destination keeps its state.
 *
 * ✓ in the corner for a film of My list, a bar for one started. « Vu » waits for
 * S20-02: a finished film is not in the list of started ones this screen reads.
 */
@Composable
internal fun VodGridTv(
    state: VodState,
    films: LazyPagingItems<VodItem>,
    viewModel: VodViewModel,
    onOpenSources: () -> Unit,
    onOpenFilm: (String) -> Unit,
    returnedFilmId: String?,
    onReturnHandled: () -> Unit,
) {
    val focusTarget = remember { FocusRequester() }
    val filterFocus = remember { FocusRequester() }
    val gridState = rememberLazyGridState()
    var focusIndex by remember { mutableIntStateOf(0) }
    var focused by remember { mutableStateOf<VodItem?>(null) }
    var filterOpen by remember { mutableStateOf(false) }
    var menuFilm by remember { mutableStateOf<VodItem?>(null) }
    // Where the focus goes back to when a panel closes: the poster, or the pill.
    var refocusOwed by remember { mutableStateOf(false) }
    // The poster that holds the focus, and the one a return from a sheet owes it to.
    var focusedIndex by remember { mutableStateOf<Int?>(null) }
    var returnFocus by remember { mutableStateOf<Int?>(null) }
    val watchlist by viewModel.gridWatchlistState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.onGridShown() }

    LaunchedEffect(returnedFilmId, films.itemCount) {
        val target = returnedFilmId ?: return@LaunchedEffect
        val index = films.itemSnapshotList.items.indexOfFirst { it.id == target }
        if (index < 0) return@LaunchedEffect
        focusIndex = index
        returnFocus = index
        gridState.scrollToItem(lumoTvGridScrollTarget(index))
        onReturnHandled()
    }

    // The poster a return points at is not placed yet when the index changes, and
    // the first poster takes the focus meanwhile: ask again until the right one
    // really holds it.
    LaunchedEffect(returnFocus) {
        val wanted = returnFocus ?: return@LaunchedEffect
        repeat(REFOCUS_TRIES) {
            delay(REFOCUS_RETRY_MILLIS)
            if (focusedIndex == wanted) {
                returnFocus = null
                return@LaunchedEffect
            }
            focusIndex = wanted
            runCatching { focusTarget.requestFocus() }
        }
        returnFocus = null
    }

    LaunchedEffect(focusIndex, films.itemCount) {
        if (films.itemCount == 0) return@LaunchedEffect
        runCatching { focusTarget.requestFocus() }
    }

    LaunchedEffect(refocusOwed, filterOpen, menuFilm) {
        if (!refocusOwed || filterOpen || menuFilm != null) return@LaunchedEffect
        repeat(REFOCUS_TRIES) {
            if (runCatching { focusTarget.requestFocus() }.getOrDefault(false)) {
                refocusOwed = false
                return@LaunchedEffect
            }
            delay(REFOCUS_RETRY_MILLIS)
        }
        refocusOwed = false
    }

    val categoryName = remember(state.categories) { state.categories.associate { it.id to it.name } }
    val progress = remember(state.continueWatching) { filmProgress(state.continueWatching) }

    Box(modifier = Modifier.fillMaxSize()) {
        // No `canFocus = false` behind a panel: the element that held the focus
        // would lose it and hand it to a poster before the panel could take it.
        // The panel takes the focus itself and keeps ◀ ▶.
        Column(modifier = Modifier.fillMaxSize()) {
            LumoTvGridHeader(
                title = stringResource(R.string.feature_vod_title),
                filterLabel = filterLabel(state),
                countLabel = films.itemCount.takeIf { it > 0 }?.let {
                    pluralStringResource(R.plurals.feature_vod_tv_count, it, it)
                },
                onFilter = { filterOpen = true },
                filterFocusRequester = filterFocus,
                // `.vg-head` keeps 160 px clear on the right for the clock.
                modifier = Modifier
                    .padding(start = LumoTvGridContentStart, end = LumoTvGridContentEnd + CLOCK_ROOM)
                    .focusProperties { down = focusTarget },
                trailing = { HeaderStatus(state = state, onOpenSources = onOpenSources, viewModel = viewModel) },
            )
            Spacer(Modifier.height(19.dp))
            LumoTvGridInfo(
                title = focused?.name,
                meta = focused?.let { film ->
                    factsLine(film.year, durationLabel(film.durationSeconds), film.categoryId?.let(categoryName::get), film.rating)
                },
                modifier = Modifier.padding(start = LumoTvGridContentStart, end = LumoTvGridContentEnd),
            )
            Spacer(Modifier.height(5.dp))

            when {
                emptyGridOf(films.itemCount, state.refreshing, state.refreshFailed) == EmptyGrid.Unavailable ->
                    LumoTvStateMessage(
                        title = stringResource(DataR.string.core_data_catalogue_unavailable_title),
                        body = stringResource(DataR.string.core_data_catalogue_unavailable_body),
                        actionLabel = stringResource(DataR.string.core_data_catalogue_retry),
                        onAction = viewModel::refresh,
                    )

                films.itemCount == 0 && state.refreshing -> LumoTvStateMessage(
                    busy = true,
                    title = stringResource(R.string.feature_vod_loading_title),
                    body = loadingBody(state.loadProgress),
                )

                films.itemCount == 0 -> LumoTvStateMessage(
                    title = stringResource(R.string.feature_vod_empty_title),
                    body = stringResource(R.string.feature_vod_empty_body),
                )

                else -> PosterGrid(
                    films = films,
                    gridState = gridState,
                    focusIndex = focusIndex,
                    focusTarget = focusTarget,
                    watchlistIds = state.watchlistIds,
                    progress = progress,
                    onFocused = { index, film ->
                        focusedIndex = index
                        focusIndex = index
                        focused = film
                    },
                    onOpen = onOpenFilm,
                    onMenu = { film ->
                        viewModel.onFilmMenuOpened(film.id)
                        menuFilm = film
                    },
                )
            }
        }

        if (filterOpen) {
            BackHandler {
                filterOpen = false
                refocusOwed = true
            }
            FilterPanel(
                state = state,
                total = films.itemCount,
                onPick = { pick ->
                    filterOpen = false
                    when (pick) {
                        FilterPick.All -> viewModel.onCategorySelected(null)
                        FilterPick.Resume -> viewModel.onResumeSelected()
                        is FilterPick.Category -> viewModel.onCategorySelected(pick.id)
                    }
                    focusIndex = 0
                    focused = null
                    refocusOwed = true
                },
            )
        }

        menuFilm?.let { film ->
            BackHandler {
                menuFilm = null
                refocusOwed = true
            }
            LumoTvGridMenu(
                kicker = film.name,
                openLabel = stringResource(R.string.feature_vod_tv_menu_open),
                onOpen = {
                    menuFilm = null
                    onOpenFilm(film.id)
                },
                watchlist = watchlist.asButtonState(),
                onToggleWatchlist = viewModel::onGridWatchlistToggle,
                onRetryWatchlist = viewModel::onGridWatchlistRetry,
            )
        }
    }
}

@Composable
private fun PosterGrid(
    films: LazyPagingItems<VodItem>,
    gridState: LazyGridState,
    focusIndex: Int,
    focusTarget: FocusRequester,
    watchlistIds: Set<String>,
    progress: Map<String, Float>,
    onFocused: (Int, VodItem) -> Unit,
    onOpen: (String) -> Unit,
    onMenu: (VodItem) -> Unit,
) {
    val seenLabel = stringResource(DesignR.string.lumo_tv_grid_seen)
    // On each poster, the focus target: a container would speak for its children.
    val hints = listOf(
        tvOkHint(stringResource(DesignR.string.lumo_tv_hint_details)),
        tvMenuHint(stringResource(DesignR.string.lumo_tv_hint_options)),
    )
    LumoTvPosterGridLayout(
        count = films.itemCount,
        key = films.itemKey { it.id },
        state = gridState,
    ) { index ->
        val film = films[index]
        LumoTvGridPoster(
            posterUrl = film?.posterUrl,
            title = film?.name,
            inList = film != null && film.id in watchlistIds,
            progress = film?.let { progress[it.id] },
            seen = false,
            seenLabel = seenLabel,
            onClick = { film?.let { onOpen(it.id) } },
            onMenu = film?.let { { onMenu(it) } },
            onFocused = { film?.let { onFocused(index, it) } },
            modifier = (if (index == focusIndex) Modifier.focusRequester(focusTarget) else Modifier)
                .tvKeyHints(hints),
        )
    }
}

/** The header's status, after the pill: offline, the download, the source's notice. */
@Composable
private fun HeaderStatus(state: VodState, onOpenSources: () -> Unit, viewModel: VodViewModel) {
    if (state.origin == DataOrigin.Cache && !state.refreshing) {
        androidx.tv.material3.Text(
            text = stringResource(R.string.feature_vod_offline),
            style = androidx.tv.material3.MaterialTheme.typography.labelLarge,
            color = tv.lumo.android.core.designsystem.theme.LumoColors.OnDarkMuted,
        )
    }
    state.loadProgress?.takeIf { it.total > 0 }?.let { p ->
        androidx.tv.material3.Text(
            text = stringResource(R.string.feature_vod_loading_count, p.loaded, p.total),
            style = androidx.tv.material3.MaterialTheme.typography.labelLarge,
            color = tv.lumo.android.core.designsystem.theme.LumoColors.OnDarkMuted,
        )
    }
    state.notice?.let { notice ->
        val wording = notice.wording()
        LumoTvSourceNotice(
            title = stringResource(wording.title),
            message = stringResource(wording.message),
            hint = wording.hint?.let { stringResource(it) },
            isError = wording.failed,
            actionLabel = stringResource(wording.action).takeIf { wording.actionable },
            onAction = onOpenSources,
            retryLabel = wording.retry?.let { stringResource(it) },
            onRetry = viewModel::refreshSource,
            compact = true,
        )
    }
}

internal sealed interface FilterPick {
    data object All : FilterPick
    data object Resume : FilterPick
    data class Category(val id: String) : FilterPick
}

/** The prototype's « Genre » panel: everything, the started films, then each category. */
@Composable
private fun FilterPanel(state: VodState, total: Int, onPick: (FilterPick) -> Unit) {
    val selected = remember { FocusRequester() }
    var landed by remember { mutableStateOf(false) }
    LumoTvPanelFocus(selected) { landed }
    val options = filterOptions(state.categories, state.continueWatching.size)
    val current = when (val f = state.filter) {
        VodFilter.All -> FilterPick.All
        VodFilter.Resume -> FilterPick.Resume
        is VodFilter.Category -> FilterPick.Category(f.id)
    }
    LumoTvSidePanel(
        kicker = stringResource(R.string.feature_vod_title),
        title = stringResource(R.string.feature_vod_tv_filter_title),
    ) {
        // A plain scrolling column, not a lazy one: requesting the focus inside a
        // lazy list handed it back to the last poster through the shell's
        // focus restorer. A source's categories are counted in tens.
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            options.forEach { option ->
                val isCurrent = option.pick == current
                LumoTvPanelItem(
                    icon = if (isCurrent) "✓" else "",
                    label = when (option.pick) {
                        FilterPick.All -> stringResource(R.string.feature_vod_tv_all_categories)
                        FilterPick.Resume -> stringResource(R.string.feature_vod_continue_watching)
                        is FilterPick.Category -> option.label.orEmpty()
                    },
                    sub = (if (option.pick == FilterPick.All && current == FilterPick.All) total else option.count)
                        ?.takeIf { it > 0 }?.let { "%,d".format(it) },
                    onClick = { onPick(option.pick) },
                    focusRequester = if (isCurrent) selected else null,
                    onFocusChange = { if (it && isCurrent) landed = true },
                )
            }
        }
    }
}

internal data class FilterOption(val pick: FilterPick, val label: String?, val count: Int?) {
    val key: String = when (pick) {
        FilterPick.All -> "all"
        FilterPick.Resume -> "resume"
        is FilterPick.Category -> "c:${pick.id}"
    }
}

/** All first; the started films second, only when there are some; then the categories. */
internal fun filterOptions(categories: List<Category>, resumable: Int): List<FilterOption> = buildList {
    add(FilterOption(FilterPick.All, null, null))
    if (resumable > 0) add(FilterOption(FilterPick.Resume, null, resumable))
    categories.forEach { add(FilterOption(FilterPick.Category(it.id), it.name, it.channelCount)) }
}

@Composable
private fun filterLabel(state: VodState): String = when (val f = state.filter) {
    VodFilter.All -> stringResource(R.string.feature_vod_tv_all_categories)
    VodFilter.Resume -> stringResource(R.string.feature_vod_continue_watching)
    is VodFilter.Category -> state.categories.firstOrNull { it.id == f.id }?.name
        ?: stringResource(R.string.feature_vod_tv_all_categories)
}

/** `1 h 52` or `45 min`, rounded to the minute; null with no running time. */
@Composable
internal fun durationLabel(seconds: Int?): String? = splitDuration(seconds)?.let { (h, m) ->
    if (h > 0) stringResource(R.string.feature_vod_tv_hours_minutes, h, m) else stringResource(R.string.feature_vod_minutes, m)
}

/** Hours and minutes of [seconds], rounded to the nearest minute. */
internal fun splitDuration(seconds: Int?): Pair<Int, Int>? {
    val secs = seconds?.takeIf { it > 0 } ?: return null
    val total = (secs + SECONDS_PER_MINUTE / 2) / SECONDS_PER_MINUTE
    return total / MINUTES_PER_HOUR to total % MINUTES_PER_HOUR
}

/**
 * `1998 · 1 h 52 · Comédie · ★ 7.4`: the facts a film states, the missing ones
 * left out. The rating is the source's text; the star goes before a number only,
 * so that `★★★★` is not drawn with a fifth.
 */
/** The line, joined; pure, for the tests. */
internal fun factsLine(year: Int?, duration: String?, category: String?, rating: String?): String =
    listOfNotNull(
        year?.toString(),
        duration,
        category?.takeIf { it.isNotBlank() },
        rating?.trim()?.takeIf { it.isNotEmpty() }?.let { if (it.first().isDigit()) "★ $it" else it },
    ).joinToString(" · ")

/** How far each started film is, 0 to 1; a film with no known length shows a sliver. */
internal fun filmProgress(resumable: List<ResumableFilm>): Map<String, Float> =
    resumable.associate { r ->
        val duration = r.progress.durationMs?.takeIf { it > 0 }
            ?: r.film.durationSeconds?.takeIf { it > 0 }?.let { it * 1000L }
        r.film.id to (duration?.let { (r.progress.positionMs.toFloat() / it).coerceIn(0f, 1f) } ?: 0f)
    }

/** `.vg-head` `padding-right: 160px`. */
private val CLOCK_ROOM = 80.dp
private const val REFOCUS_TRIES = 20
private const val REFOCUS_RETRY_MILLIS = 50L
private const val SECONDS_PER_MINUTE = 60
private const val MINUTES_PER_HOUR = 60
