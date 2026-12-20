package tv.lumo.android.feature.vod

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import tv.lumo.android.core.data.model.Category
import tv.lumo.android.core.data.model.ResumableFilm
import tv.lumo.android.core.data.model.VodItem
import tv.lumo.android.core.data.model.WatchProgress
import tv.lumo.android.core.designsystem.component.lumoTvGridScrollTarget

/** The films grid of the television (S20-01): the facts line, the bars, the filter, the scroll. */
class VodGridTvTest {

    @Test
    fun `the facts line leaves out what the film does not state`() {
        assertThat(factsLine(1998, "1 h 52", "Comédie", "7.4")).isEqualTo("1998 · 1 h 52 · Comédie · ★ 7.4")
        assertThat(factsLine(null, null, " ", null)).isEmpty()
        assertThat(factsLine(2001, null, null, "★★★★")).isEqualTo("2001 · ★★★★")
        assertThat(factsLine(null, null, null, "PG-13")).isEqualTo("PG-13")
    }

    @Test
    fun `a duration rounds to the minute and splits at the hour`() {
        assertThat(splitDuration(6_720)).isEqualTo(1 to 52)
        assertThat(splitDuration(2_729)).isEqualTo(0 to 45)
        assertThat(splitDuration(3_570)).isEqualTo(1 to 0)
        assertThat(splitDuration(0)).isNull()
        assertThat(splitDuration(null)).isNull()
    }

    @Test
    fun `a bar is the saved position over the length, the film's when the save has none`() {
        val bars = filmProgress(
            listOf(
                resumable("a", positionMs = 30_000, durationMs = 120_000, filmSeconds = null),
                resumable("b", positionMs = 60_000, durationMs = null, filmSeconds = 240),
                resumable("c", positionMs = 60_000, durationMs = null, filmSeconds = null),
            ),
        )
        assertThat(bars["a"]).isEqualTo(0.25f)
        assertThat(bars["b"]).isEqualTo(0.25f)
        assertThat(bars["c"]).isEqualTo(0f)
    }

    @Test
    fun `the filter lists everything first, the started films only when there are some`() {
        val categories = listOf(Category("c1", "Action", 12), Category("c2", "Drame", null))
        assertThat(filterOptions(categories, resumable = 0).map { it.key }).containsExactly("all", "c:c1", "c:c2").inOrder()
        val withResume = filterOptions(categories, resumable = 3)
        assertThat(withResume.map { it.key }).containsExactly("all", "resume", "c:c1", "c:c2").inOrder()
        assertThat(withResume[1].count).isEqualTo(3)
        assertThat(withResume[2].count).isEqualTo(12)
    }

    @Test
    fun `a return scrolls to the row before the film's`() {
        assertThat(lumoTvGridScrollTarget(3)).isEqualTo(0)
        assertThat(lumoTvGridScrollTarget(9)).isEqualTo(0)
        assertThat(lumoTvGridScrollTarget(15)).isEqualTo(7)
        assertThat(lumoTvGridScrollTarget(22)).isEqualTo(14)
    }

    private fun resumable(id: String, positionMs: Long, durationMs: Long?, filmSeconds: Int?) = ResumableFilm(
        film = VodItem(
            id = id, sourceId = "src", categoryId = null, name = id, posterUrl = null, year = null,
            durationSeconds = filmSeconds, rating = null, plot = null, isAdult = false,
        ),
        progress = WatchProgress(sourceId = "src", filmId = id, positionMs = positionMs, durationMs = durationMs),
    )
}
