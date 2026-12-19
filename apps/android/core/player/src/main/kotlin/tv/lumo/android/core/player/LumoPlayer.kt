package tv.lumo.android.core.player

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import tv.lumo.android.core.common.playback.TrackPreferences

/**
 * Playback, with no opinion about the shape of the device.
 *
 * The phone and the television share this interface and its implementation; only
 * the controls around it differ (touch versus D-pad, docs/architecture.md §3).
 * Nothing outside this module imports `androidx.media3` — the Compose surface
 * that draws the video lives here too, for exactly that reason. That is what
 * would make replacing the engine a change to one module rather than to every
 * screen that plays something.
 */
interface LumoPlayer {

    val state: StateFlow<PlaybackState>

    /**
     * Where playback has got to, and whether it can be moved.
     *
     * Separate from [state] and not folded into [PlaybackState.Playing], because
     * the two change on completely different clocks: the state changes a handful
     * of times per stream, this changes several times a second. One flow would
     * recompose every screen that watches playback at the tick rate of a
     * progress bar.
     *
     * Idle between streams, and it says [SeekAvailability.UNKNOWN] rather than
     * zero — a scrubber drawn at the start of a film nobody has loaded is a
     * scrubber that lies for one frame.
     */
    val progress: StateFlow<PlaybackProgress>

    /**
     * The audio tracks the loaded stream carries.
     *
     * Empty until the stream has been opened far enough to know, and empty again
     * between streams — a picker drawn from a stale list would offer a language
     * belonging to the previous episode.
     *
     * A flow rather than a getter because the answer arrives *after* playback
     * starts: a container declares its tracks when its header is read, which on
     * a slow panel is a second or two into the picture.
     */
    val audioTracks: StateFlow<List<AudioTrack>>

    /**
     * Audio, subtitles and quality of the loaded stream, in one value (S13-01).
     *
     * [TrackOptions.known] is false until the stream has declared its tracks: a
     * menu drawn before that would say "no subtitles" about a stream that has not
     * been asked yet. Reset by [play] and [stop], for the reason [audioTracks] is.
     *
     * The default is "never known", for a player that cannot tell — which is the
     * limit PS rules ask to announce rather than to dress up as "no track".
     */
    val trackOptions: StateFlow<TrackOptions> get() = UNKNOWN_TRACK_OPTIONS

    /** Loads a stream and starts playing it. Replaces whatever was playing. */
    fun play(request: PlaybackRequest)

    /**
     * Plays a different audio track of the current stream.
     *
     * Ignored for an [id] the current stream does not carry, and ignored for a
     * track whose [AudioTrack.playable] is false — see that field for why
     * choosing one would end the film rather than change its language.
     */
    fun selectAudioTrack(id: String)

    /**
     * Shows another subtitle track of the current stream, or none at all ([id] null).
     *
     * Null turns **every** text track off, a forced one included (PS-05). Ignored
     * for an id the current stream does not carry or a track this device cannot
     * render, as [selectAudioTrack] is.
     */
    fun selectSubtitleTrack(id: String?) = Unit

    /**
     * Pins one video variant of the current stream, or goes back to automatic ([id] null).
     *
     * For the current stream only: [play] returns to automatic, so the next
     * content never inherits a manual choice (S13-02).
     */
    fun selectVideoQuality(id: String?) = Unit

    /**
     * Track changes that failed while being applied (PS-07): a player error
     * arrived while a change of that kind was unanswered. The player has already
     * put the previous selection back and resumed — the error is the change's,
     * not the stream's, and is never published as [PlaybackState.Failed].
     */
    val trackChangeFailures: Flow<TrackKind> get() = emptyFlow()

    /** The change of [kind] was confirmed: an error from now on is the stream's again. */
    fun settleTrackChange(kind: TrackKind) = Unit

    /** The change of [kind] went unanswered: put back the selection it replaced. */
    fun revertTrackChange(kind: TrackKind) = Unit

    /**
     * Moves within the current stream.
     *
     * Ignored when [PlaybackProgress.seek] is not [SeekAvailability.AVAILABLE] —
     * a caller that draws a disabled scrubber and one that does not both end up
     * doing the right thing, and neither can put the player somewhere it cannot
     * come back from.
     */
    fun seekTo(positionMs: Long)

    fun pause()

    fun resume()

    /**
     * Resumes a live stream at its edge rather than where the buffer stopped.
     *
     * What a channel left in the background does when the viewer comes back
     * ([BackgroundPlayback]). The default is a plain [resume], for a player that
     * has no notion of an edge.
     */
    fun resumeAtLiveEdge() = resume()

    /**
     * The time actually watched since the previous call, for a progress save (S12-02).
     *
     * Wall-clock intervals during which the stream was playing — not paused, not
     * buffering, not seeking — closed at the moment of the call, at most twenty
     * (`adr/0012`). Reset by [play] and [stop]: a caller that saves on the way out
     * takes it **before** stopping, as it reads the position.
     *
     * The default is nothing, for a player that does not measure.
     */
    fun takeWatched(): WatchedTime = WatchedTime.NONE

    /** Stops and clears the current stream, keeping the player alive. */
    fun stop()

    /**
     * Stops the current stream **only if it was started as a preview**
     * ([PlaybackRequest.preview], S19-02).
     *
     * What the Direct calls when its preview goes away. The screen leaves after
     * the player it opened has already started its own stream, and a plain
     * [stop] at that moment would cut the channel the viewer just chose.
     */
    fun stopPreview() = Unit

    /** Frees the codec and the socket. After this the instance is unusable. */
    fun release()

    /**
     * A Chromecast plays, not this device (S16, ADR 0013).
     *
     * Leaving the application must not pause it then: the picture is on the
     * television, and the phone going to sleep is not the room going quiet
     * ([BackgroundPlayback]). Nor does leaving open a floating window over a
     * picture the phone is not showing.
     */
    val isRemote: Boolean get() = false
}

/**
 * What to play.
 *
 * [streamUrl] is obtained per playback from `GET /channels/{id}/playback` and is
 * credential-bearing: it is never cached, never logged, and never leaves this
 * object (AGENTS.md §5). [toString] is overridden so it cannot reach a log line
 * through a data class's default.
 */
data class PlaybackRequest(
    val streamUrl: String,
    /** Shown in the info bar and in the notification. Never the URL. */
    val title: String?,
    /** Live streams have no meaningful duration and cannot be seeked. */
    val isLive: Boolean = true,
    /**
     * The languages to start with (S13-02), read by the caller from this
     * device's preferences. Null leaves the stream's own defaults alone.
     */
    val trackPreferences: TrackPreferences? = null,
    /**
     * The source requires its own User-Agent (`user_agent` in the playback
     * answer). A Cast receiver sends its own and cannot be told otherwise, so such
     * a stream is never offered to one (S16, decision 6).
     */
    val needsUserAgent: Boolean = false,
    /** The poster or the channel logo the user's own source advertises, for the Cast receiver. */
    val artworkUrl: String? = null,
    /**
     * The muted picture of the Direct's preview column (S19-02): no sound, no
     * audio focus (a preview must not pause somebody's music), the picture capped
     * at 480p (it is drawn a quarter of the screen wide, and a cheap box decodes
     * that without dropping the list's frames), never sent to a Chromecast. The
     * next request that is not a preview puts all of it back.
     */
    val preview: Boolean = false,
) {
    override fun toString(): String = "PlaybackRequest(title=$title, isLive=$isLive, preview=$preview)"
}

/**
 * One audio track of the stream being played.
 *
 * <h2>Why this exists</h2>
 *
 * IPTV files routinely carry two or three: the original, the dub, sometimes an
 * audio description. Until now the player took whichever one the muxer happened
 * to put first, and somebody who wanted the other one had no way to ask.
 *
 * <h2>Nothing here is interpreted</h2>
 *
 * [language], [label] and [mimeType] are what the container declares, passed
 * through. A stream that says `fre` and a stream that says `fra` both arrive as
 * they are; deciding they mean the same thing is a screen's problem, and getting
 * it wrong here would be wrong everywhere at once.
 *
 * @property id stable for as long as this stream is loaded, and no longer. It
 *              identifies a position in the container, not a language, so it
 *              must not be persisted and re-applied to a different episode.
 * @property playable whether **this device** can decode it, which is not a
 *              property of the file. Many phones ship no AC-3 decoder while
 *              nearly every television does, so the same episode has a choosable
 *              French track on one and an unplayable one on the other. Offered
 *              rather than hidden: "your telephone cannot decode this track" is
 *              an answer, and a track that silently is not in the list is the
 *              mystery this whole thread started with.
 */
data class AudioTrack(
    val id: String,
    val language: String?,
    val label: String?,
    /** Media3's own mime type — `audio/ac3`, `audio/mp4a-latm`. Never the panel's word. */
    val mimeType: String?,
    val channelCount: Int?,
    val selected: Boolean,
    val playable: Boolean,
    /** The container marks it as the default track. Breaks ties within one language (PS-06). */
    val isDefault: Boolean = false,
)

/**
 * One subtitle track of the stream being played (S13-01).
 *
 * Passed through like [AudioTrack]: [language] and [label] are what the
 * container declares, [forced] only when the container flags it — a role is
 * never guessed from a name (PS-06).
 *
 * @property playable whether this device can **show** it. Bitmap formats (PGS,
 *   DVB, VobSub) are decoded by Media3 but not drawn by the product's subtitle
 *   layer, so they are offered as unavailable rather than as a choice that
 *   would show nothing.
 */
data class SubtitleTrack(
    val id: String,
    val language: String?,
    val label: String?,
    val mimeType: String?,
    val selected: Boolean,
    val playable: Boolean,
    val forced: Boolean = false,
    val isDefault: Boolean = false,
)

/**
 * One video variant the player can be pinned to (S13-01).
 *
 * @property selected true only for a variant chosen **manually**: in automatic
 *   mode every variant of the adaptive set is "selected" as far as Media3 is
 *   concerned, which says nothing a viewer can use.
 * @property applied Media3 has this variant selected right now — the player's
 *   answer to a manual choice, which is what confirms it (PS-07).
 */
data class VideoQuality(
    val id: String,
    val width: Int?,
    val height: Int?,
    /** Bits per second, when the stream declares it. */
    val bitrate: Int?,
    val selected: Boolean,
    val playable: Boolean,
    val applied: Boolean = false,
)

/**
 * Everything the "audio, subtitles and quality" menu is drawn from (S13-01).
 *
 * @property known false until the stream has declared its tracks.
 * @property qualityAuto true while no variant is pinned — always the case when a
 *   stream opens (S13-02).
 * @property subtitleLanguageUnavailable subtitles are wanted, and the stream has
 *   none in the preferred language: nothing was turned on, and the preference is
 *   kept (PS-04). The menu says so.
 */
data class TrackOptions(
    val known: Boolean = false,
    val audio: List<AudioTrack> = emptyList(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val qualities: List<VideoQuality> = emptyList(),
    val qualityAuto: Boolean = true,
    val subtitleLanguageUnavailable: Boolean = false,
) {
    /** No text track is shown. */
    val subtitlesOff: Boolean get() = subtitles.none { it.selected }

    /** A manual quality is worth offering only between two variants that both play. */
    val offersQualityChoice: Boolean get() = qualities.count { it.playable } > 1
}

private val UNKNOWN_TRACK_OPTIONS: StateFlow<TrackOptions> = MutableStateFlow(TrackOptions())

sealed interface PlaybackState {
    data object Idle : PlaybackState

    /** Loading. The UI shows a spinner; US-09 budgets five seconds for this. */
    data object Buffering : PlaybackState

    data class Playing(val title: String?) : PlaybackState

    data object Paused : PlaybackState

    data object Ended : PlaybackState

    /**
     * Playback failed. [error] is a stable code the UI maps to a localised
     * string — never a raw player message, which would be untranslated and
     * would leak the URL.
     */
    data class Failed(val error: PlaybackError) : PlaybackState
}

enum class PlaybackError {
    /** The user's server could not be reached at all. */
    UNREACHABLE,

    /**
     * The server answered, and refused.
     *
     * On IPTV panels this is most often the simultaneous-connection limit rather
     * than a real authorisation problem, which is why US-09 asks for a message
     * about the subscription's stream limit rather than "access denied".
     */
    REFUSED,

    /** The stream was reached but could not be decoded on this device. */
    UNPLAYABLE,

    /**
     * The server answered with a web page instead of a stream (S16B-10).
     *
     * An internet provider blocking the user's panel does exactly this — a
     * redirect to a notice page — and so does a panel serving its own error
     * page. Neither is the device's fault, and a sentence about decoders would
     * send somebody to the wrong place.
     */
    NOT_A_STREAM,

    UNKNOWN,
}

/**
 * How far into the stream playback is, and whether that can be changed.
 *
 * <h2>Why seeking is a state and not a boolean</h2>
 *
 * A film that cannot be seeked and a live channel that cannot be seeked are the
 * same `false` and two completely different sentences. On a channel, seeking is
 * meaningless and the control should not exist. On a film, it is a thing the
 * user's own server will not do, and S5-08 is explicit about the difference:
 * *"un curseur qui ne bouge pas sans dire pourquoi est un défaut ; un curseur
 * absent est une fonction qu'on croit ne pas avoir livrée."*
 *
 * So the screen gets four answers, and only one of them draws a working scrubber.
 */
data class PlaybackProgress(
    val positionMs: Long = 0L,
    /** Null while unknown, and for a live stream, which has no meaningful end. */
    val durationMs: Long? = null,
    val seek: SeekAvailability = SeekAvailability.UNKNOWN,
)

enum class SeekAvailability {
    /** Nothing loaded yet. A scrubber drawn now would be drawing a guess. */
    UNKNOWN,

    /** A live stream. Seeking has no meaning, so no control is offered at all. */
    LIVE,

    AVAILABLE,

    /**
     * The stream is a file, and the user's server will not serve part of it.
     *
     * Seeking a progressive file needs HTTP `Range` requests, and a great many
     * IPTV panels answer the whole body regardless. Media3 finds that out at the
     * first attempt, not before — so this state is reached *during* playback, and
     * a screen that has already drawn a working scrubber has to change it in
     * place rather than pretend it was never there.
     *
     * **One case is not detected, and is stated rather than hidden.** A server
     * that ignores `Range` and answers `200` with the whole file from byte zero
     * produces no error at all: Media3 reads and discards its way forward, which
     * looks exactly like a slow connection. Nothing here can tell those two
     * apart, and inventing a timeout that called one of them a refusal would be
     * guessing at somebody else's server.
     */
    REFUSED,
}
