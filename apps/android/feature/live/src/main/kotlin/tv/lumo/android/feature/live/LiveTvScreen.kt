package tv.lumo.android.feature.live

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import tv.lumo.android.core.player.ui.LumoVideoSurface
import tv.lumo.android.core.player.PlaybackState
import tv.lumo.android.core.player.LumoPlayer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import tv.lumo.android.core.data.DirectView
import tv.lumo.android.core.data.EmptyGrid
import tv.lumo.android.core.data.EpgDay
import tv.lumo.android.core.data.EpgDayWindow
import tv.lumo.android.core.data.R as DataR
import tv.lumo.android.core.data.SourceNotice
import tv.lumo.android.core.data.SourceNoticeWording
import tv.lumo.android.core.data.emptyGridOf
import tv.lumo.android.core.data.labelRes
import tv.lumo.android.core.data.messageRes
import tv.lumo.android.core.data.model.Category
import tv.lumo.android.core.data.model.Channel
import tv.lumo.android.core.data.model.DataOrigin
import tv.lumo.android.core.data.model.EpgProgramme
import tv.lumo.android.core.data.model.FavoriteGroup
import tv.lumo.android.core.data.wording
import tv.lumo.android.core.designsystem.R as DesignR
import tv.lumo.android.core.designsystem.component.LumoFavoriteGroupChoice
import tv.lumo.android.core.designsystem.component.LumoTvAcknowledgeDialog
import tv.lumo.android.core.designsystem.component.LumoTvFavoriteGroupSheet
import tv.lumo.android.core.designsystem.component.LumoTvSourceNotice
import tv.lumo.android.core.designsystem.component.LumoTvStateMessage
import tv.lumo.android.core.designsystem.effect.PollWhile
import tv.lumo.android.core.designsystem.effect.SOURCE_NOTICE_POLL_MILLIS
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing
import tv.lumo.android.core.designsystem.tv.LumoTvFocusColors
import tv.lumo.android.core.designsystem.tv.TvKeyHint
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.lumoTvFocus
import tv.lumo.android.core.designsystem.tv.tvHoldOkHint
import tv.lumo.android.core.designsystem.tv.tvKeyHints
import tv.lumo.android.core.designsystem.tv.tvOkHint
import tv.lumo.android.core.designsystem.tv.tvOverscanEdges

/**
 * Direct on a television (US-16, S9-03): a scrolling column of categories on the
 * left, the channel grid on the right, one line of key hints at the bottom.
 *
 * <h2>The band became a column (S9-04-03)</h2>
 *
 * The filters used to be a strip above the grid. The 19 September review put
 * them in a **scrolling column** at the left of the cards, on web and on
 * television, and that is the layout here: `Toutes`, `Repris`, the favourite
 * groups that hold something, then the source's categories. The column is
 * outside the content area, so **it is there even when the search finds
 * nothing** — an empty result swaps the grid for a sentence and two ways out,
 * and never removes the shelf somebody might want next.
 *
 * `Repris` stays second, where S4-08 put it: it is what somebody turning the
 * television on reaches for most often, and the one shelf they did not have to
 * build.
 *
 * <h2>Two views, one screen (S9-04), one set of filters</h2>
 *
 * The `Chaînes`/`Guide` pills sit in the header, and the search field above the
 * content is shared by both, exactly as on the phone. Stepping into the Guide
 * keeps the category and the query (GD-01); a change of source drops both and
 * opens the new source on the view it was left on (GD-02, GD-03), which is the
 * shared [tv.lumo.android.core.data.repository.DirectViewRepository]'s job and
 * not this screen's. The Guide draws [GuideGridTv], the hour grid with the
 * reference-hour D-pad rule (S9-05-03).
 *
 * <h2>What is on, under each card and in the grid</h2>
 *
 * The guide arrived with C1. Each card carries the title of the programme on
 * air; the Guide's hour grid reads its **displayed day** whole, one grouped
 * window per page of channels. Both come from **one request per page**: the
 * screen watches which indices are visible, rounds them to a page of
 * [EPG_PAGE_SIZE] with [epgPageIds] — the same function the Guide uses — and
 * hands the page's channel ids to the view model, which asks once for what it
 * does not hold. Never a request per card, and never per cell — that is the trap
 * S7-04 names.
 *
 * Where the guide has nothing — no `tvg_id`, no guide on the source, not loaded
 * — a card shows its name and number and **nothing else**: no placeholder, no
 * "unavailable". The `[mock] données manquantes` badge that stood here while
 * the server's `epg` package was empty is gone with it (S7-03).
 *
 * <h2>Focus</h2>
 *
 * Arrival lands on the first channel, a return from the player on the channel
 * that was being watched (US-10). **A skeleton is never a target**: Paging draws
 * a window it has not loaded yet at the size of a card, and [arrivalFocusIndex]
 * skips it rather than stopping the remote on a dead end (S9-04-03). `LEFT` from
 * the grid reaches the category column and, beyond it, the rail; `UP` from the
 * first row reaches the search field and the view pills.
 */
@Composable
fun LiveTvScreen(
    onPlay: (channelId: String, name: String?) -> Unit,
    onOpenSources: () -> Unit,
    modifier: Modifier = Modifier,
    returnedChannelId: String? = null,
    onReturnHandled: () -> Unit = {},
    requestedView: DirectView? = null,
    onRequestHandled: () -> Unit = {},
    viewModel: LiveViewModel = hiltViewModel(),
    previewViewModel: LivePreviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val previewEnabled by previewViewModel.enabled.collectAsStateWithLifecycle()
    val channelSchedule by viewModel.channelSchedule.collectAsStateWithLifecycle()
    val channels = viewModel.channels.collectAsLazyPagingItems()

    // The home screen's explicit entry (S9-04-04): "All channels" or "TV guide"
    // asked for a view, and it beats what the source remembers for this open. The
    // request is consumed here so that the effect can fire again for the *same*
    // view on a later press — `requestedView` goes back to null in between.
    LaunchedEffect(requestedView) {
        if (requestedView != null) {
            viewModel.onExplicitEntry(requestedView)
            onRequestHandled()
        }
    }

    // A refresh on display has to move, and to go away when it ends (US-024).
    PollWhile(
        active = state.notice is SourceNotice.Refreshing,
        everyMillis = SOURCE_NOTICE_POLL_MILLIS,
        onTick = viewModel::refreshSource,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LumoColors.Ink)
            .tvOverscanEdges(top = true, end = true, bottom = true),
    ) {
        when (state.step) {
            LiveStep.Loading -> Centered {
                Text(
                    text = stringResource(R.string.feature_live_tv_loading),
                    style = MaterialTheme.typography.titleLarge,
                    color = LumoColors.OnDarkMuted,
                )
            }

            LiveStep.NoSource -> Message(
                title = stringResource(R.string.feature_live_no_source_title),
                body = stringResource(R.string.feature_live_no_source_body),
            )

            LiveStep.NeedsChoice -> Message(
                title = stringResource(R.string.feature_live_needs_choice_title),
                body = stringResource(R.string.feature_live_needs_choice_body),
            )

            // The two faces of a first import, which used to share one "not
            // ready" sentence. Each has a button — "My sources" — so that `RIGHT`
            // from the rail lands somewhere while there is no grid to land on.
            LiveStep.Importing -> LumoTvStateMessage(
                title = stringResource(DataR.string.core_data_first_import_title),
                detail = stringResource(
                    (state.notice as? SourceNotice.Refreshing)?.step.labelRes(),
                ),
                body = stringResource(DataR.string.core_data_first_import_body),
                actionLabel = stringResource(DataR.string.core_data_notice_open_sources),
                onAction = onOpenSources,
            )

            LiveStep.ImportFailed -> LumoTvStateMessage(
                title = stringResource(DataR.string.core_data_first_import_failed_title),
                detail = stringResource(
                    (state.notice as? SourceNotice.Failed)?.code.messageRes(),
                ),
                isError = true,
                body = stringResource(DataR.string.core_data_first_import_failed_body),
                actionLabel = stringResource(DataR.string.core_data_notice_open_sources),
                onAction = onOpenSources,
            )

            // An outage with nothing cached (US-024, "Indisponibilité et hors
            // ligne"): not "no source", and two targets so that `RIGHT` from
            // the rail lands somewhere — "try again" first, then "change source".
            LiveStep.Unreachable -> LumoTvStateMessage(
                title = stringResource(DataR.string.core_data_unreached_title),
                body = stringResource(DataR.string.core_data_unreached_body),
                actionLabel = stringResource(DataR.string.core_data_catalogue_retry),
                onAction = viewModel::refreshSource,
                secondaryActionLabel = stringResource(DataR.string.core_data_notice_change_source),
                onSecondaryAction = onOpenSources,
            )

            LiveStep.Browsing -> Browsing(
                state = state,
                channels = channels,
                onChannelsVisible = viewModel::onChannelsVisible,
                onDayVisible = viewModel::onDayVisible,
                onGuideRetry = viewModel::onGuideRetry,
                onOpenSources = onOpenSources,
                onRetry = viewModel::refresh,
                onRefreshSource = viewModel::refreshSource,
                onSelectView = viewModel::onDirectViewSelected,
                onSearchChanged = viewModel::onSearchChanged,
                onSearchCleared = viewModel::onSearchCleared,
                onSelectCategory = viewModel::onCategorySelected,
                onSelectGroup = viewModel::onGroupSelected,
                onSelectRecent = viewModel::onRecentSelected,
                onFavorite = viewModel::onFavoriteLongPressed,
                onPlay = onPlay,
                onProgrammeOpened = viewModel::onProgrammeOpened,
                onProgrammeClosed = viewModel::onProgrammeClosed,
                channelSchedule = channelSchedule,
                onScheduleOpened = viewModel::onScheduleOpened,
                onScheduleClosed = viewModel::onScheduleClosed,
                onAnchorChanged = viewModel::onGuideAnchorChanged,
                returnedChannelId = returnedChannelId,
                onReturnHandled = onReturnHandled,
                preview = previewViewModel.preview,
                previewEnabled = previewEnabled,
                player = previewViewModel.player,
            )
        }

        state.sheetChannel?.let { channel ->
            val inGroups = state.groupsOf(channel.id)
            LumoTvFavoriteGroupSheet(
                title = channel.name,
                groups = state.groups.map { group ->
                    LumoFavoriteGroupChoice(
                        id = group.id,
                        label = group.displayName(),
                        checked = group.id in inGroups,
                    )
                },
                onToggle = { groupId, checked ->
                    viewModel.onGroupToggled(channel.id, groupId, checked)
                },
                onDismiss = viewModel::onGroupSheetDismissed,
            )
        }
    }
}

@Composable
private fun Browsing(
    state: LiveState,
    channels: LazyPagingItems<Channel>,
    onChannelsVisible: (List<String>) -> Unit,
    onDayVisible: (EpgDay, List<String>) -> Unit,
    onGuideRetry: () -> Unit,
    onOpenSources: () -> Unit,
    onRetry: () -> Unit,
    onRefreshSource: () -> Unit,
    onSelectView: (DirectView) -> Unit,
    onSearchChanged: (String) -> Unit,
    onSearchCleared: () -> Unit,
    onSelectCategory: (String?) -> Unit,
    onSelectGroup: (String) -> Unit,
    onSelectRecent: () -> Unit,
    onFavorite: (Channel) -> Unit,
    onPlay: (channelId: String, name: String?) -> Unit,
    onProgrammeOpened: (channelId: String, channelName: String?, programme: EpgProgramme, number: Int?) -> Unit,
    onProgrammeClosed: () -> Unit,
    channelSchedule: ChannelSchedule?,
    onScheduleOpened: (channelId: String, channelName: String?, channelNumber: Int?) -> Unit,
    onScheduleClosed: () -> Unit,
    onAnchorChanged: (GuideAnchor?) -> Unit,
    returnedChannelId: String?,
    onReturnHandled: () -> Unit,
    preview: LivePreview,
    previewEnabled: Boolean,
    player: LumoPlayer,
) {
    val focusTarget = remember { FocusRequester() }
    val gridState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // The channel the preview describes: the last row the remote was on (S19-01).
    var previewChannel by remember { mutableStateOf<Channel?>(null) }
    // Lumo cannot be reached: rows greyed, OK explains (S19-01).
    val offline = state.notice == SourceNotice.Unreached
    var explainOffline by remember { mutableStateOf(false) }
    // The open category, where `LEFT` from a row goes (S19-01).
    val selectedCategory = remember { FocusRequester() }
    // Another category is another list: the preview starts again on its head.
    LaunchedEffect(state.filter, state.search) { previewChannel = null }
    // The video preview (S19-02): for the channel under the focus, while the
    // focus is in the list and the screen is on, never offline or in the Guide.
    var listFocused by remember { mutableStateOf(false) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val previewTarget = previewChannel?.id?.takeIf {
        previewEnabled &&
            listFocused &&
            !offline &&
            !explainOffline &&
            state.view != DirectView.Guide &&
            state.sheetChannel == null &&
            lifecycle.isAtLeast(Lifecycle.State.STARTED)
    }
    LaunchedEffect(previewTarget) { preview.focus(previewTarget) }
    DisposableEffect(preview) { onDispose { preview.stop() } }
    val previewPlaying by preview.playing.collectAsState()
    val previewUnavailable by preview.unavailable.collectAsState()
    val playerState by preview.playerState.collectAsState()
    val previewSurface: @Composable (Modifier) -> Unit = remember(player) {
        { surfaceModifier -> LumoVideoSurface(player, surfaceModifier) }
    }
    var focusIndex by remember { mutableIntStateOf(0) }
    // The row that carries the requester, by channel and read as state: a lazy
    // row keeps its composition when the list reorders, and a requester placed
    // by index stayed on the row that held it before (seen on the emulator).
    val focusKey by remember { derivedStateOf { channels.itemSnapshotList.getOrNull(focusIndex)?.id } }
    var focusSettled by remember { mutableStateOf(false) }
    // A focus request owed to the list: on arrival and on the way back from the
    // player, never because the list changed under a category the remote is
    // browsing (S19-01: categories filter as soon as they hold the focus).
    var focusOwed by remember { mutableStateOf(true) }
    var now by remember { mutableStateOf(Instant.now()) }
    // The clock the screen draws with (S19-03): progress bars, time left, the
    // guide's cyan line. It ticks; `now` above is what Maintenant set, and the
    // guide re-places its selection when that one moves.
    var clock by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(CLOCK_TICK_MILLIS)
            clock = Instant.now()
        }
    }
    // Entering the Guide reads the hour again: the screen may have stayed on the
    // channel list for hours, and the grid must open on what is on now.
    val selectView: (DirectView) -> Unit = { view ->
        if (view == DirectView.Guide && state.view != DirectView.Guide) now = Instant.now()
        onSelectView(view)
    }
    // The day tab the Guide is on. Null means "today", which Maintenant resets
    // to; the five days themselves are derived from the clock below.
    var selectedDay by remember { mutableStateOf<LocalDate?>(null) }

    // « Programme de la chaîne » (S19-05): Back closes it, and the focus goes
    // back to the row Menu was pressed on. Declared before the sheet's handler,
    // so a sheet opened from the schedule closes first.
    val closeSchedule: () -> Unit = {
        val at = previewChannel?.let { ch -> channels.itemSnapshotList.items.indexOfFirst { it.id == ch.id } } ?: -1
        onScheduleClosed()
        if (at >= 0 && state.view == DirectView.Channels) {
            focusIndex = at
            focusOwed = true
        }
    }
    BackHandler(enabled = channelSchedule != null) { closeSchedule() }

    // The sheet is a modal dialog over the guide or the schedule: Back closes it
    // before anything else, exactly like Fermer (S9-06-01).
    BackHandler(enabled = state.programmeSheet != null) { onProgrammeClosed() }

    // Coming back from the player (US-10): the channel that was being watched,
    // not the head of the grid. A return owns the focus, so the arrival pass
    // below stands down and does not move it.
    LaunchedEffect(returnedChannelId, channels.itemCount) {
        val target = returnedChannelId ?: return@LaunchedEffect
        val index = channels.itemSnapshotList.items.indexOfFirst { it.id == target }

        if (index < 0) return@LaunchedEffect

        focusIndex = index
        focusSettled = true
        focusOwed = true
        gridState.scrollToItem(listTopFor(index))
        onReturnHandled()
    }

    // Arrival focus, and the rule that a skeleton never takes it (S9-04-03).
    // Read from the Paging snapshot so it re-runs when a page actually loads in,
    // it settles once and then leaves the grid to the viewer.
    LaunchedEffect(channels, returnedChannelId) {
        if (returnedChannelId != null) return@LaunchedEffect
        snapshotFlow {
            arrivalFocusIndex(
                count = channels.itemCount,
                isLoaded = { index -> channels.itemSnapshotList.getOrNull(index) != null },
                current = 0,
            )
        }
            .distinctUntilChanged()
            .collect { index -> if (!focusSettled) focusIndex = index }
    }

    LaunchedEffect(focusIndex, channels.itemCount, state.view, focusOwed) {
        if (!focusOwed) return@LaunchedEffect
        if (channels.itemCount == 0) return@LaunchedEffect
        if (channels.itemSnapshotList.getOrNull(focusIndex) == null) return@LaunchedEffect
        if (runCatching { focusTarget.requestFocus() }.getOrDefault(false)) {
            focusSettled = true
            focusOwed = false
        }
    }

    // Another category or another search is another list: `RIGHT` enters it on
    // its head, as the prototype's `FOCUS.forget(box)`, and nothing is focused
    // for the viewer until they go there.
    var listShown by remember { mutableStateOf(state.filter to state.search) }
    LaunchedEffect(state.filter, state.search) {
        if (listShown == (state.filter to state.search)) return@LaunchedEffect
        listShown = state.filter to state.search
        focusIndex = 0
        gridState.scrollToItem(0)
    }

    // The page on display, for the guide. Read from the grid's layout and from
    // Paging's snapshot — both are state, so this re-runs when a page loads in
    // or the grid scrolls, and `distinctUntilChanged` keeps a scroll within a
    // page from asking anything. One grouped request per page, never per card.
    LaunchedEffect(gridState, channels) {
        snapshotFlow {
            epgPageIds(
                visible = gridState.layoutInfo.visibleItemsInfo.map { it.index },
                itemCount = channels.itemCount,
                idAt = { index -> channels.itemSnapshotList.getOrNull(index)?.id },
            )
        }
            .distinctUntilChanged()
            .collect(onChannelsVisible)
    }

    Column(
        modifier = Modifier.padding(LumoTvSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.lg),
    ) {
        // The Guide's initial error is a screen of its own (GD-10). The view
        // toggle is shell chrome, not a way out of that state: hiding it leaves
        // the message as the only focus target right of the rail, so a single
        // RIGHT lands on Réessayer (BUG-S9-06-03-02, rule 1 of
        // tv-focus-map.md). "Voir les chaînes" is the switch the toggle gave, so
        // the exit is not lost. The search field is hidden for the same reason.
        val guideInitialError =
            state.view == DirectView.Guide && state.guideState() == GuideState.InitialError
        val wording = state.notice?.wording()

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.feature_live_title),
                style = MaterialTheme.typography.displayMedium,
                color = LumoColors.OnDark,
            )
            if (!guideInitialError) {
                ViewToggle(view = state.view, onSelectView = selectView)
            }
            if (state.origin == DataOrigin.Cache) {
                Text(
                    text = stringResource(R.string.feature_live_offline),
                    style = MaterialTheme.typography.labelLarge,
                    color = LumoColors.OnDarkMuted,
                )
            }

            // A refresh is text, and it fits in the header line, compact: the
            // grid below has the height of two rows of cards, and a notice of its
            // own height would push the second off the panel.
            if (wording != null && !wording.actionable) {
                SourceNoticeLine(wording, onOpenSources, onRefreshSource, Modifier.weight(1f))
            }
        }

        // A failure ("My sources") or an outage ("try again", "change source")
        // gets its own line under the header. In it, next to the title and the
        // Channels/Guide toggle, the buttons left the text no width at all on a
        // 1080p panel: the television showed a lone "My sources", never that the
        // refresh had failed nor that the catalogue may be out of date
        // (BUG-R020-03-04). `UP` from the search field still reaches it.
        if (wording != null && wording.actionable) {
            // Title and message as one run: its last words, "may be out of date",
            // are the point, and stacked lines would take the grid's height.
            SourceNoticeLine(wording, onOpenSources, onRefreshSource, Modifier.fillMaxWidth(), runIn = true)
        }

        // A grid that failed to load is not an empty grid (US-024), and on a
        // television it needs a target: without one `RIGHT` from the rail is dead.
        if (
            state.filter == CatalogueFilter.All &&
            emptyGridOf(channels.itemCount, state.refreshing, state.refreshFailed) ==
            EmptyGrid.Unavailable
        ) {
            LumoTvStateMessage(
                title = stringResource(DataR.string.core_data_catalogue_unavailable_title),
                body = stringResource(DataR.string.core_data_catalogue_unavailable_body),
                actionLabel = stringResource(DataR.string.core_data_catalogue_retry),
                onAction = onRetry,
            )
            return@Column
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(LIVE_COLUMN_GUTTER_DP.dp),
        ) {
            // The column is a sibling of the content, so a search that finds
            // nothing takes the grid away and leaves the shelf in place: it stays
            // reachable, which is the whole point of the move (S9-04-03).
            //
            // The Guide does not draw it. The column and its gutter are what
            // left the hour columns 212 dp on the 1080p panel, a half-hour
            // clipped to "Jour…" (BUG-S9-05-03-01); the filter itself stays in
            // state, so leaving the Guide and coming back changes nothing.
            if (guideFiltersColumnVisible(state.view)) {
                LiveCategoryColumn(
                    entries = liveCategoriesOf(state),
                    selected = state.filter,
                    toList = focusTarget.takeIf { state.view != DirectView.Guide && focusKey != null },
                    selectedRequester = selectedCategory,
                    onSelect = { filter ->
                        when (filter) {
                            CatalogueFilter.All -> onSelectCategory(null)
                            is CatalogueFilter.Category -> onSelectCategory(filter.id)
                            is CatalogueFilter.Group -> onSelectGroup(filter.id)
                            CatalogueFilter.Recent -> onSelectRecent()
                        }
                    },
                    modifier = Modifier
                        .width(LIVE_CATEGORY_WIDTH)
                        .fillMaxHeight(),
                )
            }

            Column(
                // The Guide takes the width; the channel list is the prototype's
                // middle column, the preview on its right (S19-01).
                modifier = if (state.view == DirectView.Guide) Modifier.weight(1f) else Modifier.width(LIVE_LIST_WIDTH),
                verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
            ) {
                // The Guide's initial error is a full screen of its own (GD-10):
                // the shell gives it the search field's band too, so title, body
                // and both actions fit (BUG-S9-06-03-01). The rule is read from
                // LiveState.guideState(), the same one the grid uses, rather than
                // rewritten here.
                // The Guide has no search field of its own (S19-03, as the
                // prototype); a search typed on the channel list still filters
                // it, and then the field shows, so it can be seen and cleared.
                if (!guideInitialError && (state.view != DirectView.Guide || state.search.isNotEmpty())) {
                    TvSearchField(
                        value = state.search,
                        onValueChange = onSearchChanged,
                        onClear = onSearchCleared,
                    )
                }

                val nothingFound = state.searchFoundNothing(
                    itemCount = channels.itemCount,
                    loading = channels.loadState.refresh is LoadState.Loading,
                )

                when {
                    // A search that found nothing is not an empty catalogue: say
                    // which it is, and give the two ways out the design names —
                    // clear the query, or widen the filter to Toutes. The category
                    // column on the left is still there to be reached.
                    nothingFound -> TvEmptySearch(
                        query = state.search,
                        onClear = onSearchCleared,
                        onAll = { onSelectCategory(null) },
                    )

                    // The hour grid (S9-05-03): channels as rows, hours as
                    // columns, five day tabs J−1→J+3 and Maintenant. It reports
                    // its page for the day it draws, and the view model asks
                    // once for what it does not hold — never one request per
                    // cell.
                    state.view == DirectView.Guide -> {
                        val zone = remember { ZoneId.systemDefault() }
                        val days = remember(now, zone) { EpgDayWindow.around(now, zone) }
                        val today = days[EpgDayWindow.DAYS_BEFORE.toInt()]
                        val activeDay = days.firstOrNull { it.date == selectedDay } ?: today

                        GuideGridTv(
                            state = state,
                            channels = channels,
                            days = days,
                            activeDay = activeDay,
                            today = today.date,
                            now = now,
                            onNow = {
                                now = Instant.now()
                                selectedDay = null
                            },
                            onSelectDay = { selectedDay = it.date },
                            // The programme on now plays at once; any other goes
                            // through its sheet (S19-05, prototype).
                            onOpenProgramme = { id, name, programme, number ->
                                when {
                                    !watchAllowed(programme, Instant.now()) -> onProgrammeOpened(id, name, programme, number)
                                    offline -> explainOffline = true
                                    else -> onPlay(id, name)
                                }
                            },
                            onDayVisible = onDayVisible,
                            onAnchorChanged = onAnchorChanged,
                            onSeeChannels = { onSelectView(DirectView.Channels) },
                            onRetryGuide = onGuideRetry,
                            clock = clock,
                            categories = liveCategoriesOf(state),
                            selectedCategory = state.filter,
                            onSelectCategory = { filter ->
                                when (filter) {
                                    CatalogueFilter.All -> onSelectCategory(null)
                                    is CatalogueFilter.Category -> onSelectCategory(filter.id)
                                    is CatalogueFilter.Group -> onSelectGroup(filter.id)
                                    CatalogueFilter.Recent -> onSelectRecent()
                                }
                            },
                            onPlayChannel = { id, name -> if (offline) explainOffline = true else onPlay(id, name) },
                            covered = state.programmeSheet != null,
                        )
                    }

                    // The channel list (S19-01): one row per channel, the
                    // focused one kept fourth, the preview beside it. One list
                    // per category and search: a lazy list gives the focus back
                    // to the row it last held, and a row keyed by channel is
                    // the same row in the next category — `RIGHT` then landed
                    // on the channel left behind, not on the head of the new
                    // list (seen on the emulator). The prototype forgets it.
                    else -> key(state.filter, state.search) { LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(LIVE_ROW_GAP),
                        state = gridState,
                        contentPadding = PaddingValues(vertical = LumoTvSpacing.xs, horizontal = LumoTvSpacing.sm),
                        modifier = Modifier
                            .fillMaxSize()
                            .onFocusChanged { listFocused = it.hasFocus },
                    ) {
                        items(
                            count = channels.itemCount,
                            key = channels.itemKey { it.id },
                        ) { index ->
                            val channel = channels[index]
                            ChannelRow(
                                channel = channel,
                                onAir = channel?.let { state.onAir[it.id] },
                                now = clock,
                                favorited = channel != null && state.isFavorited(channel.id),
                                dimmed = offline,
                                onFocused = { focusedChannel ->
                                    previewChannel = focusedChannel
                                    val at = channels.itemSnapshotList.items.indexOfFirst { it.id == focusedChannel.id }
                                    if (at >= 0) scope.launch { gridState.animateScrollToItem(listTopFor(at)) }
                                },
                                onPlay = { played ->
                                    if (offline) explainOffline = true else onPlay(played.id, played.name)
                                },
                                onFavorite = onFavorite,
                                onSchedule = { ch -> onScheduleOpened(ch.id, ch.name, ch.number) },
                                toCategories = selectedCategory.takeIf { liveCategoriesOf(state).any { it.filter == state.filter } },
                                // One requester, moved to whichever row is the
                                // target: the first on arrival, the one just watched
                                // on the way back.
                                requester = focusTarget.takeIf { channel != null && channel.id == focusKey },
                            )
                        }
                    } }
                }
            }

            if (state.view != DirectView.Guide) {
                val shown = previewChannel ?: channels.itemSnapshotList.items.firstOrNull()
                ChannelPreview(
                    channel = shown,
                    categoryName = shown?.categoryId?.let { id -> state.categories.firstOrNull { it.id == id }?.name },
                    onAir = shown?.let { state.onAir[it.id] },
                    upcoming = shown?.let { upcomingProgrammes(state.guideProgrammes[it.id].orEmpty(), clock) }.orEmpty(),
                    now = clock,
                    offline = offline,
                    previewUnavailable = shown != null && previewUnavailable == shown.id,
                    // One surface for as long as the Direct is on screen, not one per
                    // channel: Media3 holds the main thread until the decoder lets
                    // go of a surface being destroyed, and a surface per preview
                    // froze the list for up to a second at each channel (S19-02,
                    // measured on the emulator). The logo covers it in between.
                    // Turned off in Settings (S21-03): the logo stays, and there is no surface.
                    video = LivePreviewVideo(
                        showing = shown != null && shown.id == previewPlaying && playerState is PlaybackState.Playing,
                        surface = previewSurface,
                    ).takeIf { previewEnabled },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }

    }

    if (explainOffline) {
        LumoTvAcknowledgeDialog(
            message = stringResource(R.string.feature_live_offline_play),
            actionLabel = stringResource(R.string.feature_live_offline_play_ok),
            onAcknowledge = { explainOffline = false },
        )
    }

    // The programme sheet (S9-06-01) rides over the guide as a side panel, so
    // the grid stays drawn behind it and Fermer restores the selected cell
    // (S9-06-02 restores the focus itself). `now` is the screen's clock: the
    // panel asks for it to be read again at the programme's end (GD-07).
    channelSchedule?.let { schedule ->
        ChannelScheduleTv(
            schedule = schedule,
            covered = state.programmeSheet != null,
            onPick = { programme, moment ->
                if (moment == ProgrammeMoment.Current) {
                    if (offline) {
                        explainOffline = true
                    } else {
                        onScheduleClosed()
                        onPlay(schedule.channelId, schedule.channelName)
                    }
                } else {
                    onProgrammeOpened(schedule.channelId, schedule.channelName, programme, schedule.channelNumber)
                }
            },
        )
    }

    state.programmeSheet?.let { sheet ->
        ProgrammeSheetTv(
            sheet = sheet,
            now = now,
            onClose = onProgrammeClosed,
            onWatch = { open ->
                // The action is the channel's direct, whatever the programme's
                // moment (S19-05): playing leaves the sheet and the schedule
                // behind; the return to the grid is S9-06-02's.
                if (offline) {
                    explainOffline = true
                } else {
                    onProgrammeClosed()
                    onScheduleClosed()
                    onPlay(open.channelId, open.channelName)
                }
            },
            onTimePassed = { now = Instant.now() },
        )
    }
}

/**
 * The `Chaînes`/`Guide` pills (S9-04). Two values, so two pills and not a tab
 * row: the phone draws the same pair, and a single vocabulary across surfaces is
 * what lets the shared search and filter mean the same thing on each of them.
 */
@Composable
private fun ViewToggle(view: DirectView, onSelectView: (DirectView) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.sm)) {
        ViewTab(
            label = stringResource(R.string.feature_live_view_channels),
            selected = view == DirectView.Channels,
            onClick = { onSelectView(DirectView.Channels) },
        )
        ViewTab(
            label = stringResource(R.string.feature_live_view_guide_tv),
            selected = view == DirectView.Guide,
            onClick = { onSelectView(DirectView.Guide) },
        )
    }
}

/**
 * `.tab` of the prototype: the open view on a raised surface, the focused one the
 * light fill (S19-01).
 */
@Composable
private fun ViewTab(label: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
        color = when {
            focused -> LumoTvFocusColors.Content
            selected -> LumoColors.OnDark
            else -> LumoColors.OnDarkMuted
        },
        maxLines = 1,
        modifier = Modifier
            .onFocusChanged { focused = it.isFocused }
            .lumoTvControlFocus(
                focused,
                shape = LumoTvShapes.pill,
                rest = if (selected) LumoColors.SurfaceRaised else Color.Transparent,
                scale = LumoFocus.ControlScale,
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/**
 * The name search (S9-04), shared by Chaînes and Guide and kept across the
 * switch (GD-01). It filters by channel name over the local cache — it answers
 * offline — and it leaves the active filter chip alone.
 *
 * A single-line field focused from the D-pad; the centre key opens the
 * television's own keyboard. Up and down leave the field for the view pills and
 * the content, because a single line has no vertical cursor to move.
 */
@Composable
private fun TvSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.feature_live_search)
    val clearDescription = stringResource(R.string.feature_live_search_clear)
    var focused by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .lumoTvFocus(focused, shape = LumoTvShapes.pill)
            .clip(LumoTvShapes.pill)
            .background(LumoColors.Surface)
            .padding(horizontal = LumoTvSpacing.md, vertical = LumoTvSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.sm),
    ) {
        Text(
            text = stringResource(R.string.feature_live_glyph_search),
            style = MaterialTheme.typography.titleLarge,
            color = LumoColors.OnDarkMuted,
        )

        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = stringResource(R.string.feature_live_search_hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = LumoColors.OnDarkMuted,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = LumoColors.OnDark),
                cursorBrush = SolidColor(LumoColors.Accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = description },
            )
        }

        if (value.isNotEmpty()) {
            Text(
                text = stringResource(R.string.feature_live_glyph_clear),
                style = MaterialTheme.typography.titleLarge,
                color = LumoColors.OnDarkMuted,
                modifier = Modifier
                    .clip(LumoTvShapes.pill)
                    .clickable(onClick = onClear)
                    .padding(LumoTvSpacing.xs)
                    .semantics { contentDescription = clearDescription },
            )
        }
    }
}

/**
 * A search that found nothing (S9-04), versus one still loading.
 *
 * The same two ways out as the phone: clear the query, or widen the filter back
 * to Toutes. The category column beside this message is untouched, so the shelf
 * that narrowed the result is still one `LEFT` away.
 */
@Composable
private fun TvEmptySearch(query: String, onClear: () -> Unit, onAll: () -> Unit) {
    LumoTvStateMessage(
        title = stringResource(R.string.feature_live_search_empty_title),
        body = stringResource(R.string.feature_live_search_empty_body, query),
        actionLabel = stringResource(R.string.feature_live_search_clear),
        onAction = onClear,
        secondaryActionLabel = stringResource(R.string.feature_live_all_categories),
        onSecondaryAction = onAll,
    )
}

@Composable
private fun Message(title: String, body: String) {
    Column(
        modifier = Modifier.padding(LumoTvSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.displayMedium,
            color = LumoColors.OnDark,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = LumoColors.OnDarkMuted,
        )
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

/** The source notice of the Direct, wherever [LiveTvScreen] places it. */
@Composable
private fun SourceNoticeLine(
    wording: SourceNoticeWording,
    onOpenSources: () -> Unit,
    onRefreshSource: () -> Unit,
    modifier: Modifier,
    runIn: Boolean = false,
) {
    LumoTvSourceNotice(
        title = stringResource(wording.title),
        message = stringResource(wording.message),
        hint = wording.hint?.let { stringResource(it) },
        isError = wording.failed,
        actionLabel = stringResource(wording.action).takeIf { wording.actionable },
        onAction = onOpenSources,
        retryLabel = wording.retry?.let { stringResource(it) },
        onRetry = onRefreshSource,
        compact = true,
        runIn = runIn,
        modifier = modifier,
    )
}

/** How often the screen's clock moves: progress and the cyan line by the half minute. */
private const val CLOCK_TICK_MILLIS = 30_000L
