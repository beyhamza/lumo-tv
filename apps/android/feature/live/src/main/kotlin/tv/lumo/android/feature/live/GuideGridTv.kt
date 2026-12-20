package tv.lumo.android.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import tv.lumo.android.core.data.EpgDay
import tv.lumo.android.core.data.model.Channel
import tv.lumo.android.core.data.model.EpgProgramme
import tv.lumo.android.core.designsystem.component.LumoTvSourceNotice
import tv.lumo.android.core.designsystem.component.LumoTvStateMessage
import tv.lumo.android.core.designsystem.format.formatTimeOfDay
import tv.lumo.android.core.designsystem.theme.LumoBrush
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing
import tv.lumo.android.core.designsystem.tv.LumoTvFocusColors
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.lumoTvOnControl

/**
 * The day the television's grid is showing, and what its reads have answered.
 *
 * The grid reads **one day at a time** — the day it draws — and this is that
 * day's answer, kept per channel so a row can say "not answered yet" and draw
 * nothing (S7-03): an initial load must not announce an empty guide. A source
 * that has no guide configured ([configured] false) draws no grid at all.
 *
 * [programmes] is the whole day for the channel, as the repository delivers it
 * ordered by start; [answered] is the set of channel ids the day's read has
 * come back for, empty programmes included — a real answer is not a hole.
 */
data class GuideDay(
    val day: EpgDay? = null,
    val programmes: Map<String, List<EpgProgramme>> = emptyMap(),
    val answered: Set<String> = emptySet(),
    val configured: Boolean? = null,
    /**
     * What the day's read last did, and how old the guide is (S9-06-03).
     * [GuideState] is derived from it, not stored beside it (see
     * `GuideStates.kt`).
     */
    val status: GuideStatus = GuideStatus(),
)

/**
 * The television guide grid: channels as rows, hours as columns, and a D-pad
 * rule that keeps an hour of reference across rows (US-16, S9-05-03).
 *
 * <h2>One grouped read per displayed day, never one per cell</h2>
 *
 * The screen reports the **page of channels on display** for the day it is
 * showing — the same [epgPageIds] the "En ce moment" list and the channel grid
 * use — and the view model asks the guide once for the pages it does not hold.
 * The number of `/epg` calls does not depend on the number of channels, rows or
 * cells (S9-03/S9-04, and the network proof is S9-07). This component only lays
 * out what the state already holds; it fetches nothing itself.
 *
 * <h2>Instants, never local hours</h2>
 *
 * Every position is a fraction of the day's two instants (`from` inclusive,
 * `to` exclusive), so a 23-hour day, a 25-hour one and a programme crossing
 * midnight all land where they belong; the hour labels are printed through
 * `formatTimeOfDay`, in the device's zone, and never parsed back (GD-12). The
 * reference-hour rule itself lives in `GuideFocus.kt`, pure and unit-tested.
 *
 * <h2>An absent guide says nothing, a gap says one sentence</h2>
 *
 * Until the day's read answers, a row draws nothing: an initial load must not
 * announce an empty guide. Once it has answered, a row with no programme over
 * the visible hours, and every gap inside it, draw the one sentence the product
 * allows — **« Aucun programme disponible sur ce créneau »** — and invent no
 * cause. A source with no guide configured (`configured == false`) draws no grid
 * at all (S7-03), which S9-06 will explain.
 *
 * <h2>Escapes stay reachable</h2>
 *
 * The grid consumes the four directions so the remote walks the day instead of
 * leaving the timeline; at the day's first cell `LEFT` is let through to the
 * category column, and `UP` from the first row is let through to the tabs and
 * the search field, so no control is a dead end (GD-06).
 */
@Composable
internal fun GuideGridTv(
    state: LiveState,
    channels: LazyPagingItems<Channel>,
    days: List<EpgDay>,
    activeDay: EpgDay,
    today: LocalDate,
    now: Instant,
    onNow: () -> Unit,
    onSelectDay: (EpgDay) -> Unit,
    onOpenProgramme: (channelId: String, channelName: String?, programme: EpgProgramme, number: Int?) -> Unit,
    onDayVisible: (EpgDay, List<String>) -> Unit,
    onAnchorChanged: (GuideAnchor?) -> Unit,
    onSeeChannels: () -> Unit,
    onRetryGuide: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    // The clock the grid draws with — the cyan line, the progress, "12 min left"
    // (S19-03). It ticks; [now] does not: [now] is the press of Maintenant, and
    // moving it re-places the selection.
    clock: Instant = now,
    categories: List<LiveCategory> = emptyList(),
    selectedCategory: CatalogueFilter = CatalogueFilter.All,
    onSelectCategory: (CatalogueFilter) -> Unit = {},
    onPlayChannel: (channelId: String, name: String?) -> Unit = { _, _ -> },
    // True while a dialog drawn over the grid (the programme sheet) holds the
    // focus; when it goes, the selected cell takes the focus back (S19-05).
    covered: Boolean = false,
) {
    val guideDay = state.guideDay
    val zone = remember { ZoneId.systemDefault() }
    // Where a day opens: now on today, 20:00 on another day (S19-03, the
    // prototype's `resetWindow`) — a guide for tomorrow is read for its evening.
    val entryAt = guideEntryReference(activeDay, now, zone)
    var choosingCategory by remember { mutableStateOf(false) }
    // The open day's pill, where `UP` from the first channel goes (S19-03, as the
    // prototype): left to the native search, it reached the tabs from some cells.
    val openDay = remember { FocusRequester() }
    // Whether the focus is on the bar: a day, Maintenant or a category chosen
    // there re-places the selection, and the focus stays on the pill, as the
    // prototype's `gday` does — the days can be walked with ◀ ▶.
    var barFocused by remember { mutableStateOf(false) }

    // The rows the grid navigates: one per Paging item, with the programmes the
    // day's read has delivered. A placeholder or an unanswered row is null-ish
    // for the algorithm, which steps over it (a skeleton is never a target).
    // The state still holding the previous day is no answer for this one: its
    // programmes, clipped to the new day, placed the entry on the wrong cell
    // once the new day opened at 20:00 (S19-03, seen on the emulator).
    val dayHeld = guideDay.day == null || guideDay.day == activeDay
    val rows: List<GuideRow?> = remember(channels.itemSnapshotList, guideDay, dayHeld) {
        (0 until channels.itemCount).map { index ->
            channels.itemSnapshotList.getOrNull(index)?.let { channel ->
                GuideRow(
                    channelId = channel.id,
                    programmes = guideDay.programmes[channel.id].orEmpty(),
                    answered = dayHeld && guideRowAnswered(
                        channelId = channel.id,
                        status = guideDay.status,
                        answered = guideDay.answered,
                        programmes = guideDay.programmes,
                    ),
                )
            }
        }
    }

    val initialReference = entryAt
    // The cell the view model kept from the last visit, so a return from the
    // player lands where the viewer left instead of at the head of the grid
    // (GD-09). Null on a first entry, or when the remembered day is not this one.
    val remembered = state.guideAnchor
    var selection by remember(activeDay) {
        mutableStateOf(resolveReturnSelection(remembered, rows, activeDay, entryAt))
    }
    val focusRequester = remember { FocusRequester() }

    // The initial-error retry, and whether the viewer took it. The message never
    // takes the focus on arrival (LumoTvStateMessage); but a retry whose read
    // fails again disposes the button that had the focus, and the focus falls
    // back to the rail (BUG-S9-06-03-02). The flag lets the effect below give the
    // focus back to *that* button on the way back, and only then.
    val retryFocusRequester = remember { FocusRequester() }
    var retryTaken by remember { mutableStateOf(false) }

    // The page on display, for the day being shown: one grouped read per page,
    // none for a page already held (S9-03's rule, through [epgPageIds]).
    LaunchedEffect(listState, channels, activeDay) {
        snapshotFlow {
            epgPageIds(
                visible = listState.layoutInfo.visibleItemsInfo.map { it.index },
                itemCount = channels.itemCount,
                idAt = { index -> channels.itemSnapshotList.getOrNull(index)?.id },
            )
        }
            .distinctUntilChanged()
            .collect { ids -> onDayVisible(activeDay, ids) }
    }

    // Arrival, and a page arriving. A selection is placed only when there is
    // none — first composition, a new day, or a page that emptied the row under
    // it — because a page loading in must not yank the viewer back to the head
    // of the grid. The `now` read is the one current at that composition; the
    // effect below handles the deliberate re-entry.
    LaunchedEffect(activeDay, rows) {
        val current = selection
        if (current == null || current.rowIndex !in rows.indices) {
            // A return re-resolves the remembered cell against the refreshed
            // guide; a first entry and a new day still place Maintenant.
            selection = resolveReturnSelection(remembered, rows, activeDay, entryAt)
        }
    }

    // **Maintenant** is the one move that re-enters on purpose: it re-reads the
    // clock and places the selection on the programme that contains it, on the
    // first channel of the filtered result. `now` changes on that press and
    // nowhere else, so keying on it alone never fires on a page append.
    LaunchedEffect(now) {
        selection = entrySelection(rows, activeDay, entryAt)
    }

    // The anchor follows the placement: the first landing and every deliberate
    // move are what a later return restores. The channel id lives on the row the
    // cell sits on, not in the cell, and a null selection (no rows) leaves the
    // previous anchor untouched rather than forgetting it.
    LaunchedEffect(selection, rows) {
        val current = selection ?: return@LaunchedEffect
        val channelId = rows.getOrNull(current.rowIndex)?.channelId ?: return@LaunchedEffect
        onAnchorChanged(current.anchorOn(channelId))
    }

    // The selected cell is the only focusable node, so every move has to put the
    // focus back on it: the cell that had it stops being focusable when the
    // selection moves, and Compose clears the focus rather than guessing where
    // it should go. Scroll to the row first — a row the list has not composed
    // yet has no node to receive the request — then request after the frame that
    // composed it. Without this a D-pad press would land once and then fall on
    // the floor.
    LaunchedEffect(selection) {
        val row = selection?.rowIndex ?: return@LaunchedEffect
        listState.scrollToItem(row)
        withFrameNanos { }
        if (!barFocused) focusRequester.requestFocusAfterRecompose()
    }

    // The sheet closed: the focus it held would otherwise be cleared, land on
    // the rail and open it (seen on the emulator, S19-05).
    var wasCovered by remember { mutableStateOf(covered) }
    LaunchedEffect(covered) {
        val uncovered = wasCovered && !covered
        wasCovered = covered
        if (!uncovered) return@LaunchedEffect
        withFrameNanos { }
        if (!barFocused) focusRequester.requestFocusAfterRecompose()
    }

    fun handleKey(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        val current = selection ?: return false
        return when (event.key) {
            Key.DirectionUp -> {
                val next = moveVertical(rows, current, -1, activeDay)
                if (next == current) {
                    // The first channel: up to the open day, or, without the
                    // bar, wherever the native search goes.
                    runCatching { openDay.requestFocus() }.getOrDefault(false)
                } else {
                    selection = next
                    true
                }
            }

            Key.DirectionDown -> {
                val next = moveVertical(rows, current, +1, activeDay)
                if (next == current) false else {
                    selection = next
                    true
                }
            }

            Key.DirectionLeft -> {
                val next = moveHorizontal(rows, current, -1, activeDay)
                if (next == current) {
                    false // The day's first cell: let LEFT reach the categories.
                } else {
                    selection = next
                    true
                }
            }

            Key.DirectionRight -> {
                selection = moveHorizontal(rows, current, +1, activeDay)
                true
            }

            else -> false
        }
    }

    val guideState = state.guideState()
    val guideAge = guideAgeOf(guideDay.status)

    // A retry is only done when the screen leaves the initial error; when the
    // read fails again the screen comes back to it, and the focus goes back to
    // the button the viewer pressed rather than falling to the rail (GD-10,
    // "focus conservés"). A load in flight keeps the flag, so the second
    // InitialError is the one that is restored; the first arrival never sets it,
    // so the focus is never taken from the rail on entry.
    LaunchedEffect(guideState, retryTaken) {
        if (!retryTaken) return@LaunchedEffect
        when (guideState) {
            GuideState.InitialError -> {
                withFrameNanos { }
                runCatching { retryFocusRequester.requestFocus() }
            }

            // In flight: the button is gone, the flag waits for the outcome.
            GuideState.Loading -> Unit

            // The retry resolved into content, an empty day or data carried over:
            // there is no button left to re-seat, and a later error must not
            // inherit the flag.
            else -> retryTaken = false
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // The day-tab header belongs to a guide there is something to navigate.
        // An initial error is a screen of its own (GD-10): its two rows are what
        // left the message ~105 dp on the 1080p panel, less than the message's own
        // padding, so nothing was drawn (BUG-S9-06-03-01). The message carries both
        // ways out, so the tabs are not needed here.
        if (guideState != GuideState.InitialError) {
            GuideBar(
                days = days,
                activeDay = activeDay,
                today = today,
                onSelectDay = onSelectDay,
                onNow = onNow,
                categoryLabel = categories.firstOrNull { it.filter == selectedCategory }?.label()
                    ?: stringResource(R.string.feature_live_all_channels_category),
                onOpenCategories = { choosingCategory = true },
                openDay = openDay,
                modifier = Modifier.onFocusChanged { barFocused = it.hasFocus },
            )
        }

        if (choosingCategory) {
            GuideCategorySheet(
                entries = categories,
                selected = selectedCategory,
                onSelect = { filter ->
                    choosingCategory = false
                    onSelectCategory(filter)
                },
                onDismiss = { choosingCategory = false },
            )
        }

        // No guide configured: nothing to draw (S7-03). The header above stays,
        // so the exits and the day tabs remain reachable.
        if (guideDay.configured == false) return@Column

        // The guide's age, when it is old or its last import did not finish
        // (GD-11). A fresh or undated guide says nothing — the ordinary case is
        // not a warning.
        guideAge?.let { age ->
            Text(
                text = guideAgeLabel(age),
                style = MaterialTheme.typography.labelLarge,
                color = LumoColors.OnDarkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = LumoTvSpacing.xs),
            )
        }

        // A failed read with **no** data is a screen of its own, never an empty
        // guide (GD-10): the neutral sentence belongs to a guide that answered.
        // Réessayer is the primary action, Voir les chaînes the way out.
        if (guideState == GuideState.InitialError) {
            LumoTvStateMessage(
                title = stringResource(R.string.feature_live_guide_error_title),
                body = stringResource(R.string.feature_live_guide_error_body),
                isError = true,
                actionLabel = stringResource(R.string.feature_live_guide_retry),
                onAction = {
                    retryTaken = true
                    onRetryGuide()
                },
                secondaryActionLabel = stringResource(R.string.feature_live_guide_see_channels),
                onSecondaryAction = onSeeChannels,
                actionFocusRequester = retryFocusRequester,
                // The leftover band under the header, explicitly: the message is
                // centred in what is left rather than measured against the whole
                // column and clipped (BUG-S9-06-03-01).
                modifier = Modifier.weight(1f),
            )
            return@Column
        }

        // A failed read **with** data keeps the grid and the focus sitting on it;
        // only a distinct line says the update failed (GD-10). The retry is an
        // extra focus stop, never a focus owner: the selection keeps the focus.
        if (guideState == GuideState.DataError) {
            LumoTvSourceNotice(
                title = stringResource(R.string.feature_live_guide_stale_title),
                message = stringResource(R.string.feature_live_guide_stale_body),
                isError = true,
                retryLabel = stringResource(R.string.feature_live_guide_retry),
                onRetry = onRetryGuide,
                compact = true,
            )
        }

        // What the selected cell is (`.g-info` of the prototype): the channel, the
        // day, the slot and how it stands against the clock, the summary.
        val selected = selection
        val selectedRow = selected?.let { rows.getOrNull(it.rowIndex) }
        GuideInfo(
            channel = selected?.let { channels.itemSnapshotList.getOrNull(it.rowIndex) },
            block = selectedRow?.let { dayBlocks(it.programmes, activeDay.from, activeDay.to).getOrNull(selected.blockIndex) },
            noGuide = selectedRow?.let { it.answered && it.programmes.isEmpty() } == true,
            clock = clock,
        )

        Box(modifier = Modifier.fillMaxSize().onPreviewKeyEvent(::handleKey)) {
            // The visible window is what fits when a **half-hour** cell stays
            // readable, and the width that matters is the one the hour columns
            // actually get. It is measured on their own Row — not assumed to be
            // the panel minus the name column — so a change to either can never
            // silently widen the window past what is drawn (BUG-S9-05-03-01).
            var hourColumnsWidthDp by remember { mutableStateOf(0) }
            val visible = remember(hourColumnsWidthDp) {
                guideVisibleWindow(hourColumnsWidthDp)
            }
            var window by remember(activeDay, visible) {
                mutableStateOf(
                    // Opened on the half hour before the reference, not on it: the
                    // window then holds the reference without moving (S19-03).
                    guideWindow(
                        previous = GuideWindow(activeDay.from, activeDay.from),
                        reference = guideOpeningStart(initialReference, activeDay),
                        day = activeDay,
                        visible = visible,
                    ),
                )
            }

            // The window follows the reference only when it must.
            LaunchedEffect(selection?.reference, activeDay, visible) {
                val reference = selection?.reference ?: return@LaunchedEffect
                val next = guideWindow(window, reference, activeDay, visible)
                if (next != window) window = next
            }

            Column(modifier = Modifier.fillMaxSize()) {
                HourHeaderRow(
                    day = activeDay,
                    window = window,
                    onHourColumnsWidth = { hourColumnsWidthDp = it },
                )

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = LumoTvSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(GRID_ROW_GAP),
                ) {
                    items(
                        count = channels.itemCount,
                        key = channels.itemKey { it.id },
                    ) { index ->
                        val channel = channels[index]
                        GuideChannelRow(
                            channel = channel,
                            row = rows.getOrNull(index),
                            day = activeDay,
                            window = window,
                            selected = selection?.takeIf { it.rowIndex == index },
                            focusRequester = focusRequester,
                            clock = clock,
                            hourColumnsWidthDp = hourColumnsWidthDp,
                            onOpenProgramme = onOpenProgramme,
                            onPlayChannel = onPlayChannel,
                        )
                    }
                }
            }

            // The cyan line at the hour (S19-03, `.g-now`), over the rows, from
            // the hour labels down; drawn only while the hour is on screen.
            if (clock >= window.from && clock < window.to && hourColumnsWidthDp > 0) {
                val x = GRID_NAME_WIDTH + (hourColumnsWidthDp * window.fraction(clock, window.from)).dp
                Box(
                    modifier = Modifier
                        .padding(start = x - NOW_LINE_WIDTH / 2, top = GRID_HEADER_HEIGHT - 3.dp)
                        .width(NOW_LINE_WIDTH)
                        .fillMaxHeight()
                        .background(LumoColors.Accent),
                )
                Box(
                    modifier = Modifier
                        .padding(start = x - NOW_DOT / 2, top = GRID_HEADER_HEIGHT - NOW_DOT)
                        .size(NOW_DOT)
                        .clip(CircleShape)
                        .background(LumoColors.Accent),
                )
            }
        }
    }
}

/** The one line GD-11 allows about the guide's age, or its incomplete import. */
@Composable
internal fun guideAgeLabel(age: GuideAge): String = when (age) {
    is GuideAge.LastImport -> stringResource(
        R.string.feature_live_guide_age,
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withZone(ZoneId.systemDefault())
            .format(age.at),
    )

    GuideAge.Incomplete -> stringResource(R.string.feature_live_guide_age_incomplete)
}

/**
 * The guide's bar (`.g-bar` of the prototype, S19-03): the days and Maintenant on
 * the left, the category on the right — the same category as the channel list.
 *
 * "Voir les chaînes" left the bar: the Chaînes tab is one `UP` away and says the
 * same. The initial error keeps its own (GD-10), where the tabs are hidden.
 */
@Composable
private fun GuideBar(
    days: List<EpgDay>,
    activeDay: EpgDay,
    today: LocalDate,
    onSelectDay: (EpgDay) -> Unit,
    onNow: () -> Unit,
    categoryLabel: String,
    onOpenCategories: () -> Unit,
    openDay: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = LumoTvSpacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Scrollable so that more days than a narrow panel shows stay reachable.
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(PILL_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            days.forEach { day ->
                GuidePill(
                    label = dayTabLabel(day.date, today),
                    selected = day.date == activeDay.date,
                    onClick = { onSelectDay(day) },
                    modifier = if (day.date == activeDay.date) Modifier.focusRequester(openDay) else Modifier,
                )
            }
            GuidePill(
                label = stringResource(R.string.feature_live_guide_now),
                selected = false,
                strong = true,
                onClick = onNow,
            )
        }
        Spacer(modifier = Modifier.width(LumoTvSpacing.md))
        GuidePill(
            label = stringResource(R.string.feature_live_guide_category_pill, categoryLabel),
            selected = false,
            onClick = onOpenCategories,
        )
    }
}

/**
 * `.pill` of the prototype: the open day in cyan on a cyan tint, Maintenant in
 * full ink, the others muted; the focused one is the light fill (S18-02).
 */
@Composable
private fun GuidePill(
    label: String,
    selected: Boolean,
    strong: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    var focused by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .height(PILL_HEIGHT)
            .onFocusChanged { focused = it.isFocused }
            .lumoTvControlFocus(
                focused,
                shape = LumoTvShapes.pill,
                rest = if (selected) LumoColors.Accent.copy(alpha = 0.12f) else LumoColors.Surface,
                scale = LumoFocus.ControlScale,
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = PILL_PADDING),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
            color = when {
                focused -> LumoTvFocusColors.Content
                selected -> LumoColors.Accent
                strong -> LumoColors.OnDark
                else -> LumoColors.OnDarkMuted
            },
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * The selected cell, spelled out (`.g-info`, S19-03): channel, day, slot,
 * duration and where it stands — on now and what is left, in how long, or aired —
 * then two lines of summary. A fixed height, so the grid does not jump from one
 * cell to the next.
 */
@Composable
private fun GuideInfo(
    channel: Channel?,
    block: GuideBlock?,
    noGuide: Boolean,
    clock: Instant,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(GUIDE_INFO_HEIGHT),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (channel == null || block == null) return@Column
        val programme = block.programme
        val locale = LocalConfiguration.current.locales[0]
        val date = programme?.let {
            remember(it.startsAt, locale) {
                DateTimeFormatter.ofPattern("EEEE d MMMM", locale).format(it.startsAt.atZone(ZoneId.systemDefault()))
            }
        }
        Text(
            text = listOfNotNull(channel.number?.let { "%03d".format(it) }, channel.name, date)
                .joinToString(" · ")
                .uppercase(locale),
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.1.em,
            ),
            color = LumoColors.OnDarkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = when {
                programme != null -> programme.title
                noGuide -> channel.name
                else -> stringResource(R.string.feature_live_guide_empty_slot)
            },
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            color = LumoColors.OnDark,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (programme != null) {
            val status = programmeTimingOf(programme, clock)
            Row(
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${formatTimeOfDay(programme.startsAt)} – ${formatTimeOfDay(programme.endsAt)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
                    color = LumoColors.OnDarkMuted,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = durationLabel(Duration.between(programme.startsAt, programme.endsAt).toMinutes()),
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                    color = LumoColors.OnDarkMuted,
                    maxLines = 1,
                )
                Text(
                    text = when (status) {
                        is ProgrammeTiming.OnNow -> stringResource(R.string.feature_live_guide_on_now_left, durationLabel(status.leftMinutes))
                        is ProgrammeTiming.Upcoming -> stringResource(R.string.feature_live_guide_starts_in, durationLabel(status.inMinutes))
                        ProgrammeTiming.Aired -> stringResource(R.string.feature_live_guide_aired)
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                    color = if (status is ProgrammeTiming.OnNow) LumoColors.Accent else LumoColors.OnDarkMuted,
                    maxLines = 1,
                )
            }
        }
        val summary = when {
            programme != null -> programme.description?.takeIf { it.isNotBlank() }
            noGuide -> stringResource(R.string.feature_live_guide_no_guide_watch)
            else -> null
        }
        summary?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 11.sp, lineHeight = 16.sp),
                color = LumoColors.OnDarkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A length of time as the guide writes it: `45 min`, `2 h`, `1 h 30`. */
@Composable
internal fun durationLabel(minutes: Long): String {
    val (hours, rest) = guideDurationParts(minutes)
    return when {
        hours == 0L -> stringResource(R.string.feature_live_duration_minutes, rest.toInt())
        rest == 0L -> stringResource(R.string.feature_live_duration_hours, hours.toInt())
        else -> stringResource(R.string.feature_live_duration_hours_minutes, hours.toInt(), rest.toInt())
    }
}

/**
 * The hour labels, over the same window and the same fractional columns: one
 * every half hour, each on a thin line (`.g-head`, S19-03).
 */
@Composable
private fun HourHeaderRow(
    day: EpgDay,
    window: GuideWindow,
    onHourColumnsWidth: (Int) -> Unit,
) {
    val marks = remember(day) { hourMarks(day.from, day.to, HEADER_STEP) }
    val density = LocalDensity.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(GRID_HEADER_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(modifier = Modifier.width(GRID_NAME_WIDTH))
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .onSizeChanged { size ->
                    onHourColumnsWidth(with(density) { size.width.toDp() }.value.toInt())
                },
        ) {
            marks.zipWithNext().forEach { (from, to) ->
                val start = maxOf(from, window.from)
                val end = minOf(to, window.to)
                val weight = window.fraction(end, start)
                if (weight > 0f) {
                    Row(
                        modifier = Modifier.weight(weight).fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!from.isBefore(window.from)) {
                            Box(
                                modifier = Modifier
                                    .width(0.5.dp)
                                    .fillMaxHeight()
                                    .background(LumoColors.Outline),
                            )
                            Text(
                                text = formatTimeOfDay(from),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.5.sp,
                                ),
                                color = LumoColors.OnDarkMuted,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * One channel row (`.g-row`, S19-03): logo, number and name on their own tile,
 * then the day clipped to the visible window.
 *
 * A placeholder or an unanswered row draws no cell — **a skeleton is never a
 * target** — and keeps the row's height so the grid does not jump as pages load.
 * A channel that has answered with **no programme at all** for the day has one
 * cell, « Pas de programme annoncé », and `OK` on it watches the channel: there
 * is nothing to open, and the channel itself still plays.
 */
@Composable
private fun GuideChannelRow(
    channel: Channel?,
    row: GuideRow?,
    day: EpgDay,
    window: GuideWindow,
    selected: GuideSelection?,
    focusRequester: FocusRequester,
    clock: Instant,
    hourColumnsWidthDp: Int,
    onOpenProgramme: (channelId: String, channelName: String?, programme: EpgProgramme, number: Int?) -> Unit,
    onPlayChannel: (channelId: String, name: String?) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(GRID_ROW_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .width(GRID_CHANNEL_WIDTH)
                .fillMaxHeight()
                .clip(CHANNEL_SHAPE)
                .background(if (selected != null) LumoColors.SurfaceRaised else LumoColors.Surface)
                .padding(horizontal = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (channel != null) {
                ChannelLogo(channel, size = GRID_LOGO)
                channel.number?.let { number ->
                    Text(
                        text = "%03d".format(number),
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace, fontSize = 9.sp),
                        color = LumoColors.OnDarkMuted,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
                    color = LumoColors.OnDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.width(GRID_CHANNEL_GAP))

        Row(modifier = Modifier.weight(1f).fillMaxHeight()) {
            val answered = channel != null && row?.answered == true
            val noGuide = answered && row.programmes.isEmpty()
            val blocks = if (answered) dayBlocks(row.programmes, day.from, day.to) else emptyList()

            blocks.forEachIndexed { index, block ->
                val start = maxOf(block.startsAt, window.from)
                val end = minOf(block.endsAt, window.to)
                val weight = window.fraction(end, start)
                if (weight > 0f) {
                    GuideCell(
                        block = block,
                        weight = weight,
                        visible = GuideWindow(start, end),
                        cutLeft = block.startsAt.isBefore(window.from),
                        noGuide = noGuide,
                        wide = hourColumnsWidthDp * weight >= CELL_TIME_MIN_WIDTH_DP,
                        clock = clock,
                        selected = selected?.blockIndex == index,
                        focusRequester = focusRequester,
                        onOpen = { programme -> channel?.let { onOpenProgramme(it.id, it.name, programme, it.number) } },
                        onPlay = { channel?.let { onPlayChannel(it.id, it.name) } },
                        modifier = Modifier.fillMaxHeight(),
                    )
                }
            }

            // An unanswered row keeps its space and draws nothing at all.
            if (!answered) Spacer(modifier = Modifier.weight(1f))
        }
    }
}

/**
 * One cell (`.cell`, S19-03): a programme, a gap that may be selected but not
 * played, or the one cell of a channel without a guide, which plays the channel.
 *
 * The programme on now is raised, in medium weight, with its progress along the
 * bottom up to the cyan line; an aired one is muted. A cell the window's left
 * edge cuts keeps its title at that edge — it is drawn from the edge, not from
 * its start — and squares its left corners to say it goes on.
 *
 * Only the selected cell is focusable, so the native focus search can never
 * land on a cell the reference-hour rule did not choose; the caller's key
 * handler drives the selection and this node only carries the focus signature.
 */
@Composable
private fun RowScope.GuideCell(
    block: GuideBlock,
    weight: Float,
    visible: GuideWindow,
    cutLeft: Boolean,
    noGuide: Boolean,
    wide: Boolean,
    clock: Instant,
    selected: Boolean,
    focusRequester: FocusRequester,
    onOpen: (EpgProgramme) -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    // Lit only while it holds the focus: the selection stays put when the focus
    // goes up to the bar, and two lit controls would leave the viewer guessing.
    var focused by remember { mutableStateOf(false) }
    val lit = selected && focused
    val timing = block.programme?.let { programmeTimingOf(it, clock) }
    val onNow = timing is ProgrammeTiming.OnNow
    val shape = if (cutLeft) CELL_SHAPE_CUT else CELL_SHAPE

    Box(
        modifier = Modifier
            .weight(weight)
            .then(modifier)
            .padding(end = GRID_CELL_GAP)
            .onFocusChanged { focused = it.isFocused }
            .lumoTvControlFocus(
                focused = lit,
                shape = shape,
                rest = if (onNow) LumoColors.SurfaceRaised else LumoColors.Surface,
                scale = LumoFocus.RowScale,
            )
            .then(
                when {
                    !selected -> Modifier
                    block.programme != null -> Modifier
                        .focusRequester(focusRequester)
                        .clickable(interactionSource = interactionSource, indication = null) {
                            onOpen(block.programme)
                        }

                    noGuide -> Modifier
                        .focusRequester(focusRequester)
                        .clickable(interactionSource = interactionSource, indication = null, onClick = onPlay)

                    else -> Modifier.focusRequester(focusRequester).focusable()
                },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            if (block.isEmpty) {
                Text(
                    text = stringResource(
                        if (noGuide) R.string.feature_live_guide_no_programme else R.string.feature_live_guide_empty_slot,
                    ),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 10.5.sp, fontStyle = FontStyle.Italic),
                    color = lumoTvOnControl(lit, LumoColors.OnDarkMuted, muted = true),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = block.title.orEmpty(),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 10.5.sp,
                        fontWeight = if (onNow) FontWeight.Medium else FontWeight.Normal,
                    ),
                    color = lumoTvOnControl(
                        lit,
                        if (timing == ProgrammeTiming.Aired) LumoColors.OnDarkMuted else LumoColors.OnDark,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (wide) {
                    Text(
                        text = gridCellTimeLabel(
                            startLabel = formatTimeOfDay(block.startsAt),
                            endLabel = formatTimeOfDay(block.endsAt),
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace, fontSize = 8.sp),
                        color = lumoTvOnControl(lit, LumoColors.OnDarkMuted, muted = true),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        if (onNow) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(visible.fraction(clock, visible.from))
                    .height(2.dp)
                    .background(LumoBrush.Brand),
            )
        }
    }
}

/**
 * The time line of a guide cell, from the two labels a programme has: the
 * **start alone**, never the range.
 *
 * The cell's end is already carried by the next cell, and the full range belongs
 * to the S9-06 detail sheet (`docs/design/0.2.0/direct-guide.md`). Rendering the
 * range here is what made a 12-hour clock's `12:00 PM – 12:30 PM` overflow the
 * ~200 dp content box and lose its tail (#215); the start alone does not depend
 * on the 12 h / 24 h setting at all. Pure and free of Compose so the shape is a
 * plain unit test. `endLabel` is taken on purpose: the decision to drop it is
 * pinned by a test rather than by a missing parameter.
 */
internal fun gridCellTimeLabel(startLabel: String, endLabel: String): String = startLabel

/**
 * A day's pill: Hier, Aujourd'hui, Demain, then the weekday and its date
 * (« Lundi 21 »), as the prototype writes them.
 */
@Composable
private fun dayTabLabel(date: LocalDate, today: LocalDate): String {
    when (date) {
        today.minusDays(1) -> return stringResource(R.string.feature_live_guide_yesterday)
        today -> return stringResource(R.string.feature_live_guide_today)
        today.plusDays(1) -> return stringResource(R.string.feature_live_guide_tomorrow)
    }
    val locale = LocalConfiguration.current.locales[0]
    return remember(date, locale) {
        DateTimeFormatter.ofPattern("EEEE d", locale).format(date)
            .replaceFirstChar { it.titlecase(locale) }
    }
}

/**
 * The visible window's share of `[start, end)`, `0f` for an interval that is not
 * inside it.
 *
 * The one place the grid turns instants into widths: both the hour header and
 * the programme cells call it, so the columns line up without either knowing the
 * other's heights.
 */
private fun GuideWindow.fraction(end: Instant, start: Instant): Float {
    val span = java.time.Duration.between(from, to).toMillis().toFloat()
    if (span <= 0f) return 0f
    val inside = java.time.Duration.between(
        maxOf(start, from),
        minOf(end, to),
    ).toMillis().toFloat()
    return (inside / span).coerceIn(0f, 1f)
}

// ---- constants -------------------------------------------------------------
// The prototype in pixels of a 1080p frame, halved (S18-01, S19-03).

/** The channel tile and the gap after it: where the hours start. */
private val GRID_NAME_WIDTH = GRID_NAME_WIDTH_DP.dp

/** `.g-ch { width: 340px; margin-right: 12px }`. */
private val GRID_CHANNEL_GAP = GRID_CHANNEL_GAP_DP.dp
private val GRID_CHANNEL_WIDTH = (GRID_NAME_WIDTH_DP - GRID_CHANNEL_GAP_DP).dp
private val CHANNEL_SHAPE = RoundedCornerShape(8.dp)
private val GRID_LOGO = 24.dp

/** `.g-head { height: 40px }`. */
private val GRID_HEADER_HEIGHT = 20.dp

/** `.g-row { height: 72px }`, and `.g-rows { gap: 6px }`. */
private val GRID_ROW_HEIGHT = 36.dp
private val GRID_ROW_GAP = 3.dp

/** `.cell`: 14 px corners, 6 px between two cells, 4 px corners where the edge cuts it. */
private val CELL_SHAPE = RoundedCornerShape(7.dp)
private val CELL_SHAPE_CUT = RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp, topEnd = 7.dp, bottomEnd = 7.dp)
private val GRID_CELL_GAP = 3.dp

/** A cell says its start time when it is wider than this (`w > 150` px). */
private const val CELL_TIME_MIN_WIDTH_DP = 75

/** `.g-now`: a 3 px line under a 13 px dot. */
private val NOW_LINE_WIDTH = 1.5.dp
private val NOW_DOT = 6.5.dp

/** `.g-info { height: 196px }`, a little less: the panel has the key hints too. */
private val GUIDE_INFO_HEIGHT = 84.dp

/** `.pill { height: 54px; padding: 0 22px }`, `.g-days { gap: 10px }`. */
private val PILL_HEIGHT = 27.dp
private val PILL_PADDING = 11.dp
private val PILL_GAP = 5.dp

/** The hour labels, every half hour. */
private val HEADER_STEP: Duration = Duration.ofMinutes(30)

/**
 * `focusRequester.requestFocus()` after the frame that moved the selection.
 *
 * The selected cell is the only focusable node; when the selection changes, the
 * old node loses it and the new one is composed on the next frame. Requesting in
 * the same frame would target a node that does not exist yet.
 */
private fun FocusRequester.requestFocusAfterRecompose() {
    runCatching { requestFocus() }
}

