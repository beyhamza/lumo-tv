package tv.lumo.android.feature.live

import java.time.Clock
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tv.lumo.android.core.data.model.DataOrigin
import tv.lumo.android.core.data.model.EpgProgramme
import tv.lumo.android.core.data.repository.EpgRepository

/**
 * « Programme de la chaîne » (S19-05, prototype `live.js`, `channelSchedule`).
 *
 * One channel's programmes, from an hour ago to twelve hours ahead, in a side
 * panel opened by Menu on a channel of the Direct or from the player. The focus
 * arrives on the programme on now; OK on it watches the channel, OK on any
 * other opens its sheet.
 *
 * Everything that decides is a function of instants here, so it is a plain unit
 * test ([ChannelScheduleTest]); the panel only draws it.
 */
data class ChannelSchedule(
    val channelId: String,
    val channelName: String?,
    val channelNumber: Int?,
    /** Null while the guide is being read; empty when the channel announces nothing. */
    val programmes: List<EpgProgramme>?,
)

/** How far back the schedule reaches: the programme that just ended is still there. */
internal val SCHEDULE_BEFORE: Duration = Duration.ofHours(1)

/** How far ahead it reaches, as the prototype draws it. */
internal val SCHEDULE_AHEAD: Duration = Duration.ofHours(12)

/** The window read for the schedule opened at [now]. */
internal fun scheduleWindow(now: Instant): Pair<Instant, Instant> =
    now.minus(SCHEDULE_BEFORE) to now.plus(SCHEDULE_AHEAD)

/**
 * The rows of the schedule at [now]: the programmes overlapping the window,
 * by start. A programme that ended more than [SCHEDULE_BEFORE] ago is gone.
 */
internal fun scheduleRows(programmes: List<EpgProgramme>, now: Instant): List<EpgProgramme> {
    val (from, to) = scheduleWindow(now)
    return programmes
        .filter { it.endsAt.isAfter(from) && it.startsAt.isBefore(to) }
        .sortedWith(compareBy({ it.startsAt }, { it.id }))
}

/**
 * Where the focus arrives: on the programme on now, else on the next one to
 * start, else on the first row. Null for an empty schedule.
 */
internal fun scheduleArrivalIndex(rows: List<EpgProgramme>, now: Instant): Int? {
    if (rows.isEmpty()) return null
    val current = rows.indexOfFirst { momentOf(it, now) == ProgrammeMoment.Current }
    if (current >= 0) return current
    val next = rows.indexOfFirst { momentOf(it, now) == ProgrammeMoment.Future }
    return if (next >= 0) next else 0
}

/**
 * Whole minutes until [programme] starts, rounded up so « dans 1 min » is said
 * until it has started. Zero or less once it has.
 */
internal fun minutesUntilStart(programme: EpgProgramme, now: Instant): Long {
    val millis = Duration.between(now, programme.startsAt).toMillis()
    return if (millis <= 0) 0 else (millis + MINUTE_MILLIS - 1) / MINUTE_MILLIS
}

private const val MINUTE_MILLIS = 60_000L

/**
 * Reads one channel's schedule for a screen, and forgets it when closed.
 *
 * The guide is read the way every screen reads it ([EpgRepository.window]): the
 * cache first, then the server. An empty cache that is about to be answered is
 * not « cette chaîne n'annonce pas ses programmes » — the schedule stays loading
 * until the server has spoken, or could not.
 */
internal class ChannelScheduleLoader(
    private val epg: EpgRepository,
    private val clock: Clock,
    private val scope: CoroutineScope,
) {
    private val _schedule = MutableStateFlow<ChannelSchedule?>(null)

    /** The schedule on screen, or null when none is open. */
    val schedule: StateFlow<ChannelSchedule?> = _schedule.asStateFlow()

    private var job: Job? = null

    fun open(sourceId: String, channelId: String, channelName: String?, channelNumber: Int?) {
        job?.cancel()
        val (from, to) = scheduleWindow(clock.instant())
        _schedule.value = ChannelSchedule(channelId, channelName, channelNumber, programmes = null)
        job = scope.launch {
            epg.window(sourceId, listOf(channelId), from, to)
                .catch { /* An unreadable guide says what an empty one says. */ }
                .collect { cached ->
                    val found = cached.value.channels
                        .firstOrNull { it.channelId == channelId }
                        ?.programmes
                        .orEmpty()
                    val waitingForServer = found.isEmpty() &&
                        cached.origin == DataOrigin.Cache &&
                        cached.staleReason == null
                    if (!waitingForServer) settle(channelId, found)
                }
            // The read is over: whatever was not answered is an empty schedule.
            _schedule.update { s ->
                if (s?.channelId == channelId && s.programmes == null) s.copy(programmes = emptyList()) else s
            }
        }
    }

    fun close() {
        job?.cancel()
        job = null
        _schedule.value = null
    }

    private fun settle(channelId: String, programmes: List<EpgProgramme>) {
        _schedule.update { s -> if (s?.channelId == channelId) s.copy(programmes = programmes) else s }
    }
}
