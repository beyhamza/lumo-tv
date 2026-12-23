package tv.lumo.android.feature.vod

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import tv.lumo.android.core.data.R as DataR
import tv.lumo.android.core.designsystem.component.LumoTvAcknowledgeDialog
import tv.lumo.android.core.designsystem.component.LumoTvButton
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.tvOverscan
import tv.lumo.android.core.player.ui.LumoVideoSurface
import tv.lumo.android.core.player.ui.PlayerLifecycleEffect
import tv.lumo.android.core.player.PlaybackState
import tv.lumo.android.core.player.R as CorePlayerR
import tv.lumo.android.core.player.ui.TvPlayerOptionsSheet
import tv.lumo.android.core.player.ui.TvVodControls
import tv.lumo.android.core.player.ui.rememberTvVodControlsState
import tv.lumo.android.core.player.ui.tvVodSurface

/**
 * Watching a film on a television (US-13), with the control bar of the prototype
 * (S20-04).
 *
 * The focus map is `docs/design/tv-focus-map.md`. The bar is [TvVodControls], shared
 * with the episode player: type and title at the top; at the bottom a progress bar
 * that `◀` `▶` move, the position, « Fin à 19:40 » and the time left; then Play/Pause,
 * Audio and subtitles, From the beginning. `OK` and the media keys play and pause.
 *
 * There is no "Resume?" question here: the film's sheet asked it already, and the
 * route carries the answer (`resumeFromMs`).
 *
 * <h2>When the server will not seek, the bar says so rather than doing nothing</h2>
 *
 * Seeking a progressive file needs the user's own server to answer HTTP `Range`
 * requests, and a great many panels do not (`core:player` reports it as
 * `SeekAvailability.REFUSED`). The bar is then drawn muted, with the sentence under
 * it, and "From the beginning" is disabled. A key that appears dead is a remote
 * somebody thinks has stopped working.
 */
@Composable
fun VodPlayerTvScreen(
    filmId: String,
    sourceId: String,
    title: String?,
    resumeFromMs: Long,
    onBack: () -> Unit,
    onOpenSources: () -> Unit,
    onSourceGone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VodPlayerViewModel = hiltViewModel(),
) {
    val subtitleSize by viewModel.subtitleSize.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val trackOptions by viewModel.trackOptions.collectAsStateWithLifecycle()
    val trackNotSaved by viewModel.trackNotSaved.collectAsStateWithLifecycle()
    val sourceDeleted by viewModel.sourceDeleted.collectAsStateWithLifecycle()

    // Coming back to the foreground is one of the moments the product names for
    // noticing a source deleted elsewhere (C4, D5). The `ON_START` of opening
    // the player reaches nobody: the watch has not begun, and need not have.
    // Leaving pauses what is playing (S10B-03); see PlayerLifecycleEffect.
    PlayerLifecycleEffect(onForeground = viewModel::onForeground, onBackground = viewModel::onBackground)

    LaunchedEffect(filmId) { viewModel.start(filmId, sourceId, title, resumeFromMs) }

    DisposableEffect(Unit) {
        // Stop, not release: the player is the process's one codec, and stopping
        // is what clears the credential-bearing URL out of it.
        onDispose { viewModel.stop() }
    }

    // BACK returns to the film's own screen, which is the entry underneath — and
    // that screen's own BACK is what puts the grid back on the right card.
    BackHandler(onBack = onBack)

    // A layer of its own: the panel takes the focus, the bar gives it back.
    var pickingAudio by remember { mutableStateOf(false) }
    // Once the stream has declared its tracks (S13-01).
    val canPickAudio = trackOptions.known
    val controls = rememberTvVodControlsState()
    val retry = remember { FocusRequester() }
    // Not while the deleted-source dialog is up: it is a window of its own, it
    // holds the focus, and a failure panel drawn under it would ask for the
    // focus of a button nobody can reach.
    val failed = state.failure != null && !sourceDeleted
    // The player reports a buffer and the end as paused too: only Playing is playing.
    val playing = state.playback is PlaybackState.Playing

    LaunchedEffect(failed) {
        // Whichever of the two is the real target right now. Requesting focus on
        // a composable that is not there throws.
        runCatching { if (failed) retry.requestFocus() else controls.surface.requestFocus() }
    }

    // BACK hides the bar first, then leaves (S20-04): nobody leaves a film by
    // accident. Registered after the screen's own handler, so it wins while enabled.
    BackHandler(enabled = controls.shown && !failed && !sourceDeleted && !pickingAudio) { controls.hide() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .tvVodSurface(controls)
            // Preview, so the keys are taken before Compose's focus search sees
            // them: on a full-screen picture it would find nothing and drop them.
            .onPreviewKeyEvent { event ->
                controls.onKey(
                    event = event,
                    enabled = !failed && !sourceDeleted && !pickingAudio,
                    progress = state.progress,
                    playing = playing,
                    onTogglePlay = viewModel::togglePlayPause,
                    onSeekTo = viewModel::seekTo,
                    onTracks = { if (canPickAudio) pickingAudio = true },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        LumoVideoSurface(
            player = viewModel.player,
            modifier = Modifier.fillMaxSize(),
            subtitleSize = subtitleSize,
        )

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

            failed -> TvFailure(
                failure = state.failure!!,
                title = title,
                onRetry = viewModel::retry,
                onOpenSources = onOpenSources,
                retryFocus = retry,
                onBack = onBack,
            )

            else -> TvVodControls(
                state = controls,
                kicker = stringResource(CorePlayerR.string.core_player_tv_film),
                title = title,
                progress = state.progress,
                playing = playing,
                paused = state.playback is PlaybackState.Paused || state.playback is PlaybackState.Ended,
                tracksAvailable = canPickAudio,
                seekRefused = stringResource(R.string.feature_vod_seek_refused),
                onTogglePlay = viewModel::togglePlayPause,
                onSeekTo = viewModel::seekTo,
                onTracks = { if (canPickAudio) pickingAudio = true },
            )
        }

        if (pickingAudio) {
            // BACK closes the panel and only the panel. The system delivers it to
            // the back dispatcher before any key listener sees it, so without this
            // handler — registered after the screen's — it left the player too.
            BackHandler {
                pickingAudio = false
                controls.show(focusBar = true)
            }
            TvPlayerOptionsSheet(
                options = trackOptions,
                choices = viewModel.trackChoices,
                notSaved = trackNotSaved,
                onDismiss = {
                    pickingAudio = false
                    // Back on the bar the panel was opened from. Without this the
                    // remote would point at a panel that no longer exists.
                    controls.show(focusBar = true)
                },
            )
        }
    }
}

/**
 * Playback failed. Same sentences as the phone, at the television scale.
 *
 * The retry button becomes the focus target, because now there *is* something to
 * press — the surface has nothing left to open.
 */
@Composable
private fun TvFailure(
    failure: VodPlayerFailure,
    title: String?,
    onRetry: () -> Unit,
    onOpenSources: () -> Unit,
    retryFocus: FocusRequester,
    onBack: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    // The focus goes to the first button there is: Back is the only one when
    // neither a retry nor "My sources" can help — never a panel with no target.
    val backTakesFocus = !failure.isRetryable() && failure != VodPlayerFailure.CredentialsRefused

    Column(
        modifier = Modifier
            .fillMaxSize()
            .tvOverscan()
            .padding(LumoTvSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.md, Alignment.CenterVertically),
    ) {
        title?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.titleLarge,
                color = LumoColors.OnDarkMuted,
            )
        }

        Text(
            text = failure.tvMessage(),
            style = MaterialTheme.typography.displayMedium,
            color = LumoColors.OnDark,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        )

        Text(
            text = stringResource(R.string.feature_vod_tv_back_hint),
            style = MaterialTheme.typography.bodyLarge,
            color = LumoColors.OnDarkMuted,
        )

        // The provider refused the credentials (C4, D2): retrying cannot help, and
        // the one target is the screen that says where a source is corrected.
        if (failure == VodPlayerFailure.CredentialsRefused) {
            LumoTvButton(
                text = stringResource(R.string.feature_vod_player_open_sources),
                onClick = onOpenSources,
                primary = true,
                focusRequester = retryFocus,
            )
        }

        if (failure.isRetryable()) {
            Text(
                text = stringResource(R.string.feature_vod_player_retry),
                style = MaterialTheme.typography.titleLarge,
                color = if (focused) LumoColors.OnAccent else LumoColors.OnDark,
                modifier = Modifier
                    .focusRequester(retryFocus)
                    .onFocusChanged { focused = it.isFocused }
                    .lumoTvControlFocus(
                        focused,
                        shape = LumoTvShapes.medium,
                        rest = LumoColors.SurfaceRaised,
                        scale = LumoFocus.ControlScale,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onRetry,
                    )
                    .padding(horizontal = LumoTvSpacing.xl, vertical = LumoTvSpacing.md)
                    .fillMaxWidth(fraction = 0.4f),
            )
        }

        // A button as well as the BACK key (CW-25): Retry and Back are the two ways
        // out of a failed launch, and the home screen puts the focus back on the card.
        LumoTvButton(
            text = stringResource(R.string.feature_vod_player_back),
            onClick = onBack,
            focusRequester = retryFocus.takeIf { backTakesFocus },
        )
    }
}

@Composable
private fun VodPlayerFailure.tvMessage(): String = when (this) {
    is VodPlayerFailure.Unreachable -> stringResource(R.string.feature_vod_player_unreachable)

    is VodPlayerFailure.TooManyStreams -> if (allowed == null) {
        stringResource(R.string.feature_vod_player_too_many_streams)
    } else {
        stringResource(R.string.feature_vod_player_too_many_streams_count, allowed)
    }

    VodPlayerFailure.SourceNotReady -> stringResource(R.string.feature_vod_player_not_ready)
    VodPlayerFailure.CredentialsRefused -> stringResource(R.string.feature_vod_player_auth_failed)
    VodPlayerFailure.SubscriptionExpired -> stringResource(R.string.feature_vod_player_expired)
    VodPlayerFailure.FilmGone -> stringResource(R.string.feature_vod_player_film_gone)
    VodPlayerFailure.Unplayable -> stringResource(R.string.feature_vod_player_unplayable)
    VodPlayerFailure.NotAStream -> stringResource(R.string.feature_vod_player_not_a_stream)
    VodPlayerFailure.Unexpected -> stringResource(R.string.feature_vod_player_unexpected)
}
