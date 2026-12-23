package tv.lumo.android.feature.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tv.lumo.android.core.common.playback.SubtitleSize
import tv.lumo.android.core.data.repository.FavoriteRepository
import tv.lumo.android.core.data.LumoError
import tv.lumo.android.core.data.LumoResult
import tv.lumo.android.core.data.NowAndNext
import tv.lumo.android.core.data.OnAirTracker
import tv.lumo.android.core.data.PlaybackSourceGuard
import tv.lumo.android.core.data.currentAndNext
import tv.lumo.android.core.data.model.Channel
import tv.lumo.android.core.data.model.EpgProgramme
import tv.lumo.android.core.data.model.PlaybackTarget
import tv.lumo.android.core.data.repository.CatalogueRepository
import tv.lumo.android.core.data.repository.EpgRepository
import tv.lumo.android.core.data.repository.PlaybackRepository
import tv.lumo.android.core.data.NetworkBlock
import tv.lumo.android.core.data.PlaybackNetworkGuard
import tv.lumo.android.core.data.repository.PlaybackPreferencesRepository
import tv.lumo.android.core.player.AudioTrack
import tv.lumo.android.core.player.TrackChoices
import tv.lumo.android.core.player.TrackOptions
import tv.lumo.android.core.player.BackgroundPlayback
import tv.lumo.android.core.player.LumoPlayer
import tv.lumo.android.core.player.PlaybackError
import tv.lumo.android.core.player.PlaybackRequest
import tv.lumo.android.core.player.PlaybackState
import tv.lumo.android.network.generated.model.ErrorCode

/**
 * Playing one channel (US-09).
 *
 * <h2>The URL is fetched per playback and kept nowhere</h2>
 *
 * `GET /channels/{id}/playback` is the only operation in the contract that emits
 * a stream URL, and on most Xtream panels that URL carries the user's own
 * credentials in its path. It is asked for at the moment of playing, handed
 * straight to the player, and never written to Room, to a log, or to saved state
 * (AGENTS.md §5). [PlaybackTarget] overrides `toString` for the same reason.
 *
 * <h2>Two failures, two sentences, and neither is a black rectangle</h2>
 *
 * US-09 names them. A stream that will not open gets a message and a retry —
 * "the application does not crash and does not sit on a silent black screen" is
 * the acceptance criterion, and a silent black screen is exactly what an
 * unhandled player error looks like. A subscription already streaming as much as
 * it allows gets a sentence naming **the user's own** limit, which
 * `PlaybackInfo.max_connections` is carried all the way here to make possible.
 *
 * <h2>The player is a singleton, so this stops it rather than releasing it</h2>
 *
 * A codec is scarce on the cheap boxes this product runs on. Releasing it here
 * would leave the next screen without a player at all; stopping clears the media
 * item, which is what drops the credential-bearing URL out of memory.
 *
 * <h2>What is on, asked once per channel (US-16, S7-03 taken up by S9-03)</h2>
 *
 * The guide of the channel is asked for **when the channel opens**, over three
 * hours, and never again while it plays: the bar opens several times an
 * evening, and each opening recomputes "now" and "next" over the window already
 * held ([PlayerUiState.onAir]) rather than asking the server. The one request
 * goes through [OnAirTracker], which the grid and the home screen share, so
 * that the three surfaces of S9-03 cannot count requests differently.
 */
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playback: PlaybackRepository,
    private val catalogue: CatalogueRepository,
    private val sourceGuard: PlaybackSourceGuard,
    epg: EpgRepository,
    clock: Clock,
    private val preferences: PlaybackPreferencesRepository,
    private val networkGuard: PlaybackNetworkGuard,
    favorites: FavoriteRepository,
    /** Exposed for the video surface, which needs the instance rather than its state. */
    val player: LumoPlayer,
) : ViewModel() {

    /** The options menu's choices, and the preference each one leaves (S13-01/02). */
    val trackChoices = TrackChoices(player, viewModelScope) { preferences.saveTrackPreferences(it) }
    val trackOptions: StateFlow<TrackOptions> = player.trackOptions
    val trackNotSaved: StateFlow<Boolean> = trackChoices.notSaved

    /** Video held back by the Wi-Fi only setting (S13-05). Never set on a television. */
    val networkBlock: StateFlow<NetworkBlock?> = networkGuard.block

    /** S15-02: leaving the application during a playback opens the floating window. Phone only. */
    val floatingWindowOnLeave: StateFlow<Boolean> = preferences.floatingWindowOnLeave
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** How big the television draws the subtitles (S21-03). */
    val subtitleSize: StateFlow<SubtitleSize> = preferences.subtitleSize
        .stateIn(viewModelScope, SharingStarted.Eagerly, SubtitleSize.Medium)

    init {
        // A channel has no position to keep: stopped, and *Resume* rejoins the
        // live edge of the current programme (Q7).
        networkGuard.watch(viewModelScope) {
            player.stop()
            _target.value = null
        }
    }

    /** *Try again* or *Resume* on the network panel. */
    fun retryAfterNetwork() = retry()

    private val guide = OnAirTracker(epg, clock, viewModelScope)

    /** What is on for the rows of the channel list (S19-04), apart from the bar's own guide. */
    private val listGuide = OnAirTracker(epg, clock, viewModelScope)

    private val _failure = MutableStateFlow<PlayerFailure?>(null)
    private val _target = MutableStateFlow<PlaybackTarget?>(null)
    private val _channel = MutableStateFlow<Channel?>(null)

    private val schedule = ChannelScheduleLoader(epg, clock, viewModelScope)

    /** « Programme de la chaîne » from the player's menu (S19-05), or null. */
    val channelSchedule: StateFlow<ChannelSchedule?> = schedule.schedule

    /** The schedule of the channel being watched. */
    fun openSchedule() {
        val channel = _channel.value ?: return
        schedule.open(channel.sourceId, channel.id, channel.name, channel.number)
    }

    fun closeSchedule() = schedule.close()
    private val _paused = MutableStateFlow(false)
    private var channelId: String? = null
    private var recorded = false

    val state: StateFlow<PlayerUiState> =
        combine(player.state, _failure, _target, _channel, _paused) { playback, failure, target, channel, paused ->
            PlayerUiState(
                playback = playback,
                // A failure this screen produced outranks the player's own: it
                // has a code behind it, and the player's is always UNKNOWN when
                // the stream never started.
                failure = failure ?: (playback as? PlaybackState.Failed)?.error?.asPlayerFailure(target),
                channel = channel,
                paused = paused,
            )
        }.combine(guide.programmes) { state, programmes ->
            // The guide of the channel on screen, which after "next channel" is
            // not the one the route named.
            state.copy(programmes = state.channel?.id?.let { programmes[it] }.orEmpty())
        }.combine(favorites.favoritedChannelIds()) { state, favorited ->
            state.copy(favorite = state.channel?.id in favorited)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = PlayerUiState(),
        )

    /** Called once, with the channel the screen was opened for. */
    /**
     * The audio tracks of what is playing, and the way to change which one plays.
     *
     * Passed straight through rather than folded into the screen's state: the
     * list changes when a container header is read and when a choice is made,
     * which is a handful of times per stream, while the state above changes
     * several times a second. One flow would recompose the picker at the tick
     * rate of a progress bar.
     */
    val audioTracks: StateFlow<List<AudioTrack>> = player.audioTracks

    fun selectAudioTrack(id: String) = player.selectAudioTrack(id)
    // ---- zapping (S19-04) ---------------------------------------------------

    /**
     * Every channel of the source being played, in its order: the list ◀ opens
     * over the picture. The source's order, as ▲ ▼ use it — the player is not
     * told which category the viewer came from.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val channelList: Flow<PagingData<Channel>> = _channel
        .map { it?.sourceId }
        .distinctUntilChanged()
        .flatMapLatest { sourceId -> sourceId?.let { catalogue.channels(it) } ?: emptyFlow() }
        .cachedIn(viewModelScope)

    /** What is on now for the rows of [channelList] the list has shown. */
    val listOnAir: StateFlow<Map<String, EpgProgramme>> = listGuide.onAir

    /** The rows the channel list shows: one request for those not asked yet. */
    fun onListVisible(channelIds: List<String>) {
        val sourceId = _channel.value?.sourceId ?: return
        if (channelIds.isNotEmpty()) listGuide.show(sourceId, channelIds)
    }

    /** Where the channel on screen sits in [channelList], for the list to open on it. */
    suspend fun currentIndex(): Int? = channelId?.let { catalogue.channelIndex(it) }

    /** The channel a viewer typed, in the source being played. */
    suspend fun findByNumber(number: Int): Channel? =
        _channel.value?.sourceId?.let { catalogue.channelByNumber(it, number) }

    private val zapping = Mutex()
    private var tuning: Job? = null

    /**
     * ▲ ▼ (S19-04): the channel [step] places away, wrapping round. The bar
     * names the new channel at once; the stream is asked for only once the
     * presses stop ([ZAP_SETTLE_MILLIS]) — ten channels crossed are not ten
     * streams opened at the provider, nor ten entries in « Récentes ».
     */
    fun zap(step: Int) {
        viewModelScope.launch {
            zapping.withLock {
                val from = channelId ?: return@withLock
                val to = catalogue.neighbourChannel(from, step) ?: return@withLock
                switchTo(to, settle = true)
            }
        }
    }

    /** A channel picked in the list or typed: played at once. */
    fun tuneTo(channel: Channel) {
        viewModelScope.launch { zapping.withLock { switchTo(channel, settle = false) } }
    }

    private fun switchTo(channel: Channel, settle: Boolean) {
        if (channel.id == channelId && _target.value != null && _failure.value == null) return
        channelId = channel.id
        _channel.value = channel
        _failure.value = null
        // The previous picture goes at once: the bar already names another channel.
        player.stop()
        _target.value = null
        guide.show(channel.sourceId, listOf(channel.id))
        tuning?.cancel()
        tuning = viewModelScope.launch {
            if (settle) delay(ZAP_SETTLE_MILLIS)
            open(channel.id)
        }
    }

    fun start(channelId: String) {
        if (this.channelId == channelId) return
        this.channelId = channelId
        viewModelScope.launch {
            val channel = catalogue.channel(channelId)
            _channel.value = channel
            // The source comes from the cached row: a stream says nothing to the
            // API for as long as it plays, so the question "does this source still
            // exist" has to be asked on a clock (US-024).
            channel?.sourceId?.let(::watchSource)
            // One request, now, over three hours (S7-03). Nothing when the
            // channel is not cached: there is no source to ask under.
            channel?.sourceId?.let { guide.show(it, listOf(channelId)) }
        }
        open(channelId)
    }

    private fun watchSource(sourceId: String) = sourceGuard.watch(viewModelScope, sourceId) {
        // Stopped before the sentence appears. Stop, not release: the player is
        // shared by the process, and stopping is what drops the stream URL.
        player.stop()
        _target.value = null
    }

    // ---- a source deleted elsewhere while this plays (US-024, C4 D5) --------

    /**
     * True once the server has **proven** that the source of what is playing was
     * deleted — `404 SOURCE_NOT_FOUND`, never a network error. Playback has been
     * stopped by then; the screen says so and offers *Continue*.
     */
    val sourceDeleted: StateFlow<Boolean> = sourceGuard.deleted

    /** What leaving the screen and coming back do to the stream (S10B-03). */
    private val background = BackgroundPlayback(player)

    /** The application is back in front of somebody: a reason to ask the server early. */
    fun onForeground() {
        sourceGuard.onForeground()
        if (!sourceGuard.deleted.value) background.onForeground(live = true)
    }

    /** HOME, the TV's input switch, the screen going off: nobody is watching. */
    fun onBackground() {
        background.onBackground()
    }

    /**
     * *Continue*. The active source is re-decided first — the one left, a question
     * when several are, "add a source" when none is — and only then does the
     * screen leave, onto a shell that already knows what it browses. Nothing else
     * is started on the viewer's behalf.
     */
    fun onSourceDeletedAcknowledged(leave: () -> Unit) {
        // Once: a second press while the list is being read would pop a second
        // entry off the back stack, and take the viewer out of where they were.
        if (acknowledging) return
        acknowledging = true

        viewModelScope.launch {
            sourceGuard.acknowledge()
            leave()
        }
    }

    private var acknowledging = false

    fun retry() {
        val channelId = channelId ?: return
        open(channelId)
    }

    /**
     * « Chaîne suivante » on a stream that stopped: the channel after this one
     * in the source's order, played in place. At the end of the list nothing
     * happens, which the screen already says by staying where it is.
     */
    fun next() {
        val channelId = channelId ?: return
        viewModelScope.launch {
            val next = catalogue.nextChannel(channelId) ?: return@launch
            zapping.withLock { switchTo(next, settle = false) }
        }
    }

    /**
     * Pause and resume, on a live stream. Not timeshift (v2, AGENTS.md §6): a
     * paused live stream resumes at or near the live edge, which is what the
     * button honestly does.
     */
    fun togglePause() {
        // Our own flag rather than the player's state: Media3 reports "paused"
        // while it rebuffers a live stream too, and a button that read that
        // would resume a stream nobody had paused.
        if (_paused.value) player.resume() else player.pause()
        _paused.update { !it }
    }

    /**
     * *Direct*, from the floating window (S15-01): back to the live edge, playing.
     * A paused channel resumed with [togglePause] picks up near where the buffer
     * stopped; this is the button that says "now".
     */
    fun goLive() {
        _paused.value = false
        player.resumeAtLiveEdge()
    }

    private fun open(channelId: String) {
        _failure.value = null
        _paused.value = false
        recorded = false
        background.reset()

        viewModelScope.launch {
            // Wi-Fi only (S13-05): a channel is a video launch like any other.
            if (!networkGuard.admit()) return@launch

            val result = playback.playbackTarget(channelId)
            // Zapped away while the server answered (S19-04): this stream is
            // nobody's any more, and playing it would undo the press.
            if (this@PlayerViewModel.channelId != channelId) return@launch
            when (result) {
                is LumoResult.Success -> {
                    val target = result.value
                    _target.value = target
                    val languages = preferences.trackPreferences()
                    trackChoices.opened(languages)
                    // For a Chromecast's screen (S16-01): the cached row, read once.
                    val channel = _channel.value?.takeIf { it.id == channelId } ?: catalogue.channel(channelId)
                    player.play(
                        PlaybackRequest(
                            streamUrl = target.streamUrl,
                            // The channel's name: what a Chromecast shows (S16-01).
                            title = channel?.name,
                            isLive = true,
                            trackPreferences = languages,
                            // S16: never offered to a Chromecast, which cannot send it.
                            needsUserAgent = target.userAgent != null,
                            artworkUrl = channel?.logoUrl,
                        ),
                    )
                    recordWatched(channelId)
                }

                is LumoResult.Failure -> _failure.value = result.error.asPlayerFailure()
            }
        }
    }

    /**
     * Records that a channel was actually watched.
     *
     * Sent when playback is started, never when a channel is focused or scrolled
     * past: a "recently watched" rail built from what a finger flicked over is
     * noise, and it is the user's own history being made worse. Failure is
     * ignored on purpose — this is a side effect of watching television, not a
     * step of it, and a player that interrupted itself to report a failed
     * bookkeeping call would be worse than a rail that misses an entry.
     */
    private fun recordWatched(channelId: String) {
        if (recorded) return
        recorded = true
        viewModelScope.launch { playback.recordWatched(channelId) }
    }

    /** Leaving the screen. The player survives; the stream and its URL do not. */
    fun stop() {
        sourceGuard.stop()
        networkGuard.idle()
        background.reset()
        player.stop()
        guide.clear()
        listGuide.clear()
        schedule.close()
        tuning?.cancel()
        _target.value = null
        _channel.value = null
        channelId = null
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L

        /** The prototype's 0,65 s: how long ▲ ▼ must rest before a stream is asked for. */
        const val ZAP_SETTLE_MILLIS = 650L
    }
}

data class PlayerUiState(
    val playback: PlaybackState = PlaybackState.Idle,
    val failure: PlayerFailure? = null,
    /** The channel being played, from the cache: name, number, quality for the bar. */
    val channel: Channel? = null,
    /** The viewer pressed pause; the picture is held until they press again. */
    val paused: Boolean = false,
    /**
     * The channel's guide over the three hours from its opening, or empty: no
     * `tvg_id`, no guide on the source, a guide that has not loaded — the three
     * are one empty list here, and the bar draws nothing for it (S7-03).
     */
    val programmes: List<EpgProgramme> = emptyList(),
    /** The channel on screen is a favourite: ★ on the bar (S19-04). */
    val favorite: Boolean = false,
) {

    /**
     * "En ce moment" and "Ensuite" at [now], over the window held.
     *
     * Computed when the bar opens, with the screen's clock, and not on a timer:
     * a bar that goes away after five seconds has no business redrawing per
     * second (S7-03). Both null when the guide has nothing — and the bar then
     * shows the channel's name, as before, and nothing else.
     */
    fun onAir(now: Instant): NowAndNext = currentAndNext(programmes, now)
}

/** What this screen can say, and what it offers when it says it. */
sealed interface PlayerFailure {

    /** Worth trying again unchanged: the server did not answer, or the app is offline. */
    data class Unreachable(val retryable: Boolean = true) : PlayerFailure

    /**
     * The subscription is already streaming as much as it allows.
     *
     * [allowed] is the user's own ceiling, echoed from their panel by
     * `PlaybackInfo.max_connections`. Null when the panel did not say — the
     * sentence then names the limit without a number rather than inventing one.
     */
    data class TooManyStreams(val allowed: Int?) : PlayerFailure

    /**
     * `SOURCE_NOT_READY`: the source is being refreshed, or was never imported.
     *
     * Since lot C4 the catalogue stays browsable during a refresh and **playback
     * waits for its end**, so this is what somebody meets when they press a
     * channel they can see. Worth trying again: the refresh ends.
     */
    data object SourceNotReady : PlayerFailure

    /**
     * `SOURCE_AUTH_FAILED`: the last synchronisation had its credentials refused
     * by the provider, and the server will not hand out a stream that would be
     * refused too (C4, decision D2). Retrying cannot help; "My sources" can.
     */
    data object CredentialsRefused : PlayerFailure

    /** The user's subscription with their provider has expired. */
    data object SubscriptionExpired : PlayerFailure

    /** The channel is gone — dropped by a re-synchronisation, most likely. */
    data object ChannelGone : PlayerFailure

    /** Reached, and not decodable on this device. Retrying will not help. */
    data object Unplayable : PlayerFailure

    /**
     * The server sent a web page instead of the stream (S16B-10): a block by the
     * internet provider, or the server's own error page. Not the device's fault.
     */
    data object NotAStream : PlayerFailure

    data object Unexpected : PlayerFailure
}

/** The contract's refusals. All four of the `409`s are different sentences. */
internal fun LumoError.asPlayerFailure(): PlayerFailure = when (this) {
    is LumoError.Offline -> PlayerFailure.Unreachable()
    is LumoError.Api -> when (code) {
        ErrorCode.SOURCE_MAX_CONNECTIONS -> PlayerFailure.TooManyStreams(null)
        ErrorCode.SOURCE_NOT_READY -> PlayerFailure.SourceNotReady
        ErrorCode.SOURCE_AUTH_FAILED -> PlayerFailure.CredentialsRefused
        ErrorCode.SOURCE_EXPIRED -> PlayerFailure.SubscriptionExpired
        ErrorCode.CHANNEL_NOT_FOUND -> PlayerFailure.ChannelGone
        else -> PlayerFailure.Unexpected
    }
    is LumoError.UnknownCode, is LumoError.Unreadable -> PlayerFailure.Unexpected
}

/**
 * The player's own failures.
 *
 * `REFUSED` is the interesting one: a panel out of allowed connections answers
 * with an HTTP error rather than a network failure, so this is the case US-09
 * asks to be worded as a subscription limit rather than as an outage — and the
 * number comes from the target the server already handed us.
 */
internal fun PlaybackError.asPlayerFailure(target: PlaybackTarget?): PlayerFailure = when (this) {
    PlaybackError.UNREACHABLE -> PlayerFailure.Unreachable()
    PlaybackError.REFUSED -> PlayerFailure.TooManyStreams(target?.maxConnections)
    PlaybackError.UNPLAYABLE -> PlayerFailure.Unplayable
    PlaybackError.NOT_A_STREAM -> PlayerFailure.NotAStream
    PlaybackError.UNKNOWN -> PlayerFailure.Unexpected
}
