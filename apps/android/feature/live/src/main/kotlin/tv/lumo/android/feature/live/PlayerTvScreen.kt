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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import tv.lumo.android.core.data.NowAndNext
import tv.lumo.android.core.data.R as DataR
import tv.lumo.android.core.data.model.Channel
import tv.lumo.android.core.data.model.EpgProgramme
import tv.lumo.android.core.designsystem.component.LumoTvAcknowledgeDialog
import tv.lumo.android.core.designsystem.component.LumoTvButton
import tv.lumo.android.core.designsystem.format.formatTimeOfDay
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.lumoTvOnControl
import tv.lumo.android.core.designsystem.tv.tvOverscan
import tv.lumo.android.core.player.TrackOptions
import tv.lumo.android.core.player.spokenName
import tv.lumo.android.core.player.ui.LumoVideoSurface
import tv.lumo.android.core.player.ui.PlayerLifecycleEffect
import tv.lumo.android.core.player.ui.TvPlayerOptionsSheet

/**
 * The live player on a television (US-09, US-10), as the prototype draws it
 * since S19-04 (`tv/live.js`, « Lecteur direct »).
 *
 * <h2>The picture, and nothing to focus but the picture</h2>
 *
 * Full screen, no rail, no key hints of the shell. The picture holds the focus
 * and reads the remote:
 *
 * - ▲ ▼ change channel in the source's order, wrapping round; ▲ is the lower
 *   number, as in the list on the left. The bar names the new channel at once,
 *   and the stream is only asked for once the presses stop (0,65 s).
 * - ◀ opens the list of the channels over the picture, on the channel playing;
 *   the video goes on behind. OK changes channel, ▶ or `BACK` close.
 * - OK or ▶ show or hide the information bar.
 * - 0-9 types a number: three digits, or 1,5 s after the last one.
 * - Menu opens audio, subtitles and quality, when the stream offers a choice.
 * - Play/pause on the remote pauses. Not timeshift (v2): a paused live stream
 *   resumes at or near the live edge.
 * - `BACK` leaves the player, onto the channel being watched (US-10).
 *
 * <h2>The bar</h2>
 *
 * Shown five seconds at opening, four after a change of channel, six on OK:
 * logo, number, name, ★ for a favourite, `DIRECT`, the programme on now with its
 * slot and progress, « Ensuite », and on the right the quality, the audio track
 * and the subtitles. The pause, subtitles, quality and guide pills are gone: the
 * last three were mock-ups, and the remote's keys do what pause did.
 *
 * When the guide has nothing, the bar says « Pas de programme annoncé », as the
 * Direct's list does since S19-01.
 *
 * <h2>When playback has failed</h2>
 *
 * What happened, then *Réessayer* only when a new try can work (never for a
 * stream replaced by a web page, S16B-10), *Chaîne suivante* and *Quitter le
 * lecteur*. ▲ ▼ still change channel from there: a channel that does not answer
 * is no reason to leave.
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
    val subtitleSize by viewModel.subtitleSize.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val trackOptions by viewModel.trackOptions.collectAsStateWithLifecycle()
    val trackNotSaved by viewModel.trackNotSaved.collectAsStateWithLifecycle()
    val sourceDeleted by viewModel.sourceDeleted.collectAsStateWithLifecycle()

    // Coming back to the foreground is one of the moments the product names for
    // noticing a source deleted elsewhere (C4, D5). Leaving pauses what is
    // playing (S10B-03); see PlayerLifecycleEffect.
    PlayerLifecycleEffect(onForeground = viewModel::onForeground, onBackground = viewModel::onBackground)

    LaunchedEffect(channelId) { viewModel.start(channelId) }

    DisposableEffect(Unit) {
        onDispose { viewModel.stop() }
    }

    val channelSchedule by viewModel.channelSchedule.collectAsStateWithLifecycle()

    var pickingTracks by remember { mutableStateOf(false) }
    var listing by remember { mutableStateOf(false) }
    // Menu's panel (S19-05), and the sheet of a programme picked in the schedule.
    var menuOpen by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<ProgrammeSheet?>(null) }
    var sheetNow by remember { mutableStateOf(Instant.now()) }
    val overlay = listing || pickingTracks || menuOpen || channelSchedule != null || sheet != null
    // A second audio track, any subtitle, or two qualities (S13-01).
    val canPickTracks = trackOptions.known &&
        (trackOptions.audio.size > 1 || trackOptions.subtitles.isNotEmpty() || trackOptions.offersQualityChoice)

    // The bar: visible, for how long, restarted by each reason to show it.
    var bannerVisible by remember { mutableStateOf(false) }
    var bannerMillis by remember { mutableLongStateOf(BANNER_OPEN_MILLIS) }
    var bannerTick by remember { mutableIntStateOf(0) }
    fun showBanner(millis: Long) {
        bannerVisible = true
        bannerMillis = millis
        bannerTick++
    }
    LaunchedEffect(bannerTick) {
        if (!bannerVisible) return@LaunchedEffect
        delay(bannerMillis)
        bannerVisible = false
    }
    LaunchedEffect(Unit) { showBanner(BANNER_OPEN_MILLIS) }

    // The number being typed, and the one that matched nothing.
    var dialled by remember { mutableStateOf("") }
    var dialMiss by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(dialled) {
        if (dialled.isEmpty()) return@LaunchedEffect
        if (!dialComplete(dialled)) delay(DIAL_PAUSE_MILLIS)
        val number = dialled.toInt()
        dialled = ""
        val found = viewModel.findByNumber(number)
        if (found != null) {
            viewModel.tuneTo(found)
            showBanner(BANNER_ZAP_MILLIS)
        } else {
            dialMiss = number
            delay(DIAL_PAUSE_MILLIS)
            dialMiss = null
        }
    }

    // The channel the player knows beats the one the route named: after a zap
    // they differ, and BACK must land on the one being watched.
    val currentId = state.channel?.id ?: channelId
    val currentName = state.channel?.name ?: channelName

    BackHandler { onBack(currentId) }

    val surface = remember { FocusRequester() }
    val retry = remember { FocusRequester() }
    // Not while the deleted-source dialog is up: it is a window of its own, it
    // holds the focus.
    val failed = state.failure != null && !sourceDeleted

    LaunchedEffect(failed, overlay) {
        if (overlay) return@LaunchedEffect
        runCatching { if (failed) retry.requestFocus() else surface.requestFocus() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(surface)
            // The picture is not a control: it takes the D-pad without
            // pretending the whole screen is a button.
            .focusable()
            // Read on the way down: the video surface is an Android view that
            // takes the focus for itself on some sets.
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                // The list, the menu and its panels have the focus and their keys.
                if (overlay || sourceDeleted) return@onPreviewKeyEvent false
                zapStepOf(event.key)?.let { step ->
                    viewModel.zap(step)
                    showBanner(BANNER_ZAP_MILLIS)
                    return@onPreviewKeyEvent true
                }
                // A number typed leaves a channel that does not answer too.
                digitOf(event.key)?.let { digit ->
                    dialMiss = null
                    dialled = dialWith(dialled, digit)
                    return@onPreviewKeyEvent true
                }
                // On the failure panel, ◀ ▶ and OK are its buttons'.
                if (failed) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        listing = true
                        bannerVisible = false
                        true
                    }

                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.DirectionRight -> {
                        if (bannerVisible) bannerVisible = false else showBanner(BANNER_OK_MILLIS)
                        true
                    }

                    Key.Menu -> {
                        menuOpen = true
                        bannerVisible = false
                        true
                    }

                    Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                        val wantsPause = event.key != Key.MediaPlay
                        val wantsPlay = event.key != Key.MediaPause
                        if ((state.paused && wantsPlay) || (!state.paused && wantsPause)) viewModel.togglePause()
                        showBanner(BANNER_OK_MILLIS)
                        true
                    }

                    else -> false
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (bannerVisible) bannerVisible = false else showBanner(BANNER_OK_MILLIS)
            },
        contentAlignment = Alignment.Center,
    ) {
        LumoVideoSurface(
            player = viewModel.player,
            modifier = Modifier.fillMaxSize(),
            subtitleSize = subtitleSize,
        )

        // The source was deleted from another device, and the server has
        // confirmed it (US-024). Playback is already stopped.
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
                onLeave = { onBack(currentId) },
                onOpenSources = onOpenSources,
                retryFocus = retry,
            )

            bannerVisible -> {
                // Against the clock at this showing of the bar, over the window
                // fetched when the channel opened (S7-03).
                val now = remember(bannerTick, state.programmes) { Instant.now() }
                Banner(
                    channel = state.channel,
                    channelName = currentName,
                    favorite = state.favorite,
                    onAir = remember(state.programmes, now) { state.onAir(now) },
                    now = now,
                    tracks = trackOptions,
                    paused = state.paused,
                )
            }
        }

        if (dialled.isNotEmpty() || dialMiss != null) {
            Dial(
                text = dialMiss?.let { stringResource(R.string.feature_live_tv_no_channel_number, it) }
                    ?: dialled.padEnd(DIAL_DIGITS, '_'),
                modifier = Modifier.align(Alignment.TopEnd),
            )
        }

        if (listing) {
            val channels = viewModel.channelList.collectAsLazyPagingItems()
            val onAir by viewModel.listOnAir.collectAsStateWithLifecycle()
            var startIndex by remember { mutableStateOf<Int?>(null) }
            LaunchedEffect(Unit) { startIndex = viewModel.currentIndex() ?: 0 }
            val close = {
                listing = false
                runCatching { surface.requestFocus() }
                Unit
            }
            BackHandler { close() }
            startIndex?.let { start ->
                ChannelListOverlay(
                    channels = channels,
                    currentId = currentId,
                    onAir = onAir,
                    startIndex = start,
                    onVisible = viewModel::onListVisible,
                    onPick = { channel ->
                        close()
                        viewModel.tuneTo(channel)
                        showBanner(BANNER_ZAP_MILLIS)
                    },
                    onDismiss = close,
                )
            }
        }

        if (menuOpen) {
            BackHandler { menuOpen = false }
            PlayerMenuTv(
                channelNumber = state.channel?.number,
                channelName = currentName,
                canPickTracks = canPickTracks,
                onTracks = {
                    menuOpen = false
                    pickingTracks = true
                },
                onSchedule = {
                    menuOpen = false
                    viewModel.openSchedule()
                },
            )
        }

        // « Programme de la chaîne » over the picture (S19-05). The programme on
        // now is what is playing: OK on it goes back to the picture; any other
        // opens its sheet, without the watch action — the player is already on
        // the channel.
        channelSchedule?.let { schedule ->
            BackHandler { viewModel.closeSchedule() }
            ChannelScheduleTv(
                schedule = schedule,
                covered = sheet != null,
                onPick = { programme, moment ->
                    if (moment == ProgrammeMoment.Current) {
                        viewModel.closeSchedule()
                    } else {
                        sheetNow = Instant.now()
                        sheet = ProgrammeSheet(schedule.channelId, schedule.channelName, programme, schedule.channelNumber)
                    }
                },
            )
        }

        sheet?.let { open ->
            BackHandler { sheet = null }
            ProgrammeSheetTv(
                sheet = open,
                now = sheetNow,
                onClose = { sheet = null },
                onWatch = { sheet = null },
                onTimePassed = { sheetNow = Instant.now() },
                offerWatch = false,
            )
        }

        if (pickingTracks) {
            // BACK closes the panel and only the panel.
            BackHandler {
                pickingTracks = false
                runCatching { surface.requestFocus() }
            }
            TvPlayerOptionsSheet(
                options = trackOptions,
                choices = viewModel.trackChoices,
                notSaved = trackNotSaved,
                onDismiss = {
                    pickingTracks = false
                    runCatching { surface.requestFocus() }
                },
            )
        }
    }
}

// ---- the bar ---------------------------------------------------------------------

/** `.pl-banner` of the prototype, at the bottom of the picture. */
@Composable
private fun Banner(
    channel: Channel?,
    channelName: String?,
    favorite: Boolean,
    onAir: NowAndNext,
    now: Instant,
    tracks: TrackOptions,
    paused: Boolean,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            // Ink fading up from the bottom, so the bar reads over any picture.
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.45f to Color.Transparent,
                    1f to LumoColors.Ink.copy(alpha = 0.92f),
                ),
            )
            .tvOverscan(),
        contentAlignment = Alignment.BottomStart,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(15.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                channel?.let { ChannelLogo(it, size = BANNER_LOGO) }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        channel?.number?.let {
                            Text(
                                text = "%03d".format(it),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp,
                                ),
                                color = LumoColors.OnDark,
                            )
                        }
                        Text(
                            text = channelName ?: stringResource(R.string.feature_live_tv_unknown_channel),
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                            color = LumoColors.OnDarkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        if (favorite) {
                            Text(
                                text = "★",
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 10.5.sp),
                                color = LumoColors.AccentViolet,
                            )
                        }
                        LiveTag()
                    }

                    val current = onAir.current
                    Text(
                        text = current?.title ?: stringResource(R.string.feature_live_no_programme),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 22.sp,
                            lineHeight = 25.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = LumoColors.OnDark,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp, bottom = 6.dp),
                    )
                    current?.let { programme ->
                        Row(
                            modifier = Modifier.width(BANNER_TIME_WIDTH),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TimeText(formatTimeOfDay(programme.startsAt))
                            ProgrammeBar(
                                fraction = fractionOf(programme, now),
                                track = LumoColors.OnDark.copy(alpha = 0.18f),
                                modifier = Modifier.weight(1f),
                            )
                            TimeText(formatTimeOfDay(programme.endsAt))
                        }
                    }
                    onAir.next?.let { next ->
                        Row(
                            modifier = Modifier.padding(top = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.feature_live_tv_next_label),
                                style = BANNER_LINE,
                                color = LumoColors.OnDarkMuted,
                            )
                            Text(
                                text = "${formatTimeOfDay(next.startsAt)} · ${next.title}",
                                style = BANNER_LINE.copy(fontWeight = FontWeight.Medium),
                                color = LumoColors.OnDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (paused) Tag(stringResource(R.string.feature_live_tv_paused_tag))
                    channel?.quality?.let { Tag(it) }
                    if (tracks.known) {
                        tracks.audio.firstOrNull { it.selected }?.let { audio ->
                            (audio.spokenName() ?: audio.label)?.let {
                                Tag(stringResource(R.string.feature_live_tv_audio_tag, it))
                            }
                        }
                        val subtitles = tracks.subtitles.firstOrNull { it.selected }
                            ?.let { it.spokenName() ?: it.label }
                            ?: stringResource(R.string.feature_live_tv_subtitles_off)
                        Tag(stringResource(R.string.feature_live_tv_subtitles_tag, subtitles))
                    }
                }
            }

            Row(
                modifier = Modifier.padding(top = 15.dp),
                horizontalArrangement = Arrangement.spacedBy(17.dp),
            ) {
                KeyHint("▲ ▼", stringResource(R.string.feature_live_tv_key_zap))
                KeyHint("◀", stringResource(R.string.feature_live_tv_key_list))
                KeyHint("0-9", stringResource(R.string.feature_live_tv_key_number))
                KeyHint(stringResource(R.string.feature_live_tv_key_menu_name), stringResource(R.string.feature_live_tv_key_menu))
                KeyHint(stringResource(R.string.feature_live_tv_key_back_name), stringResource(R.string.feature_live_tv_leave_player))
            }
        }
    }
}

@Composable
private fun TimeText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
        color = LumoColors.OnDarkMuted,
        maxLines = 1,
    )
}

/** `.tag` of the prototype: a small outlined pill. */
@Composable
private fun Tag(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 9.5.sp),
        color = LumoColors.OnDarkMuted,
        maxLines = 1,
        modifier = Modifier
            .border(0.5.dp, LumoColors.Outline, LumoTvShapes.pill)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun KeyHint(key: String, label: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = key,
            style = BANNER_KEYS.copy(fontWeight = FontWeight.SemiBold),
            color = LumoColors.OnDarkMuted,
        )
        Text(text = label, style = BANNER_KEYS, color = LumoColors.OnDarkMuted.copy(alpha = 0.7f))
    }
}

/** « ● DIRECT » — the prototype's `.live-tag`, in the charter's `danger`. */
@Composable
private fun LiveTag() {
    Row(
        modifier = Modifier
            .background(LumoColors.Error.copy(alpha = 0.16f), LumoTvShapes.pill)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(LumoColors.Error),
        )
        Text(
            text = stringResource(R.string.feature_live_tv_live_badge),
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
            color = LumoColors.Error,
        )
    }
}

/** `.pl-digits`: the number being typed, top right. */
@Composable
private fun Dial(text: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.tvOverscan()) {
        Text(
            text = text,
            style = MaterialTheme.typography.displayMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 36.sp,
                letterSpacing = 3.sp,
            ),
            color = LumoColors.OnDark,
            modifier = Modifier
                .background(LumoColors.Ink.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                .padding(horizontal = 14.dp, vertical = 3.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

// ---- the channel list --------------------------------------------------------------

/**
 * `.pl-list`: the channels of the source over the left of the picture, the one
 * playing marked in cyan and focused at opening. OK changes channel and closes;
 * ▶ or `BACK` close without changing anything.
 */
@Composable
private fun ChannelListOverlay(
    channels: LazyPagingItems<Channel>,
    currentId: String,
    onAir: Map<String, EpgProgramme>,
    startIndex: Int,
    onVisible: (List<String>) -> Unit,
    onPick: (Channel) -> Unit,
    onDismiss: () -> Unit,
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (startIndex - LIST_ROWS_ABOVE).coerceAtLeast(0))
    val opening = remember { FocusRequester() }

    LaunchedEffect(channels.itemCount) {
        if (channels.itemCount == 0) return@LaunchedEffect
        // The current row is a placeholder until its page arrives; asking for
        // it is what loads that page.
        repeat(LIST_FOCUS_ATTEMPTS) {
            if (runCatching { opening.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(LIST_FOCUS_RETRY_MILLIS)
        }
    }
    LaunchedEffect(listState, channels) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.index } }
            .distinctUntilChanged()
            .collect { indices ->
                onVisible(indices.mapNotNull { index -> channels.peek(index)?.id })
            }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    0f to LIST_SCRIM,
                    0.6f to Color.Transparent,
                ),
            )
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionRight -> {
                        onDismiss()
                        true
                    }
                    // Nothing on the left: the list is against the edge.
                    Key.DirectionLeft -> true
                    else -> false
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .tvOverscan()
                .width(LIST_WIDTH),
        ) {
            Text(
                text = stringResource(R.string.feature_live_all_channels_category),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.5.sp),
                color = LumoColors.OnDarkMuted,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(count = channels.itemCount) { index ->
                    val channel = channels[index]
                    ListRow(
                        channel = channel,
                        current = channel?.id == currentId,
                        onAir = channel?.id?.let(onAir::get),
                        onPick = onPick,
                        modifier = if (index == startIndex) Modifier.focusRequester(opening) else Modifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun ListRow(
    channel: Channel?,
    current: Boolean,
    onAir: EpgProgramme?,
    onPick: (Channel) -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = LIST_ROW_HEIGHT)
            .onFocusChanged { focused = it.isFocused }
            .lumoTvControlFocus(focused, shape = LIST_ROW_SHAPE, rest = LIST_ROW_REST, scale = LumoFocus.RowScale)
            .drawWithContent {
                drawContent()
                // `.is-cur`: a cyan edge on the channel playing.
                if (current) drawRect(LumoColors.Accent, size = Size(2.dp.toPx(), size.height))
            }
            .then(
                if (channel != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onPick(channel) }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = channel?.number?.let { "%03d".format(it) }.orEmpty(),
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
            color = lumoTvOnControl(focused, LumoColors.OnDarkMuted, muted = true),
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(26.dp),
        )
        channel?.let { ChannelLogo(it, size = LIST_LOGO) } ?: Spacer(modifier = Modifier.size(LIST_LOGO))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel?.name.orEmpty(),
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                color = lumoTvOnControl(focused, LumoColors.OnDark),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (channel != null) {
                Text(
                    text = onAir?.title ?: stringResource(R.string.feature_live_no_programme),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 9.5.sp, lineHeight = 12.sp),
                    color = lumoTvOnControl(focused, LumoColors.OnDarkMuted, muted = true),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ---- when playback has failed --------------------------------------------------------

/** `.pl-error`: what happened, and what can be done about it. */
@Composable
private fun Failure(
    failure: PlayerFailure,
    channelName: String?,
    onRetry: () -> Unit,
    onNext: () -> Unit,
    onLeave: () -> Unit,
    onOpenSources: () -> Unit,
    retryFocus: FocusRequester,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FAILURE_SCRIM)
            .tvOverscan(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.width(FAILURE_WIDTH),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(LumoColors.Error.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "!",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                    color = LumoColors.Error,
                )
            }
            Text(
                text = channelName?.let { stringResource(R.string.feature_live_tv_failure_title_named, it) }
                    ?: stringResource(R.string.feature_live_tv_failure_title),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.5.sp, fontWeight = FontWeight.SemiBold),
                color = LumoColors.OnDark,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 13.dp, bottom = 6.dp)
                    .semantics { liveRegion = LiveRegionMode.Assertive },
            )
            Text(
                text = failure.tvMessage(),
                style = MaterialTheme.typography.bodyLarge,
                color = LumoColors.OnDarkMuted,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md)) {
                if (failure == PlayerFailure.CredentialsRefused) {
                    // Every channel of this source would be refused alike (C4,
                    // D2): the one target is the screen where a source is corrected.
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
                    LumoTvButton(text = stringResource(R.string.feature_live_tv_next_channel), onClick = onNext)
                } else {
                    LumoTvButton(
                        text = stringResource(R.string.feature_live_tv_next_channel),
                        onClick = onNext,
                        primary = true,
                        focusRequester = retryFocus,
                    )
                }
                LumoTvButton(text = stringResource(R.string.feature_live_tv_leave_player), onClick = onLeave)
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

/** The prototype's: 5 s at opening, 4 s after a change of channel, 6 s on OK. */
private const val BANNER_OPEN_MILLIS = 5_000L
private const val BANNER_ZAP_MILLIS = 4_000L
private const val BANNER_OK_MILLIS = 6_000L

private val BANNER_LOGO = 60.dp
private val BANNER_TIME_WIDTH = 380.dp
private val BANNER_LINE = androidx.compose.ui.text.TextStyle(fontSize = 11.sp)
private val BANNER_KEYS = androidx.compose.ui.text.TextStyle(fontSize = 9.5.sp)

private val LIST_WIDTH = 330.dp
private val LIST_ROW_HEIGHT = 42.dp
private val LIST_LOGO = 26.dp
private val LIST_ROW_SHAPE = RoundedCornerShape(6.dp)
private val LIST_ROW_REST = Color(0xE616141D)
private val LIST_SCRIM = Color(0xD9050408)
private const val LIST_ROWS_ABOVE = 3
private const val LIST_FOCUS_ATTEMPTS = 20
private const val LIST_FOCUS_RETRY_MILLIS = 50L

private val FAILURE_WIDTH = 500.dp
private val FAILURE_SCRIM = Color(0xD1050408)
