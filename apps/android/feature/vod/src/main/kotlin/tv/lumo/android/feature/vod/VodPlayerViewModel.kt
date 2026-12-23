package tv.lumo.android.feature.vod

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import tv.lumo.android.core.common.playback.SubtitleSize
import tv.lumo.android.core.data.LumoError
import tv.lumo.android.core.data.LumoResult
import tv.lumo.android.core.data.PlaybackSourceGuard
import tv.lumo.android.core.data.model.VodPlaybackTarget
import tv.lumo.android.core.data.model.WatchReport
import tv.lumo.android.core.data.repository.PlaybackRepository
import tv.lumo.android.core.data.repository.ProgressRepository
import tv.lumo.android.core.data.repository.VodRepository
import tv.lumo.android.core.data.NetworkBlock
import tv.lumo.android.core.data.PlaybackNetworkGuard
import tv.lumo.android.core.data.repository.PlaybackPreferencesRepository
import tv.lumo.android.core.player.AudioTrack
import tv.lumo.android.core.player.TrackChoices
import tv.lumo.android.core.player.TrackOptions
import tv.lumo.android.core.player.BackgroundPlayback
import tv.lumo.android.core.player.LumoPlayer
import tv.lumo.android.core.player.PlaybackError
import tv.lumo.android.core.player.PlaybackProgress
import tv.lumo.android.core.player.PlaybackRequest
import tv.lumo.android.core.player.PlaybackState
import tv.lumo.android.core.player.SeekAvailability
import tv.lumo.android.core.player.seekWhenSeekable
import tv.lumo.android.network.generated.model.ErrorCode

/**
 * Playing one film (US-13).
 *
 * <h2>The same player, and the same rules about its URL</h2>
 *
 * `GET /vod/{id}/playback` is the film half of the one operation family that
 * emits a stream URL, and everything written on `PlayerViewModel` applies
 * unchanged: fetched per playback, handed straight to the player, never written
 * to Room, to a log or to saved state (AGENTS.md §5). [VodPlaybackTarget]
 * overrides `toString` for the same reason its channel counterpart does.
 *
 * <h2>Three differences, and all three are what a film is</h2>
 *
 * **It is not live.** No live indicator, and `isLive = false` on the request —
 * which is what makes the player treat the stream as a file with an end rather
 * than as an edge to join.
 *
 * **It can be moved through, sometimes.** Seeking a progressive file needs the
 * user's own server to answer HTTP `Range` requests, and a great many panels do
 * not. `core:player` reports which of the four states applies, and this screen
 * draws a working scrubber only for one of them.
 *
 * **Its position is written, and a channel's is not.** Every thirty seconds while
 * playing, on pause, and on the way out — never per frame: `PUT /me/progress` is
 * an idempotent upsert, not a stream, and thirty seconds is the trade between
 * losing a minute when the process is killed and writing two thousand times a
 * film.
 *
 * The guard against saving a *live* position is [savable], and it is a function
 * rather than a comment because the risk is real: this view model and the channel
 * player share one [LumoPlayer], and a shared player is exactly the thing that
 * ends up writing a position for a continuous stream on its own.
 */
@HiltViewModel
class VodPlayerViewModel @Inject constructor(
    private val playback: PlaybackRepository,
    private val progress: ProgressRepository,
    private val sourceGuard: PlaybackSourceGuard,
    private val preferences: PlaybackPreferencesRepository,
    private val networkGuard: PlaybackNetworkGuard,
    /** The poster, from the cache, for a Chromecast (S16-01). */
    private val vod: VodRepository,
    /** Exposed for the video surface, which needs the instance rather than its state. */
    val player: LumoPlayer,
) : ViewModel() {

    private val _failure = MutableStateFlow<VodPlayerFailure?>(null)
    private val _target = MutableStateFlow<VodPlaybackTarget?>(null)
    private var filmId: String? = null
    private var sourceId: String? = null
    private var resumeFromMs: Long = 0L
    private var saver: Job? = null
    private var resumeSeek: Job? = null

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
        networkGuard.watch(viewModelScope, ::interruptForNetwork)
    }

    /**
     * The network turned against video during playback (S13-05): position saved
     * and kept, stream **stopped** — a paused player keeps buffering — and nothing
     * restarted until *Resume*, which checks the network again.
     */
    private fun interruptForNetwork() {
        resumeSeek?.cancel()
        val snapshot = player.progress.value
        if (snapshot.savable()) resumeFromMs = snapshot.positionMs
        saveNow()
        saver?.cancel()
        saver = null
        player.stop()
        _target.value = null
    }

    /** *Try again* or *Resume* on the network panel. */
    fun retryAfterNetwork() = retry()

    val state: StateFlow<VodPlayerUiState> =
        combine(
            player.state,
            player.progress,
            _failure,
            _target,
        ) { playbackState, progress, failure, target ->
            VodPlayerUiState(
                playback = playbackState,
                progress = progress,
                // A failure this screen produced outranks the player's own: it
                // carries a contract code, and the player's is UNKNOWN whenever
                // the stream never started at all.
                failure = failure
                    ?: (playbackState as? PlaybackState.Failed)?.error?.asVodFailure(target),
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = VodPlayerUiState(),
        )

    /**
     * Called once, with the film the screen was opened for.
     *
     * @param sourceId needed to save a position: it is part of the key the
     *   contract upserts on. The screen has it because the film's own screen
     *   read it from the cache before opening this one.
     * @param resumeFromMs where the viewer chose to start. Zero is the
     *   beginning, and that is a choice somebody made on the previous screen —
     *   never a default this player applied on their behalf.
     */
    fun start(filmId: String, sourceId: String, title: String?, resumeFromMs: Long) {
        if (this.filmId == filmId) return
        this.filmId = filmId
        this.sourceId = sourceId
        this.resumeFromMs = resumeFromMs
        open(filmId, title)

        // A film is two hours without a word to the API — the stream comes from
        // the user's own server — so "does this source still exist" is asked on a
        // clock (US-024). A blank id, from a deep link, watches nothing.
        sourceGuard.watch(viewModelScope, sourceId) {
            // No last save: the progress row went with the source, and the server
            // would answer `404` to a write that names it.
            saver?.cancel()
            saver = null
            player.stop()
            _target.value = null
        }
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
        if (!sourceGuard.deleted.value) background.onForeground(live = false)
    }

    /** HOME, the TV's input switch, the screen going off: nobody is watching. */
    fun onBackground() {
        // The most likely last position of the evening: kept now, not in thirty seconds.
        if (background.onBackground()) saveNow()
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
        val filmId = filmId ?: return
        open(filmId, currentTitle)
    }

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
    fun seekTo(positionMs: Long) = player.seekTo(positionMs)

    fun togglePlayPause() {
        if (player.state.value is PlaybackState.Playing) {
            player.pause()
            onPaused()
        } else {
            player.resume()
        }
    }

    private var currentTitle: String? = null

    private fun open(filmId: String, title: String?) {
        resumeSeek?.cancel()
        _failure.value = null
        background.reset()
        currentTitle = title

        viewModelScope.launch {
            // Wi-Fi only (S13-05): blocked, not even the stream address is asked for.
            if (!networkGuard.admit()) return@launch

            when (val result = playback.vodPlaybackTarget(filmId)) {
                is LumoResult.Success -> {
                    val target = result.value
                    _target.value = target
                    val languages = preferences.trackPreferences()
                    trackChoices.opened(languages)
                    player.play(
                        PlaybackRequest(
                            streamUrl = target.streamUrl,
                            title = title,
                            // The whole reason a film gets a scrubber and a
                            // channel does not.
                            isLive = false,
                            trackPreferences = languages,
                            // S16: never offered to a Chromecast, which cannot send it.
                            needsUserAgent = target.userAgent != null,
                            artworkUrl = vod.filmsByIds(listOf(filmId)).firstOrNull()?.posterUrl,
                        ),
                    )
                    // After `play`, because the player has no timeline before it, and only
                    // once the stream says it can be moved through: asked while that is
                    // still unknown, the seek used to be dropped and every resume started
                    // from zero (S12-05). A server that will not serve part of a file
                    // cannot resume one either, and is not asked to.
                    resumeSeek = viewModelScope.launch { player.seekWhenSeekable(resumeFromMs) }
                    startSaving()
                }

                is LumoResult.Failure -> _failure.value = result.error.asVodFailure()
            }
        }
    }

    /**
     * Leaving the screen. The player survives; the stream and its URL do not.
     *
     * The last save happens **before** the player is stopped, because stopping
     * resets the position to zero — saving after it would write a viewer back to
     * the beginning of every film they leave.
     */
    fun stop() {
        resumeSeek?.cancel()
        sourceGuard.stop()
        networkGuard.idle()
        background.reset()
        // Nothing to save once the source is gone: its progress went with it.
        if (!sourceGuard.deleted.value) saveNow()
        saver?.cancel()
        saver = null
        player.stop()
        _target.value = null
    }

    /**
     * The thirty-second loop.
     *
     * A loop rather than a listener, because nothing in the player fires as time
     * passes — the position advances with the clock. It runs while a stream is
     * loaded, including while paused: pausing is the single most likely moment
     * for somebody to walk away, and a paused position is the one most worth
     * having.
     */
    private fun startSaving() {
        saver?.cancel()
        saver = viewModelScope.launch {
            while (isActive) {
                delay(SAVE_EVERY_MILLIS)
                saveNow()
            }
        }
    }

    /** A tap on pause. The moment a position is most likely to matter. */
    private fun onPaused() = saveNow()

    private fun saveNow() {
        val filmId = filmId ?: return
        val sourceId = sourceId ?: return
        val snapshot = player.progress.value
        if (!snapshot.savable()) return
        // Read with the position, synchronously: `stop()` resets both right after.
        val report = player.watchReport()

        viewModelScope.launch {
            progress.save(
                sourceId = sourceId,
                filmId = filmId,
                positionMs = snapshot.positionMs,
                durationMs = snapshot.durationMs,
                report = report,
            )
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L

        /** See the class documentation: an upsert, not a stream. */
        const val SAVE_EVERY_MILLIS = 30_000L
    }
}

data class VodPlayerUiState(
    val playback: PlaybackState = PlaybackState.Idle,
    val progress: PlaybackProgress = PlaybackProgress(),
    val failure: VodPlayerFailure? = null,
)

/**
 * What this screen can say.
 *
 * Its own type rather than `feature:live`'s, and not out of preference: a feature
 * module never depends on another feature module (`settings.gradle.kts`), and the
 * two lists genuinely differ — a film cannot be `SOURCE_MAX_CONNECTIONS`-free and
 * a channel cannot be `VOD_ITEM_NOT_FOUND`. The day a third surface needs them
 * both, the shared half moves down into `core:`; duplicating two enums is a
 * smaller debt than a dependency the architecture forbids.
 */
sealed interface VodPlayerFailure {

    /** Worth trying again unchanged: the server did not answer, or we are offline. */
    data class Unreachable(val retryable: Boolean = true) : VodPlayerFailure

    /**
     * The subscription is already streaming as much as it allows.
     *
     * A film counts against that ceiling exactly as a channel does, and the
     * sentence has to name **the user's own** provider's rule rather than imply
     * ours (US-09).
     */
    data class TooManyStreams(val allowed: Int?) : VodPlayerFailure

    /**
     * `SOURCE_NOT_READY`: the source is being refreshed, or was never imported.
     * Since lot C4 the catalogue stays browsable during a refresh and **playback
     * waits for its end**. Worth trying again: the refresh ends.
     */
    data object SourceNotReady : VodPlayerFailure

    /**
     * `SOURCE_AUTH_FAILED`: the provider refused the credentials at the last
     * synchronisation, and the server will not hand out a stream that would be
     * refused too (C4, decision D2). Retrying cannot help; "My sources" can.
     */
    data object CredentialsRefused : VodPlayerFailure

    /** The user's subscription with their provider has expired. */
    data object SubscriptionExpired : VodPlayerFailure

    /** The film is gone — dropped by a re-synchronisation, most likely. */
    data object FilmGone : VodPlayerFailure

    /** Reached, and not decodable on this device. Retrying will not help. */
    data object Unplayable : VodPlayerFailure

    /**
     * The server sent a web page instead of the stream (S16B-10): a block by the
     * internet provider, or the server's own error page. Not the device's fault.
     */
    data object NotAStream : VodPlayerFailure

    data object Unexpected : VodPlayerFailure
}

internal fun LumoError.asVodFailure(): VodPlayerFailure = when (this) {
    is LumoError.Offline -> VodPlayerFailure.Unreachable()
    is LumoError.Api -> when (code) {
        ErrorCode.SOURCE_MAX_CONNECTIONS -> VodPlayerFailure.TooManyStreams(null)
        ErrorCode.SOURCE_NOT_READY -> VodPlayerFailure.SourceNotReady
        ErrorCode.SOURCE_AUTH_FAILED -> VodPlayerFailure.CredentialsRefused
        ErrorCode.SOURCE_EXPIRED -> VodPlayerFailure.SubscriptionExpired
        ErrorCode.VOD_ITEM_NOT_FOUND -> VodPlayerFailure.FilmGone
        else -> VodPlayerFailure.Unexpected
    }
    is LumoError.UnknownCode, is LumoError.Unreadable -> VodPlayerFailure.Unexpected
}

internal fun PlaybackError.asVodFailure(
    target: VodPlaybackTarget?,
): VodPlayerFailure = when (this) {
    PlaybackError.UNREACHABLE -> VodPlayerFailure.Unreachable()
    PlaybackError.REFUSED -> VodPlayerFailure.TooManyStreams(target?.maxConnections)
    PlaybackError.UNPLAYABLE -> VodPlayerFailure.Unplayable
    PlaybackError.NOT_A_STREAM -> VodPlayerFailure.NotAStream
    PlaybackError.UNKNOWN -> VodPlayerFailure.Unexpected
}

/** Whether trying the same thing again can help. Same answers as the channel player. */
internal fun VodPlayerFailure.isRetryable(): Boolean = when (this) {
    is VodPlayerFailure.Unreachable -> retryable
    is VodPlayerFailure.TooManyStreams -> true
    VodPlayerFailure.SourceNotReady -> true
    VodPlayerFailure.CredentialsRefused -> false
    VodPlayerFailure.SubscriptionExpired -> false
    VodPlayerFailure.FilmGone -> false
    VodPlayerFailure.Unplayable -> false
    VodPlayerFailure.NotAStream -> false
    VodPlayerFailure.Unexpected -> true
}

/**
 * Whether this position is worth sending to the server.
 *
 * <h2>Two guards, and only one of them is an optimisation</h2>
 *
 * **A live stream is never saved.** `ProgressItemType` has no `LIVE` value, so
 * the contract cannot express it — but a type system does not stop a shared
 * player from being handed a channel and this view model from writing what it
 * reports. The sprint asks for a test on each client for exactly that reason,
 * and this function is what a test can hold.
 *
 * **A position of zero is not saved either**, and that one is not thrift: a save
 * at zero overwrites a real position with the beginning of the film. It happens
 * on every open — the player reports zero for the frames before the first one
 * decodes — so without this guard opening a film and closing it immediately
 * would lose where somebody was.
 *
 * `UNKNOWN` is refused with the same reasoning: nothing has loaded, so whatever
 * the position says is not a position.
 */
/**
 * What a save carries besides the position (S12-02, `adr/0012`): the intervals
 * actually watched since the previous save, when the position was read, and when
 * this playback really started. The server decides what that makes eligible.
 */
internal fun LumoPlayer.watchReport(now: Long = System.currentTimeMillis()): WatchReport {
    val watched = takeWatched()
    return WatchReport(
        observedAtMs = now,
        sessionStartedAtMs = watched.sessionStartedAtMs,
        segments = watched.segments.map { it.startedAtMs to it.endedAtMs },
    )
}

internal fun PlaybackProgress.savable(): Boolean = when (seek) {
    SeekAvailability.LIVE, SeekAvailability.UNKNOWN -> false
    SeekAvailability.AVAILABLE, SeekAvailability.REFUSED -> positionMs > 0L
}
