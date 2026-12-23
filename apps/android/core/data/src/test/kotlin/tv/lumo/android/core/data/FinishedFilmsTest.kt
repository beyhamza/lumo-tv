package tv.lumo.android.core.data

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import tv.lumo.android.core.data.model.VodItem
import tv.lumo.android.core.data.model.WatchProgress
import tv.lumo.android.core.data.repository.finishedFilmsOf

/** The "Films watched" row of the library's History tab (S21-02). Fictional titles only. */
class FinishedFilmsTest {

    @Test
    fun `only finished films, in the order of the rows`() {
        val rows = listOf(row("b", 99), row("started", 40), row("a", 100))

        assertThat(finishedFilmsOf(rows, listOf(film("a"), film("b"), film("started")), SOURCE).map { it.id })
            .containsExactly("b", "a").inOrder()
    }

    @Test
    fun `a film hidden from Continue is still a film watched`() {
        assertThat(finishedFilmsOf(listOf(row("a", 99).copy(hidden = true)), listOf(film("a")), SOURCE)).hasSize(1)
    }

    @Test
    fun `a film gone from the catalogue, or of another source, drops out`() {
        val rows = listOf(row("gone", 99), row("other", 99).copy(sourceId = "source-2"))

        assertThat(finishedFilmsOf(rows, listOf(film("other")), SOURCE)).isEmpty()
    }

    private fun row(id: String, percent: Long) =
        WatchProgress(sourceId = SOURCE, filmId = id, positionMs = percent, durationMs = 100)

    private fun film(id: String) = VodItem(
        id = id,
        sourceId = SOURCE,
        categoryId = null,
        name = "Film $id",
        posterUrl = null,
        year = null,
        durationSeconds = null,
        rating = null,
        plot = null,
        isAdult = false,
    )

    private companion object {
        const val SOURCE = "source-1"
    }
}
