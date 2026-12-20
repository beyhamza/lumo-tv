package tv.lumo.android.core.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import tv.lumo.android.core.designsystem.component.LumoTvButton
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoBrush
import tv.lumo.android.core.designsystem.tv.tvOverscan
import tv.lumo.android.core.player.PlaybackProgress
import tv.lumo.android.core.player.R
import tv.lumo.android.core.player.SeekAvailability

/**
 * The control bar of the film and episode players on a television (S20-04), as the
 * prototype draws it (`.vplayer` in `docs/design/prototypes/tv/vod.js`).
 *
 * The bar opens with the player and leaves after five seconds of **playing**
 * without a key. It never leaves otherwise — paused, buffering, ended: a picture
 * that does not move is somebody who has stopped to look at the bar. `playing` is
 * [tv.lumo.android.core.player.PlaybackState.Playing] alone, since the player
 * reports a buffer and the end as paused as well.
 *
 * <h2>Three stops for the focus</h2>
 *
 * - **the picture**, while the bar is hidden. `OK` plays or pauses, any arrow
 *   opens the bar on the progress bar, and `◀` `▶` seek at once;
 * - **the progress bar**: `◀` `▶` seek, `OK` plays or pauses, `▼` goes to the
 *   buttons;
 * - **the buttons**: Play/Pause, Audio and subtitles, From the beginning. `▲` goes
 *   back to the progress bar.
 *
 * The media keys play and pause wherever the focus is, and `Menu` opens the
 * audio and subtitles panel. Both screens route their keys through
 * [TvVodControlsState.onKey].
 *
 * <h2>The step grows when the key is pressed again</h2>
 *
 * Ten seconds a press, then 30 s, 1 min, 2 min and 5 min when the presses follow
 * each other within 0.7 s ([tvSeekStepSeconds]). The step is written above the
 * knob, so somebody holding the key can see how fast they are moving.
 */
@Stable
class TvVodControlsState internal constructor() {
    /** The bar is on screen. It opens with the player. */
    var shown by mutableStateOf(true)
        private set

    /** Bumped by every key, so the five seconds start again. */
    internal var activity by mutableIntStateOf(0)
        private set

    /** The picture: where the focus waits while the bar is hidden. */
    val surface = FocusRequester()
    internal val seekBar = FocusRequester()
    internal val toggle = FocusRequester()

    /** Whether the focus is on the picture itself, and not on a control drawn over it. */
    internal var surfaceFocused by mutableStateOf(false)
    internal var controlsFocused by mutableStateOf(false)

    /** Set when the bar should take the focus as soon as it is drawn. */
    internal var focusSeekBar by mutableIntStateOf(0)

    internal var flashPlaying by mutableStateOf<Boolean?>(null)
    internal var flashTick by mutableIntStateOf(0)
    internal var bubbleSeconds by mutableIntStateOf(0)
    internal var bubbleTick by mutableIntStateOf(0)

    private val seek = TvSeekAccumulator()

    /** Opens the bar, and puts the focus on the progress bar when [focusBar]. */
    fun show(focusBar: Boolean = false) {
        shown = true
        activity++
        if (focusBar) focusSeekBar++
    }

    /**
     * Hides the bar. The focus goes back to the picture first when it was on the
     * bar — a control that disappears with the focus on it leaves a remote
     * pointing at nothing — unless [keepFocus], for a layer that takes the focus
     * itself (the next-episode card).
     */
    fun hide(keepFocus: Boolean = false) {
        if (!keepFocus && controlsFocused) runCatching { surface.requestFocus() }
        shown = false
    }

    internal fun poke() {
        activity++
    }

    internal fun flash(playing: Boolean) {
        flashPlaying = playing
        flashTick++
    }

    /**
     * Where one more press of `◀` or `▶` lands, and the step it took.
     *
     * Returns null when the server refuses to seek: nothing moves, the bar shows
     * the sentence that says why.
     */
    internal fun seekTarget(direction: Int, progress: PlaybackProgress): Long? {
        if (progress.seek == SeekAvailability.REFUSED || progress.seek == SeekAvailability.LIVE) return null
        val step = seek.next(
            direction = direction,
            positionMs = progress.positionMs,
            durationMs = progress.durationMs,
            nowMs = System.currentTimeMillis(),
        )
        bubbleSeconds = direction * step.stepSeconds
        bubbleTick++
        return step.targetMs
    }

    /**
     * The keys of the whole player, read before Compose's focus search.
     *
     * [enabled] is false while something else holds the screen — a failure, a
     * dialog, a panel, the next-episode card: their own keys must reach them.
     * Returns true when the key was used.
     */
    fun onKey(
        event: KeyEvent,
        enabled: Boolean,
        progress: PlaybackProgress,
        playing: Boolean,
        onTogglePlay: () -> Unit,
        onSeekTo: (Long) -> Unit,
        onTracks: () -> Unit,
    ): Boolean {
        if (event.type != KeyEventType.KeyDown || !enabled) return false
        if (shown) poke()
        when (event.key) {
            Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                val wantsPause = event.key != Key.MediaPlay && playing
                val wantsPlay = event.key != Key.MediaPause && !playing
                if (wantsPause || wantsPlay) {
                    onTogglePlay()
                    flash(playing = wantsPlay)
                    show()
                }
                return true
            }

            Key.Menu -> {
                onTracks()
                return true
            }
        }
        if (!surfaceFocused) return false
        when (event.key) {
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                onTogglePlay()
                flash(playing = !playing)
                show(focusBar = true)
            }

            Key.DirectionLeft, Key.DirectionRight -> {
                show(focusBar = true)
                seekTarget(if (event.key == Key.DirectionRight) 1 else -1, progress)?.let(onSeekTo)
            }

            Key.DirectionUp, Key.DirectionDown -> show(focusBar = true)
            else -> return false
        }
        return true
    }
}

@Composable
fun rememberTvVodControlsState(): TvVodControlsState = remember { TvVodControlsState() }

/**
 * The picture's own modifier: the focus target while the bar is hidden. The
 * screen adds its key handler ([TvVodControlsState.onKey]) after it.
 */
fun Modifier.tvVodSurface(state: TvVodControlsState): Modifier = this
    .focusRequester(state.surface)
    .onFocusChanged { state.surfaceFocused = it.isFocused }
    // The picture is not a control, so `focusable` rather than `clickable`: it
    // takes the D-pad without pretending to be a button.
    .focusable()

/**
 * Everything drawn over the picture: the bar, the play/pause flash in the centre.
 *
 * @param kicker the line above the title: « Film », or the series and the
 *   episode's number.
 * @param seekRefused the sentence shown when the server will not seek; it names
 *   a film or an episode.
 * @param playing the picture moves: the bar may hide itself.
 * @param paused paused by somebody, or ended: the button offers « Lecture ».
 * @param tracksAvailable the stream has declared its tracks. Before that the
 *   button is drawn, disabled: "no subtitles" would be a guess.
 */
@Composable
fun TvVodControls(
    state: TvVodControlsState,
    kicker: String,
    title: String?,
    progress: PlaybackProgress,
    playing: Boolean,
    paused: Boolean,
    tracksAvailable: Boolean,
    seekRefused: String,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onTracks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Five seconds of playing without a key; never while paused.
    LaunchedEffect(state.shown, state.activity, playing) {
        if (!state.shown || !playing) return@LaunchedEffect
        delay(HIDE_AFTER_MILLIS)
        state.hide()
    }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = state.shown,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Bar(
                state = state,
                kicker = kicker,
                title = title,
                progress = progress,
                playing = playing,
                paused = paused,
                tracksAvailable = tracksAvailable,
                seekRefused = seekRefused,
                onTogglePlay = onTogglePlay,
                onSeekTo = onSeekTo,
                onTracks = onTracks,
            )
        }
        Flash(state, Modifier.align(Alignment.Center))
    }
}

@Composable
private fun Bar(
    state: TvVodControlsState,
    kicker: String,
    title: String?,
    progress: PlaybackProgress,
    playing: Boolean,
    paused: Boolean,
    tracksAvailable: Boolean,
    seekRefused: String,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onTracks: () -> Unit,
) {
    // The bar appears in the same frame as the request: wait for it to be placed.
    LaunchedEffect(state.focusSeekBar) {
        if (state.focusSeekBar == 0) return@LaunchedEffect
        repeat(FOCUS_ATTEMPTS) {
            if (runCatching { state.seekBar.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
            withFrameNanos { }
        }
    }

    val refused = progress.seek == SeekAvailability.REFUSED
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TOP_SHADE)
            .background(BOTTOM_SHADE)
            .onFocusChanged { state.controlsFocused = it.hasFocus }
            .tvOverscan(),
    ) {
        Column(modifier = Modifier.align(Alignment.TopStart)) {
            Text(
                text = kicker.uppercase(),
                style = KICKER_STYLE,
                color = LumoColors.OnDarkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            title?.let {
                Text(
                    text = it,
                    style = TITLE_STYLE,
                    color = LumoColors.OnDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(top = 3.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }

        Column(modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
            SeekBar(state, progress, onTogglePlay = onTogglePlay, onSeekTo = onSeekTo, playing = playing)
            Times(progress)
            if (refused) {
                Text(
                    text = seekRefused,
                    style = NOTE_STYLE,
                    color = LumoColors.OnDarkMuted,
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val buttons = Modifier.focusProperties {
                    up = state.seekBar
                    down = FocusRequester.Cancel
                }
                LumoTvButton(
                    // « Pause » while loading too: only a real pause, or the end, offers « Lecture ».
                    text = stringResource(if (paused) R.string.core_player_tv_play else R.string.core_player_tv_pause),
                    onClick = {
                        onTogglePlay()
                        state.flash(playing = !playing)
                        state.poke()
                    },
                    focusRequester = state.toggle,
                    modifier = buttons,
                )
                LumoTvButton(
                    text = stringResource(R.string.core_player_audio_subtitles),
                    onClick = onTracks,
                    enabled = tracksAvailable,
                    modifier = buttons,
                )
                LumoTvButton(
                    text = stringResource(R.string.core_player_tv_from_start),
                    onClick = {
                        onSeekTo(0L)
                        state.poke()
                    },
                    // Starting over is a seek, and a server that refuses one
                    // refuses this too.
                    enabled = !refused,
                    modifier = buttons,
                )
            }
        }
    }
}

/**
 * `.vp-seek`: a focusable bar. 3 dp at rest, 5 dp with the focus; the knob grows
 * and takes a cyan halo. Muted when the server refuses to seek.
 */
@Composable
private fun SeekBar(
    state: TvVodControlsState,
    progress: PlaybackProgress,
    playing: Boolean,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val duration = progress.durationMs
    // Unknown length: an empty track. A bar drawn full because the end is unknown lies.
    val fraction = if (duration != null && duration > 0L) {
        (progress.positionMs.toFloat() / duration).coerceIn(0f, 1f)
    } else {
        0f
    }
    val enabled = progress.seek == SeekAvailability.AVAILABLE

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(SEEK_HEIGHT)
            .focusRequester(state.seekBar)
            .onFocusChanged { focused = it.isFocused }
            .focusProperties {
                down = state.toggle
                up = FocusRequester.Cancel
            }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionLeft, Key.DirectionRight -> {
                        state.seekTarget(if (event.key == Key.DirectionRight) 1 else -1, progress)?.let(onSeekTo)
                        true
                    }

                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        onTogglePlay()
                        state.flash(playing = !playing)
                        true
                    }

                    else -> false
                }
            }
            .focusable(),
        contentAlignment = Alignment.CenterStart,
    ) {
        val width = maxWidth
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (focused) TRACK_FOCUSED else TRACK_REST)
                .clip(RoundedCornerShape(3.dp))
                .background(TRACK),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(if (enabled) LumoBrush.Brand else SolidColor(LumoColors.OnDarkMuted)),
            )
        }
        val knob = if (focused) KNOB_FOCUSED else KNOB_REST
        Box(
            modifier = Modifier
                .offset(x = width * fraction - knob / 2)
                .size(knob)
                .then(
                    if (focused) {
                        Modifier
                            .background(HALO, CircleShape)
                            .padding(HALO_WIDTH)
                    } else {
                        Modifier
                    },
                )
                .background(LumoColors.OnDark, CircleShape),
        )
        Bubble(state, Modifier.offset(x = width * fraction, y = -BUBBLE_LIFT))
    }
}

/** « +30 s », « −2 min »: the step of the last press, above the knob. */
@Composable
private fun Bubble(state: TvVodControlsState, modifier: Modifier) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(state.bubbleTick) {
        if (state.bubbleTick == 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(BUBBLE_MILLIS, easing = LinearEasing))
    }
    val seconds = state.bubbleSeconds
    val magnitude = kotlin.math.abs(seconds)
    val amount = if (magnitude >= SECONDS_PER_MINUTE) {
        stringResource(R.string.core_player_tv_step_minutes, magnitude / SECONDS_PER_MINUTE)
    } else {
        stringResource(R.string.core_player_tv_step_seconds, magnitude)
    }
    Text(
        text = (if (seconds >= 0) "+" else "−") + amount,
        style = BUBBLE_STYLE,
        color = LumoColors.OnAccent,
        maxLines = 1,
        modifier = modifier
            .graphicsLayer {
                val t = progress.value
                // `@keyframes bubble`: in over 15 %, held to 70 %, out by the end.
                alpha = when {
                    t < BUBBLE_IN -> t / BUBBLE_IN
                    t < BUBBLE_HOLD -> 1f
                    else -> (1f - t) / (1f - BUBBLE_HOLD)
                }
                // Centred on the knob: half its own width back.
                translationX = -size.width / 2
            }
            .background(LumoColors.OnDark, RoundedCornerShape(5.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

/** `.vp-times`: the position, « Fin à 19:40 » and the time left, in mono. */
@Composable
private fun Times(progress: PlaybackProgress) {
    val duration = progress.durationMs?.takeIf { it > 0L }
    val left = duration?.let { (it - progress.positionMs).coerceAtLeast(0L) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = progress.positionMs.asPlayerClock(), style = TIMES_STYLE, color = LumoColors.OnDarkMuted)
        if (left != null) {
            Text(
                text = stringResource(R.string.core_player_tv_ends_at, endsAt(left)),
                style = TIMES_STYLE,
                color = LumoColors.OnDarkMuted,
            )
            Text(text = "−" + left.asPlayerClock(), style = TIMES_STYLE, color = LumoColors.OnDarkMuted)
        }
    }
}

/** `.vp-flash`: ▶ or ❚❚ in a dark disc, in the centre, for 0.7 s. */
@Composable
private fun Flash(state: TvVodControlsState, modifier: Modifier) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(state.flashTick) {
        if (state.flashTick == 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(FLASH_MILLIS, easing = LinearEasing))
    }
    val playing = state.flashPlaying ?: return
    Box(
        modifier = modifier
            .size(FLASH_SIZE)
            .graphicsLayer {
                val t = progress.value
                // 0 → 30 %: fades in and grows to full size; then fades out growing on.
                alpha = if (t < FLASH_PEAK) t / FLASH_PEAK else 1f - (t - FLASH_PEAK) / (1f - FLASH_PEAK)
                val scale = if (t < FLASH_PEAK) 0.8f + 0.2f * t / FLASH_PEAK else 1f + 0.15f * (t - FLASH_PEAK) / (1f - FLASH_PEAK)
                scaleX = scale
                scaleY = scale
            }
            .background(FLASH_DISC, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = if (playing) "▶" else "❚❚", style = FLASH_STYLE, color = LumoColors.OnDark)
    }
}

/** The steps of [TvSeekAccumulator], in seconds: 10 s three times, then longer. */
internal fun tvSeekStepSeconds(streak: Int): Int = SEEK_STEPS_SECONDS[streak.coerceIn(0, SEEK_STEPS_SECONDS.lastIndex)]

/**
 * Counts the presses of `◀` `▶` that follow each other, and keeps the target of
 * the last one: the player's position lags behind a held key, and adding the step
 * to it would land short of where the bubble said.
 */
internal class TvSeekAccumulator {
    private var lastAt = Long.MIN_VALUE
    private var streak = 0
    private var target = 0L

    data class Step(val targetMs: Long, val stepSeconds: Int)

    fun next(direction: Int, positionMs: Long, durationMs: Long?, nowMs: Long): Step {
        val following = lastAt != Long.MIN_VALUE && nowMs - lastAt < STREAK_WINDOW_MILLIS
        streak = if (following) streak + 1 else 0
        val from = if (following) target else positionMs
        val seconds = tvSeekStepSeconds(streak)
        val end = durationMs?.takeIf { it > 0L }?.let { (it - MILLIS_PER_SECOND).coerceAtLeast(0L) } ?: Long.MAX_VALUE
        target = (from + direction * seconds * MILLIS_PER_SECOND).coerceIn(0L, end)
        lastAt = nowMs
        return Step(target, seconds)
    }
}

/** Hours only when there are any: « 4:05 », « 1:02:09 ». */
internal fun Long.asPlayerClock(): String {
    val total = (this / MILLIS_PER_SECOND).coerceAtLeast(0L)
    val hours = total / 3_600L
    val minutes = (total / 60L) % 60L
    val seconds = total % 60L
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}

/** The wall clock when the title ends, in the device's own format. */
private fun endsAt(leftMs: Long): String =
    END_CLOCK.format(Instant.ofEpochMilli(System.currentTimeMillis() + leftMs).atZone(ZoneId.systemDefault()))

private val END_CLOCK = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
private val SEEK_STEPS_SECONDS = intArrayOf(10, 10, 10, 30, 30, 60, 60, 120, 300)
private const val STREAK_WINDOW_MILLIS = 700L
private const val MILLIS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60
private const val HIDE_AFTER_MILLIS = 5_000L
private const val FOCUS_ATTEMPTS = 20
private const val FLASH_MILLIS = 700
private const val FLASH_PEAK = 0.3f
private const val BUBBLE_MILLIS = 1_100
private const val BUBBLE_IN = 0.15f
private const val BUBBLE_HOLD = 0.7f

// The prototype in pixels of a 1080p frame, halved (S18-01).
private val TOP_SHADE = Brush.verticalGradient(0f to Color(0xD9050408), 0.26f to Color.Transparent)
private val BOTTOM_SHADE = Brush.verticalGradient(0.58f to Color.Transparent, 1f to Color(0xEB050408))
private val SEEK_HEIGHT = 22.dp
private val TRACK_REST = 3.dp
private val TRACK_FOCUSED = 5.dp
private val TRACK = Color.White.copy(alpha = 0.22f)
private val KNOB_REST = 9.dp
private val KNOB_FOCUSED = 19.dp
private val HALO_WIDTH = 3.dp
private val HALO = Color(0x596EE7F0)
private val BUBBLE_LIFT = 20.dp
private val FLASH_SIZE = 75.dp
private val FLASH_DISC = Color(0x990D0C12)
private val KICKER_STYLE = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.em)
private val TITLE_STYLE = TextStyle(fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
private val TIMES_STYLE = TextStyle(fontSize = 10.sp, fontFamily = FontFamily.Monospace)
private val NOTE_STYLE = TextStyle(fontSize = 11.sp)
private val BUBBLE_STYLE = TextStyle(fontSize = 10.sp, fontFamily = FontFamily.Monospace)
private val FLASH_STYLE = TextStyle(fontSize = 27.sp)
