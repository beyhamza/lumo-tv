package tv.lumo.android.core.player.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** S20-04: the step of `◀` `▶` grows when the presses follow each other, as the prototype. */
class TvSeekAccumulatorTest {

    @Test
    fun `steps grow from ten seconds to five minutes`() {
        val steps = (0..10).map(::tvSeekStepSeconds)
        assertThat(steps).containsExactly(10, 10, 10, 30, 30, 60, 60, 120, 300, 300, 300).inOrder()
    }

    @Test
    fun `presses within the window add up from the last target, not the lagging position`() {
        val seek = TvSeekAccumulator()
        val first = seek.next(direction = 1, positionMs = 60_000L, durationMs = 3_600_000L, nowMs = 0L)
        // The player has not caught up yet: it still reports the old position.
        val second = seek.next(direction = 1, positionMs = 60_000L, durationMs = 3_600_000L, nowMs = 300L)
        assertThat(first.targetMs).isEqualTo(70_000L)
        assertThat(second.targetMs).isEqualTo(80_000L)
    }

    @Test
    fun `a pause longer than the window starts again at ten seconds from the position`() {
        val seek = TvSeekAccumulator()
        repeat(5) { seek.next(direction = 1, positionMs = 0L, durationMs = null, nowMs = it * 100L) }
        val fresh = seek.next(direction = -1, positionMs = 500_000L, durationMs = null, nowMs = 5_000L)
        assertThat(fresh).isEqualTo(TvSeekAccumulator.Step(targetMs = 490_000L, stepSeconds = 10))
    }

    @Test
    fun `the target stays inside the title`() {
        val seek = TvSeekAccumulator()
        assertThat(seek.next(-1, positionMs = 4_000L, durationMs = 60_000L, nowMs = 0L).targetMs).isEqualTo(0L)
        assertThat(seek.next(1, positionMs = 55_000L, durationMs = 60_000L, nowMs = 10_000L).targetMs).isEqualTo(59_000L)
    }

    @Test
    fun `clock shows hours only when there are any`() {
        assertThat(245_000L.asPlayerClock()).isEqualTo("4:05")
        assertThat(3_729_000L.asPlayerClock()).isEqualTo("1:02:09")
    }
}
