package tv.lumo.android.core.data

import com.google.common.truth.Truth.assertThat
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test
import tv.lumo.android.core.data.model.PendingIntention
import tv.lumo.android.core.data.model.WatchlistEntry
import tv.lumo.android.core.data.model.WatchlistSlice
import tv.lumo.android.core.data.model.WatchlistType
import tv.lumo.android.core.data.model.WatchlistWriteOutcome
import tv.lumo.android.core.data.repository.WatchlistRepository

/** The grid's ✓ (S20-01): every page walked, unavailable items left out, failures said. */
class WatchlistIdsTest {

    @Test
    fun `walks every page and keeps the content ids`() = runTest {
        val repo = Pages(listOf(listOf(entry("a"), entry(null)), listOf(entry("b"))))
        val ids = repo.contentIds("src", WatchlistType.Film)
        assertThat(ids).isEqualTo(LumoResult.Success(setOf("a", "b")))
        assertThat(repo.asked).containsExactly(0, 1).inOrder()
        assertThat(repo.sizes).containsExactly(WatchlistRepository.MAX_PAGE_SIZE)
        assertThat(repo.types).containsExactly(WatchlistType.Film)
    }

    @Test
    fun `stops at the page ceiling`() = runTest {
        val repo = Pages(List(5) { listOf(entry("e$it")) })
        val ids = repo.contentIds("src", WatchlistType.Series, maxPages = 2)
        assertThat(ids).isEqualTo(LumoResult.Success(setOf("e0", "e1")))
    }

    @Test
    fun `a failed page is a failure, not an empty list`() = runTest {
        val repo = Pages(listOf(listOf(entry("a")), listOf(entry("b"))), failAt = 1)
        val ids = repo.contentIds("src", WatchlistType.Film)
        assertThat(ids).isInstanceOf(LumoResult.Failure::class.java)
    }

    @Test
    fun `the toggle's answer adds or removes one id, and unknown changes nothing`() {
        val ids = setOf("a")
        assertThat(ids.withMembership("b", WatchlistToggleState(membership = WatchlistMembership.In("item-b"))))
            .containsExactly("a", "b")
        assertThat(ids.withMembership("a", WatchlistToggleState(membership = WatchlistMembership.Out))).isEmpty()
        assertThat(ids.withMembership("a", WatchlistToggleState())).isEqualTo(ids)
    }

    private fun entry(contentId: String?) = WatchlistEntry(
        id = "item-${contentId ?: "gone"}",
        sourceId = "src",
        type = WatchlistType.Film,
        contentId = contentId,
        available = contentId != null,
        title = "Titre",
        posterUrl = null,
        addedAt = Instant.EPOCH,
    )

    private class Pages(val pages: List<List<WatchlistEntry>>, val failAt: Int = -1) : WatchlistRepository {
        val asked = mutableListOf<Int>()
        val sizes = mutableSetOf<Int>()
        val types = mutableSetOf<WatchlistType?>()
        override val reconnections = MutableSharedFlow<Unit>()

        override suspend fun page(sourceId: String, type: WatchlistType?, page: Int, size: Int): LumoResult<WatchlistSlice> {
            asked += page; sizes += size; types += type
            if (page == failAt) return LumoResult.Failure(LumoError.Offline(IOException("lost")))
            return LumoResult.Success(WatchlistSlice(pages[page], page, pages.size, 0, emptySet()))
        }

        override suspend fun find(sourceId: String, type: WatchlistType, contentId: String) =
            LumoResult.Success<WatchlistEntry?>(null)

        override suspend fun write(intention: PendingIntention) = WatchlistWriteOutcome.Confirmed(null)
    }
}
