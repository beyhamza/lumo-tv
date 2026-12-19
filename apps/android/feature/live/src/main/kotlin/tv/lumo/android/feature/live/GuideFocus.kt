package tv.lumo.android.feature.live

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import tv.lumo.android.core.data.DirectView
import tv.lumo.android.core.data.EpgDay
import tv.lumo.android.core.data.model.EpgProgramme

/**
 * The television guide grid's geometry and its D-pad rule, as pure functions
 * (US-16, S9-05-03, GD-04/05/06).
 *
 * <h2>Why this is a file of its own, and why it is pure</h2>
 *
 * The one thing the acceptance names about the grid is a rule no screen can be
 * trusted to hold by eye: **a vertical move keeps an hour of reference**, so a
 * programme of a different length under the same hour is selected, and going
 * down then back up returns where it started instead of drifting. Pinning that
 * to a Compose screen would leave it to a real remote to find a regression —
 * which is exactly the defect `docs/design/tv-focus-map.md` exists to prevent.
 * Everything here is a function of instants and lists: no Compose, no clock, no
 * `TimeZone.getDefault()`, so the example the design writes out (référence
 * 20:25, lignes A/B/C) is a plain unit test.
 *
 * <h2>Instants, never local hours</h2>
 *
 * A grid is a comparison between instants (guide-interactions.md, "heure
 * locale"). A day is `[from, to)`, half-open, and a programme's interval
 * includes its start and excludes its end: at 21:00 exactly the 21:00 programme
 * is the one on, and the 20:00–21:00 one is over. Nothing here formats or parses
 * an hour; the screen prints one with the device's zone, and this code never
 * looks at the wall clock.
 */

/**
 * One channel row of the grid: the channel's id and the day's listing.
 *
 * `programmes` is the whole day for that channel, sorted by start as the server
 * and the cache deliver it. An empty list is a real answer — the guide answered
 * and had nothing — not a hole, and the caller draws the one sentence a slot is
 * allowed (guide-interactions.md).
 */
internal data class GuideRow(
    val channelId: String,
    val programmes: List<EpgProgramme>,
    /**
     * Whether the day's read has answered for this channel. False is a row the
     * grid has no guide for yet: it draws nothing and the remote does not stop
     * on it — an initial load must not announce an empty guide
     * (guide-interactions.md, "Données absentes, chargement").
     */
    val answered: Boolean = true,
)

/**
 * One cell of a row: a programme, or the neutral cell that fills a gap.
 *
 * `programme == null` marks a gap before, between or after the day's
 * programmes. A gap is a **real target**: it may be selected and is drawn as an
 * empty slot, but it has no playback action, and a gap never removes its row
 * from the grid nor skips the channel on a vertical move (GD-06).
 */
internal data class GuideBlock(
    /** Stable identity: the programme's id, or `gap-<startEpochMillis>`. */
    val key: String,
    val title: String?,
    val startsAt: Instant,
    val endsAt: Instant,
    val programme: EpgProgramme?,
) {
    val isEmpty: Boolean get() = programme == null

    /** Start inclusive, end exclusive — the rule a programme is on follows. */
    fun covers(instant: Instant): Boolean =
        !instant.isBefore(startsAt) && instant.isBefore(endsAt)
}

/**
 * The remote's place on the grid.
 *
 * @param rowIndex the channel row, an index into the rows the screen drew.
 * @param blockIndex the selected block of that row, an index into
 *   [dayBlocks] of the row's programmes.
 * @param reference the instant a vertical move keeps. [moveHorizontal] moves it
 *   to the start of the block it lands on; [moveVertical] never changes it.
 */
internal data class GuideSelection(
    val rowIndex: Int,
    val blockIndex: Int,
    val reference: Instant,
)

/**
 * The part of the day the screen shows at once.
 *
 * A television cannot draw twenty-four readable hour columns, so the grid is a
 * moving window: [guideWindow] shifts it only when the selection leaves it
 * (guide-interactions.md: "la navigation temporelle déplace la fenêtre
 * uniquement si la cible sort du créneau visible").
 */
internal data class GuideWindow(val from: Instant, val to: Instant)

/**
 * A day's programmes clipped to `[from, to)` with the gaps filled.
 *
 * A programme that started yesterday is drawn from `from`, one that ends after
 * the window stops at `to`; one that ends exactly at `from` or starts exactly at
 * `to` is not of this window. Programmes are taken in start order and a listing
 * that would begin before the previous ended starts where the previous left off,
 * so overlapping data never yields a negative or doubled cell — the same rule
 * the web grid applies (S9-05-02, `dayBlocks`).
 *
 * A window with no programmes is one empty block, so a caller always has a cell
 * to draw rather than an absence to guess about.
 */
internal fun dayBlocks(
    programmes: List<EpgProgramme>,
    from: Instant,
    to: Instant,
): List<GuideBlock> {
    if (!from.isBefore(to)) return emptyList()

    val placed = programmes
        .filter { it.startsAt.isBefore(to) && it.endsAt.isAfter(from) }
        .sortedWith(compareBy({ it.startsAt }, { it.id }))

    val blocks = mutableListOf<GuideBlock>()
    var cursor = from

    for (programme in placed) {
        val begins = maxOf(programme.startsAt, cursor)
        val finishes = minOf(programme.endsAt, to)
        if (begins.isAfter(cursor)) blocks += gapBlock(cursor, begins)
        if (finishes.isAfter(begins)) {
            blocks += GuideBlock(
                key = programme.id,
                title = programme.title,
                startsAt = begins,
                endsAt = finishes,
                programme = programme,
            )
            cursor = finishes
        }
    }

    if (cursor.isBefore(to)) blocks += gapBlock(cursor, to)
    return blocks
}

private fun gapBlock(from: Instant, to: Instant) = GuideBlock(
    key = "gap-${from.toEpochMilli()}",
    title = null,
    startsAt = from,
    endsAt = to,
    programme = null,
)

/**
 * The cell the remote lands on when the Guide opens, or a day is picked.
 *
 * The first channel of the filtered result, and on it the programme that
 * contains [now] — or, in a gap, the neutral cell of that gap. The reference is
 * [now] itself when it falls inside [day], and the day's own start otherwise (a
 * day the viewer picked and that is not today has no "now" to speak of).
 *
 * Null only when there is no row to land on.
 */
internal fun entrySelection(rows: List<GuideRow?>, day: EpgDay, now: Instant): GuideSelection? {
    val index = rows.indexOfFirst { it?.answered == true }
    if (index < 0) return null
    val first = checkNotNull(rows[index])
    val reference = if (now >= day.from && now < day.to) now else day.from
    val blocks = dayBlocks(first.programmes, day.from, day.to)
    return GuideSelection(
        rowIndex = index,
        blockIndex = indexCovering(blocks, reference),
        reference = reference,
    )
}

/**
 * The place a viewer left the Guide at, kept across a return from the player
 * (GD-09).
 *
 * A cell is identified by its **channel and its hour of reference**, not by a
 * block index: an EPG refresh renumbers the blocks, and a return must land on the
 * same channel at the same hour even when the programme that was there has been
 * replaced. [rowIndex] is the one ordering hint an anchor carries: when the
 * channel itself has left the filtered result, it is what lets
 * [resolveReturnSelection] pick the next channel, or the previous one at the end
 * of the list (guide-interactions.md, "Focus TV : conserver une heure de
 * référence").
 *
 * The reference is an instant, so it already says which day it belongs to: an
 * anchor whose hour is outside the day now on screen is a new entry, never a
 * return into that day.
 */
data class GuideAnchor(
    val channelId: String,
    val reference: Instant,
    val rowIndex: Int,
)

/** The anchor of a placed selection, on the row [channelId] names. */
internal fun GuideSelection.anchorOn(channelId: String): GuideAnchor =
    GuideAnchor(channelId = channelId, reference = reference, rowIndex = rowIndex)

/**
 * The cell a **return** lands on (GD-09).
 *
 * A return is not a new entry: the catalogue and the guide may both have moved
 * while the viewer was in the player, so the remembered place is re-resolved
 * against what is on screen now rather than trusted as it was. The rules are the
 * design's, in order:
 *
 * - the same channel and the same hour when that channel is still answered —
 *   the block that covers the remembered reference, a gap included, so a
 *   programme that ended does not move the viewer to another channel;
 * - the channel gone from the result: the row that took its place (the
 *   remembered [GuideAnchor.rowIndex], clamped), or the previous row at the end
 *   of the list — never a skeleton;
 * - no anchor, or an anchor from a day that is no longer on screen: a first
 *   placement, [entrySelection], which is null when there is no row and leaves
 *   the focus to the filter control.
 *
 * Pure, like everything else here: instants and lists in, a cell out.
 */
internal fun resolveReturnSelection(
    anchor: GuideAnchor?,
    rows: List<GuideRow?>,
    day: EpgDay,
    now: Instant,
): GuideSelection? {
    if (anchor == null) return entrySelection(rows, day, now)

    // The remembered hour belongs to a day that is not on screen: the viewer
    // chose another day rather than returned, and Maintenant is the placement.
    if (anchor.reference.isBefore(day.from) || !anchor.reference.isBefore(day.to)) {
        return entrySelection(rows, day, now)
    }

    val exact = rows.indexOfFirst { it?.channelId == anchor.channelId && it.answered }
    val rowIndex = if (exact >= 0) exact else fallbackRow(rows, anchor.rowIndex)
    if (rowIndex < 0) return null

    val row = checkNotNull(rows[rowIndex])
    val blocks = dayBlocks(row.programmes, day.from, day.to)
    return GuideSelection(
        rowIndex = rowIndex,
        blockIndex = indexCovering(blocks, anchor.reference),
        reference = anchor.reference,
    )
}

/**
 * The row a return lands on when the anchored channel is gone: the row that took
 * its place, or the previous row at the end of the list (GD-09), stepping over
 * skeletons in either direction. -1 when nothing is loaded.
 */
private fun fallbackRow(rows: List<GuideRow?>, rowIndex: Int): Int {
    if (rows.isEmpty()) return -1
    val from = rowIndex.coerceIn(0, rows.lastIndex)
    if (rows[from]?.answered == true) return from
    for (i in from + 1 until rows.size) if (rows[i]?.answered == true) return i
    for (i in from - 1 downTo 0) if (rows[i]?.answered == true) return i
    return -1
}

/**
 * Up or down: the neighbouring channel, **at the same hour of reference**.
 *
 * That is the whole rule (GD-04). The row changes, the reference does not, and
 * the block selected on the new row is the one that covers it — so a twenty-five
 * minute programme and an hour-long one both answer to the same hour, and a
 * gap does not skip the channel: the gap's neutral cell is selected. At the top
 * and bottom rows the selection stays where it is and never wraps.
 */
internal fun moveVertical(
    rows: List<GuideRow?>,
    selection: GuideSelection,
    delta: Int,
    day: EpgDay,
): GuideSelection {
    if (rows.isEmpty()) return selection

    // A row Paging has not loaded is a skeleton, and a skeleton is never a
    // target: the move steps over it to the next row that has a channel
    // (docs/design/tv-focus-map.md). At the end of the list it stays put.
    var target = selection.rowIndex
    val step = if (delta > 0) 1 else -1
    repeat(kotlin.math.abs(delta)) {
        var candidate = target + step
        while (candidate in rows.indices && rows[candidate]?.answered != true) candidate += step
        if (candidate in rows.indices) target = candidate
    }
    if (target == selection.rowIndex) return selection

    val row = checkNotNull(rows[target])
    val blocks = dayBlocks(row.programmes, day.from, day.to)
    return selection.copy(
        rowIndex = target,
        blockIndex = indexCovering(blocks, selection.reference),
        reference = selection.reference,
    )
}

/**
 * Left or right: the adjacent cell of the **same row**, and the reference moves
 * to the start of the cell it lands on (GD-05).
 *
 * The cells are the row's blocks, gaps included, so the remote walks a gap one
 * cell at a time instead of jumping across it. At the first and last cells the
 * selection stays and never wraps around the day.
 */
internal fun moveHorizontal(
    rows: List<GuideRow?>,
    selection: GuideSelection,
    delta: Int,
    day: EpgDay,
): GuideSelection {
    val row = rows.getOrNull(selection.rowIndex) ?: return selection
    val blocks = dayBlocks(row.programmes, day.from, day.to)
    if (blocks.isEmpty()) return selection

    val target = (selection.blockIndex + delta).coerceIn(0, blocks.lastIndex)
    return selection.copy(
        blockIndex = target,
        reference = blocks[target].startsAt,
    )
}

/**
 * The window that shows [reference], moving the previous one only when it must.
 *
 * If [reference] is already inside [previous], the window does not move: a
 * vertical step that stays in the visible hours must not jog the whole grid
 * sideways. Otherwise the window is re-anchored on [reference], clamped so it
 * stays inside [day]. A day shorter than the window (the spring-forward day is
 * 23 hours, but a caller may ask for less) gives the whole day rather than a
 * window that runs past its end.
 */
internal fun guideWindow(
    previous: GuideWindow,
    reference: Instant,
    day: EpgDay,
    visible: Duration,
): GuideWindow {
    val daySpan = Duration.between(day.from, day.to)
    if (daySpan <= Duration.ZERO) return GuideWindow(day.from, day.to)

    val span = if (daySpan < visible) daySpan else visible
    if (reference >= previous.from && reference < previous.to) return previous

    val latestStart = day.to.minus(span)
    val start = maxOf(day.from, minOf(reference, latestStart))
    return GuideWindow(start, start.plus(span))
}

/**
 * The visible window the grid can afford, from the width its hour columns get.
 *
 * The design asks the television grid for **two hours** (`direct-guide.md`
 * S9-E02), and asks it to "se réorganiser pour rester lisible" at small widths.
 * So the window is not a constant: it is what fits while keeping a **half-hour
 * cell** readable — the smallest thing the grid draws, and the one
 * BUG-S9-05-03-01 caught cut to "…".
 *
 * The floor is therefore on the half hour and not the hour. A 200 dp hour (the
 * earlier, wrong floor) let a 30-minute cell fall to ~100 dp on the 1080p panel
 * and clip its title and its times. Two hours are shown once two readable
 * half-hours fit per hour — `4 × [MIN_HALF_HOUR_WIDTH_DP]` of columns — one
 * below, never zero, so a narrow grid still draws a column instead of nothing,
 * and never more than the target, so a wide screen does not drift back to the
 * three-hour window.
 *
 * Pure, like the rest of this file: the composable measures the hour columns
 * once and passes their width, the test passes numbers.
 */
internal fun guideVisibleWindow(hourColumnsWidthDp: Int): Duration {
    val hoursThatFit = hourColumnsWidthDp / (2 * MIN_HALF_HOUR_WIDTH_DP)
    return when {
        hoursThatFit >= GUIDE_TARGET_HOURS -> GUIDE_TARGET_WINDOW
        hoursThatFit < 1 -> GUIDE_MIN_WINDOW
        else -> Duration.ofHours(hoursThatFit.toLong())
    }
}

/**
 * The width a **half-hour** cell needs to stay readable at three metres: room
 * for a title and the two times under it once the cell's own padding is out
 * (BUG-S9-05-03-01). 72 dp since S18-01, which halved the TV type scale: the
 * text it has to hold is half the size it was when 144 dp was measured.
 */
internal const val MIN_HALF_HOUR_WIDTH_DP: Int = 72

/** The window the design asks for: two hours (direct-guide.md S9-E02). */
internal val GUIDE_TARGET_WINDOW: Duration = Duration.ofHours(2)

/** Never fewer than one hour, so a narrow grid still draws a column. */
internal val GUIDE_MIN_WINDOW: Duration = Duration.ofHours(1)

private const val GUIDE_TARGET_HOURS: Int = 2

/**
 * Whether the channel-filter column is drawn beside [view].
 *
 * The filter column is part of the **channel list** (S9-04-03) and stays there
 * — the layout above the grid keeps it. On the Guide it is not composed, and
 * that is the whole fix of BUG-S9-05-03-01: on the 1080p panel the screen has
 * 644 dp, and the filter column ([FILTER_COLUMN_WIDTH_DP]) plus its gutter
 * ([LIVE_COLUMN_GUTTER_DP]) and the name column ([GRID_NAME_WIDTH_DP]) left the
 * hour columns 212 dp — a 106 dp half-hour, clipped to "Jour…". GD-06 asks for
 * the day tabs, the exits and the gap cells, not the filter column, so the
 * Guide drops it; the filter itself stays in state (GD-01), only unshown on the
 * grid. (Figures of 0.2.0; S18-01 halved every TV dimension, the budget with
 * them.)
 */
internal fun guideFiltersColumnVisible(view: DirectView): Boolean =
    view != DirectView.Guide

/**
 * The width the Guide's hour columns get, from the width the screen is given.
 *
 * A budget, so a test can hold the panel's **real** numbers instead of the
 * 432 dp a previous test assumed: the screen's own [screenWidthDp], the filter
 * column and its gutter when it is drawn, and the name column the hours start
 * after. The result is what decides readability, and the grid does not trust
 * this arithmetic — it measures its hour Row and calls [guideVisibleWindow] on
 * the measurement — but keeping the budget pure is what lets a test fail on the
 * width the panel actually has.
 */
internal fun guideHourColumnsWidthDp(
    screenWidthDp: Int,
    filtersVisible: Boolean,
    nameColumnDp: Int = GRID_NAME_WIDTH_DP,
    filterColumnDp: Int = FILTER_COLUMN_WIDTH_DP,
    columnGutterDp: Int = LIVE_COLUMN_GUTTER_DP,
): Int {
    val filters = if (filtersVisible) filterColumnDp + columnGutterDp else 0
    return (screenWidthDp - filters - nameColumnDp).coerceAtLeast(0)
}

/**
 * Where the guide's hours start, `GRID_NAME_WIDTH` in GuideGridTv: the channel
 * tile (logo, number, name) and the gap after it — the prototype's 340 + 12 px,
 * halved (S19-03). 100 dp before, a name alone.
 */
internal const val GRID_NAME_WIDTH_DP: Int = 176

/** The gap between the channel tile and the first cell. */
internal const val GRID_CHANNEL_GAP_DP: Int = 6

/**
 * The instant a day opens on (S19-03): [now] when it is in [day]; on another
 * day, its evening — [GUIDE_OTHER_DAY_HOUR] o'clock in [zone], as the prototype
 * opens tomorrow at 20:00 — or the day's start if that hour does not exist in it.
 */
internal fun guideEntryReference(day: EpgDay, now: Instant, zone: ZoneId): Instant {
    if (now >= day.from && now < day.to) return now
    val evening = day.date.atTime(GUIDE_OTHER_DAY_HOUR, 0).atZone(zone).toInstant()
    return if (evening >= day.from && evening < day.to) evening else day.from
}

/**
 * Where the window starts when the grid opens on [reference] (S19-03): the half
 * hour before the one [reference] is in, counted from the day's start so that it
 * falls on an hour label — the prototype's `floor30(now) - 30 min`. The cyan line
 * then sits a quarter of the way in, with what just started to its left.
 */
internal fun guideOpeningStart(reference: Instant, day: EpgDay): Instant {
    val step = Duration.ofMinutes(30).toMillis()
    val into = Duration.between(day.from, reference).toMillis().coerceAtLeast(0)
    val start = day.from.plusMillis((into / step - 1) * step)
    return maxOf(start, day.from)
}

/** The hour another day than today opens at. */
internal const val GUIDE_OTHER_DAY_HOUR: Int = 20

/** Where a programme stands against the clock, as the guide says it (S19-03). */
internal sealed interface ProgrammeTiming {
    /** On now, with what is left, rounded to the minute. */
    data class OnNow(val leftMinutes: Long) : ProgrammeTiming

    /** To come, and in how long. */
    data class Upcoming(val inMinutes: Long) : ProgrammeTiming

    /** Over. */
    data object Aired : ProgrammeTiming
}

/** [programme] against [now]: start inclusive, end exclusive, as everywhere else. */
internal fun programmeTimingOf(programme: EpgProgramme, now: Instant): ProgrammeTiming = when {
    now.isBefore(programme.startsAt) -> ProgrammeTiming.Upcoming(roundedMinutes(now, programme.startsAt))
    now.isBefore(programme.endsAt) -> ProgrammeTiming.OnNow(roundedMinutes(now, programme.endsAt))
    else -> ProgrammeTiming.Aired
}

/** Hours and the minutes left over, for `45 min`, `2 h`, `1 h 30`. */
internal fun guideDurationParts(minutes: Long): Pair<Long, Long> {
    val total = minutes.coerceAtLeast(0)
    return total / 60 to total % 60
}

private fun roundedMinutes(from: Instant, to: Instant): Long =
    (Duration.between(from, to).toMillis() + 30_000) / 60_000

/**
 * The channel-list filter column, `FILTER_COLUMN_WIDTH` in LiveTvScreen: the
 * prototype's 300 px category column, halved (S18-01). 100 dp, the old 200 dp
 * halved, clipped « Recently watched ».
 */
internal const val FILTER_COLUMN_WIDTH_DP: Int = 150

/** The gutter between the filter column and the grid, `LumoTvSpacing.xl`. */
internal const val LIVE_COLUMN_GUTTER_DP: Int = 24

/**
 * The block of [blocks] that covers [instant], clamped to the ends.
 *
 * The blocks tile the day, so a reference inside it always finds one. The clamp
 * only serves a reference that fell outside the day — after switching to a day
 * the viewer did not measure — and then the first or last cell is the honest
 * landing rather than an index that does not exist.
 */
private fun indexCovering(blocks: List<GuideBlock>, instant: Instant): Int {
    if (blocks.isEmpty()) return 0
    val index = blocks.indexOfFirst { it.covers(instant) }
    if (index >= 0) return index
    return if (instant.isBefore(blocks.first().startsAt)) 0 else blocks.lastIndex
}

/**
 * The instants an hour column starts at, from [from] stepped by fixed [step],
 * plus [to] as the exclusive end.
 *
 * Stepped by an absolute duration and not rebuilt from calendar hours: a
 * spring-forward day yields 23 intervals and a fall-back day 25, and the
 * duplicated hour a fall-back prints is the honest picture of that instant (the
 * web grid's `hourMarks`, S9-05-02). The last mark is always [to], so a caller
 * can use each mark as a column boundary without a special case.
 */
internal fun hourMarks(
    from: Instant,
    to: Instant,
    step: Duration = Duration.ofHours(1),
): List<Instant> {
    if (!from.isBefore(to) || step <= Duration.ZERO) return emptyList()
    val marks = mutableListOf<Instant>()
    var instant = from
    while (instant < to) {
        marks += instant
        instant = instant.plus(step)
    }
    marks += to
    return marks
}
