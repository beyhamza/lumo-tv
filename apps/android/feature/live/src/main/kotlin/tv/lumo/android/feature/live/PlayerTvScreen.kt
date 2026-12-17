package tv.lumo.android.feature.live

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import java.time.Instant
import kotlinx.coroutines.delay
import tv.lumo.android.core.data.NowAndNext
import tv.lumo.android.core.data.R as DataR
import tv.lumo.android.core.designsystem.component.LumoMockNotImplemented
import tv.lumo.android.core.designsystem.component.LumoTvAcknowledgeDialog
import tv.lumo.android.core.designsystem.component.LumoTvAudioTrackSheet
import tv.lumo.android.core.designsystem.component.LumoTvButton
import tv.lumo.android.core.designsystem.format.formatTimeOfDay
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing
import tv.lumo.android.core.designsystem.tv.tvOverscan
import tv.lumo.android.core.player.ui.LumoVideoSurface
import tv.lumo.android.core.player.ui.PlayerLifecycleEffect
import tv.lumo.android.core.player.ui.TvPlayerOptionsSheet

/**
 * The television player (US-09, US-10), laid out as `TV4 — Lecteur`.
 *
 * <h2>At rest, nothing but the picture</h2>
 *
 * Full screen, no chrome, and the rail is gone (`LumoTvApp` hides it on this
 * route). The picture itself takes the focus, so the D-pad has somewhere to be:
 * `OK` opens the bar, `UP` the audio picker when there is more than one track,
 * `BACK` leaves. The bar closes on its own after five seconds without a press.
 *
 * <h2>The bar, as the canvas draws it</h2>
 *
 * Number, name, what is on and what is next, `DIRECT`, and a row of pills:
 * pause, subtitles, quality, guide. Subtitles, quality and the guide are screens
 * that do not exist: each is on the bar and says so with the shared `[mock]`
 * badge, rather than being left off and looking like a decision.
 *
 * <h2>What is on, and what is not said (US-16, S7-03)</h2>
 *
 * Two lines under the channel's name: the programme on air with the time it
 * ends, and the one after it. They come from **one** request made when the
 * channel opened, over three hours, and are recomputed against the clock each
 * time the bar opens — never per second, and never by asking again. No progress
 * bar: it would redraw per second a layer that leaves after five.
 *
 * When the guide has nothing — a channel without `tvg_id`, a source without a
 * guide, a guide that has not loaded — the bar shows **the channel's name, as
 * before, and nothing else**. No "programme unavailable", no reserved space:
 * somebody whose provider never gives a guide would read that sentence at every
 * opening, for ever. A missing piece of information hides nothing; a missing
 * door would.
 *
 * Pause is real. It is not timeshift (v2): a paused live stream resumes at the
 * live edge or thereabouts, which is what the button honestly does.
 *
 * <h2>When playback has failed</h2>
 *
 * The picture is replaced by `TV6 — erreur de flux`: what happened, and two
 * answers, `Réessayer` and `Chaîne suivante`. The focus lands on the first, so
 * one press of OK is the obvious recovery. A silent black screen is exactly what
 * an unhandled player error looks like, and US-09 forbids it.
 */
@Composable
fun PlayerTvScreen(
    channelId: String,
    channelName: String?,
    onBack: (channelId: String) -> Unit,
    onOpenSources: () -> Unit,
    onSourceGone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val trackOptions by viewModel.trackOptions.collectAsStateWithLifecycle()
    val trackNotSaved by viewModel.trackNotSaved.collectAsStateWithLifecycle()
    val sourceDeleted by viewModel.sourceDeleted.collectAsStateWithLifecycle()

    // Coming back to the foreground is one of the moments the product names for
    // noticing a source deleted elsewhere (C4, D5). The `ON_START` of opening
    // the player reaches nobody: the watch has not begun, and need not have.
    // Leaving pauses what is playing (S10B-03); see PlayerLifecycleEffect.
    PlayerLifecycleEffect(onForeground = viewModel::onForeground, onBackground = viewModel::onBackground)

    LaunchedEffect(channelId) { viewModel.start(channelId) }

    DisposableEffect(Unit) {
        onDispose { viewModel.stop() }
    }

    var infoVisible by remember { mutableStateOf(false) }
    var pickingAudio by remember { mutableStateOf(false) }
    // Which pill said "[mock]" last, so the notice sits next to the bar rather
    // than interrupting it.
    var mockNotice by remember { mutableStateOf(false) }
    // A second audio track, any subtitle, or two qualities (S13-01). A channel
    // with nothing to choose keeps UP free, as before.
    val canPickAudio = trackOptions.known &&
        (trackOptions.audio.size > 1 || trackOptions.subtitles.isNotEmpty() || trackOptions.offersQualityChoice)
    var activityTick by remember { mutableIntStateOf(0) }

    // The channel the player knows beats the one the route named: after
    // "next channel" they differ, and the bar must say where we are now.
    val currentId = state.channel?.id ?: channelId
    val currentName = state.channel?.name ?: channelName

    BackHandler {
        if (infoVisible) infoVisible = false else onBack(currentId)
    }

    // Keyed on the tick as well as on visibility: every press restarts the five
    // seconds instead of letting the first one run out under somebody's thumb.
    LaunchedEffect(infoVisible, activityTick) {
        if (!infoVisible) return@LaunchedEffect
        delay(INFO_BAR_TIMEOUT_MILLIS)
        infoVisible = false
        mockNotice = false
    }

    val surface = remember { FocusRequester() }
    val retry = remember { FocusRequester() }
    val pause = remember { FocusRequester() }
    // Not while the deleted-source dialog is up: it is a window of its own, it
    // holds the focus, and a failure panel drawn under it would ask for the
    // focus of a button nobody can reach.
    val failed = state.failure != null && !sourceDeleted

    LaunchedEffect(failed, infoVisible) {
        // Whichever of the three is the real target right now. Requesting focus
        // on a composable that is not there throws, which is why this follows
        // the state rather than running once.
        runCatching {
            when {
                failed -> retry.requestFocus()
                infoVisible -> pause.requestFocus()
                else -> surface.requestFocus()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(surface)
            // The picture is not a control, so `focusable` rather than
            // `clickable`: it takes the D-pad without pretending the whole screen
            // is a button.
            .focusable()
            // Keys are read here, on the way down, rather than on whichever
            // child holds the focus: the video surface is an Android view that
            // takes the focus for itself on some sets, and OK pressed on it
            // would otherwise reach nothing.
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                // Any key while the bar is up restarts its five seconds: moving
                // along the pills is activity, and a bar that vanishes under a
                // thumb halfway to "Guide" is a bar that was not listening.
                if (infoVisible) activityTick++
                when (event.key) {
                    Key.DirectionUp -> {
                        if (!canPickAudio || infoVisible || failed) return@onPreviewKeyEvent false
                        pickingAudio = true
                        true
                    }

                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        // The centre key on the picture opens the bar. Once the
                        // bar is up the focus is on its pills, and OK is theirs.
                        if (infoVisible || failed || pickingAudio) return@onPreviewKeyEvent false
                        infoVisible = true
                        activityTick++
                        true
                    }

                    else -> false
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                // The centre key on the picture. It only ever opens the bar —
                // once the bar is up the focus is on its pills, and OK is theirs.
                infoVisible = true
                activityTick++
            },
        contentAlignment = Alignment.Center,
    ) {
        LumoVideo(viewModel)

        // The source was deleted from another device, and the server has
        // confirmed it (US-024). Playback is already stopped. One sentence, one
        // button that takes the focus, and `BACK` does what the button does —
        // leave the player; what is browsed next is the shell's to settle.
        if (sourceDeleted) {
            LumoTvAcknowledgeDialog(
                message = stringResource(DataR.string.core_data_source_deleted_message),
                actionLabel = stringResource(DataR.string.core_data_source_deleted_continue),
                onAcknowledge = { viewModel.onSourceDeletedAcknowledged(onSourceGone) },
            )
        }

        when {
            sourceDeleted -> Unit

            failed -> Failure(
                failure = state.failure!!,
                channelName = currentName,
                onRetry = viewModel::retry,
                onNext = viewModel::next,
                onOpenSources = onOpenSources,
                retryFocus = retry,
            )

            infoVisible -> InfoBar(
                channelName = currentName,
                channelNumber = state.channel?.number,
                quality = state.channel?.quality,
                // Against the clock at this opening of the bar, over the window
                // fetched when the channel opened. `remember` on the guide as
                // well: it may arrive while the bar is up.
                onAir = remember(state.programmes) { state.onAir(Instant.now()) },
                paused = state.paused,
                audioHint = canPickAudio,
                mockNotice = mockNotice,
                pauseFocus = pause,
                onPause = {
                    viewModel.togglePause()
                    activityTick++
                },
                onMock = {
                    mockNotice = true
                    activityTick++
                },
            )
        }

        if (pickingAudio) {
            // BACK closes the panel and only the panel. The system delivers it to
            // the back dispatcher before any key listener sees it, so without this
            // handler — registered after the screen's — it left the player too.
            BackHandler {
                pickingAudio = false
                runCatching { surface.requestFocus() }
            }
            TvPlayerOptionsSheet(
                options = trackOptions,
                choices = viewModel.trackChoices,
                notSaved = trackNotSaved,
                onDismiss = {
                    pickingAudio = false
                    runCatching { surface.requestFocus() }
                },
            )
        }
    }
}

@Composable
private fun LumoVideo(viewModel: PlayerViewModel) {
    LumoVideoSurface(
        player = viewModel.player,
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun InfoBar(
    channelName: String?,
    channelNumber: Int?,
    quality: String?,
    onAir: NowAndNext,
    paused: Boolean,
    audioHint: Boolean,
    mockNotice: Boolean,
    pauseFocus: FocusRequester,
    onPause: () -> Unit,
    onMock: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            // Ink fading up from the bottom, so the bar reads over any picture
            // without an opaque slab across a third of it.
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.6f to Color.Transparent,
                    1f to LumoColors.Ink.copy(alpha = 0.92f),
                ),
            )
            .tvOverscan(),
        contentAlignment = Alignment.BottomStart,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The number, in the monospaced face the canvas gives every
                // technical figure.
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 32.dp)
                        .clip(LumoTvShapes.small)
                        .background(LumoColors.SurfaceRaised),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = channelNumber?.let { "%03d".format(it) } ?: "—",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                        color = LumoColors.OnDarkMuted,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.xs),
                ) {
                    Text(
                        text = channelName ?: stringResource(R.string.feature_live_tv_unknown_channel),
                        style = MaterialTheme.typography.titleLarge,
                        color = LumoColors.OnDark,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    // « Journal · Fin à 21:30 » then « Ensuite : Météo », each
                    // only when the guide has it; the quality is always real.
                    onAir.current?.let { current ->
                        Text(
                            text = stringResource(
                                R.string.feature_live_tv_on_air,
                                current.title,
                                formatTimeOfDay(current.endsAt),
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = LumoColors.OnDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    onAir.next?.let { next ->
                        Text(
                            text = stringResource(R.string.feature_live_tv_next_program, next.title),
                            style = MaterialTheme.typography.labelLarge,
                            color = LumoColors.OnDarkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    quality?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelLarge,
                            color = LumoColors.OnDarkMuted,
                        )
                    }
                }

                LiveBadge()
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LumoTvButton(
                    text = stringResource(
                        if (paused) R.string.feature_live_tv_resume else R.string.feature_live_tv_pause,
                    ),
                    onClick = onPause,
                    primary = true,
                    focusRequester = pauseFocus,
                )
                LumoTvButton(text = stringResource(R.string.feature_live_tv_subtitles), onClick = onMock)
                LumoTvButton(text = stringResource(R.string.feature_live_tv_quality), onClick = onMock)
                LumoTvButton(text = stringResource(R.string.feature_live_tv_guide), onClick = onMock)

                Spacer(modifier = Modifier.weight(1f))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.xs),
                ) {
                    if (mockNotice) LumoMockNotImplemented(scale = TV_TYPE_SCALE)
                    Text(
                        text = if (audioHint) {
                            stringResource(R.string.feature_live_tv_player_hints)
                        } else {
                            stringResource(R.string.feature_live_tv_back_hint)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = LumoColors.OnDarkMuted,
                    )
                }
            }
        }
    }
}

/** « ● DIRECT » — the canvas's red pill, in the charter's `danger`. */
@Composable
private fun LiveBadge() {
    Row(
        modifier = Modifier
            .border(1.dp, LumoColors.Error.copy(alpha = 0.5f), LumoTvShapes.pill)
            .background(LumoColors.Error.copy(alpha = 0.12f), LumoTvShapes.pill)
            .padding(horizontal = LumoTvSpacing.md, vertical = LumoTvSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(LumoColors.Error),
        )
        Text(
            text = stringResource(R.string.feature_live_tv_live_badge),
            style = MaterialTheme.typography.labelLarge,
            color = LumoColors.Error,
        )
    }
}

/**
 * Playback failed, and there is something to say and two things to press.
 */
@Composable
private fun Failure(
    failure: PlayerFailure,
    channelName: String?,
    onRetry: () -> Unit,
    onNext: () -> Unit,
    onOpenSources: () -> Unit,
    retryFocus: FocusRequester,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LumoColors.Ink)
            .tvOverscan(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(FAILURE_WIDTH)
                .clip(LumoTvShapes.large)
                .background(LumoColors.Surface)
                .padding(LumoTvSpacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
        ) {
            Text(
                text = "⚠",
                style = MaterialTheme.typography.displayMedium,
                color = LumoColors.Error,
            )
            channelName?.let {
                Text(text = it, style = MaterialTheme.typography.labelLarge, color = LumoColors.OnDarkMuted)
            }
            Text(
                text = stringResource(R.string.feature_live_tv_failure_title),
                style = MaterialTheme.typography.titleLarge,
                color = LumoColors.OnDark,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
            Text(
                text = failure.tvMessage(),
                style = MaterialTheme.typography.bodyLarge,
                color = LumoColors.OnDarkMuted,
            )
            Spacer(modifier = Modifier.height(LumoTvSpacing.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md)) {
                if (failure == PlayerFailure.CredentialsRefused) {
                    // The provider refused the credentials (C4, D2): every channel
                    // of this source would be refused alike, so "next channel" is
                    // not an offer. The one target is the screen that says where
                    // a source is corrected.
                    LumoTvButton(
                        text = stringResource(R.string.feature_live_player_open_sources),
                        onClick = onOpenSources,
                        primary = true,
                        focusRequester = retryFocus,
                    )
                } else if (failure.isRetryable()) {
                    LumoTvButton(
                        text = stringResource(R.string.feature_live_player_retry),
                        onClick = onRetry,
                        primary = true,
                        focusRequester = retryFocus,
                    )
                    LumoTvButton(
                        text = stringResource(R.string.feature_live_tv_next_channel),
                        onClick = onNext,
                    )
                } else {
                    LumoTvButton(
                        text = stringResource(R.string.feature_live_tv_next_channel),
                        onClick = onNext,
                        primary = true,
                        focusRequester = retryFocus,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerFailure.tvMessage(): String = when (this) {
    is PlayerFailure.Unreachable -> stringResource(R.string.feature_live_player_unreachable)

    is PlayerFailure.TooManyStreams -> if (allowed == null) {
        stringResource(R.string.feature_live_player_too_many_streams)
    } else {
        stringResource(R.string.feature_live_player_too_many_streams_count, allowed)
    }

    PlayerFailure.SourceNotReady -> stringResource(R.string.feature_live_player_not_ready)
    PlayerFailure.CredentialsRefused -> stringResource(R.string.feature_live_player_auth_failed)
    PlayerFailure.SubscriptionExpired -> stringResource(R.string.feature_live_player_expired)
    PlayerFailure.ChannelGone -> stringResource(R.string.feature_live_player_channel_gone)
    PlayerFailure.Unplayable -> stringResource(R.string.feature_live_player_unplayable)
    PlayerFailure.NotAStream -> stringResource(R.string.feature_live_player_not_a_stream)
    PlayerFailure.Unexpected -> stringResource(R.string.feature_live_player_unexpected)
}

private const val INFO_BAR_TIMEOUT_MILLIS = 5_000L
private val FAILURE_WIDTH = 380.dp

/** `platforms.tv.typeScale` — what the mock badge grows by on a television. */
private const val TV_TYPE_SCALE = 1.75f
