package tv.lumo.android.core.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import tv.lumo.android.core.common.playback.TrackPreferences

/**
 * Media3 behind [LumoPlayer].
 *
 * Three things are configured here that every IPTV player needs and that are
 * easy to leave out until a user complains:
 *
 * - **Audio focus** is delegated to ExoPlayer, so an incoming call pauses
 *   playback and a navigation prompt ducks it (US-09).
 * - **A wake lock** tied to the player keeps the CPU and the Wi-Fi radio alive
 *   while playing. Without it a phone with the screen off stops mid-stream, and
 *   some TV boxes drop the connection after their idle timeout.
 * - **`stop()` clears the media item.** ExoPlayer keeps the last item otherwise,
 *   and the URL is credential-bearing (AGENTS.md §5): it should not linger in
 *   memory after the user leaves the channel.
 */
@Singleton
internal class Media3LumoPlayer @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : Media3Player {

    private val _state = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val _progress = MutableStateFlow(PlaybackProgress())
    override val progress: StateFlow<PlaybackProgress> = _progress.asStateFlow()

    private val _audioTracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    override val audioTracks: StateFlow<List<AudioTrack>> = _audioTracks.asStateFlow()

    /**
     * Where each published [AudioTrack] actually lives in the current stream.
     *
     * An override has to name a `TrackGroup` and an index inside it; an
     * identifier a screen can pass around cannot be either of those. So the map
     * is rebuilt on every `onTracksChanged` and holds only what is loaded right
     * now — which is also what makes a stale id from the previous episode
     * resolve to nothing instead of to whatever occupies that slot today.
     */
    private var trackSlots: Map<String, TrackSlot> = emptyMap()

    /** As [trackSlots], for subtitles and video variants (S13-01). */
    private var textSlots: Map<String, TrackSlot> = emptyMap()
    private var videoSlots: Map<String, TrackSlot> = emptyMap()

    private val _trackOptions = MutableStateFlow(TrackOptions())
    override val trackOptions: StateFlow<TrackOptions> = _trackOptions.asStateFlow()

    /**
     * The text of the subtitles on screen right now, for `LumoVideoSurface`.
     *
     * Text only: bitmap formats are published as unplayable in [trackOptions]
     * rather than drawn as nothing.
     */
    private val _cues = MutableStateFlow<List<String>>(emptyList())
    override val cues: StateFlow<List<String>> = _cues.asStateFlow()

    /**
     * The languages to apply when the stream declares its tracks, then null.
     *
     * Applied once per stream: after that, what the viewer picks in the menu is
     * the last word for this stream (PS rules, "un choix manuel prime").
     */
    private var pendingPreferences: TrackPreferences? = null
    private var subtitleLanguageUnavailable: Boolean = false

    /** The variant pinned by hand, or null in automatic. Never carried to the next stream. */
    private var manualQualityId: String? = null

    private data class TrackSlot(val group: TrackGroup, val index: Int, val playable: Boolean)

    /**
     * What each unanswered change replaced (PS-07), by kind: the overrides of
     * that track type, and the text switch or manual quality that go with them.
     * Taken at the first choice of a kind and dropped when the change is
     * settled, reverted, or the stream goes.
     */
    private data class ChangeSnapshot(
        val overrides: List<TrackSelectionOverride>,
        val textDisabled: Boolean,
        val manualQualityId: String?,
        val subtitleLanguageUnavailable: Boolean,
    )

    private val pendingChanges = HashMap<TrackKind, ChangeSnapshot>()

    private val _trackChangeFailures = MutableSharedFlow<TrackKind>(extraBufferCapacity = 3)
    override val trackChangeFailures: Flow<TrackKind> = _trackChangeFailures.asSharedFlow()

    private var currentTitle: String? = null
    private var isLive: Boolean = true

    /**
     * A seek asked for and not yet answered.
     *
     * The one piece of state that makes a refused `Range` request tellable from
     * an outage: both arrive as the same player error, and only this says which
     * of the two the user was doing at the time.
     */
    private var seekInFlight: Boolean = false

    /**
     * The position to come back to if that seek turns out to be refused.
     *
     * Without it, a refusal costs the viewer their place in the film as well as
     * the ability to move — two losses for one failure.
     */
    private var positionBeforeSeek: Long = 0L

    /**
     * Where the ticker runs.
     *
     * Its own scope rather than a caller's: this object outlives every screen in
     * the process, and a progress loop tied to whichever screen started playback
     * would stop the moment that screen went away, on a stream that is still
     * playing.
     */
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private var ticker: Job? = null

    /** Consecutive rejoins of a live edge; see [shouldRejoinLiveEdge]. */
    private var liveEdgeRejoins: Int = 0

    /** Actual playback of the current stream (S12-02); see [takeWatched]. */
    private val watched = WatchedSegmentTracker()

    /** What the last response was, to word a failure (S16B-10). Before [exoPlayer], which uses it. */
    private val lastResponse = LastResponse()

    /** The stream on now was started as a preview (S19-02). See [stopPreview]. */
    private var previewing: Boolean = false

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .build()

    override val exoPlayer: ExoPlayer = ExoPlayer.Builder(context)
        .setMediaSourceFactory(mediaSourceFactory(context, lastResponse))
        .build()
        .apply {
            setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            setWakeMode(C.WAKE_MODE_NETWORK)
            addListener(StateListener())
        }

    override fun play(request: PlaybackRequest) {
        currentTitle = request.title
        isLive = request.isLive
        seekInFlight = false
        positionBeforeSeek = 0L
        liveEdgeRejoins = 0
        lastResponse.clear()
        // A new stream is a new session: the previous one's intervals were taken
        // by its own last save, and must not be credited to this one.
        watched.reset()
        // Both cleared before the new stream, not after. An override belongs to
        // the container it was chosen in: carried over, it would pick "the second
        // audio track" of the next episode, which is a different language or does
        // not exist. Choosing a language once and having it stick across episodes
        // is a real want, and a real feature — it is a preference expressed in
        // languages, not an index, and it is not this.
        clearAudioSelection()
        clearOtherSelections()
        preferTracks(request.trackPreferences)
        applyPreview(request.preview)
        _state.value = PlaybackState.Buffering
        _progress.value = PlaybackProgress(
            seek = if (request.isLive) SeekAvailability.LIVE else SeekAvailability.UNKNOWN,
        )

        exoPlayer.setMediaItem(
            MediaItem.Builder()
                .setUri(request.streamUrl)
                .setMediaMetadata(
                    MediaMetadata.Builder().setTitle(request.title).build(),
                )
                // Live streams get a shorter target offset so the player joins
                // the edge rather than the start of the buffer.
                .setLiveConfiguration(
                    MediaItem.LiveConfiguration.Builder()
                        .setTargetOffsetMs(if (request.isLive) LIVE_TARGET_OFFSET_MS else C.TIME_UNSET)
                        .build(),
                )
                .build(),
        )
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
        startTicker()
    }

    /**
     * Moves within the stream, refusing what the stream cannot do.
     *
     * Guarded here rather than only in the screens: two surfaces call this, a
     * remote control sends `LEFT` and `RIGHT` at it, and a seek on a live
     * stream is an ExoPlayer exception rather than a no-op.
     */
    override fun seekTo(positionMs: Long) {
        if (_progress.value.seek != SeekAvailability.AVAILABLE) return

        positionBeforeSeek = exoPlayer.currentPosition
        seekInFlight = true
        // The jump is not watching (CW-04).
        watched.onSeek()
        exoPlayer.seekTo(positionMs.coerceAtLeast(0L))
        // Optimistic, so the scrubber lands under the thumb rather than snapping
        // back for the frame before ExoPlayer reports its new position.
        _progress.update { it.copy(positionMs = positionMs) }
    }

    /**
     * Plays another audio track of the current stream.
     *
     * <p><b>An unplayable track is refused rather than attempted</b>, and that is
     * the one judgement call in here. An explicit override is honoured by the
     * track selector even when the device has no decoder for it, and the result
     * is not silence — it is a renderer failure that ends the film. Somebody who
     * asked to hear the French track would lose the picture as well.
     *
     * <p>Refusing is not the player arguing, because nothing is hidden: the track
     * is in [audioTracks] with `playable = false`, the screen draws it and says
     * why, and "this device has no decoder for that track" is an answer somebody
     * can act on — which is more than the silence that started all of this.
     */
    override fun selectAudioTrack(id: String) {
        val slot = trackSlots[id] ?: return
        if (!slot.playable) return
        beginChange(TrackKind.AUDIO)

        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setOverrideForType(TrackSelectionOverride(slot.group, slot.index))
            .build()
    }

    override fun selectSubtitleTrack(id: String?) {
        if (id == null) {
            beginChange(TrackKind.SUBTITLES)
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                // Disabled rather than "no override": with no override Media3 is
                // free to pick a forced or default track by itself, and Off has to
                // mean none at all (PS-05).
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            subtitleLanguageUnavailable = false
            publishOptions()
            return
        }
        val slot = textSlots[id] ?: return
        if (!slot.playable) return
        beginChange(TrackKind.SUBTITLES)

        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(slot.group, slot.index))
            .build()
        subtitleLanguageUnavailable = false
        publishOptions()
    }

    override fun selectVideoQuality(id: String?) {
        if (id == null) {
            beginChange(TrackKind.QUALITY)
            manualQualityId = null
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                .build()
            publishOptions()
            return
        }
        val slot = videoSlots[id] ?: return
        if (!slot.playable) return
        beginChange(TrackKind.QUALITY)

        manualQualityId = id
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setOverrideForType(TrackSelectionOverride(slot.group, slot.index))
            .build()
        publishOptions()
    }

    override fun settleTrackChange(kind: TrackKind) {
        pendingChanges.remove(kind)
    }

    override fun revertTrackChange(kind: TrackKind) {
        val before = pendingChanges.remove(kind) ?: return
        restore(kind, before)
        publishOptions()
    }

    private fun beginChange(kind: TrackKind) {
        if (kind in pendingChanges) return
        val parameters = exoPlayer.trackSelectionParameters
        pendingChanges[kind] = ChangeSnapshot(
            overrides = parameters.overrides.values.filter { it.type == kind.trackType() },
            textDisabled = C.TRACK_TYPE_TEXT in parameters.disabledTrackTypes,
            manualQualityId = manualQualityId,
            subtitleLanguageUnavailable = subtitleLanguageUnavailable,
        )
    }

    /** Puts back the overrides of [kind]'s track type only: another kind's confirmed choice stays. */
    private fun restore(kind: TrackKind, before: ChangeSnapshot) {
        val builder = exoPlayer.trackSelectionParameters.buildUpon().clearOverridesOfType(kind.trackType())
        before.overrides.forEach { builder.addOverride(it) }
        when (kind) {
            TrackKind.SUBTITLES -> {
                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, before.textDisabled)
                subtitleLanguageUnavailable = before.subtitleLanguageUnavailable
            }
            TrackKind.QUALITY -> manualQualityId = before.manualQualityId
            TrackKind.AUDIO -> Unit
        }
        exoPlayer.trackSelectionParameters = builder.build()
    }

    override fun pause() {
        exoPlayer.playWhenReady = false
    }

    override fun resume() {
        exoPlayer.playWhenReady = true
    }

    override fun resumeAtLiveEdge() {
        // The default position of a live window is its edge, minus the target
        // offset set in play(). A no-op seek on a stream that is not live.
        if (isLive) exoPlayer.seekToDefaultPosition()
        exoPlayer.playWhenReady = true
    }

    override fun takeWatched(): WatchedTime = watched.take()

    override fun stopPreview() {
        if (previewing) stop()
    }

    /**
     * Sound, audio focus and picture size for a preview or for a real playback
     * (S19-02), set on every [play] so that neither leaks into the other.
     */
    private fun applyPreview(preview: Boolean) {
        previewing = preview
        exoPlayer.volume = if (preview) 0f else 1f
        exoPlayer.setAudioAttributes(audioAttributes, /* handleAudioFocus = */ !preview)
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .apply {
                if (preview) setMaxVideoSize(PREVIEW_MAX_WIDTH, PREVIEW_MAX_HEIGHT) else clearVideoSizeConstraints()
            }
            .build()
    }

    override fun stop() {
        previewing = false
        stopTicker()
        watched.reset()
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        currentTitle = null
        seekInFlight = false
        clearAudioSelection()
        clearOtherSelections()
        _state.value = PlaybackState.Idle
        _progress.value = PlaybackProgress()
    }

    /**
     * Forgets the tracks of a stream that is no longer loaded, and the choice
     * made among them.
     *
     * Both halves matter. An empty list is what stops a picker drawing the
     * previous episode's languages over the next one's picture; dropping the
     * override is what stops "the second track" following somebody from a film
     * into a channel.
     */
    private fun clearAudioSelection() {
        trackSlots = emptyMap()
        _audioTracks.value = emptyList()
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .build()
    }

    /**
     * Subtitles and quality, forgotten with the stream they were chosen in.
     *
     * The quality override above all: a variant pinned on one film must not
     * follow somebody into the next one, which starts in automatic (S13-02).
     */
    private fun clearOtherSelections() {
        textSlots = emptyMap()
        videoSlots = emptyMap()
        manualQualityId = null
        pendingChanges.clear()
        pendingPreferences = null
        subtitleLanguageUnavailable = false
        _cues.value = emptyList()
        _trackOptions.value = TrackOptions()
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setPreferredAudioLanguage(null)
            .setPreferredTextLanguage(null)
            .build()
    }

    /**
     * Hints Media3 towards the preferred languages before anything is loaded.
     *
     * Only a hint, so the first frames are already in the right language most of
     * the time; the rules themselves are applied — and Media3's choice corrected
     * where it differs — once the tracks are known, in [applyPreferences].
     */
    private fun preferTracks(preferences: TrackPreferences?) {
        pendingPreferences = preferences
        if (preferences == null) return
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setPreferredAudioLanguage(preferences.audioLanguage)
            .setPreferredTextLanguage(preferences.subtitleLanguage.takeIf { preferences.subtitlesEnabled })
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !preferences.subtitlesEnabled)
            .build()
    }

    /** Once per stream, when its tracks are first known. See [chooseInitialTracks]. */
    private fun applyPreferences(preferences: TrackPreferences) {
        val options = _trackOptions.value
        val initial = chooseInitialTracks(options.audio, options.subtitles, preferences)
        subtitleLanguageUnavailable = initial.subtitleLanguageUnavailable

        val builder = exoPlayer.trackSelectionParameters.buildUpon()
        initial.audioId
            ?.takeIf { id -> options.audio.none { it.id == id && it.selected } }
            ?.let { trackSlots[it] }
            ?.let { builder.setOverrideForType(TrackSelectionOverride(it.group, it.index)) }

        val text = initial.subtitleId?.let { textSlots[it] }
        if (text == null) {
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(text.group, text.index))
        }
        exoPlayer.trackSelectionParameters = builder.build()
    }

    private fun publishOptions() {
        _trackOptions.update {
            it.copy(
                qualityAuto = manualQualityId == null,
                qualities = it.qualities.map { q -> q.copy(selected = q.id == manualQualityId) },
                subtitleLanguageUnavailable = subtitleLanguageUnavailable,
            )
        }
    }

    override fun release() {
        stopTicker()
        watched.reset()
        exoPlayer.release()
        _state.value = PlaybackState.Idle
        _progress.value = PlaybackProgress()
    }

    private inner class StateListener : Player.Listener {

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) onReady()

            // Folded over the current state rather than assigned: a failure
            // arrives as two callbacks, and the second one must not erase the
            // first. See [afterExoPlayerState].
            _state.update { current ->
                current.afterExoPlayerState(
                    playbackState = playbackState,
                    playWhenReady = exoPlayer.playWhenReady,
                    title = currentTitle,
                )
            }
        }

        /**
         * The audio tracks of the stream, each time the answer changes.
         *
         * <p>Fires when the container's header has been read, and again after an
         * override — which is why `selected` is taken from Media3 rather than
         * remembered here: the selector has the last word, and a screen showing a
         * tick beside a track the player did not take would be lying.
         */
        override fun onTracksChanged(tracks: Tracks) {
            val slots = LinkedHashMap<String, TrackSlot>()
            val published = ArrayList<AudioTrack>()

            for ((groupIndex, group) in tracks.groups.withIndex()) {
                if (group.type != C.TRACK_TYPE_AUDIO) continue
                for (index in 0 until group.length) {
                    // Position in the container, not a language: it is stable for
                    // this stream and meaningless for the next one, which is
                    // exactly what `AudioTrack.id` promises.
                    val id = "$groupIndex:$index"
                    val format = group.getTrackFormat(index)
                    val playable = group.isTrackSupported(index)

                    slots[id] = TrackSlot(group.mediaTrackGroup, index, playable)
                    published += AudioTrack(
                        id = id,
                        language = format.language,
                        label = format.label,
                        mimeType = format.sampleMimeType,
                        channelCount = format.channelCount.takeIf { it > 0 },
                        selected = group.isTrackSelected(index),
                        playable = playable,
                        isDefault = (format.selectionFlags and C.SELECTION_FLAG_DEFAULT) != 0,
                    )
                }
            }

            trackSlots = slots
            _audioTracks.value = published

            val texts = LinkedHashMap<String, TrackSlot>()
            val subtitles = ArrayList<SubtitleTrack>()
            val videos = LinkedHashMap<String, TrackSlot>()
            val qualities = ArrayList<VideoQuality>()

            for ((groupIndex, group) in tracks.groups.withIndex()) {
                when (group.type) {
                    C.TRACK_TYPE_TEXT -> for (index in 0 until group.length) {
                        val id = "$groupIndex:$index"
                        val format = group.getTrackFormat(index)
                        val playable = group.isTrackSupported(index) && !format.isBitmapSubtitle()
                        texts[id] = TrackSlot(group.mediaTrackGroup, index, playable)
                        subtitles += SubtitleTrack(
                            id = id,
                            language = format.language,
                            label = format.label,
                            mimeType = format.codecs ?: format.sampleMimeType,
                            selected = group.isTrackSelected(index),
                            playable = playable,
                            forced = (format.selectionFlags and C.SELECTION_FLAG_FORCED) != 0,
                            isDefault = (format.selectionFlags and C.SELECTION_FLAG_DEFAULT) != 0,
                        )
                    }

                    C.TRACK_TYPE_VIDEO -> for (index in 0 until group.length) {
                        val id = "$groupIndex:$index"
                        val format = group.getTrackFormat(index)
                        val playable = group.isTrackSupported(index)
                        videos[id] = TrackSlot(group.mediaTrackGroup, index, playable)
                        qualities += VideoQuality(
                            id = id,
                            width = format.width.takeIf { it > 0 },
                            height = format.height.takeIf { it > 0 },
                            bitrate = format.declaredBitrate(),
                            selected = id == manualQualityId,
                            playable = playable,
                            applied = group.isTrackSelected(index),
                        )
                    }
                }
            }

            textSlots = texts
            videoSlots = videos
            val known = !tracks.isEmpty
            _trackOptions.value = TrackOptions(
                known = known,
                audio = published,
                subtitles = subtitles,
                qualities = qualities,
                qualityAuto = manualQualityId == null,
                subtitleLanguageUnavailable = subtitleLanguageUnavailable,
            )

            // Once, on the first answer: what the viewer picks afterwards is the
            // last word for this stream.
            val preferences = pendingPreferences
            if (known && preferences != null) {
                pendingPreferences = null
                applyPreferences(preferences)
                publishOptions()
            }
        }

        override fun onCues(cueGroup: CueGroup) {
            _cues.value = cueGroup.cues.mapNotNull { cue ->
                cue.text?.toString()?.takeIf { it.isNotBlank() }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            // Before the failure guard: a failed stream stops playing, and that
            // closes its interval whatever the screen is told (CW-05).
            watched.onPlaying(isPlaying)
            if (_state.value is PlaybackState.Failed) return
            // Not "not playing = paused": the end and a buffer stop playback too.
            // See [afterIsPlaying].
            _state.update { current ->
                current.afterIsPlaying(
                    isPlaying = isPlaying,
                    playbackState = exoPlayer.playbackState,
                    title = currentTitle,
                )
            }
        }

        /**
         * A failure, or a server that will not serve part of a file.
         *
         * The distinction is the whole of S5-08's seeking requirement and it
         * cannot be made from the error alone: a refused `Range` request and a
         * connection that dropped arrive as the same `ERROR_CODE_IO_*`. What
         * separates them is that the viewer had just asked to move.
         *
         * So a seek that ends in an IO error is not a failed film. Playback goes
         * back to where it was, the scrubber becomes `REFUSED` and says why, and
         * the picture stays up — which is the truthful outcome, because the film
         * itself was playing perfectly a second ago.
         */
        override fun onPlayerError(error: PlaybackException) {
            if (shouldRejoinLiveEdge(error.errorCode, isLive, liveEdgeRejoins)) {
                liveEdgeRejoins++
                exoPlayer.seekToDefaultPosition()
                exoPlayer.prepare()
                return
            }

            val failure = playbackErrorFor(error.errorCode, lastResponse.contentType)

            if (seekInFlight && failure != PlaybackError.UNPLAYABLE) {
                seekInFlight = false
                _progress.update { it.copy(seek = SeekAvailability.REFUSED) }
                watched.onSeek()
                exoPlayer.seekTo(positionBeforeSeek)
                exoPlayer.prepare()
                return
            }

            // An error while a track change is unanswered is the change's (PS-07):
            // the previous selection goes back, the stream is prepared again from
            // where it was, and the menu says the choice could not be applied. Once:
            // the snapshots are gone, so a second error is the stream's own.
            if (pendingChanges.isNotEmpty()) {
                val failed = pendingChanges.toMap()
                pendingChanges.clear()
                failed.forEach { (kind, before) -> restore(kind, before) }
                publishOptions()
                exoPlayer.prepare()
                failed.keys.forEach { _trackChangeFailures.tryEmit(it) }
                return
            }

            // The exception message can contain the stream URL. It is mapped to
            // a code and dropped; it is never logged and never shown.
            seekInFlight = false
            _state.value = PlaybackState.Failed(failure)
        }
    }

    /**
     * What the stream turns out to allow, once there is enough of it to say.
     *
     * `isCurrentMediaItemSeekable` is Media3's answer and it is honest about the
     * common case: a panel that streams MPEG-TS under a film's name produces no
     * seek map at all, and this is false. It is **not** the whole answer — an MP4
     * with a valid index reports true whatever the server does about `Range` —
     * which is why the refusal above exists as well.
     */
    private fun onReady() {
        seekInFlight = false
        liveEdgeRejoins = 0

        if (isLive) {
            _progress.update { it.copy(seek = SeekAvailability.LIVE) }
            return
        }

        _progress.update {
            // Once refused, it stays refused for this stream. Asking again would
            // be another request against a server that has already answered.
            if (it.seek == SeekAvailability.REFUSED) {
                it
            } else if (exoPlayer.isCurrentMediaItemSeekable) {
                it.copy(seek = SeekAvailability.AVAILABLE)
            } else {
                it.copy(seek = SeekAvailability.REFUSED)
            }
        }
    }

    /**
     * The progress loop.
     *
     * Polled rather than pushed, because Media3 has no position callback — the
     * position advances with the clock and nothing fires. Twice a second: fast
     * enough that a scrubber does not visibly step, slow enough to be nothing on
     * a TV box's main thread.
     *
     * It runs while a stream is loaded, including while paused: a paused film
     * still has a position, and a bar that froze at the wrong value on pause
     * would be worse than one that does not move.
     */
    private fun startTicker() {
        stopTicker()
        ticker = scope.launch {
            while (isActive) {
                val duration = exoPlayer.duration
                _progress.update {
                    it.copy(
                        positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                        // `C.TIME_UNSET` is what a live stream and a not-yet-loaded
                        // file both report. Null rather than zero: a bar that draws
                        // itself full because the end is unknown is a bar that lies.
                        durationMs = duration.takeIf { it != C.TIME_UNSET && it > 0L },
                    )
                }
                delay(TICK_MILLIS)
            }
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    private companion object {
        const val LIVE_TARGET_OFFSET_MS = 5_000L

        /** Twice a second. See [startTicker]. */
        const val TICK_MILLIS = 500L

        /** A preview's ceiling (S19-02): 480p, about four times the pixels it is drawn at. */
        const val PREVIEW_MAX_WIDTH = 854
        const val PREVIEW_MAX_HEIGHT = 480
    }
}

/**
 * How the player reaches a stream, set explicitly rather than left to Media3.
 *
 * The stock HTTP source refuses a redirect that changes protocol, and Xtream
 * panels redirect a stream from `http` to `https`, or to another host, all the
 * time: the channel failed here while it played everywhere else (S10B-04). A
 * downgrade from `https` to `http` is followed too — the same server's choice,
 * on a URL the user typed, and cleartext to the user's own servers is already
 * what ADR 0008 accepts.
 *
 * Timeouts fixed rather than inherited: Media3's eight seconds is short for a
 * panel's first segment on a busy evening, and a hang longer than fifteen is
 * an outage the viewer should be told about.
 */
// The HTTP source's setters and the media source factory are still marked
// @UnstableApi in Media3 1.x — the opt-in is confined to these two functions,
// as it is to LumoVideoSurface for the Compose surface.
@OptIn(UnstableApi::class)
internal fun httpDataSourceFactory(): DefaultHttpDataSource.Factory =
    DefaultHttpDataSource.Factory()
        .setAllowCrossProtocolRedirects(true)
        .setUserAgent(PLAYER_USER_AGENT)
        .setConnectTimeoutMs(PLAYER_CONNECT_TIMEOUT_MS)
        .setReadTimeoutMs(PLAYER_READ_TIMEOUT_MS)

/**
 * Every stream, progressive or HLS, goes through [httpDataSourceFactory], and
 * each response's type is noted in [lastResponse] (S16B-10).
 */
@OptIn(UnstableApi::class)
private fun mediaSourceFactory(context: Context, lastResponse: LastResponse): MediaSource.Factory =
    DefaultMediaSourceFactory(
        DefaultDataSource.Factory(context, RecordingDataSourceFactory(httpDataSourceFactory(), lastResponse)),
    )

/** Panels that reject the stock ExoPlayer agent exist; the API's ingestion uses the same name. */
private const val PLAYER_USER_AGENT = "LumoTV/1.0"
private const val PLAYER_CONNECT_TIMEOUT_MS = 10_000
private const val PLAYER_READ_TIMEOUT_MS = 15_000

/** Media3-aware view of [LumoPlayer], visible only inside `core:player`. */
internal interface Media3Player : LumoPlayer {
    val exoPlayer: ExoPlayer

    /** The subtitle text to draw over the picture right now. */
    val cues: StateFlow<List<String>>
}

/**
 * Subtitles that are pictures rather than text.
 *
 * Media3 parses them, but the product's subtitle layer draws text only, so they
 * would show nothing: they are offered as unavailable instead (S13-01). Since
 * Media3 1.4 subtitles are parsed during extraction and the original format
 * moves to `codecs`, hence both fields.
 */
/** What a variant declares, or null. `Format.bitrate` is still @UnstableApi in Media3 1.x. */
@OptIn(UnstableApi::class)
private fun Format.declaredBitrate(): Int? = bitrate.takeIf { it > 0 }

private fun Format.isBitmapSubtitle(): Boolean =
    listOfNotNull(sampleMimeType, codecs).any { it in BITMAP_SUBTITLE_TYPES }

private val BITMAP_SUBTITLE_TYPES = setOf(
    MimeTypes.APPLICATION_PGS,
    MimeTypes.APPLICATION_DVBSUBS,
    MimeTypes.APPLICATION_VOBSUB,
)


private fun TrackKind.trackType(): Int = when (this) {
    TrackKind.AUDIO -> C.TRACK_TYPE_AUDIO
    TrackKind.SUBTITLES -> C.TRACK_TYPE_TEXT
    TrackKind.QUALITY -> C.TRACK_TYPE_VIDEO
}
