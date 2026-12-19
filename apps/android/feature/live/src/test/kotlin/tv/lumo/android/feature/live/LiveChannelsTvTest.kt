package tv.lumo.android.feature.live

import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.Instant
import org.junit.Test
import tv.lumo.android.core.data.model.Category
import tv.lumo.android.core.data.model.Channel
import tv.lumo.android.core.data.model.EpgProgramme
import tv.lumo.android.core.data.model.FavoriteChannel
import tv.lumo.android.core.data.model.FavoriteGroup

/** The rules of the Direct in three columns (S19-01). */
class LiveChannelsTvTest {

    @Test
    fun `the categories come favourites first, then Recent, All, and the source's`() {
        val state = LiveState(
            groups = listOf(group("g1"), group("g-empty")),
            favorites = listOf(favorite("f1", "g1", channel("a")), favorite("f2", "g1", channel("b"))),
            recent = listOf(channel("c")),
            categories = listOf(Category("news", "News", 4), Category("sport", "Sport", 6)),
        )

        val entries = liveCategoriesOf(state)

        assertThat(entries.map { it.key })
            .containsExactly("group:g1", "recent", "all", "category:news", "category:sport").inOrder()
        assertThat(entries.map { it.count }).containsExactly(2, 1, 10, 4, 6).inOrder()
    }

    @Test
    fun `All is not counted when a category is not, and Recent is absent when empty`() {
        val state = LiveState(categories = listOf(Category("news", "News", 4), Category("x", "X", null)))

        val entries = liveCategoriesOf(state)

        assertThat(entries.map { it.key }).containsExactly("all", "category:news", "category:x").inOrder()
        assertThat(entries.first().count).isNull()
    }

    @Test
    fun `the focused row stays fourth, and the head of the list scrolls nothing`() {
        assertThat(listTopFor(0)).isEqualTo(0)
        assertThat(listTopFor(3)).isEqualTo(0)
        assertThat(listTopFor(4)).isEqualTo(1)
        assertThat(listTopFor(20)).isEqualTo(17)
    }

    @Test
    fun `the preview's next lines are the two programmes after the one on`() {
        val now = Instant.parse("2026-12-19T20:30:00Z")
        val onAir = programme("on", now.minusSeconds(600), now.plusSeconds(1200))
        val next = programme("next", now.plusSeconds(1200), now.plusSeconds(3000))
        val later = programme("later", now.plusSeconds(3000), now.plusSeconds(5000))
        val last = programme("last", now.plusSeconds(5000), now.plusSeconds(7000))

        assertThat(upcomingProgrammes(listOf(last, onAir, later, next), now).map { it.id })
            .containsExactly("next", "later").inOrder()
    }

    @Test
    fun `a channel without a logo gets up to two letters of its name`() {
        assertThat(channelInitials("Canal Nord")).isEqualTo("CN")
        assertThat(channelInitials("info24")).isEqualTo("IN")
        assertThat(channelInitials("VIP - NO EVENT")).isEqualTo("VN")
        assertThat(channelInitials("---")).isEqualTo("?")
    }

    private fun group(id: String) = FavoriteGroup(id = id, name = id, position = 0, isDefault = false)

    private fun channel(id: String) = Channel(
        id = id,
        sourceId = "source",
        categoryId = null,
        name = "Channel $id",
        logoUrl = null,
        number = null,
        quality = null,
        isAdult = false,
    )

    private fun favorite(id: String, groupId: String, channel: Channel) =
        FavoriteChannel(favoriteId = id, groupId = groupId, position = 0, channel = channel)

    private fun programme(id: String, start: Instant, end: Instant) = EpgProgramme(
        id = id,
        startsAt = start,
        endsAt = end,
        title = id,
        description = null,
        category = null,
    ).also { check(Duration.between(start, end) > Duration.ZERO) }
}
