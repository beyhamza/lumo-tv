package tv.lumo.android.feature.vod

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import tv.lumo.android.core.data.model.PrimaryPlay
import tv.lumo.android.core.data.model.VodItem
import tv.lumo.android.core.data.model.WatchProgress

/** The film sheet's state (S20-02): when "Mark as seen" is offered, and what "seen" is. */
class VodDetailStateTest {

    @Test
    fun `the running time comes from the saved row, else from the source, else there is none`() {
        assertThat(state(filmSeconds = 6_240, row = null).durationMs).isEqualTo(6_240_000L)
        assertThat(state(filmSeconds = 6_240, row = row(0, 7_000_000)).durationMs).isEqualTo(7_000_000L)
        assertThat(state(filmSeconds = null, row = row(60_000, null)).durationMs).isNull()
        assertThat(state(filmSeconds = 0, row = null).durationMs).isNull()
    }

    @Test
    fun `a film is seen past 95 percent, which is where mark as seen puts it`() {
        assertThat(state(filmSeconds = 6_240, row = row(6_240_000, 6_240_000)).seen).isTrue()
        assertThat(state(filmSeconds = 6_240, row = row(6_240_000, 6_240_000)).play.primary)
            .isEqualTo(PrimaryPlay.WatchAgain)
        assertThat(state(filmSeconds = 6_240, row = row(3_120_000, 6_240_000)).seen).isFalse()
        assertThat(state(filmSeconds = 6_240, row = null).seen).isFalse()
    }

    @Test
    fun `without a running time no position counts as the end`() {
        assertThat(state(filmSeconds = null, row = row(99_000_000, null)).seen).isFalse()
    }

    private fun state(filmSeconds: Int?, row: WatchProgress?) = VodDetailState(
        film = VodItem(
            id = "f", sourceId = "src", categoryId = "c", name = "f", posterUrl = null, year = null,
            durationSeconds = filmSeconds, rating = null, plot = null, isAdult = false,
        ),
        resumeFrom = row,
    )

    private fun row(positionMs: Long, durationMs: Long?) =
        WatchProgress(sourceId = "src", filmId = "f", positionMs = positionMs, durationMs = durationMs)
}
