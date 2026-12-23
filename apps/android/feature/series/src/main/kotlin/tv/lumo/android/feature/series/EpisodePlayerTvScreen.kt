package tv.lumo.android.feature.series

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import tv.lumo.android.core.data.R as DataR
import tv.lumo.android.core.designsystem.component.LumoTvAcknowledgeDialog
import tv.lumo.android.core.designsystem.component.LumoPoster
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
import tv.lumo.android.core.player.ui.TvPlayerOptionsSheet
import tv.lumo.android.core.player.ui.TvVodControls
import tv.lumo.android.core.player.ui.rememberTvVodControlsState
import tv.lumo.android.core.player.ui.tvVodSurface

/**
 * Watching an episode on a television (US-15, S6-06).
 *
 * `VodPlayerTvScreen` with one thing added, and the added thing is what makes an
 * application a series application. The control bar is the same one,
 * [TvVodControls] (S20-04): the series and the episode's number above its title,
 * the progress bar that `◀` `▶` move, « Fin à 19:40 », Play/Pause, Audio and
 * subtitles, From the beginning. `OK` and the media keys play and pause. There is
 * no "Resume?" question here: the series sheet asked it already.
 *
 * <h2>"Next episode", and the default behaviour is the whole of the argument</h2>
 *
 * At the end of an episode a card offers the next one and counts ten seconds down.
 * `OK` starts it now, `BACK` returns to the series.
 *
 * **The countdown stops at the first key press, and the card stays.** Somebody
 * pressing a key is somebody watching — they reached for the remote *because* the
 * credits started — and beginning the next episode under their thumb is the kind of
 * thing that is not forgiven. What they lose is the automatic part; the offer is
 * still there, and `OK` still takes it.
 *
 * **Advancing does not navigate.** The episode is replaced inside this screen, so
 * six of them leave one back stack entry and `BACK` returns to the series rather
 * than walking backwards through an evening. Chaining across a season boundary and
 * stopping at the end of a series are `EpisodePlayerViewModel`'s, shared with the
 * phone, and the rule itself is tested in `core:data`.
 *
 * **Ten seconds**, against the phone's five. A remote may be on the arm of the
 * sofa; a phone is already in the hand.
 *
 * <h2>A third focus target, and only while the card is up</h2>
 *
 * The card is focusable and takes the focus when it appears, so `OK` means "play it
 * now" without anybody having to travel to it. It gives the focus back to the
 * picture when it goes, which is the part a focus map exists to catch: a card that
 * left with the focus still on it would leave a screen where `OK` did nothing.
 */
@Composable
fun EpisodePlayerTvScreen(
    episodeId: String,
    title: String?,
    resumeFromMs: Long,
    onBack: () -> Unit,
    onOpenSources: () -> Unit,
    onSourceGone: () -> Unit,
    onBackToSeries: (seriesId: String) -> Unit,
    nextOfSeries: String?,
    modifier: Modifier = Modifier,
    viewModel: EpisodePlayerViewModel = hiltViewModel(),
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

    LaunchedEffect(episodeId) {
        viewModel.start(
            episodeId = episodeId,
            title = title,
            autoAdvanceSeconds = AUTO_ADVANCE_SECONDS,
            resumeFromMs = resumeFromMs,
            nextOfSeries = nextOfSeries,
        )
    }

    DisposableEffect(Unit) {
        // Stop, not release: the player is the process's one codec, and stopping
        // is what clears the credential-bearing URL out of it.
        onDispose { viewModel.stop() }
    }

    // BACK returns to the series, which is the entry underneath — and that screen's
    // own BACK is what puts the grid back on the right card.
    BackHandler(onBack = onBack)

    // The last episode of the series has finished and nothing is offered. The
    // screen leaves rather than holding a frozen last frame, which at three metres
    // is indistinguishable from a set that has stopped answering.
    // Back to the series sheet, without a countdown (CW-15).
    LaunchedEffect(state.finished) {
        if (state.finished) state.episode?.seriesId?.let(onBackToSeries) ?: onBack()
    }

    // A layer of its own: the panel takes the focus, the bar gives it back.
    var pickingAudio by remember { mutableStateOf(false) }
    // Once the stream has declared its tracks (S13-01). With one track or none
    // the menu still opens and says there is no other one.
    val canPickAudio = trackOptions.known
    val controls = rememberTvVodControlsState()
    val retry = remember { FocusRequester() }
    val upNext = remember { FocusRequester() }
    // Not while the deleted-source dialog is up: it is a window of its own, it
    // holds the focus, and a failure panel drawn under it would ask for the
    // focus of a button nobody can reach.
    val failed = state.failure != null && !sourceDeleted
    val offering = state.upNext != null
    // The player reports a buffer and the end as paused too: only Playing is playing.
    val playing = state.playback is PlaybackState.Playing

    // Whichever of the three is the real target right now. Requesting focus on a
    // composable that is not there throws, and the card appearing and leaving is
    // exactly when that would happen.
    LaunchedEffect(failed, offering) {
        // The card takes the focus itself: the bar goes without handing it back.
        if (offering) controls.hide(keepFocus = true)
        repeat(FOCUS_ATTEMPTS) {
            val landed = runCatching {
                when {
                    failed -> retry.requestFocus()
                    offering -> upNext.requestFocus()
                    else -> controls.surface.requestFocus()
                }
            }.getOrDefault(false)
            if (landed) return@LaunchedEffect
            withFrameNanos { }
        }
    }

    // A new episode — the next one, by the card or by itself — opens the bar on
    // its title, as the prototype does when it advances.
    val episodeId = state.episode?.id
    LaunchedEffect(episodeId) { if (episodeId != null) controls.show() }

    // BACK hides the bar first, then leaves (S20-04). Registered after the
    // screen's own handler, so it wins while enabled.
    BackHandler(enabled = controls.shown && !failed && !sourceDeleted && !pickingAudio && !offering) {
        controls.hide()
    }

    // What the player is called right now, and it changes when an episode advances.
    // The route's title is only the answer for the first one.
    val playingTitle = state.episode
        ?.let { episode ->
            episode.name
                ?: stringResource(R.string.feature_series_episode, episode.episodeNumber)
        }
        ?: title
    // « Les Falaises · S1 · É2 » above the title, as the prototype writes it.
    val kicker = state.episode
        ?.let { stringResource(R.string.feature_series_tv_episode_tag, it.seasonNumber, it.episodeNumber) }
        ?.let { tag -> listOfNotNull(state.seriesName, tag).joinToString(" · ") }
        .orEmpty()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .tvVodSurface(controls)
            // Preview, so the keys are taken before Compose's focus search sees
            // them: on a full-screen picture it would find nothing and drop them.
            .onPreviewKeyEvent { event ->
                // Any key at all, before anything else this screen does with it.
                // The offer stops counting; it does not go away. See the class
                // documentation — this is the half of the feature that has to be
                // right, and it has to be right for keys this screen ignores too.
                if (event.type == KeyEventType.KeyDown) viewModel.keepWatching()

                // Nothing else while the offer is up: the episode is over and the
                // keys belong to the card.
                controls.onKey(
                    event = event,
                    enabled = !failed && !sourceDeleted && !pickingAudio && !offering,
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
                title = playingTitle,
                onRetry = viewModel::retry,
                onOpenSources = onOpenSources,
                retryFocus = retry,
                onBack = onBack,
                // A next episode that failed: back to the series (CW-27).
                onBackToSeries = state.seriesBack?.let { series -> { onBackToSeries(series) } },
            )

            else -> TvVodControls(
                state = controls,
                kicker = kicker,
                title = playingTitle,
                progress = state.progress,
                playing = playing,
                paused = state.playback is PlaybackState.Paused || state.playback is PlaybackState.Ended,
                tracksAvailable = canPickAudio,
                seekRefused = stringResource(R.string.feature_series_seek_refused),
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

        state.upNext?.let { offer ->
            UpNextCard(
                offer = offer,
                posterUrl = state.seriesPosterUrl,
                seriesName = state.seriesName.orEmpty(),
                focusRequester = upNext,
                onPlay = viewModel::playNext,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
    }
}

/**
 * The offer at the end of an episode, as the prototype draws it (`.vp-next`):
 * a dark card at the bottom right, the series' poster — episodes have no picture
 * of their own (S20-00) — then « Épisode suivant · dans 8 s », the episode, and
 * « ▶ Lire maintenant », which holds the focus.
 *
 * Over the picture rather than replacing it: the credits are part of what somebody
 * is watching.
 *
 * **The count is a number, always**, and not only a shrinking bar. A number is what
 * tells somebody how long they have to decide; an animation tells them that
 * something is happening.
 *
 * There is no "cancel" control, and that is deliberate rather than an omission: on
 * a television `BACK` is a physical key that already returns to the series, and
 * drawing a second target for it would be a control the focus map would have to
 * describe as the long way round to a key press. The prototype's « Voir le
 * générique » is not drawn either: the card comes when the file has ended, so there
 * are no credits left to watch.
 */
@Composable
private fun UpNextCard(
    offer: UpNext,
    posterUrl: String?,
    seriesName: String,
    focusRequester: FocusRequester,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val episode = offer.episode
    val tag = stringResource(R.string.feature_series_tv_episode_tag, episode.seasonNumber, episode.episodeNumber)
    val name = episode.name ?: stringResource(R.string.feature_series_episode, episode.episodeNumber)
    val resume = offer.resumeAtMs?.let { stringResource(R.string.feature_series_up_next_resume_at, it.asResumeClock()) }
    val kicker = offer.secondsLeft
        ?.let { seconds ->
            val text = stringResource(R.string.feature_series_tv_up_next_in, seconds)
            val number = seconds.toString()
            buildAnnotatedString {
                append(text)
                // The count in cyan, as `.vp-next-body .cd`.
                text.lastIndexOf(number).takeIf { it >= 0 }?.let { start ->
                    addStyle(SpanStyle(color = LumoColors.Accent), start, start + number.length)
                }
            }
        }
        ?: AnnotatedString(stringResource(R.string.feature_series_tv_up_next))

    Box(modifier = modifier.tvOverscan()) {
        Row(
            modifier = Modifier
                .padding(bottom = CARD_LIFT)
                .width(CARD_WIDTH)
                .clip(LumoTvShapes.large)
                .background(CARD_FILL)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LumoPoster(
                posterUrl = posterUrl,
                title = seriesName,
                ratio = CARD_ART_RATIO,
                shape = LumoTvShapes.small,
                modifier = Modifier.width(CARD_ART_WIDTH),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = kicker,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
                    color = LumoColors.OnDarkMuted,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                Text(
                    text = "$tag · $name",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = LumoColors.OnDark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
                resume?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.sp),
                        color = LumoColors.OnDarkMuted,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                LumoTvButton(
                    text = stringResource(R.string.feature_series_tv_play_now),
                    onClick = onPlay,
                    primary = true,
                    focusRequester = focusRequester,
                    modifier = Modifier.padding(top = 9.dp),
                )
            }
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
    failure: EpisodePlayerFailure,
    title: String?,
    onRetry: () -> Unit,
    onOpenSources: () -> Unit,
    retryFocus: FocusRequester,
    onBack: () -> Unit,
    onBackToSeries: (() -> Unit)?,
) {
    var focused by remember { mutableStateOf(false) }
    // The focus goes to the first button there is: Back is the only one when
    // neither a retry nor "My sources" can help — never a panel with no target.
    val backTakesFocus = !failure.isRetryable() && failure != EpisodePlayerFailure.CredentialsRefused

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
            text = stringResource(R.string.feature_series_tv_back_hint),
            style = MaterialTheme.typography.bodyLarge,
            color = LumoColors.OnDarkMuted,
        )

        // The provider refused the credentials (C4, D2): retrying cannot help, and
        // the one target is the screen that says where a source is corrected.
        if (failure == EpisodePlayerFailure.CredentialsRefused) {
            LumoTvButton(
                text = stringResource(R.string.feature_series_player_open_sources),
                onClick = onOpenSources,
                primary = true,
                focusRequester = retryFocus,
            )
        }

        if (failure.isRetryable()) {
            Text(
                text = stringResource(R.string.feature_series_player_retry),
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
                    .fillMaxWidth(fraction = RETRY_WIDTH_FRACTION),
            )
        }

        // A button as well as the BACK key (CW-25): "Back" is one of the two ways
        // out the failure offers, and a remote's BACK is not a thing everybody tries.
        LumoTvButton(
            text = stringResource(
                if (onBackToSeries != null) R.string.feature_series_player_back_to_series else R.string.feature_series_player_back,
            ),
            onClick = onBackToSeries ?: onBack,
            focusRequester = retryFocus.takeIf { backTakesFocus },
        )
    }
}

@Composable
private fun EpisodePlayerFailure.tvMessage(): String = when (this) {
    is EpisodePlayerFailure.Unreachable ->
        stringResource(R.string.feature_series_player_unreachable)

    is EpisodePlayerFailure.TooManyStreams -> if (allowed == null) {
        stringResource(R.string.feature_series_player_too_many_streams)
    } else {
        stringResource(R.string.feature_series_player_too_many_streams_count, allowed)
    }

    EpisodePlayerFailure.SourceNotReady ->
        stringResource(R.string.feature_series_player_not_ready)

    EpisodePlayerFailure.CredentialsRefused ->
        stringResource(R.string.feature_series_player_auth_failed)

    EpisodePlayerFailure.SubscriptionExpired ->
        stringResource(R.string.feature_series_player_expired)

    EpisodePlayerFailure.EpisodeGone ->
        stringResource(R.string.feature_series_player_episode_gone)

    EpisodePlayerFailure.Unplayable ->
        stringResource(R.string.feature_series_player_unplayable)

    EpisodePlayerFailure.NotAStream ->
        stringResource(R.string.feature_series_player_not_a_stream)

    EpisodePlayerFailure.Unexpected ->
        stringResource(R.string.feature_series_player_unexpected)
}

/**
 * Ten seconds, against the phone's five.
 *
 * A remote may be on the arm of the sofa or under a cushion; a phone is already in
 * the hand. The number has to be long enough to reach for the remote and short
 * enough that somebody who wants the next episode is not waiting for permission.
 */
private const val AUTO_ADVANCE_SECONDS = 10

/** `.vp-next { width: 760px; bottom: 90px }`, halved; the art is 250 × 141. */
private val CARD_WIDTH = 380.dp
private val CARD_LIFT = 32.dp
private val CARD_ART_WIDTH = 125.dp
private const val CARD_ART_RATIO = 250f / 141f
private val CARD_FILL = Color(0xF516141D)

private const val FOCUS_ATTEMPTS = 20

private const val RETRY_WIDTH_FRACTION = 0.4f
