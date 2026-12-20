package tv.lumo.android.feature.live

import com.google.common.truth.Truth.assertThat
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import tv.lumo.android.core.data.model.Cached
import tv.lumo.android.core.data.model.DataOrigin
import tv.lumo.android.core.data.model.EpgChannelWindow
import tv.lumo.android.core.data.model.EpgProgramme
import tv.lumo.android.core.data.model.EpgWindow
import tv.lumo.android.core.data.repository.EpgRepository

/** « Programme de la chaîne » (S19-05): which rows, where the focus lands, and the read. */
class ChannelScheduleTest {

    private val now = Instant.parse("2026-12-20T20:30:00Z")

    @Test
    fun `the window reaches an hour back and twelve hours ahead`() {
        val (from, to) = scheduleWindow(now)
        assertThat(from).isEqualTo(Instant.parse("2026-12-20T19:30:00Z"))
        assertThat(to).isEqualTo(Instant.parse("2026-12-21T08:30:00Z"))
    }

    @Test
    fun `rows keep what overlaps the window, by start`() {
        val rows = scheduleRows(
            listOf(
                programme("late", "2026-12-20T21:00:00Z", "2026-12-20T22:00:00Z"),
                programme("gone", "2026-12-20T18:00:00Z", "2026-12-20T19:30:00Z"),
                programme("aired", "2026-12-20T19:00:00Z", "2026-12-20T20:00:00Z"),
                programme("now", "2026-12-20T20:00:00Z", "2026-12-20T21:00:00Z"),
                programme("tomorrow", "2026-12-21T09:00:00Z", "2026-12-21T10:00:00Z"),
            ),
            now,
        )
        assertThat(rows.map { it.id }).containsExactly("aired", "now", "late").inOrder()
    }

    @Test
    fun `the focus arrives on the programme on now`() {
        val rows = listOf(
            programme("aired", "2026-12-20T19:00:00Z", "2026-12-20T20:00:00Z"),
            programme("now", "2026-12-20T20:00:00Z", "2026-12-20T21:00:00Z"),
            programme("late", "2026-12-20T21:00:00Z", "2026-12-20T22:00:00Z"),
        )
        assertThat(scheduleArrivalIndex(rows, now)).isEqualTo(1)
    }

    @Test
    fun `in a gap the focus arrives on the next programme, else on the first`() {
        val gap = listOf(
            programme("aired", "2026-12-20T19:00:00Z", "2026-12-20T20:00:00Z"),
            programme("late", "2026-12-20T21:00:00Z", "2026-12-20T22:00:00Z"),
        )
        assertThat(scheduleArrivalIndex(gap, now)).isEqualTo(1)

        val allAired = listOf(programme("aired", "2026-12-20T19:00:00Z", "2026-12-20T20:00:00Z"))
        assertThat(scheduleArrivalIndex(allAired, now)).isEqualTo(0)
        assertThat(scheduleArrivalIndex(emptyList(), now)).isNull()
    }

    @Test
    fun `minutes until the start are rounded up, and zero once started`() {
        val later = programme("late", "2026-12-20T21:00:00Z", "2026-12-20T22:00:00Z")
        assertThat(minutesUntilStart(later, now)).isEqualTo(30)
        assertThat(minutesUntilStart(later, Instant.parse("2026-12-20T20:59:30Z"))).isEqualTo(1)
        assertThat(minutesUntilStart(later, Instant.parse("2026-12-20T21:00:00Z"))).isEqualTo(0)
    }

    @Test
    fun `an empty cache waits for the server before saying the channel announces nothing`() = runTest {
        val epg = ScriptedEpg(
            Cached(window(emptyList()), DataOrigin.Cache),
            Cached(window(listOf(programme("now", "2026-12-20T20:00:00Z", "2026-12-20T21:00:00Z"))), DataOrigin.Network),
        )
        val seen = mutableListOf<List<EpgProgramme>?>()
        val loader = ChannelScheduleLoader(epg, FixedClock(now), backgroundScope)
        epg.onEmit = { seen += loader.schedule.value?.programmes }

        loader.open("source-a", "c1", "Chaîne 1", 1)
        runCurrent()

        // Before each emission is applied: loading, then still loading.
        assertThat(seen).containsExactly(null, null).inOrder()
        assertThat(loader.schedule.value?.programmes?.map { it.id }).containsExactly("now")
        assertThat(epg.from).isEqualTo(Instant.parse("2026-12-20T19:30:00Z"))
    }

    @Test
    fun `a guide that never answers ends as an empty schedule`() = runTest {
        val epg = ScriptedEpg(Cached(window(emptyList()), DataOrigin.Cache))
        val loader = ChannelScheduleLoader(epg, FixedClock(now), backgroundScope)

        loader.open("source-a", "c1", null, null)
        runCurrent()

        assertThat(loader.schedule.value?.programmes).isEmpty()
    }

    @Test
    fun `closing forgets the schedule`() = runTest {
        val epg = ScriptedEpg(Cached(window(emptyList()), DataOrigin.Network))
        val loader = ChannelScheduleLoader(epg, FixedClock(now), backgroundScope)

        loader.open("source-a", "c1", null, null)
        runCurrent()
        loader.close()

        assertThat(loader.schedule.value).isNull()
    }

    // ---- doubles -----------------------------------------------------------

    private fun programme(id: String, start: String, end: String) = EpgProgramme(
        id = id,
        startsAt = Instant.parse(start),
        endsAt = Instant.parse(end),
        title = "Programme $id",
        description = null,
        category = null,
    )

    private fun window(programmes: List<EpgProgramme>) = EpgWindow(
        sourceId = "source-a",
        from = now.minus(Duration.ofHours(1)),
        to = now.plus(Duration.ofHours(12)),
        fetchedAt = null,
        generatedAt = null,
        importStatus = null,
        channels = listOf(EpgChannelWindow("c1", null, programmes)),
    )

    private class FixedClock(private val now: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = now
    }

    private class ScriptedEpg(private vararg val answers: Cached<EpgWindow>) : EpgRepository {
        var onEmit: () -> Unit = {}
        var from: Instant? = null

        override fun window(
            sourceId: String,
            channelIds: List<String>,
            from: Instant,
            to: Instant,
        ): Flow<Cached<EpgWindow>> = flow {
            this@ScriptedEpg.from = from
            answers.forEach {
                onEmit()
                emit(it)
            }
        }

        override suspend fun forget(sourceId: String) = Unit
    }
}
