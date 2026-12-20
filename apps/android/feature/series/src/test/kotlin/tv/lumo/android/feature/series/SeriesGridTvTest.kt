package tv.lumo.android.feature.series

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import tv.lumo.android.core.data.model.Episode
import tv.lumo.android.core.data.model.ResumableSeries
import tv.lumo.android.core.data.model.Series

/** The series grid of the television (S20-01): the bar is the episode being watched. */
class SeriesGridTvTest {

    @Test
    fun `a started series shows how far its current episode is`() {
        val bars = seriesProgress(
            listOf(
                resumable("a", positionMs = 600_000, episodeSeconds = 2_400),
                resumable("b", positionMs = 600_000, episodeSeconds = null),
            ),
        )
        assertThat(bars["a"]).isEqualTo(0.25f)
        assertThat(bars["b"]).isEqualTo(0f)
    }

    @Test
    fun `the facts line says year, category and rating`() {
        assertThat(factsLine(2019, null, "Drame", "8.1")).isEqualTo("2019 · Drame · ★ 8.1")
    }

    private fun resumable(id: String, positionMs: Long, episodeSeconds: Long?) = ResumableSeries(
        series = Series(
            id = id, sourceId = "src", categoryId = null, name = id, posterUrl = null, year = null,
            episodeRunTime = null, rating = null, plot = null, isAdult = false,
        ),
        episode = Episode(
            id = "$id-e1", seriesId = id, sourceId = "src", seasonNumber = 1, episodeNumber = 1,
            name = null, durationSeconds = episodeSeconds, plot = null,
        ),
        positionMs = positionMs,
    )
}
