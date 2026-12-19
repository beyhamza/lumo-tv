package tv.lumo.android.feature.live

import com.google.common.truth.Truth.assertThat
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import tv.lumo.android.core.data.LumoError
import tv.lumo.android.core.data.LumoResult
import tv.lumo.android.core.data.model.PlaybackTarget
import tv.lumo.android.core.player.AudioTrack
import tv.lumo.android.core.player.LumoPlayer
import tv.lumo.android.core.player.PlaybackError
import tv.lumo.android.core.player.PlaybackProgress
import tv.lumo.android.core.player.PlaybackRequest
import tv.lumo.android.core.player.PlaybackState

/** S19-02: the preview waits for the focus to rest, plays muted, and never stops a real playback. */
@OptIn(ExperimentalCoroutinesApi::class)
class LivePreviewTest {

    @Test
    fun `walking past channels asks for nothing, resting on one plays it as a preview`() = runTest {
        val rig = rig()

        rig.preview.focus("a")
        advanceTimeBy(LIVE_PREVIEW_DELAY_MILLIS / 2)
        rig.preview.focus("b")
        advanceTimeBy(LIVE_PREVIEW_DELAY_MILLIS - 1)
        runCurrent()
        assertThat(rig.fetched).isEmpty()

        advanceTimeBy(2)
        runCurrent()
        assertThat(rig.fetched).containsExactly("b")
        assertThat(rig.player.played.single().preview).isTrue()
        assertThat(rig.preview.playing.value).isEqualTo("b")
    }

    @Test
    fun `leaving the channel stops the preview at once`() = runTest {
        val rig = rig()
        rig.preview.focus("a")
        advanceTimeBy(LIVE_PREVIEW_DELAY_MILLIS + 1)
        runCurrent()

        rig.preview.focus(null)

        assertThat(rig.player.calls).containsExactly("play", "stopPreview").inOrder()
        assertThat(rig.preview.playing.value).isNull()
    }

    @Test
    fun `a preview that cannot start says so, and the next channel forgets it`() = runTest {
        val rig = rig(fail = setOf("a"))
        rig.preview.focus("a")
        advanceTimeBy(LIVE_PREVIEW_DELAY_MILLIS + 1)
        runCurrent()
        assertThat(rig.preview.unavailable.value).isEqualTo("a")
        assertThat(rig.player.played).isEmpty()

        rig.preview.focus("b")
        assertThat(rig.preview.unavailable.value).isNull()
    }

    @Test
    fun `a stream error ends the preview and marks it unavailable`() = runTest {
        val rig = rig()
        rig.preview.focus("a")
        advanceTimeBy(LIVE_PREVIEW_DELAY_MILLIS + 1)
        runCurrent()

        rig.player.state.value = PlaybackState.Failed(PlaybackError.UNREACHABLE)
        runCurrent()

        assertThat(rig.player.calls).containsExactly("play", "stopPreview").inOrder()
        assertThat(rig.preview.unavailable.value).isEqualTo("a")
    }

    private class Rig(val preview: LivePreview, val player: FakePlayer, val fetched: List<String>)

    private fun TestScope.rig(fail: Set<String> = emptySet()): Rig {
        val player = FakePlayer()
        val fetched = mutableListOf<String>()
        val preview = LivePreview(backgroundScope, player, { id ->
            fetched += id
            if (id in fail) {
                LumoResult.Failure(LumoError.Offline(IOException("down")))
            } else {
                LumoResult.Success(PlaybackTarget(id, "https://bench.test/live/$id.ts", null, null, null))
            }
        })
        runCurrent()
        return Rig(preview, player, fetched)
    }

    private class FakePlayer : LumoPlayer {
        override val state = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
        override val progress = MutableStateFlow(PlaybackProgress())
        override val audioTracks = MutableStateFlow<List<AudioTrack>>(emptyList())
        val calls = mutableListOf<String>()
        val played = mutableListOf<PlaybackRequest>()

        override fun play(request: PlaybackRequest) {
            calls += "play"
            played += request
        }

        override fun stopPreview() {
            calls += "stopPreview"
        }

        override fun selectAudioTrack(id: String) = Unit
        override fun seekTo(positionMs: Long) = Unit
        override fun pause() = Unit
        override fun resume() = Unit
        override fun stop() {
            calls += "stop"
        }

        override fun release() = Unit
    }
}
