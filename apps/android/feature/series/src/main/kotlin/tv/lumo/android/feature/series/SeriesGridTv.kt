package tv.lumo.android.feature.series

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
import tv.lumo.android.core.data.model.ResumableSeries
import tv.lumo.android.core.data.model.Series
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
 * The series grid of the television (S20-01): the films grid over the other
 * catalogue, the same keys and the same panels — see `SeriesGridTv`.
 *
 * The line under the header says year, category and rating: the listing states
 * no number of seasons, which comes with the series' own sheet (S20-03). The bar
 * of a started series is the episode being watched.
 */
@Composable
internal fun SeriesGridTv(
    state: SeriesState,
    items: LazyPagingItems<Series>,
    viewModel: SeriesViewModel,
    onOpenSources: () -> Unit,
    onOpenSeries: (String) -> Unit,
    returnedSeriesId: String?,
    onReturnHandled: () -> Unit,
) {
    val focusTarget = remember { FocusRequester() }
    val filterFocus = remember { FocusRequester() }
    val gridState = rememberLazyGridState()
    var focusIndex by remember { mutableIntStateOf(0) }
    var focused by remember { mutableStateOf<Series?>(null) }
    var filterOpen by remember { mutableStateOf(false) }
    var menuSeries by remember { mutableStateOf<Series?>(null) }
    // Where the focus goes back to when a panel closes: the poster, or the pill.
    var refocusOwed by remember { mutableStateOf(false) }
    // The poster that holds the focus, and the one a return from a sheet owes it to.
    var focusedIndex by remember { mutableStateOf<Int?>(null) }
    var returnFocus by remember { mutableStateOf<Int?>(null) }
    val watchlist by viewModel.gridWatchlistState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.onGridShown() }

    LaunchedEffect(returnedSeriesId, items.itemCount) {
        val target = returnedSeriesId ?: return@LaunchedEffect
        val index = items.itemSnapshotList.items.indexOfFirst { it.id == target }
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

    LaunchedEffect(focusIndex, items.itemCount) {
        if (items.itemCount == 0) return@LaunchedEffect
        runCatching { focusTarget.requestFocus() }
    }

    LaunchedEffect(refocusOwed, filterOpen, menuSeries) {
        if (!refocusOwed || filterOpen || menuSeries != null) return@LaunchedEffect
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
    val progress = remember(state.continueWatching) { seriesProgress(state.continueWatching) }

    Box(modifier = Modifier.fillMaxSize()) {
        // No `canFocus = false` behind a panel: the element that held the focus
        // would lose it and hand it to a poster before the panel could take it.
        // The panel takes the focus itself and keeps ◀ ▶.
        Column(modifier = Modifier.fillMaxSize()) {
            LumoTvGridHeader(
                title = stringResource(R.string.feature_series_title),
                filterLabel = filterLabel(state),
                countLabel = items.itemCount.takeIf { it > 0 }?.let {
                    pluralStringResource(R.plurals.feature_series_tv_count, it, it)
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
                meta = focused?.let { item ->
                    factsLine(item.year, null, item.categoryId?.let(categoryName::get), item.rating)
                },
                modifier = Modifier.padding(start = LumoTvGridContentStart, end = LumoTvGridContentEnd),
            )
            Spacer(Modifier.height(5.dp))

            when {
                !state.isPlaylist &&
                    emptyGridOf(items.itemCount, state.refreshing, state.refreshFailed) == EmptyGrid.Unavailable ->
                    LumoTvStateMessage(
                        title = stringResource(DataR.string.core_data_catalogue_unavailable_title),
                        body = stringResource(DataR.string.core_data_catalogue_unavailable_body),
                        actionLabel = stringResource(DataR.string.core_data_catalogue_retry),
                        onAction = viewModel::refresh,
                    )

                items.itemCount == 0 && state.refreshing -> LumoTvStateMessage(
                    busy = true,
                    title = stringResource(R.string.feature_series_loading_title),
                    body = loadingBody(state.loadProgress),
                )

                items.itemCount == 0 -> LumoTvStateMessage(
                    title = stringResource(R.string.feature_series_empty_title),
                    body = if (state.isPlaylist) {
                        stringResource(R.string.feature_series_empty_playlist)
                    } else {
                        stringResource(R.string.feature_series_empty_panel)
                    },
                )

                else -> PosterGrid(
                    items = items,
                    gridState = gridState,
                    focusIndex = focusIndex,
                    focusTarget = focusTarget,
                    watchlistIds = state.watchlistIds,
                    progress = progress,
                    onFocused = { index, item ->
                        focusedIndex = index
                        focusIndex = index
                        focused = item
                    },
                    onOpen = onOpenSeries,
                    onMenu = { item ->
                        viewModel.onSeriesMenuOpened(item.id)
                        menuSeries = item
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
                total = items.itemCount,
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

        menuSeries?.let { item ->
            BackHandler {
                menuSeries = null
                refocusOwed = true
            }
            LumoTvGridMenu(
                kicker = item.name,
                openLabel = stringResource(R.string.feature_series_tv_menu_open),
                onOpen = {
                    menuSeries = null
                    onOpenSeries(item.id)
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
    items: LazyPagingItems<Series>,
    gridState: LazyGridState,
    focusIndex: Int,
    focusTarget: FocusRequester,
    watchlistIds: Set<String>,
    progress: Map<String, Float>,
    onFocused: (Int, Series) -> Unit,
    onOpen: (String) -> Unit,
    onMenu: (Series) -> Unit,
) {
    val seenLabel = stringResource(DesignR.string.lumo_tv_grid_seen)
    // On each poster, the focus target: a container would speak for its children.
    val hints = listOf(
        tvOkHint(stringResource(DesignR.string.lumo_tv_hint_details)),
        tvMenuHint(stringResource(DesignR.string.lumo_tv_hint_options)),
    )
    LumoTvPosterGridLayout(
        count = items.itemCount,
        key = items.itemKey { it.id },
        state = gridState,
    ) { index ->
        val item = items[index]
        LumoTvGridPoster(
            posterUrl = item?.posterUrl,
            title = item?.name,
            inList = item != null && item.id in watchlistIds,
            progress = item?.let { progress[it.id] },
            seen = false,
            seenLabel = seenLabel,
            onClick = { item?.let { onOpen(it.id) } },
            onMenu = item?.let { { onMenu(it) } },
            onFocused = { item?.let { onFocused(index, it) } },
            modifier = (if (index == focusIndex) Modifier.focusRequester(focusTarget) else Modifier)
                .tvKeyHints(hints),
        )
    }
}

/** The header's status, after the pill: offline, the download, the source's notice. */
@Composable
private fun HeaderStatus(state: SeriesState, onOpenSources: () -> Unit, viewModel: SeriesViewModel) {
    if (state.origin == DataOrigin.Cache && !state.refreshing) {
        androidx.tv.material3.Text(
            text = stringResource(R.string.feature_series_offline),
            style = androidx.tv.material3.MaterialTheme.typography.labelLarge,
            color = tv.lumo.android.core.designsystem.theme.LumoColors.OnDarkMuted,
        )
    }
    state.loadProgress?.takeIf { it.total > 0 }?.let { p ->
        androidx.tv.material3.Text(
            text = stringResource(R.string.feature_series_loading_count, p.loaded, p.total),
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

/** The prototype's « Genre » panel: everything, the started series, then each category. */
@Composable
private fun FilterPanel(state: SeriesState, total: Int, onPick: (FilterPick) -> Unit) {
    val selected = remember { FocusRequester() }
    var landed by remember { mutableStateOf(false) }
    LumoTvPanelFocus(selected) { landed }
    val options = filterOptions(state.categories, state.continueWatching.size)
    val current = when (val f = state.filter) {
        SeriesFilter.All -> FilterPick.All
        SeriesFilter.Resume -> FilterPick.Resume
        is SeriesFilter.Category -> FilterPick.Category(f.id)
    }
    LumoTvSidePanel(
        kicker = stringResource(R.string.feature_series_title),
        title = stringResource(R.string.feature_series_tv_filter_title),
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
                        FilterPick.All -> stringResource(R.string.feature_series_tv_all_categories)
                        FilterPick.Resume -> stringResource(R.string.feature_series_continue_watching)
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

/** All first; the started series second, only when there are some; then the categories. */
internal fun filterOptions(categories: List<Category>, resumable: Int): List<FilterOption> = buildList {
    add(FilterOption(FilterPick.All, null, null))
    if (resumable > 0) add(FilterOption(FilterPick.Resume, null, resumable))
    categories.forEach { add(FilterOption(FilterPick.Category(it.id), it.name, it.channelCount)) }
}

@Composable
private fun filterLabel(state: SeriesState): String = when (val f = state.filter) {
    SeriesFilter.All -> stringResource(R.string.feature_series_tv_all_categories)
    SeriesFilter.Resume -> stringResource(R.string.feature_series_continue_watching)
    is SeriesFilter.Category -> state.categories.firstOrNull { it.id == f.id }?.name
        ?: stringResource(R.string.feature_series_tv_all_categories)
}

/**
 * `1998 · 1 h 52 · Comédie · ★ 7.4`: the facts a series states, the missing ones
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

/** How far the episode being watched of each started series is, 0 to 1. */
internal fun seriesProgress(resumable: List<ResumableSeries>): Map<String, Float> =
    resumable.associate { r ->
        val duration = r.episode.durationSeconds?.takeIf { it > 0 }?.let { it * 1000L }
        r.series.id to (duration?.let { (r.positionMs.toFloat() / it).coerceIn(0f, 1f) } ?: 0f)
    }

/** `.vg-head` `padding-right: 160px`. */
private val CLOCK_ROOM = 80.dp
private const val REFOCUS_TRIES = 20
private const val REFOCUS_RETRY_MILLIS = 50L
