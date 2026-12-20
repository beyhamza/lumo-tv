package tv.lumo.android.feature.vod

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import tv.lumo.android.core.data.SheetUnavailable
import tv.lumo.android.core.data.model.PrimaryPlay
import tv.lumo.android.core.data.model.VodItem
import tv.lumo.android.core.designsystem.component.LumoTvGridPoster
import tv.lumo.android.core.designsystem.component.LumoTvSheetBackdrop
import tv.lumo.android.core.designsystem.component.LumoTvSheetButton
import tv.lumo.android.core.designsystem.component.LumoTvSheetProgress
import tv.lumo.android.core.designsystem.component.LumoWatchlistButtonState
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoMotion
import tv.lumo.android.core.designsystem.tv.TvKeyHint
import tv.lumo.android.core.designsystem.tv.tvKeyHints
import tv.lumo.android.core.designsystem.R as DesignR

/**
 * One film, on a television (US-13), full screen as the prototype draws it (S20-02,
 * `tv/vod.js`, `sheetHtml`).
 *
 * <h2>What is on it</h2>
 *
 * The source's poster as a background over the right two thirds (the contract has
 * no backdrop), "Film", the title, the facts line of the grid (year · running time
 * · category · ★ rating), three lines of synopsis, the progress, then the actions
 * in a row. Below, "In the same genre": the films of the same category.
 *
 * No audio or subtitle languages: the contract states none before playback
 * (S20-00), and announcing tracks the player will then contradict is worse than
 * announcing none.
 *
 * <h2>The actions, and the arrival focus</h2>
 *
 * **The main button says what it will do** — Watch, Resume at 52:00, Watch again —
 * and has the focus on arrival: `OK OK` from the grid plays. "Start over" stands
 * beside it when there is a position; the player never asks. Then "+ My list" and
 * "✓ Mark as seen", the latter only with a known running time and never undone
 * (no "mark as unseen" in 0.5.0: S20-00).
 *
 * `◀ ▶` walk the row, `▼` goes down to the row of films and lifts the top of the
 * sheet out of the way, `BACK` closes the sheet and the grid comes back on the
 * film. There is no rail on this screen, as in the prototype: the sheet covers it.
 */
@Composable
fun VodDetailTvScreen(
    filmId: String,
    onPlay: (filmId: String, sourceId: String, title: String?, atMs: Long) -> Unit,
    onBack: (filmId: String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenFilm: (filmId: String) -> Unit = {},
    viewModel: VodDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val watchlist by viewModel.watchlistState.collectAsStateWithLifecycle()
    val similar = viewModel.similar.collectAsLazyPagingItems()

    LaunchedEffect(filmId) { viewModel.start(filmId) }
    // Back from the player: "Resume at…" follows where the film was left (S12-03).
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onShown() }

    // BACK returns to the grid **and says which film was being looked at** (US-10).
    BackHandler { onBack(filmId) }

    val play = remember { FocusRequester() }
    val retry = remember { FocusRequester() }
    val film = state.film
    val sheetPlay = state.play
    val unavailable = state.unavailable
    val resumeAt = (sheetPlay.primary as? PrimaryPlay.Resume)?.positionMs
    var low by remember { mutableStateOf(false) }

    // Keyed on the offer and on the film being there: the resume button appears a
    // moment after the first frame, and a request made before the film is cached
    // fails quietly (S11-04). Keyed on "seen" too: marking the film as seen takes
    // its button away, and the focus goes back to the main one, now "Watch again".
    LaunchedEffect(resumeAt, film != null, state.seen) {
        if (film == null) return@LaunchedEffect
        repeat(FOCUS_TRIES) {
            if (runCatching { play.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
            delay(FOCUS_RETRY_MILLIS)
        }
    }
    // Nothing cached and the fetch failed (BUG-S11-06-04): the retry takes the focus.
    LaunchedEffect(unavailable) {
        if (unavailable != null) runCatching { retry.requestFocus() }
    }

    val lift by animateDpAsState(if (low) -LOW_LIFT else 0.dp, tween(LumoMotion.SlowMillis, easing = LumoMotion.Ease), label = "sheet-lift")
    val topAlpha by animateFloatAsState(if (low) LOW_TOP_ALPHA else 1f, tween(LumoMotion.SlowMillis, easing = LumoMotion.Ease), label = "sheet-top")

    val buttonHints = listOf(
        TvKeyHint("OK", stringResource(DesignR.string.lumo_tv_hint_choose)),
        TvKeyHint("▼", stringResource(R.string.feature_vod_tv_hint_lower)),
        TvKeyHint(stringResource(DesignR.string.lumo_tv_key_back), stringResource(R.string.feature_vod_tv_hint_close_sheet)),
    )

    Box(modifier = modifier.fillMaxSize().background(LumoColors.Ink)) {
        LumoTvSheetBackdrop(posterUrl = film?.posterUrl)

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
                    text = stringResource(R.string.feature_vod_tv_sheet_kicker).uppercase(),
                    color = LumoColors.Accent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.1.em,
                )
                Text(
                    text = film?.name.orEmpty(),
                    color = LumoColors.OnDark,
                    fontSize = 32.sp,
                    lineHeight = 34.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.02).em,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 5.dp, bottom = 9.dp),
                )
                film?.let {
                    val facts = factsLine(it.year, durationLabel(it.durationSeconds), state.categoryName, it.rating)
                    if (facts.isNotEmpty()) Text(text = facts, color = LumoColors.OnDarkMuted, fontSize = 12.sp)
                }

                if (unavailable != null) {
                    Unavailable(unavailable)
                } else {
                    Text(
                        text = when {
                            film?.plot != null -> film.plot!!
                            state.loadingSynopsis -> stringResource(R.string.feature_vod_synopsis_loading)
                            film != null -> stringResource(R.string.feature_vod_synopsis_none)
                            else -> ""
                        },
                        color = if (film?.plot != null) LumoColors.OnDark else LumoColors.OnDarkMuted,
                        fontSize = 12.5.sp,
                        lineHeight = 18.75.sp,
                        maxLines = SYNOPSIS_LINES,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = SYNOPSIS_WIDTH).padding(top = 11.dp, bottom = 7.dp),
                    )
                }

                ProgressLine(state.resumeFrom?.positionMs, state.durationMs, state.seen, resumeAt != null)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(ACTION_GAP),
                    modifier = Modifier.padding(top = 17.dp),
                ) {
                    if (unavailable != null) {
                        LumoTvSheetButton(
                            label = stringResource(R.string.feature_vod_detail_retry),
                            onClick = viewModel::retry,
                            primary = true,
                            focusRequester = retry,
                            modifier = Modifier.tvKeyHints(buttonHints),
                        )
                        return@Row
                    }
                    LumoTvSheetButton(
                        label = "▶ " + primaryLabel(sheetPlay.primary) { it.asTvClock() },
                        onClick = { film?.let { onPlay(it.id, it.sourceId, it.name, sheetPlay.primary.startMs) } },
                        primary = true,
                        enabled = film != null,
                        focusRequester = play,
                        modifier = Modifier.tvKeyHints(buttonHints),
                    )
                    if (sheetPlay.startOver) {
                        LumoTvSheetButton(
                            label = "↺ " + stringResource(R.string.feature_vod_start_over),
                            onClick = { film?.let { onPlay(it.id, it.sourceId, it.name, 0L) } },
                            enabled = film != null,
                            modifier = Modifier.tvKeyHints(buttonHints),
                        )
                    }
                    WatchlistActions(
                        state = watchlist.asButtonState(unavailable),
                        onToggle = viewModel::onWatchlistToggle,
                        onRetry = viewModel::onWatchlistRetry,
                        hints = buttonHints,
                    )
                    if (state.durationMs != null && !state.seen && film != null) {
                        LumoTvSheetButton(
                            label = stringResource(
                                if (state.markSeenFailed) R.string.feature_vod_tv_mark_seen_retry else R.string.feature_vod_tv_mark_seen,
                            ),
                            onClick = viewModel::onMarkSeen,
                            enabled = !state.markingSeen,
                            modifier = Modifier.tvKeyHints(buttonHints),
                        )
                    }
                }
            }

            val others = similar.itemSnapshotList.items.filter { it.id != filmId }.take(SIMILAR_MAX)
            if (others.isNotEmpty()) {
                Similar(
                    films = others,
                    onOpen = onOpenFilm,
                    onFocusInside = { low = it },
                    modifier = Modifier.padding(top = LOW_Y),
                )
            }
        }
    }
}

/** "Seen", or the bar and "N min left" for a film with a position (`.sp-prog`). */
@Composable
private fun ProgressLine(positionMs: Long?, durationMs: Long?, seen: Boolean, resumable: Boolean) {
    when {
        seen -> LumoTvSheetProgress(
            text = stringResource(R.string.feature_vod_tv_seen),
            modifier = Modifier.padding(top = 11.dp),
        )
        resumable && positionMs != null && durationMs != null -> {
            val left = ((durationMs - positionMs) / 1_000L).toInt()
            LumoTvSheetProgress(
                text = stringResource(R.string.feature_vod_tv_remaining, durationLabel(left).orEmpty()),
                fraction = positionMs.toFloat() / durationMs,
                modifier = Modifier.padding(top = 11.dp),
            )
        }
    }
}

/**
 * "+ My list" or "✓ In my list", and "Retry" beside it when the last change was
 * not confirmed. While the membership is not known the button says so and waits.
 */
@Composable
private fun WatchlistActions(
    state: LumoWatchlistButtonState,
    onToggle: () -> Unit,
    onRetry: () -> Unit,
    hints: List<TvKeyHint>,
) {
    LumoTvSheetButton(
        label = when (state.inList) {
            true -> stringResource(DesignR.string.lumo_watchlist_in)
            false -> stringResource(R.string.feature_vod_tv_list_add)
            null -> stringResource(DesignR.string.lumo_watchlist_checking)
        },
        onClick = onToggle,
        enabled = state.enabled && state.inList != null,
        modifier = Modifier.tvKeyHints(hints),
    )
    if (state.retryable) {
        LumoTvSheetButton(
            label = stringResource(DesignR.string.lumo_watchlist_retry),
            onClick = onRetry,
            modifier = Modifier.tvKeyHints(hints),
        )
    }
}

@Composable
private fun Unavailable(reason: SheetUnavailable) {
    Column(modifier = Modifier.padding(top = 11.dp)) {
        Text(
            text = stringResource(
                when (reason) {
                    SheetUnavailable.Offline -> R.string.feature_vod_detail_offline_title
                    SheetUnavailable.Failed -> R.string.feature_vod_detail_failed_title
                },
            ),
            color = LumoColors.OnDark,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(
                when (reason) {
                    SheetUnavailable.Offline -> R.string.feature_vod_detail_offline_body
                    SheetUnavailable.Failed -> R.string.feature_vod_detail_failed_body
                },
            ),
            color = LumoColors.OnDarkMuted,
            fontSize = 12.sp,
        )
    }
}

/**
 * "In the same genre" (`.sp-low`): the films of the same category, OK opens that
 * film's sheet over this one. The genre is the source's category (S20-00).
 */
@Composable
private fun Similar(
    films: List<VodItem>,
    onOpen: (String) -> Unit,
    onFocusInside: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val seenLabel = stringResource(DesignR.string.lumo_tv_grid_seen)
    val hints = listOf(TvKeyHint("OK", stringResource(DesignR.string.lumo_tv_hint_details)))
    Column(modifier = modifier.fillMaxWidth().onFocusChanged { onFocusInside(it.hasFocus) }) {
        Text(
            text = stringResource(R.string.feature_vod_tv_similar),
            color = LumoColors.OnDarkMuted,
            fontSize = 12.sp,
            modifier = Modifier.padding(bottom = 2.dp),
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(SIMILAR_GAP),
            contentPadding = PaddingValues(vertical = SIMILAR_PAD, horizontal = SIMILAR_PAD),
            modifier = Modifier.offset(x = -SIMILAR_PAD),
        ) {
            items(films, key = { it.id }) { film ->
                LumoTvGridPoster(
                    posterUrl = film.posterUrl,
                    title = film.name,
                    inList = false,
                    progress = null,
                    seen = false,
                    seenLabel = seenLabel,
                    onClick = { onOpen(film.id) },
                    modifier = Modifier.tvKeyHints(hints),
                )
            }
        }
    }
}

/** The player's formatter: "resume at 20:14" must read as the scrubber's number. */
private fun Long.asTvClock(): String {
    val totalSeconds = (this / 1_000L).coerceAtLeast(0L)
    val seconds = totalSeconds % 60
    val minutes = (totalSeconds / 60) % 60
    val hours = totalSeconds / 3_600

    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

/** `.sp-body { left: 120px }`, `.sp-top { top: 100px; width: 1140px }`. */
private val BODY_START = 60.dp
private val TOP_Y = 50.dp
private val TOP_WIDTH = 570.dp
private val SYNOPSIS_WIDTH = 520.dp
private val ACTION_GAP = 9.dp

/** `.sp-low { top: 720px }`, lifted by 300px when the focus is down there. */
private val LOW_Y = 360.dp
private val LOW_LIFT = 150.dp
private const val LOW_TOP_ALPHA = 0.35f
private val SIMILAR_GAP = 14.dp
private val SIMILAR_PAD = 12.dp
private const val SIMILAR_MAX = 14

/** Three lines (`-webkit-line-clamp: 3`): the rest is on the phone. */
private const val SYNOPSIS_LINES = 3

private const val FOCUS_TRIES = 10
private const val FOCUS_RETRY_MILLIS = 50L
