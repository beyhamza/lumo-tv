package tv.lumo.android.feature.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tv.lumo.android.core.data.LumoResult
import tv.lumo.android.core.data.model.PlaybackTarget
import tv.lumo.android.core.data.repository.PlaybackPreferencesRepository
import tv.lumo.android.core.data.repository.PlaybackRepository
import tv.lumo.android.core.player.LumoPlayer
import tv.lumo.android.core.player.PlaybackRequest
import tv.lumo.android.core.player.PlaybackState

/**
 * The muted picture in the Direct's preview column (S19-02).
 *
 * It starts once the focus has rested [delayMillis] on a channel, so that walking
 * down the list asks for nothing. It stops as soon as the focus leaves that
 * channel, and when the screen stops. It runs on **the process's one player**, so
 * there is no second decoder and no second connection to the user's provider: a
 * cheap box has one or two decoders, and a subscription often allows a single
 * stream. Opening the channel replaces the preview with the real stream, on the
 * same player.
 *
 * A failed preview is dropped and said in two words, « Aperçu indisponible », as
 * the prototype does: the reason belongs to the player, when somebody actually
 * asks to watch.
 *
 * Kept free of Android so that its timing can be tested; [LivePreviewViewModel]
 * is the screen's handle on it.
 */
class LivePreview(
    private val scope: CoroutineScope,
    private val player: LumoPlayer,
    private val fetchTarget: suspend (channelId: String) -> LumoResult<PlaybackTarget>,
    private val delayMillis: Long = LIVE_PREVIEW_DELAY_MILLIS,
) {
    private val _playing = MutableStateFlow<String?>(null)

    /** The channel whose preview the player has been asked to play, or null. */
    val playing: StateFlow<String?> = _playing.asStateFlow()

    private val _unavailable = MutableStateFlow<String?>(null)

    /** The channel whose preview could not start or stopped on an error, or null. */
    val unavailable: StateFlow<String?> = _unavailable.asStateFlow()

    /** The player's state, for the column to show the picture only once there is one. */
    val playerState: StateFlow<PlaybackState> get() = player.state

    private var wanted: String? = null
    private var job: Job? = null

    init {
        scope.launch {
            player.state.collect { state ->
                val failed = _playing.value
                if (state is PlaybackState.Failed && failed != null) {
                    stopPlaying()
                    _unavailable.value = failed
                }
            }
        }
    }

    /**
     * The channel under the focus, or null when there is nothing to preview:
     * no focus in the list, another view, offline, the screen in the background.
     */
    fun focus(channelId: String?) {
        if (channelId == wanted) return
        wanted = channelId
        job?.cancel()
        stopPlaying()
        _unavailable.value = null
        if (channelId == null) return

        job = scope.launch {
            delay(delayMillis)
            val result = fetchTarget(channelId)
            if (wanted != channelId) return@launch
            if (result !is LumoResult.Success) {
                _unavailable.value = channelId
                return@launch
            }
            player.play(
                PlaybackRequest(
                    streamUrl = result.value.streamUrl,
                    title = null,
                    isLive = true,
                    needsUserAgent = result.value.userAgent != null,
                    preview = true,
                ),
            )
            _playing.value = channelId
        }
    }

    fun stop() = focus(null)

    private fun stopPlaying() {
        if (_playing.value == null) return
        _playing.value = null
        // Only a preview: the player may already be playing the channel opened from the list.
        player.stopPreview()
    }
}

/** The screen's handle on [LivePreview], for as long as the Direct is on the back stack. */
@HiltViewModel
class LivePreviewViewModel @Inject constructor(
    playback: PlaybackRepository,
    preferences: PlaybackPreferencesRepository,
    /** Exposed for the video surface, which needs the instance rather than its state. */
    val player: LumoPlayer,
) : ViewModel() {

    val preview = LivePreview(viewModelScope, player, playback::playbackTarget)

    /**
     * "Video preview in the Direct" (S21-03, Settings → Playback). False until it has
     * been read, so that nothing starts, and no surface is made, on a television
     * where somebody turned it off.
     */
    val enabled: StateFlow<Boolean> = preferences.livePreviewEnabled
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    override fun onCleared() {
        preview.stop()
    }
}

/** The prototype's rest before a preview starts (`tv/live.js`, 900 ms). */
const val LIVE_PREVIEW_DELAY_MILLIS = 900L
