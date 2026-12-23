package tv.lumo.android.feature.watchlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import tv.lumo.android.core.data.model.WatchlistEntry
import tv.lumo.android.core.designsystem.R as DesignR
import tv.lumo.android.core.designsystem.component.LumoTvButton
import tv.lumo.android.core.designsystem.component.LumoTvGridContentEnd
import tv.lumo.android.core.designsystem.component.LumoTvGridContentStart
import tv.lumo.android.core.designsystem.component.LumoTvGridInfo
import tv.lumo.android.core.designsystem.component.LumoTvGridPoster
import tv.lumo.android.core.designsystem.component.LumoTvPosterGridLayout
import tv.lumo.android.core.designsystem.component.LumoTvStateMessage
import tv.lumo.android.core.designsystem.component.lumoTvGridScrollTarget
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.lumoTvFocus
import tv.lumo.android.core.designsystem.tv.tvKeyHints
import tv.lumo.android.core.designsystem.tv.tvMenuHint
import tv.lumo.android.core.designsystem.tv.tvOkHint
import tv.lumo.android.feature.watchlist.navigation.WatchlistActions

/**
 * The "My list" tab of the television's library (US-022, S11-E05; S21-02): the
 * posters of the films grid, the filters above them, and the title of the poster
 * under the focus. The tabs are the application's.
 *
 * <h2>Focus map</h2>
 *
 * - **Arrival**: the first card — or, back from a sheet, the card that was opened
 *   (US-10's rule). With an empty list, "Browse films". When `OK` on the tab brought
 *   it here ([focusOnArrival] false), the focus stays on the tab.
 * - The filters, when there are any, sit above the grid: `UP` from the first row.
 *   Above them, the tabs.
 * - **Menu on a card** opens its panel: its sheet, and "Remove from my list". `OK`
 *   on a card whose content is gone opens the same panel, without the sheet.
 * - **The panel** is a dialog: the remote cannot wander onto the grid behind it,
 *   `BACK` closes it, and the focus arrives on its first button. When it closes, the
 *   focus returns to **the card that opened it**; after a removal, to the
 *   **neighbour** that took its place — or to the empty list's title (WL-03).
 * - That title is a focus target so that a removal of the last card has somewhere
 *   visible to land, not on a button about to be pressed by mistake.
 */
@Composable
fun WatchlistTvScreen(
    actions: WatchlistActions,
    modifier: Modifier = Modifier,
    focusOnArrival: Boolean = true,
    viewModel: WatchlistViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Each `ON_START` — arrival, return from a sheet, return from the background
    // (S11-05) — re-reads in place: the grid is keyed by item, so the focused card
    // keeps the focus if it is still there.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.refresh() }

    WatchlistTvContent(
        state = state,
        actions = actions,
        onRetry = viewModel::retry,
        onLoadMore = viewModel::loadMore,
        onSelectFilter = viewModel::selectFilter,
        onOpenPanel = viewModel::openPanel,
        onClosePanel = viewModel::closePanel,
        onRemove = viewModel::remove,
        onRemovalShown = viewModel::onRemovalShown,
        modifier = modifier,
        focusOnArrival = focusOnArrival,
    )
}

/** The screen over a plain state, so a focus test can drive it without Hilt. */
@Composable
internal fun WatchlistTvContent(
    state: WatchlistState,
    actions: WatchlistActions,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onSelectFilter: (WatchlistFilter) -> Unit,
    onOpenPanel: (WatchlistEntry) -> Unit,
    onClosePanel: () -> Unit,
    onRemove: (WatchlistEntry) -> Unit,
    onRemovalShown: () -> Unit,
    modifier: Modifier = Modifier,
    focusOnArrival: Boolean = true,
) {
    val titleFocus = remember { FocusRequester() }
    val requesters = remember { mutableMapOf<String, FocusRequester>() }
    val gridState = rememberLazyGridState()

    // The card last selected, saved with the back stack entry: back from a sheet,
    // the remote lands where it left.
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    // The card whose panel is open, and where it stood, to put the focus back.
    var panelOrigin by remember { mutableStateOf<Pair<String, Int>?>(null) }

    // The poster under the focus: the line above the grid names it.
    var focusedEntry by remember { mutableStateOf<WatchlistEntry?>(null) }
    // The focus is given once per arrival; a filter chosen later keeps it on its pill.
    var arriving by remember { mutableStateOf(focusOnArrival) }
    // An empty filter holds the focus on "Show all", which goes away as soon as there
    // is something to show again — pressed, or the last film of the filter removed and
    // the list read again. What comes next then takes the focus, as on arrival:
    // otherwise it falls back on the tabs.
    LaunchedEffect(state.filterEmpty) { if (state.filterEmpty) arriving = true }
    val margins = Modifier.padding(start = LumoTvGridContentStart, end = LumoTvGridContentEnd)

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = margins.height(BAR_HEIGHT),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
            ) {
                if (state.filters.isNotEmpty()) {
                    Filters(state.filters, state.filter) { filter ->
                        // The focus stays on the pill, whatever the filter brings.
                        arriving = false
                        onSelectFilter(filter)
                    }
                }
                if (state.phase == WatchlistPhase.Ready && !state.offline && !state.refreshFailed) {
                    Text(
                        text = stringResource(R.string.feature_watchlist_tv_note),
                        style = TextStyle(fontSize = 10.sp),
                        color = LumoColors.OnDarkMuted,
                        maxLines = 1,
                    )
                }
                Notices(state = state, onRetry = onRetry)
            }
            Spacer(Modifier.height(BAR_GAP))

            // The only control on a failed load: it takes the focus.
            val retryFocus = remember { FocusRequester() }
            LaunchedEffect(state.phase) {
                if (state.phase is WatchlistPhase.LoadFailed && arriving) runCatching { retryFocus.requestFocus() }
            }

            when (val phase = state.phase) {
                WatchlistPhase.Loading -> Text(
                    text = stringResource(R.string.feature_watchlist_loading),
                    style = MaterialTheme.typography.titleLarge,
                    color = LumoColors.OnDarkMuted,
                    modifier = margins,
                )

                is WatchlistPhase.LoadFailed -> LumoTvStateMessage(
                    title = stringResource(
                        if (phase.offline) {
                            R.string.feature_watchlist_offline_title
                        } else {
                            R.string.feature_watchlist_error_title
                        },
                    ),
                    body = stringResource(
                        if (phase.offline) {
                            R.string.feature_watchlist_offline_body
                        } else {
                            R.string.feature_watchlist_error_body
                        },
                    ),
                    isError = !phase.offline,
                    actionLabel = stringResource(R.string.feature_watchlist_retry),
                    onAction = onRetry,
                    actionFocusRequester = retryFocus,
                )

                WatchlistPhase.NoSource -> Text(
                    text = stringResource(R.string.feature_watchlist_no_source),
                    style = MaterialTheme.typography.titleLarge,
                    color = LumoColors.OnDarkMuted,
                    modifier = margins,
                )

                WatchlistPhase.Ready -> when {
                    state.confirmedEmpty -> Empty(
                        actions = actions,
                        titleFocus = titleFocus,
                        focusArrival = arriving,
                        afterRemoval = state.removedId != null || panelOrigin != null,
                        modifier = margins,
                    )

                    state.filterEmpty -> FilterEmpty(state.filter, margins) { onSelectFilter(WatchlistFilter.All) }

                    else -> {
                        // Never a title the filter has just taken off the grid.
                        val named = focusedEntry?.takeIf { entry -> state.items.any { it.id == entry.id } }
                        LumoTvGridInfo(
                            title = named?.title,
                            meta = named?.let { cardStatusLabel(it) },
                            modifier = margins,
                        )
                        Grid(
                            state = state,
                            gridState = gridState,
                            requesters = requesters,
                            arrivalId = selectedId,
                            focusArrival = arriving,
                            onArrived = { arriving = false },
                            onFocused = { focusedEntry = it },
                            onSelect = { index, entry ->
                                selectedId = entry.id
                                if (entry.selection() == CardSelection.OpenPanel) panelOrigin = entry.id to index
                                select(entry, actions, onOpenPanel)
                            },
                            onMenu = { index, entry ->
                                panelOrigin = entry.id to index
                                onOpenPanel(entry)
                            },
                            onLoadMore = onLoadMore,
                        )
                    }
                }
            }
        }

        state.panel?.let { entry ->
            CardPanel(
                entry = entry,
                state = state,
                onOpen = {
                    // Leaves for the sheet: the return is the grid's, by the card.
                    selectedId = entry.id
                    panelOrigin = null
                    onClosePanel()
                    select(entry, actions, onOpenPanel)
                },
                onRemove = { onRemove(entry) },
                onClose = onClosePanel,
            )
        }
    }

    // The panel closed: back to the card that opened it, or, if it was removed, to
    // the neighbour that took its place — or the title when nothing is left.
    LaunchedEffect(state.panel, state.items) {
        val origin = panelOrigin ?: return@LaunchedEffect
        if (state.panel != null) return@LaunchedEffect
        panelOrigin = null

        val (id, index) = origin
        val stillThere = state.items.indexOfFirst { it.id == id }
        val target = when {
            stillThere >= 0 -> stillThere
            state.items.isEmpty() -> -1
            else -> index.coerceAtMost(state.items.lastIndex)
        }
        // One frame for the grid (or the empty title) to be composed.
        withFrameNanos { }
        if (target < 0) {
            runCatching { titleFocus.requestFocus() }
        } else {
            gridState.scrollToItem(lumoTvGridScrollTarget(target))
            withFrameNanos { }
            val targetId = state.items[target].id
            selectedId = targetId
            runCatching { requesters[targetId]?.requestFocus() }
        }
        if (state.removedId != null) onRemovalShown()
    }
}

@Composable
private fun Notices(state: WatchlistState, onRetry: () -> Unit) {
    if (state.phase != WatchlistPhase.Ready) return
    val text = when {
        state.offline -> stringResource(R.string.feature_watchlist_offline_notice)
        state.refreshFailed -> stringResource(R.string.feature_watchlist_refresh_failed)
        else -> return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (state.offline) LumoColors.OnDarkMuted else LumoColors.Error,
            modifier = Modifier
                .widthIn(max = NOTICE_WIDTH)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (!state.rereading) {
            LumoTvButton(text = stringResource(R.string.feature_watchlist_retry), onClick = onRetry)
        }
    }
}

@Composable
private fun Filters(
    filters: List<WatchlistFilter>,
    selected: WatchlistFilter,
    onSelect: (WatchlistFilter) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.sm)) {
        filters.forEach { filter ->
            var focused by remember { mutableStateOf(false) }
            val isSelected = filter == selected
            Text(
                text = filterLabel(filter),
                style = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
                color = when {
                    focused -> LumoColors.OnAccent
                    isSelected -> LumoColors.Accent
                    else -> LumoColors.OnDarkMuted
                },
                modifier = Modifier
                    .onFocusChanged { focused = it.isFocused }
                    .tvKeyHints(listOf(tvOkHint(stringResource(R.string.feature_watchlist_tv_hint_filter))))
                    .lumoTvControlFocus(
                        focused,
                        shape = LumoTvShapes.pill,
                        rest = if (isSelected) LumoColors.SurfaceRaised else LumoColors.Surface,
                        scale = LumoFocus.ControlScale,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onSelect(filter) }
                    .padding(horizontal = 11.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun Grid(
    state: WatchlistState,
    gridState: LazyGridState,
    requesters: MutableMap<String, FocusRequester>,
    arrivalId: String?,
    focusArrival: Boolean,
    onArrived: () -> Unit,
    onFocused: (WatchlistEntry) -> Unit,
    onSelect: (index: Int, entry: WatchlistEntry) -> Unit,
    onMenu: (index: Int, entry: WatchlistEntry) -> Unit,
    onLoadMore: () -> Unit,
) {
    // Once per arrival, as on the library: an item removed from a phone meanwhile
    // must not yank the focus across the grid.
    LaunchedEffect(Unit) {
        if (!focusArrival) return@LaunchedEffect
        val index = state.items.indexOfFirst { it.id == arrivalId }.coerceAtLeast(0)
        gridState.scrollToItem(lumoTvGridScrollTarget(index))
        repeat(FOCUS_TRIES) {
            withFrameNanos { }
            val placed = runCatching { requesters[state.items[index].id]?.requestFocus() }.getOrNull() == true
            if (placed) {
                onArrived()
                return@LaunchedEffect
            }
        }
        onArrived()
    }

    LumoTvPosterGridLayout(
        count = state.items.size,
        key = { state.items[it].id },
        state = gridState,
        footer = if (state.hasMore || state.loadMoreFailed) {
            { LoadMore(state, onLoadMore) }
        } else {
            null
        },
    ) { index ->
        val entry = state.items[index]
        // One requester per composed card, registered by id while it is on
        // screen: what the focus return looks up after a scroll.
        val requester = remember { FocusRequester() }
        DisposableEffect(entry.id, requester) {
            requesters[entry.id] = requester
            onDispose { if (requesters[entry.id] === requester) requesters.remove(entry.id) }
        }
        val description = cardDescription(entry)
        LumoTvGridPoster(
            posterUrl = entry.cardPoster,
            title = entry.title,
            // Everything here is in the list: a mark on each would say nothing.
            inList = false,
            progress = null,
            // The corner tag of the grids, for what this card has to say at rest.
            seen = !entry.available,
            seenLabel = stringResource(R.string.feature_watchlist_unavailable),
            onClick = { onSelect(index, entry) },
            onMenu = { onMenu(index, entry) },
            onFocused = { onFocused(entry) },
            modifier = Modifier
                .focusRequester(requester)
                .semantics { contentDescription = description }
                .tvKeyHints(
                    listOf(
                        tvOkHint(
                            stringResource(
                                if (entry.available) {
                                    DesignR.string.lumo_tv_hint_details
                                } else {
                                    DesignR.string.lumo_tv_hint_details_remove
                                },
                            ),
                        ),
                        tvMenuHint(stringResource(DesignR.string.lumo_tv_hint_options)),
                    ),
                ),
        )
    }
}

@Composable
private fun LoadMore(state: WatchlistState, onLoadMore: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.sm)) {
        if (state.loadMoreFailed) {
            Text(
                text = stringResource(R.string.feature_watchlist_load_more_failed),
                style = MaterialTheme.typography.bodyLarge,
                color = LumoColors.Error,
            )
        }
        LumoTvButton(
            text = stringResource(
                when {
                    state.loadingMore -> R.string.feature_watchlist_loading
                    state.loadMoreFailed -> R.string.feature_watchlist_retry
                    else -> R.string.feature_watchlist_load_more
                },
            ),
            onClick = onLoadMore,
            enabled = !state.loadingMore,
        )
    }
}

@Composable
private fun Empty(
    actions: WatchlistActions,
    titleFocus: FocusRequester,
    focusArrival: Boolean,
    afterRemoval: Boolean,
    modifier: Modifier = Modifier,
) {
    val films = remember { FocusRequester() }
    // Not after the last removal: the focus goes to the title then (WL-03).
    LaunchedEffect(Unit) { if (focusArrival && !afterRemoval) runCatching { films.requestFocus() } }

    var titleFocused by remember { mutableStateOf(false) }
    // A place to land after the last removal, and only then: once left, the title is
    // no stop between the buttons and the tabs.
    var titleIsStop by remember { mutableStateOf(afterRemoval) }
    Column(
        modifier = modifier.widthIn(max = MESSAGE_WIDTH),
        verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
    ) {
        Text(
            text = stringResource(R.string.feature_watchlist_empty_title),
            style = MaterialTheme.typography.titleLarge,
            color = LumoColors.OnDark,
            modifier = Modifier
                .focusRequester(titleFocus)
                .onFocusChanged {
                    if (titleFocused && !it.isFocused) titleIsStop = false
                    titleFocused = it.isFocused
                }
                .focusProperties { canFocus = titleIsStop }
                .focusable()
                .lumoTvFocus(titleFocused)
                .testTag(TITLE_TAG),
        )
        Text(
            text = stringResource(R.string.feature_watchlist_tv_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = LumoColors.OnDarkMuted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md)) {
            LumoTvButton(
                text = stringResource(R.string.feature_watchlist_open_films),
                onClick = actions.onOpenFilms,
                primary = true,
                focusRequester = films,
            )
            LumoTvButton(
                text = stringResource(R.string.feature_watchlist_open_series),
                onClick = actions.onOpenSeriesCatalogue,
            )
        }
    }
}

@Composable
private fun FilterEmpty(filter: WatchlistFilter, modifier: Modifier = Modifier, onShowAll: () -> Unit) {
    val showAll = remember { FocusRequester() }
    LaunchedEffect(filter) { runCatching { showAll.requestFocus() } }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.md)) {
        Text(
            text = filterEmptyLabel(filter),
            style = MaterialTheme.typography.titleLarge,
            color = LumoColors.OnDark,
        )
        LumoTvButton(
            text = stringResource(R.string.feature_watchlist_show_all),
            onClick = onShowAll,
            primary = true,
            focusRequester = showAll,
        )
    }
}

/**
 * A card's panel (WL-03, S21-02), in a dialog window: the remote is held inside it,
 * and `BACK` closes it. Arrival on the first button: the sheet of a title that has
 * one, the removal of one that has not.
 */
@Composable
private fun CardPanel(
    entry: WatchlistEntry,
    state: WatchlistState,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    onClose: () -> Unit,
) {
    val removal = state.removal?.takeIf { it.itemId == entry.id }
    val first = remember { FocusRequester() }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LaunchedEffect(Unit) {
            withFrameNanos { }
            runCatching { first.requestFocus() }
        }

        Column(
            modifier = Modifier
                .width(PANEL_WIDTH)
                .clip(LumoTvShapes.large)
                .background(LumoColors.Surface)
                .padding(LumoTvSpacing.lg)
                .testTag(PANEL_TAG),
            verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
        ) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.headlineSmall,
                color = LumoColors.OnDark,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = cardStatusLabel(entry),
                style = MaterialTheme.typography.titleMedium,
                color = if (entry.available) LumoColors.OnDarkMuted else LumoColors.Error,
            )
            if (!entry.available) {
                Text(
                    text = stringResource(R.string.feature_watchlist_panel_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = LumoColors.OnDarkMuted,
                )
            }
            panelNote(state, removal)?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyLarge,
                    color = LumoColors.Error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md)) {
                if (entry.available) {
                    LumoTvButton(
                        text = stringResource(R.string.feature_watchlist_tv_open_sheet),
                        onClick = { if (removal?.busy != true) onOpen() },
                        primary = true,
                        focusRequester = first,
                    )
                }
                LumoTvButton(
                    text = stringResource(
                        when {
                            removal?.busy == true -> R.string.feature_watchlist_removing
                            removal?.unconfirmed == true -> R.string.feature_watchlist_retry
                            else -> R.string.feature_watchlist_remove
                        },
                    ),
                    // Kept focusable when it cannot act (offline, re-reading): the
                    // note above says why, and the remote is not thrown elsewhere.
                    onClick = { if (state.canRemove) onRemove() },
                    primary = !entry.available,
                    focusRequester = first.takeUnless { entry.available },
                )
                LumoTvButton(
                    text = stringResource(R.string.feature_watchlist_close),
                    onClick = { if (removal?.busy != true) onClose() },
                )
            }
        }
    }
}

internal const val TITLE_TAG = "watchlist-title"
internal const val PANEL_TAG = "watchlist-panel"

private const val FOCUS_TRIES = 30

/** `.lib-bar`: the filters and the note, then the line that names the poster. */
private val BAR_HEIGHT = 27.dp
private val BAR_GAP = 11.dp
private val NOTICE_WIDTH = 450.dp
private val MESSAGE_WIDTH = 450.dp
private val PANEL_WIDTH = 400.dp
