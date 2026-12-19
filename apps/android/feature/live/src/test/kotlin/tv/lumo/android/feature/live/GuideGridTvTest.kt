package tv.lumo.android.feature.live

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Test
import tv.lumo.android.core.data.EpgDay
import tv.lumo.android.core.data.model.EpgProgramme

/**
 * The pure rules of the restyled TV guide (S19-03): where a day opens, how a
 * programme stands against the clock, and how a length of time is written.
 */
class GuideGridTvTest {

    private val zone: ZoneId = ZoneOffset.UTC
    private val today = day(LocalDate.of(2026, 12, 19))
    private val tomorrow = day(LocalDate.of(2026, 12, 20))

    @Test
    fun `today opens on now`() {
        val now = Instant.parse("2026-12-19T17:25:00Z")
        assertThat(guideEntryReference(today, now, zone)).isEqualTo(now)
    }

    @Test
    fun `another day opens on its evening, as the prototype`() {
        val now = Instant.parse("2026-12-19T17:25:00Z")
        assertThat(guideEntryReference(tomorrow, now, zone))
            .isEqualTo(Instant.parse("2026-12-20T20:00:00Z"))
    }

    @Test
    fun `a day without that evening opens on its start`() {
        // A day the caller cut short, ending before 20:00: its own start.
        val short = EpgDay(
            date = LocalDate.of(2026, 12, 20),
            from = Instant.parse("2026-12-20T00:00:00Z"),
            to = Instant.parse("2026-12-20T12:00:00Z"),
        )
        assertThat(guideEntryReference(short, Instant.parse("2026-12-19T17:25:00Z"), zone))
            .isEqualTo(short.from)
    }

    @Test
    fun `the grid opens on the half hour before the reference`() {
        assertThat(guideOpeningStart(Instant.parse("2026-12-19T18:29:00Z"), today))
            .isEqualTo(Instant.parse("2026-12-19T17:30:00Z"))
        assertThat(guideOpeningStart(Instant.parse("2026-12-19T18:30:00Z"), today))
            .isEqualTo(Instant.parse("2026-12-19T18:00:00Z"))
        // Never before the day.
        assertThat(guideOpeningStart(Instant.parse("2026-12-19T00:10:00Z"), today)).isEqualTo(today.from)
    }

    @Test
    fun `a programme is on from its start and over at its end`() {
        val p = programme("2026-12-19T17:00:00Z", "2026-12-19T17:30:00Z")
        assertThat(programmeTimingOf(p, Instant.parse("2026-12-19T16:50:00Z")))
            .isEqualTo(ProgrammeTiming.Upcoming(10))
        assertThat(programmeTimingOf(p, Instant.parse("2026-12-19T17:00:00Z")))
            .isEqualTo(ProgrammeTiming.OnNow(30))
        assertThat(programmeTimingOf(p, Instant.parse("2026-12-19T17:18:20Z")))
            .isEqualTo(ProgrammeTiming.OnNow(12))
        assertThat(programmeTimingOf(p, Instant.parse("2026-12-19T17:30:00Z")))
            .isEqualTo(ProgrammeTiming.Aired)
    }

    @Test
    fun `a length is hours and the minutes left over`() {
        assertThat(guideDurationParts(45)).isEqualTo(0L to 45L)
        assertThat(guideDurationParts(120)).isEqualTo(2L to 0L)
        assertThat(guideDurationParts(90)).isEqualTo(1L to 30L)
        assertThat(guideDurationParts(-5)).isEqualTo(0L to 0L)
    }

    private fun day(date: LocalDate) = EpgDay(
        date = date,
        from = date.atStartOfDay(zone).toInstant(),
        to = date.plusDays(1).atStartOfDay(zone).toInstant(),
    )

    private fun programme(start: String, end: String) = EpgProgramme(
        id = "p",
        startsAt = Instant.parse(start),
        endsAt = Instant.parse(end),
        title = "Programme",
        description = null,
        category = null,
    )
}
