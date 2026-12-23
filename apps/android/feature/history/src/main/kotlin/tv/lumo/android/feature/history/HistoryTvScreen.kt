package tv.lumo.android.feature.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import tv.lumo.android.core.data.model.Channel
import tv.lumo.android.core.data.model.ContinueItem
import tv.lumo.android.core.designsystem.R as DesignR
import tv.lumo.android.core.designsystem.component.LumoPoster
import tv.lumo.android.core.designsystem.component.LumoTvButton
import tv.lumo.android.core.designsystem.component.LumoTvGridContentEnd
import tv.lumo.android.core.designsystem.component.LumoTvGridContentStart
import tv.lumo.android.core.designsystem.component.LumoTvGridPoster
import tv.lumo.android.core.designsystem.theme.LumoBrush
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.tv.lumoTvFocus
import tv.lumo.android.core.designsystem.tv.tvKeyHints
import tv.lumo.android.core.designsystem.tv.tvOkHint

/** Where a card of the history leads: every way out names another feature. */
data class HistoryActions(
    val onOpenFilm: (filmId: String) -> Unit,
    val onOpenSeries: (seriesId: String) -> Unit,
    val onPlayChannel: (channelId: String, name: String?) -> Unit,
)

/**
 * The History tab of the television's library (S21-02, `tv/lib.js`): in progress,
 * channels watched recently, films watched — in that order, an empty section not
 * drawn.
 *
 * `OK` opens a title's sheet, as on the home screen, and plays a channel. The
 * prototype's « Effacer l'historique » is not here: the contract has nothing that
 * erases it.
 *
 * @param focusOnArrival whether the content takes the focus when it appears: true
 * on arrival and on a return, false when `OK` on a tab brought it, since the focus
 * stays on that tab.
 */
@Composable
fun HistoryTvScreen(
    actions: HistoryActions,
    modifier: Modifier = Modifier,
    focusOnArrival: Boolean = true,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.refresh() }
    HistoryTvContent(state, actions, viewModel::refresh, modifier, focusOnArrival)
}

/** The screen over a plain state, so a focus test can drive it without Hilt. */
@Composable
internal fun HistoryTvContent(
    state: HistoryState,
    actions: HistoryActions,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    focusOnArrival: Boolean = true,
) {
    // The card last opened, saved with the back stack entry: a return lands on it.
    var openedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var arriving by remember { mutableStateOf(focusOnArrival) }
    // Decided once per arrival: the card opened from here must not become the
    // target while the screen is still up.
    val returnKey = remember { openedKey }
    val focus = remember { FocusRequester() }
    val target = if (arriving) returnKey?.takeIf { it in state.keys } ?: state.keys.firstOrNull() else null
    val list = rememberLazyListState()

    LaunchedEffect(target, state.phase) {
        if (target == null || state.phase != HistoryPhase.Ready) return@LaunchedEffect
        list.scrollToItem(state.sectionOf(target))
        repeat(FOCUS_TRIES) {
            withFrameNanos { }
            if (runCatching { focus.requestFocus() }.getOrDefault(false)) {
                arriving = false
                return@LaunchedEffect
            }
        }
        arriving = false
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(27.dp)
                .padding(start = LumoTvGridContentStart, end = LumoTvGridContentEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Note(
                stringResource(
                    when (state.failure.takeUnless { state.nothing }) {
                        HistoryFailure.Offline -> R.string.feature_history_offline_notice
                        HistoryFailure.Other -> R.string.feature_history_failed_notice
                        null -> R.string.feature_history_note
                    },
                ),
            )
            if (state.failure != null && !state.nothing) {
                LumoTvButton(text = stringResource(R.string.feature_history_retry), onClick = onRetry)
            }
        }
        when {
            state.phase == HistoryPhase.NoSource -> Message(title = stringResource(R.string.feature_history_no_source))
            state.phase == HistoryPhase.Loading -> Message(title = stringResource(R.string.feature_history_loading))
            state.nothing && state.failure != null -> Message(
                title = stringResource(R.string.feature_history_failed_title),
                body = stringResource(
                    if (state.failure == HistoryFailure.Offline) {
                        R.string.feature_history_offline_body
                    } else {
                        R.string.feature_history_failed_body
                    },
                ),
                action = stringResource(R.string.feature_history_retry),
                onAction = onRetry,
            )
            state.nothing -> Message(
                title = stringResource(R.string.feature_history_empty_title),
                body = stringResource(R.string.feature_history_empty_body),
            )
            else -> {
                fun open(key: String, action: () -> Unit) {
                    openedKey = key
                    action()
                }
                fun Modifier.targetOf(key: String) = if (key == target) focusRequester(focus) else this
                LazyColumn(
                    state = list,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = PaddingValues(top = 11.dp, bottom = 40.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    section(IN_PROGRESS, R.string.feature_history_in_progress, state.inProgress, { it.key }, target) {
                        InProgressCard(
                            item = it,
                            onClick = { open(it.key) { it.open(actions) } },
                            modifier = Modifier.targetOf(it.key),
                        )
                    }
                    section(CHANNELS, R.string.feature_history_channels, state.channels, { channelKey(it.id) }, target) {
                        val key = channelKey(it.id)
                        ChannelCard(
                            channel = it,
                            onClick = { open(key) { actions.onPlayChannel(it.id, it.name) } },
                            modifier = Modifier.targetOf(key),
                        )
                    }
                    section(FINISHED, R.string.feature_history_finished, state.finishedFilms, { finishedKey(it.id) }, target) {
                        val key = finishedKey(it.id)
                        LumoTvGridPoster(
                            posterUrl = it.posterUrl,
                            title = it.name,
                            inList = false,
                            progress = null,
                            seen = true,
                            seenLabel = stringResource(DesignR.string.lumo_tv_grid_seen),
                            onClick = { open(key) { actions.onOpenFilm(it.id) } },
                            modifier = Modifier
                                .targetOf(key)
                                .tvKeyHints(listOf(tvOkHint(stringResource(DesignR.string.lumo_tv_hint_details)))),
                        )
                    }
                }
            }
        }
    }
}

/** The position in the page of the section that holds [key]; empty sections take none. */
internal fun HistoryState.sectionOf(key: String): Int {
    val sections = listOf(
        inProgress.map { it.key },
        channels.map { channelKey(it.id) },
        finishedFilms.map { finishedKey(it.id) },
    ).filter { it.isNotEmpty() }
    return sections.indexOfFirst { key in it }.coerceAtLeast(0)
}

private fun ContinueItem.open(actions: HistoryActions) = when (this) {
    is ContinueItem.Film -> actions.onOpenFilm(resume.film.id)
    is ContinueItem.Show -> actions.onOpenSeries(resume.series.id)
    // Never listed here (`WatchedTitles.inProgress`).
    is ContinueItem.Unavailable -> Unit
}

/** A title, its count, and one row of cards. An empty section is not drawn. */
private fun <T> LazyListScope.section(
    id: String,
    title: Int,
    items: List<T>,
    keyOf: (T) -> String,
    target: String?,
    card: @Composable (T) -> Unit,
) {
    if (items.isEmpty()) return
    item(key = id) {
        val row = rememberLazyListState()
        LaunchedEffect(target) {
            val index = items.indexOfFirst { keyOf(it) == target }
            if (index > 0) row.scrollToItem(index)
        }
        Column {
            Row(
                modifier = Modifier.padding(start = LumoTvGridContentStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text(
                    text = stringResource(title),
                    style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    color = LumoColors.OnDark,
                )
                Text(
                    text = items.size.toString(),
                    style = TextStyle(fontSize = 9.5.sp, fontFamily = FontFamily.Monospace),
                    color = LumoColors.OnDarkMuted,
                )
            }
            LazyRow(
                state = row,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                // Room for the focus scale: a lazy row clips to its bounds.
                contentPadding = PaddingValues(start = LumoTvGridContentStart, end = LumoTvGridContentEnd, top = 12.dp, bottom = 12.dp),
            ) {
                items(items, key = { keyOf(it) }) { card(it) }
            }
        }
    }
}

/** `.card.cw`: the art cropped to 16:9, the title, what is left, and how far in. */
@Composable
private fun InProgressCard(item: ContinueItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val view = item.view()
    Box(
        modifier = modifier
            .size(IN_PROGRESS_WIDTH, IN_PROGRESS_HEIGHT)
            .onFocusChanged { focused = it.isFocused }
            .tvKeyHints(listOf(tvOkHint(stringResource(DesignR.string.lumo_tv_hint_details))))
            .lumoTvFocus(focused)
            .clip(LumoTvShapes.medium)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
    ) {
        // No title plate under the title: the card already writes it at its foot.
        LumoPoster(posterUrl = view.posterUrl, title = "", ratio = LANDSCAPE, modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(LumoColors.Ink.copy(alpha = 0f), LumoColors.Ink)))
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = view.title,
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = LumoColors.OnDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            view.subtitle?.let {
                Text(text = it, style = TextStyle(fontSize = 10.sp), color = LumoColors.OnDarkMuted, maxLines = 1)
            }
            view.fraction?.let {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(LumoColors.SurfaceRaised, CircleShape),
                ) {
                    Box(Modifier.fillMaxWidth(it).fillMaxHeight().background(LumoBrush.Brand, CircleShape))
                }
            }
        }
    }
}

private data class InProgressView(val title: String, val subtitle: String?, val posterUrl: String?, val fraction: Float?)

@Composable
private fun ContinueItem.view(): InProgressView = when (this) {
    is ContinueItem.Film -> {
        val duration = resume.progress.durationMs ?: resume.film.durationSeconds?.let { it * MILLIS }
        InProgressView(
            title = resume.film.name,
            subtitle = minutesLeft(resume.progress.positionMs, duration)?.let { stringResource(R.string.feature_history_left, it) },
            posterUrl = resume.film.posterUrl,
            fraction = fractionOf(resume.progress.positionMs, duration),
        )
    }
    is ContinueItem.Show -> {
        val episode = resume.episode
        val duration = episode.durationSeconds?.let { it * MILLIS }
        val number = stringResource(R.string.feature_history_episode, episode.seasonNumber, episode.episodeNumber)
        val rest = if (resume.positionMs <= 0L) {
            stringResource(R.string.feature_history_next_episode)
        } else {
            minutesLeft(resume.positionMs, duration)?.let { stringResource(R.string.feature_history_left, it) }
        }
        InProgressView(
            title = resume.series.name,
            subtitle = listOfNotNull(number, rest).joinToString(" · "),
            posterUrl = resume.series.posterUrl,
            fraction = fractionOf(resume.positionMs, duration),
        )
    }
    is ContinueItem.Unavailable -> InProgressView(title.orEmpty(), null, null, null)
}

/** Minutes left, one at least; null when the length is not known. */
internal fun minutesLeft(positionMs: Long, durationMs: Long?): Int? {
    if (durationMs == null || durationMs <= positionMs) return null
    return ((durationMs - positionMs) / MILLIS_PER_MINUTE).toInt().coerceAtLeast(1)
}

/**
 * How far in, 0 to 1. Null — no bar — when the length is not known, or when nothing
 * has been watched yet: the next episode of a series.
 */
internal fun fractionOf(positionMs: Long, durationMs: Long?): Float? =
    durationMs?.takeIf { it > 0 && positionMs > 0 }?.let { (positionMs.toFloat() / it).coerceIn(0f, 1f) }

/** The search's channel card: the number, then the name, no logo at this size. */
@Composable
private fun ChannelCard(channel: Channel, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .size(150.dp, 84.dp)
            .onFocusChanged { focused = it.isFocused }
            .tvKeyHints(listOf(tvOkHint(stringResource(DesignR.string.lumo_tv_hint_watch))))
            .lumoTvFocus(focused)
            .clip(LumoTvShapes.medium)
            .background(if (focused) LumoColors.SurfaceRaised else LumoColors.Surface)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        channel.number?.let {
            Text(
                text = it.toString(),
                style = TextStyle(fontSize = 9.5.sp, fontFamily = FontFamily.Monospace),
                color = LumoColors.OnDarkMuted,
            )
        }
        Text(
            text = channel.name,
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = LumoColors.OnDark,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Note(text: String) {
    Text(text = text, style = TextStyle(fontSize = 10.sp), color = LumoColors.OnDarkMuted, maxLines = 1)
}

/** `.lib-empty`. */
@Composable
private fun Message(title: String, body: String? = null, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        modifier = Modifier
            .padding(start = LumoTvGridContentStart, top = 26.dp)
            .widthIn(max = 520.dp),
    ) {
        Text(
            text = title,
            style = TextStyle(fontSize = 17.5.sp, fontWeight = FontWeight.SemiBold),
            color = LumoColors.OnDark,
        )
        body?.let {
            Text(
                text = it,
                style = TextStyle(fontSize = 12.sp),
                color = LumoColors.OnDarkMuted,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        action?.let {
            LumoTvButton(text = it, onClick = onAction, primary = true, modifier = Modifier.padding(top = 15.dp))
        }
    }
}

private const val IN_PROGRESS = "in-progress"
private const val CHANNELS = "channels"
private const val FINISHED = "finished"
private const val FOCUS_TRIES = 30
private const val LANDSCAPE = 16f / 9f
private val IN_PROGRESS_WIDTH = 210.dp
private val IN_PROGRESS_HEIGHT = 118.dp
private const val MILLIS = 1_000L
private const val MILLIS_PER_MINUTE = 60_000L
