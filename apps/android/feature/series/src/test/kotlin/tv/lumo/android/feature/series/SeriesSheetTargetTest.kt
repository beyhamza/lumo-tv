package tv.lumo.android.feature.series

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import tv.lumo.android.core.data.model.Episode
import tv.lumo.android.core.data.model.EpisodeProgress
import tv.lumo.android.core.data.model.Season
import tv.lumo.android.core.data.model.SeriesTree

/**
 * S20-03: the television sheet opens on the season of the episode to watch, the
 * episode row is entered on that episode, and "Mark as seen" is offered only where
 * a running time makes "seen" mean something.
 */
class SeriesSheetTargetTest {

    private val s1 = Season(1, 2, null, listOf(episode(1, 1), episode(1, 2)))
    private val s2 = Season(2, 2, null, listOf(episode(2, 1), episode(2, 2, duration = null)))
    private val tree = SeriesTree.Loaded(listOf(s1, s2))

    @Test
    fun `nothing watched opens the first season on its first episode, not started`() {
        val state = SeriesDetailState(tree = tree)

        assertThat(state.openSeason?.seasonNumber).isEqualTo(1)
        assertThat(state.entryEpisodeId).isEqualTo("e1-1")
        assertThat(state.started).isFalse()
    }

    @Test
    fun `the last episode of season 1 seen opens season 2 on its first episode`() {
        val state = SeriesDetailState(tree = tree, progress = mapOf(seen("e1-2", at = 2L)))

        assertThat(state.sheetPlay?.first?.id).isEqualTo("e2-1")
        assertThat(state.openSeason?.seasonNumber).isEqualTo(2)
        assertThat(state.entryEpisodeId).isEqualTo("e2-1")
        assertThat(state.started).isTrue()
    }

    @Test
    fun `a season chosen by hand is entered on its first episode`() {
        val state = SeriesDetailState(tree = tree, openedSeason = 1, progress = mapOf(seen("e1-2", at = 2L)))

        assertThat(state.openSeason?.seasonNumber).isEqualTo(1)
        assertThat(state.entryEpisodeId).isEqualTo("e1-1")
    }

    @Test
    fun `mark as seen needs a running time and an episode not finished`() {
        assertThat(episode(1, 1).markableSeen(null)).isTrue()
        assertThat(episode(2, 2, duration = null).markableSeen(null)).isFalse()
        assertThat(episode(1, 2).markableSeen(seen("e1-2", at = 1L).second)).isFalse()
    }

    private fun episode(season: Int, number: Int, duration: Long? = 2_400L) = Episode(
        id = "e$season-$number",
        seriesId = "s",
        sourceId = "src",
        seasonNumber = season,
        episodeNumber = number,
        name = null,
        durationSeconds = duration,
        plot = null,
    )

    private fun seen(id: String, at: Long) =
        id to EpisodeProgress("src", id, positionMs = 2_400_000L, durationMs = 2_400_000L, updatedAtMillis = at)
}
