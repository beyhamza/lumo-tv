package tv.lumo.android.feature.series

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tv.lumo.android.core.data.model.Episode
import tv.lumo.android.core.data.model.EpisodeProgress
import tv.lumo.android.core.data.model.PrimaryPlay
import tv.lumo.android.core.data.model.Season
import tv.lumo.android.core.data.model.SeriesTree
import tv.lumo.android.core.data.model.SheetPlay
import tv.lumo.android.core.designsystem.component.LumoPoster
import tv.lumo.android.core.designsystem.component.LumoTvPanelFocus
import tv.lumo.android.core.designsystem.component.LumoTvPanelItem
import tv.lumo.android.core.designsystem.component.LumoTvSheetBackdrop
import tv.lumo.android.core.designsystem.component.LumoTvSheetButton
import tv.lumo.android.core.designsystem.component.LumoTvSheetProgress
import tv.lumo.android.core.designsystem.component.LumoTvSidePanel
import tv.lumo.android.core.designsystem.component.LumoWatchlistButtonState
import tv.lumo.android.core.designsystem.theme.LumoBrush
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoMotion
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.tv.TvKeyHint
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.lumoTvFocus
import tv.lumo.android.core.designsystem.tv.lumoTvOnControl
import tv.lumo.android.core.designsystem.tv.tvKeyHints
import tv.lumo.android.core.designsystem.tv.tvMenuHint
import tv.lumo.android.core.designsystem.R as DesignR

/**
 * One series, on a television (US-15), full screen as the prototype draws it
 * (S20-03, `tv/vod.js`, `sheetHtml`'s series branch, `epCards`, `episodeOptions`).
 *
 * <h2>The top: the film sheet's</h2>
 *
 * The poster as a background, "Series", the title, the facts (year · seasons ·
 * category · ★ rating), three lines of synopsis, then the progress and the
 * actions. The main button **names its episode** — the one in progress, otherwise
 * the one after the last seen (`seriesSheetPlayOf`) — and has the arrival focus:
 * `OK OK` from the grid plays it. "+ My list" beside it.
 *
 * <h2>The bottom: seasons as tabs, episodes as cards</h2>
 *
 * `▼` reaches the season tabs (hidden below two seasons: a lone tab is a press
 * spent for nothing), and the episode row **follows a season as soon as it has
 * the focus**, after a short pause so that walking across ten seasons does not
 * redraw ten rows. `▼` again lands on the episode to watch, never on the first of
 * the season unless it is the one. The sheet opens on that episode's season.
 *
 * Each card is the series' poster (`Episode` has no image: S20-00) with the
 * number, "Seen" or a progress bar; the title and the running time under it. The
 * focused episode's title and summary are written under the row (`.sp-epinfo`).
 *
 * `OK` on a card plays it where it was left, or from the start. `Menu` opens its
 * options: play (or resume), play from the start, mark as seen, mark the season as
 * seen — the last two only with a known running time, and never undone (no "mark
 * as unseen" in 0.5.0: S20-00).
 */
@Composable
fun SeriesDetailTvScreen(
    seriesId: String,
    onPlay: (episodeId: String, title: String?, atMs: Long) -> Unit,
    onBack: (seriesId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SeriesDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val watchlist by viewModel.watchlistState.collectAsStateWithLifecycle()

    LaunchedEffect(seriesId) { viewModel.start(seriesId) }
    // Back from the player: the main button follows where the episode was left.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onShown() }

    var menuEpisode by remember { mutableStateOf<Episode?>(null) }
    // The card the menu was opened on, which gets the focus back when it closes.
    var menuReturnId by remember { mutableStateOf<String?>(null) }
    var menuReturnOwed by remember { mutableStateOf(false) }
    val menuReturn = remember { FocusRequester() }

    // BACK returns to the grid **and says which series was being looked at** (US-10).
    BackHandler(enabled = menuEpisode == null) { onBack(seriesId) }

    val series = state.series
    val tree = state.tree
    val sheetPlay = state.sheetPlay
    val unavailable = state.unavailable
    val treeFailed = tree == SeriesTree.Unavailable
    val first = remember { FocusRequester() }
    // The vertical moves are stated rather than left to the geometric search:
    // buttons ▼ open tab ▼ episode to watch, and back up the same way. The tabs
    // are not a focus group: as one, they handed the focus to the last card
    // focused instead of taking it (seen on the emulator, S20-03).
    val tabs = remember { FocusRequester() }
    val entry = remember { FocusRequester() }
    val hasTabs = ((tree as? SeriesTree.Loaded)?.seasons?.size ?: 0) >= 2
    val hasEpisodes = state.openSeason?.episodes?.isNotEmpty() == true
    val downFromTop = Modifier.focusProperties {
        down = when {
            hasTabs -> tabs
            hasEpisodes -> entry
            else -> FocusRequester.Default
        }
    }
    var low by remember { mutableStateOf(false) }
    var focusedEpisode by remember { mutableStateOf<Episode?>(null) }

    // The first button of the row has the arrival focus: the main one, or Retry
    // when nothing could be loaded. Keyed on which one it is, so that the focus
    // follows when the tree fails or comes back — unless it is down in the lower
    // part, where somebody is choosing an episode.
    val firstKind = when {
        unavailable != null || treeFailed -> 0
        tree is SeriesTree.Loaded && sheetPlay == null -> 2
        else -> 1
    }
    LaunchedEffect(firstKind, series != null) {
        if (series == null && unavailable == null) return@LaunchedEffect
        if (low) return@LaunchedEffect
        repeat(FOCUS_TRIES) {
            if (runCatching { first.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
            delay(FOCUS_RETRY_MILLIS)
        }
    }
    LaunchedEffect(menuReturnOwed, menuEpisode) {
        if (!menuReturnOwed || menuEpisode != null) return@LaunchedEffect
        repeat(FOCUS_TRIES) {
            if (runCatching { menuReturn.requestFocus() }.getOrDefault(false)) {
                menuReturnOwed = false
                return@LaunchedEffect
            }
            delay(FOCUS_RETRY_MILLIS)
        }
        menuReturnOwed = false
    }

    val lift by animateDpAsState(if (low) -LOW_LIFT else 0.dp, tween(LumoMotion.SlowMillis, easing = LumoMotion.Ease), label = "sheet-lift")
    val topAlpha by animateFloatAsState(if (low) LOW_TOP_ALPHA else 1f, tween(LumoMotion.SlowMillis, easing = LumoMotion.Ease), label = "sheet-top")

    val buttonHints = listOf(
        TvKeyHint("OK", stringResource(DesignR.string.lumo_tv_hint_choose)),
        TvKeyHint("▼", stringResource(R.string.feature_series_tv_hint_lower)),
        TvKeyHint(stringResource(DesignR.string.lumo_tv_key_back), stringResource(R.string.feature_series_tv_hint_close_sheet)),
    )

    Box(modifier = modifier.fillMaxSize().background(LumoColors.Ink)) {
        LumoTvSheetBackdrop(posterUrl = series?.posterUrl)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = BODY_START)
                .offset(y = lift),
        ) {
            Column(
                modifier = Modifier
                    .padding(top = TOP_Y)
                    .width(TOP_WIDTH)
                    .graphicsLayer { alpha = topAlpha },
            ) {
                Text(
                    text = stringResource(R.string.feature_series_tv_sheet_kicker).uppercase(),
                    color = LumoColors.Accent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.1.em,
                )
                Text(
                    text = series?.name.orEmpty(),
                    color = LumoColors.OnDark,
                    fontSize = 32.sp,
                    lineHeight = 34.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.02).em,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 5.dp, bottom = 9.dp),
                )
                series?.let {
                    val seasons = (tree as? SeriesTree.Loaded)?.seasons?.size?.takeIf { n -> n > 0 }
                    val facts = factsLine(
                        it.year,
                        seasons?.let { n -> pluralStringResource(R.plurals.feature_series_tv_seasons, n, n) },
                        state.categoryName,
                        it.rating,
                    )
                    if (facts.isNotEmpty()) Text(text = facts, color = LumoColors.OnDarkMuted, fontSize = 12.sp)
                }

                if (unavailable != null || treeFailed) {
                    val (title, body) = unavailableTitle(state)
                    Column(modifier = Modifier.padding(top = 11.dp)) {
                        Text(text = stringResource(title), color = LumoColors.OnDark, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(text = stringResource(body), color = LumoColors.OnDarkMuted, fontSize = 12.sp)
                    }
                } else {
                    series?.plot?.let { plot ->
                        Text(
                            text = plot,
                            color = LumoColors.OnDark,
                            fontSize = 12.5.sp,
                            lineHeight = 18.75.sp,
                            maxLines = SYNOPSIS_LINES,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = SYNOPSIS_WIDTH).padding(top = 11.dp, bottom = 7.dp),
                        )
                    }
                    sheetPlay?.let { (episode, play) -> ProgressLine(episode, play, state.progress, state.started) }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(ACTION_GAP),
                    modifier = Modifier.padding(top = 17.dp),
                ) {
                    when (firstKind) {
                        0 -> LumoTvSheetButton(
                            label = stringResource(R.string.feature_series_retry),
                            onClick = viewModel::retry,
                            primary = true,
                            focusRequester = first,
                            modifier = downFromTop.tvKeyHints(buttonHints),
                        )
                        1 -> {
                            val title = sheetPlay?.first?.let { episodePlayerTitle(it) }
                            LumoTvSheetButton(
                                label = sheetPlay
                                    ?.let { (episode, play) -> "▶ " + primaryLabel(episode, play, state.started) }
                                    ?: stringResource(R.string.feature_series_tv_loading),
                                onClick = { sheetPlay?.let { (e, p) -> onPlay(e.id, title, p.primary.startMs) } },
                                primary = true,
                                enabled = sheetPlay != null,
                                focusRequester = first,
                                modifier = downFromTop.tvKeyHints(buttonHints),
                            )
                        }
                    }
                    WatchlistActions(
                        state = watchlist.asButtonState(unavailable),
                        onToggle = viewModel::onWatchlistToggle,
                        onRetry = viewModel::onWatchlistRetry,
                        hints = buttonHints,
                        nav = downFromTop,
                        focusRequester = if (firstKind == 2) first else null,
                    )
                }
            }

            Lower(
                tree = tree,
                openSeason = state.openSeason,
                entryEpisodeId = state.entryEpisodeId,
                progress = state.progress,
                posterUrl = series?.posterUrl,
                seriesName = series?.name.orEmpty(),
                focusedEpisode = focusedEpisode,
                markSeenFailed = state.markSeenFailed,
                menuReturnId = menuReturnId,
                menuReturn = menuReturn,
                focus = SheetFocus(first = first, tabs = tabs, entry = entry, hasTabs = hasTabs, hasEpisodes = hasEpisodes),
                onSelectSeason = viewModel::onSeasonSelected,
                onFocusEpisode = { focusedEpisode = it },
                onFocusInside = { low = it },
                onPlay = onPlay,
                onMenu = {
                    menuReturnId = it.id
                    menuEpisode = it
                },
                modifier = Modifier.padding(top = LOW_Y),
            )
        }

        menuEpisode?.let { episode ->
            val close = {
                menuEpisode = null
                menuReturnOwed = true
            }
            BackHandler(onBack = close)
            val menuTitle = episodePlayerTitle(episode)
            EpisodeMenu(
                episode = episode,
                season = state.openSeason,
                progress = state.progress,
                onPlay = { atMs ->
                    menuEpisode = null
                    onPlay(episode.id, menuTitle, atMs)
                },
                onMarkSeen = { episodes ->
                    close()
                    viewModel.onMarkSeen(episodes)
                },
            )
        }
    }
}

/**
 * "▶ Resume S1 · E2", "▶ Play S1 · E3", "▶ Start S1 · E1", "▶ Watch again from
 * S1 · E1": the prototype's words. Where the episode resumes is on the line above.
 */
@Composable
private fun primaryLabel(episode: Episode, play: SheetPlay, started: Boolean): String {
    val tag = episodeTag(episode)
    return when (play.primary) {
        is PrimaryPlay.Resume -> stringResource(R.string.feature_series_tv_resume, tag)
        PrimaryPlay.WatchAgain -> stringResource(R.string.feature_series_tv_watch_again, tag)
        PrimaryPlay.Watch -> stringResource(if (started) R.string.feature_series_tv_play else R.string.feature_series_tv_start, tag)
    }
}

/**
 * `.sp-prog`: the bar and "S1 · E2 · "Title" · 20 min left" for an episode in
 * progress; "Next episode: S1 · E3 · "Title"" once something has been seen; nothing
 * for a series not started, nor for one seen to the end.
 */
@Composable
private fun ProgressLine(episode: Episode, play: SheetPlay, progress: Map<String, EpisodeProgress>, started: Boolean) {
    val named = episodeNamed(episode)
    when (val primary = play.primary) {
        is PrimaryPlay.Resume -> {
            val duration = progress[episode.id]?.durationMs ?: episode.durationSeconds?.let { it * 1_000L }
            if (duration != null && duration > 0) {
                val left = minutesLabel((duration - primary.positionMs) / 1_000L)
                LumoTvSheetProgress(
                    text = stringResource(R.string.feature_series_tv_progress_resume, named, left),
                    fraction = primary.positionMs.toFloat() / duration,
                    modifier = Modifier.padding(top = 11.dp),
                )
            }
        }
        PrimaryPlay.Watch -> if (started) {
            LumoTvSheetProgress(
                text = stringResource(R.string.feature_series_tv_progress_next, named),
                modifier = Modifier.padding(top = 11.dp),
            )
        }
        PrimaryPlay.WatchAgain -> Unit
    }
}

/** "+ My list" or "✓ In my list", and "Retry" beside it, as on the film sheet. */
@Composable
private fun WatchlistActions(
    state: LumoWatchlistButtonState,
    onToggle: () -> Unit,
    onRetry: () -> Unit,
    hints: List<TvKeyHint>,
    nav: Modifier,
    focusRequester: FocusRequester?,
) {
    LumoTvSheetButton(
        label = when (state.inList) {
            true -> stringResource(DesignR.string.lumo_watchlist_in)
            false -> stringResource(R.string.feature_series_tv_list_add)
            null -> stringResource(DesignR.string.lumo_watchlist_checking)
        },
        onClick = onToggle,
        enabled = state.enabled && state.inList != null,
        focusRequester = focusRequester,
        modifier = nav.tvKeyHints(hints),
    )
    if (state.retryable) {
        LumoTvSheetButton(
            label = stringResource(DesignR.string.lumo_watchlist_retry),
            onClick = onRetry,
            modifier = nav.tvKeyHints(hints),
        )
    }
}

/** `.sp-low`: the season tabs, the episode row and the focused episode's summary. */
@Composable
private fun Lower(
    tree: SeriesTree,
    openSeason: Season?,
    entryEpisodeId: String?,
    progress: Map<String, EpisodeProgress>,
    posterUrl: String?,
    seriesName: String,
    focusedEpisode: Episode?,
    markSeenFailed: Boolean,
    menuReturnId: String?,
    menuReturn: FocusRequester,
    focus: SheetFocus,
    onSelectSeason: (Int) -> Unit,
    onFocusEpisode: (Episode?) -> Unit,
    onFocusInside: (Boolean) -> Unit,
    onPlay: (String, String?, Long) -> Unit,
    onMenu: (Episode) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Measured past the bottom of the screen: the block is taller than what is left
    // under it, and the lift brings the rest into view when the focus is down here.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight(align = Alignment.Top, unbounded = true)
            .onFocusChanged { onFocusInside(it.hasFocus) },
    ) {
        when (tree) {
            SeriesTree.Idle, SeriesTree.Unavailable -> Unit
            SeriesTree.Loading -> Text(
                text = stringResource(R.string.feature_series_tv_loading),
                color = LumoColors.OnDarkMuted,
                fontSize = 12.sp,
            )
            is SeriesTree.Loaded -> if (tree.seasons.isEmpty()) {
                Text(
                    text = stringResource(R.string.feature_series_no_seasons_title),
                    color = LumoColors.OnDark,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.feature_series_no_seasons_body),
                    color = LumoColors.OnDarkMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.widthIn(max = SYNOPSIS_WIDTH),
                )
            } else {
                SeasonTabs(tree.seasons, openSeason, focus, onSelectSeason)
                Episodes(
                    season = openSeason,
                    entryEpisodeId = entryEpisodeId,
                    progress = progress,
                    posterUrl = posterUrl,
                    seriesName = seriesName,
                    menuReturnId = menuReturnId,
                    menuReturn = menuReturn,
                    focus = focus,
                    onFocusEpisode = onFocusEpisode,
                    onPlay = onPlay,
                    onMenu = onMenu,
                )
                EpisodeInfo(
                    episode = focusedEpisode?.takeIf { e -> openSeason?.episodes?.any { it.id == e.id } == true },
                    note = if (markSeenFailed) stringResource(R.string.feature_series_tv_mark_seen_failed) else null,
                    countMismatch = openSeason?.let { s ->
                        s.episodeCount?.takeIf { it != s.episodes.size }?.let { claimed ->
                            stringResource(R.string.feature_series_episode_count_mismatch, s.episodes.size, claimed)
                        }
                    },
                )
            }
        }
    }
}

/**
 * `.sp-seasons`: one pill a season, the open one in cyan. The row is entered on
 * the open season, whichever pill is level with the button above; and the
 * episodes follow a season [SEASON_FOLLOW_MILLIS] after it took the focus.
 */
@Composable
private fun SeasonTabs(seasons: List<Season>, openSeason: Season?, focus: SheetFocus, onSelectSeason: (Int) -> Unit) {
    if (seasons.size < 2) return
    var focusedSeason by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(focusedSeason) {
        val number = focusedSeason ?: return@LaunchedEffect
        delay(SEASON_FOLLOW_MILLIS)
        if (number != openSeason?.seasonNumber) onSelectSeason(number)
    }
    val hints = listOf(
        TvKeyHint("◀ ▶", stringResource(DesignR.string.lumo_tv_hint_choose)),
        TvKeyHint("▼", stringResource(R.string.feature_series_tv_hint_lower)),
        TvKeyHint(stringResource(DesignR.string.lumo_tv_key_back), stringResource(R.string.feature_series_tv_hint_close_sheet)),
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(SEASON_GAP),
        modifier = Modifier
            .offset(x = -TRACK_PAD)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = TRACK_PAD, vertical = 4.dp),
    ) {
        seasons.forEach { season ->
            val isOpen = season.seasonNumber == openSeason?.seasonNumber
            SeasonPill(
                label = stringResource(R.string.feature_series_season, season.seasonNumber),
                selected = isOpen,
                onFocused = { focusedSeason = season.seasonNumber },
                onClick = { onSelectSeason(season.seasonNumber) },
                modifier = (if (isOpen) Modifier.focusRequester(focus.tabs) else Modifier)
                    .focusProperties {
                        up = focus.first
                        down = if (focus.hasEpisodes) focus.entry else FocusRequester.Default
                    }
                    .tvKeyHints(hints),
            )
        }
    }
}

/** `.pill`, `.pill.is-sel`: cyan on a faint cyan when open, light when focused. */
@Composable
private fun SeasonPill(label: String, selected: Boolean, onFocused: () -> Unit, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .lumoTvControlFocus(focused, shape = CircleShape, rest = if (selected) SELECTED_PILL else LumoColors.Surface)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .height(27.dp)
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
            color = lumoTvOnControl(focused, if (selected) LumoColors.Accent else LumoColors.OnDarkMuted),
            maxLines = 1,
        )
    }
}

/**
 * `.sp-track.eps`: the season's episodes as cards. Entered on the episode to
 * watch (`.is-next`); when the focus leaves the row, the row goes back to it, so
 * that the next `▼` finds it drawn.
 */
@Composable
private fun Episodes(
    season: Season?,
    entryEpisodeId: String?,
    progress: Map<String, EpisodeProgress>,
    posterUrl: String?,
    seriesName: String,
    menuReturnId: String?,
    menuReturn: FocusRequester,
    focus: SheetFocus,
    onFocusEpisode: (Episode?) -> Unit,
    onPlay: (String, String?, Long) -> Unit,
    onMenu: (Episode) -> Unit,
) {
    val episodes = season?.episodes.orEmpty()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val entryIndex = episodes.indexOfFirst { it.id == entryEpisodeId }.coerceAtLeast(0)
    var inside by remember { mutableStateOf(false) }

    LaunchedEffect(season?.seasonNumber, entryIndex) {
        if (!inside && episodes.isNotEmpty()) listState.scrollToItem(entryIndex)
    }

    val hints = listOf(
        TvKeyHint("OK", stringResource(DesignR.string.lumo_tv_hint_watch)),
        tvMenuHint(stringResource(DesignR.string.lumo_tv_hint_options)),
        TvKeyHint(stringResource(DesignR.string.lumo_tv_key_back), stringResource(R.string.feature_series_tv_hint_close_sheet)),
    )
    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(TRACK_GAP),
        contentPadding = PaddingValues(horizontal = TRACK_PAD, vertical = TRACK_PAD),
        modifier = Modifier
            .offset(x = -TRACK_PAD)
            .onFocusChanged {
                if (inside && !it.hasFocus) {
                    onFocusEpisode(null)
                    scope.launch { listState.scrollToItem(entryIndex) }
                }
                inside = it.hasFocus
            },
    ) {
        itemsIndexed(episodes, key = { _, e -> e.id }) { index, episode ->
            val row = progress[episode.id]
            val title = episodePlayerTitle(episode)
            EpisodeCard(
                episode = episode,
                progress = row,
                posterUrl = posterUrl,
                seriesName = seriesName,
                onFocused = { onFocusEpisode(episode) },
                onClick = { onPlay(episode.id, title, row.rowStartMs(episode)) },
                onMenu = { onMenu(episode) },
                modifier = Modifier
                    .then(if (index == entryIndex) Modifier.focusRequester(focus.entry) else Modifier)
                    .focusProperties { up = if (focus.hasTabs) focus.tabs else focus.first }
                    .then(if (episode.id == menuReturnId) Modifier.focusRequester(menuReturn) else Modifier)
                    .tvKeyHints(hints),
            )
        }
    }
}

/**
 * `.card.ep`: the series' poster, the number in the corner, "Seen" or a bar; the
 * title and "45 min · 20 min left" under it.
 */
@Composable
private fun EpisodeCard(
    episode: Episode,
    progress: EpisodeProgress?,
    posterUrl: String?,
    seriesName: String,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val seen = progress?.finished == true
    val fraction = progress?.takeIf { !seen }?.let { row ->
        (row.durationMs ?: episode.durationSeconds?.let { it * 1_000L })
            ?.takeIf { it > 0 }
            ?.let { (row.positionMs.toFloat() / it).coerceIn(0f, 1f) }
    }
    Column(
        modifier = modifier
            .width(CARD_WIDTH)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .onKeyEvent { event ->
                if (event.key != Key.Menu) return@onKeyEvent false
                if (event.type == KeyEventType.KeyUp) onMenu()
                true
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
    ) {
        Box(modifier = Modifier.fillMaxWidth().lumoTvFocus(focused)) {
            LumoPoster(
                posterUrl = posterUrl,
                title = seriesName,
                shape = LumoTvShapes.medium,
                ratio = CARD_RATIO,
                modifier = Modifier.fillMaxWidth(),
            ) {
                CardMarks(number = episode.episodeNumber, seen = seen, fraction = fraction)
            }
        }
        Text(
            text = episode.name ?: stringResource(R.string.feature_series_episode, episode.episodeNumber),
            color = LumoColors.OnDark,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 7.dp),
        )
        val duration = episode.durationSeconds?.takeIf { it > 0 }
        val sub = listOfNotNull(
            duration?.let { minutesLabel(it) },
            if (fraction != null && duration != null && progress != null) {
                stringResource(R.string.feature_series_tv_remaining, minutesLabel(duration - progress.positionMs / 1_000L))
            } else {
                null
            },
        ).joinToString(" · ")
        Text(text = sub, color = LumoColors.OnDarkMuted, fontSize = 9.5.sp, maxLines = 1)
    }
}

/** `.ep-n`, `.seen-tag`, `.card.ep .bar.mini`. */
@Composable
private fun BoxScope.CardMarks(number: Int, seen: Boolean, fraction: Float?) {
    // A veil, so that the number reads on any poster.
    Box(modifier = Modifier.matchParentSize().background(CARD_VEIL))
    Text(
        text = number.toString(),
        style = TextStyle(
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            shadow = Shadow(color = Color.Black.copy(alpha = 0.7f), blurRadius = 12f),
        ),
        color = LumoColors.OnDark,
        modifier = Modifier.align(Alignment.BottomStart).padding(start = 7.dp, bottom = 4.dp),
    )
    if (seen) {
        Text(
            text = stringResource(DesignR.string.lumo_tv_grid_seen),
            style = TextStyle(fontSize = 8.sp, fontWeight = FontWeight.SemiBold),
            color = LumoColors.OnDarkMuted,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
                .background(SEEN_BACKGROUND, RoundedCornerShape(4.dp))
                .padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
    if (fraction != null) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 28.dp, end = 6.dp, bottom = 8.dp)
                .fillMaxWidth()
                .height(2.5.dp)
                .background(BAR_TRACK, CircleShape),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction.coerceIn(MIN_PROGRESS, 1f))
                    .background(LumoBrush.Brand, CircleShape),
            )
        }
    }
}

/** `.sp-epinfo`: "S1 · E2 · Title" in bold, the summary under it. */
@Composable
private fun EpisodeInfo(episode: Episode?, note: String?, countMismatch: String?) {
    Column(modifier = Modifier.padding(top = 3.dp).widthIn(max = EPINFO_WIDTH).heightIn(min = EPINFO_MIN_HEIGHT)) {
        if (episode != null) {
            Text(
                text = listOfNotNull(episodeTag(episode), episode.name).joinToString(" · "),
                color = LumoColors.OnDark,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 3.dp),
            )
            episode.plot?.let {
                Text(text = it, color = LumoColors.OnDarkMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        note?.let { Text(text = it, color = LumoColors.Error, fontSize = 10.5.sp, modifier = Modifier.padding(top = 4.dp)) }
        if (episode == null) {
            countMismatch?.let { Text(text = it, color = LumoColors.OnDarkMuted, fontSize = 10.5.sp) }
        }
    }
}

/**
 * Menu on an episode (`episodeOptions`): play or resume, play from the start,
 * mark it as seen, mark its season as seen. The two marks only where a running
 * time makes "seen" mean something, and only for what is not seen yet.
 */
@Composable
private fun EpisodeMenu(
    episode: Episode,
    season: Season?,
    progress: Map<String, EpisodeProgress>,
    onPlay: (Long) -> Unit,
    onMarkSeen: (List<Episode>) -> Unit,
) {
    val firstItem = remember { FocusRequester() }
    var landed by remember { mutableStateOf(false) }
    LumoTvPanelFocus(firstItem) { landed }
    val resumeAt = progress[episode.id].rowStartMs(episode)
    val seasonEpisodes = season?.episodes?.takeIf { list -> list.any { it.id == episode.id } }.orEmpty()

    LumoTvSidePanel(
        kicker = episodeTag(episode),
        title = episode.name ?: stringResource(R.string.feature_series_episode, episode.episodeNumber),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            LumoTvPanelItem(
                icon = "▶",
                label = if (resumeAt > 0L) {
                    stringResource(R.string.feature_series_episode_resume_at, resumeAt.asSheetClock())
                } else {
                    stringResource(R.string.feature_series_tv_play_episode)
                },
                onClick = { onPlay(resumeAt) },
                focusRequester = firstItem,
                onFocusChange = { if (it) landed = true },
            )
            if (resumeAt > 0L) {
                LumoTvPanelItem(icon = "↺", label = stringResource(R.string.feature_series_tv_play_from_start), onClick = { onPlay(0L) })
            }
            if (episode.markableSeen(progress[episode.id])) {
                LumoTvPanelItem(
                    icon = "✓",
                    label = stringResource(R.string.feature_series_tv_mark_seen),
                    onClick = { onMarkSeen(listOf(episode)) },
                )
            }
            if (seasonEpisodes.any { it.markableSeen(progress[it.id]) }) {
                LumoTvPanelItem(
                    icon = "✓",
                    label = stringResource(R.string.feature_series_tv_mark_season_seen, episode.seasonNumber),
                    onClick = { onMarkSeen(seasonEpisodes) },
                )
            }
        }
    }
}

/** The sheet's three vertical stops: the first button, the open tab, the episode to watch. */
private class SheetFocus(
    val first: FocusRequester,
    val tabs: FocusRequester,
    val entry: FocusRequester,
    val hasTabs: Boolean,
    val hasEpisodes: Boolean,
)

/** "S1 · E2". */
@Composable
private fun episodeTag(episode: Episode): String =
    stringResource(R.string.feature_series_tv_episode_tag, episode.seasonNumber, episode.episodeNumber)

/** "S1 · E2 · "Title"", or "S1 · E2" for an episode without a name. */
@Composable
private fun episodeNamed(episode: Episode): String {
    val tag = episodeTag(episode)
    return episode.name?.let { stringResource(R.string.feature_series_tv_episode_named, tag, it) } ?: tag
}

/** "45 min", rounded up below a minute so that nothing reads "0 min". */
@Composable
private fun minutesLabel(seconds: Long): String =
    stringResource(R.string.feature_series_minutes, ((seconds + 59) / 60).coerceAtLeast(1L).toInt())

/** `.sp-body { left: 120px }`, `.sp-top { top: 100px; width: 1140px }`: the film sheet's. */
private val BODY_START = 60.dp
private val TOP_Y = 50.dp
private val TOP_WIDTH = 570.dp
private val SYNOPSIS_WIDTH = 520.dp
private val ACTION_GAP = 9.dp

/** `.sp-low { top: 720px }`, lifted by 300px when the focus is down there. */
private val LOW_Y = 360.dp
private val LOW_LIFT = 150.dp
private const val LOW_TOP_ALPHA = 0.35f

/** `.sp-seasons { gap: 10px }`, `.sp-track { gap: 28px }`, `.sp-track-vp { padding: 24px }`. */
private val SEASON_GAP = 5.dp
private val TRACK_GAP = 14.dp
private val TRACK_PAD = 12.dp

/** `.card.ep { width: 360px }`, `.frame { height: 203px }`. */
private val CARD_WIDTH = 180.dp
private const val CARD_RATIO = 360f / 203f

/** `.sp-epinfo { max-width: 1400px; min-height: 80px }`. */
private val EPINFO_WIDTH = 700.dp
private val EPINFO_MIN_HEIGHT = 40.dp

/** `rgba(110, 231, 240, .12)`. */
private val SELECTED_PILL = Color(0x1F6EE7F0)
private val SEEN_BACKGROUND = Color(0xBF0D0C12)
private val BAR_TRACK = Color(0x2EFFFFFF)
private val CARD_VEIL = Color(0x330D0C12)
private const val MIN_PROGRESS = 0.04f

/** `selectSeason` waits 200 ms: walking across seasons does not redraw each row. */
private const val SEASON_FOLLOW_MILLIS = 200L

/** Three lines (`-webkit-line-clamp: 3`): the rest is on the phone. */
private const val SYNOPSIS_LINES = 3

private const val FOCUS_TRIES = 10
private const val FOCUS_RETRY_MILLIS = 50L
