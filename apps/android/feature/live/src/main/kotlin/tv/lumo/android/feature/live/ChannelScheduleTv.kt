package tv.lumo.android.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import kotlinx.coroutines.delay
import tv.lumo.android.core.data.model.EpgProgramme
import tv.lumo.android.core.designsystem.format.formatTimeOfDay
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.lumoTvOnControl

/**
 * « Programme de la chaîne » on the television (S19-05, prototype `.panel.wide`).
 *
 * A side panel on the right, over the Direct or the player: the channel's number
 * and name, then one row per programme — its start, its title, « En cours » on
 * the one on now, the aired ones muted. The focus arrives on the programme on
 * now ([scheduleArrivalIndex]); [onPick] receives the row pressed, and the
 * caller decides: the programme on now watches the channel, any other opens
 * its sheet.
 *
 * While [covered] (the sheet drawn over it) the panel leaves the focus alone;
 * when the sheet closes it takes it back on the row it was on. The panel keeps
 * its own clock, read every half minute, so a row becomes « En cours » on time.
 */
@Composable
internal fun ChannelScheduleTv(
    schedule: ChannelSchedule,
    covered: Boolean,
    onPick: (EpgProgramme, ProgrammeMoment) -> Unit,
    modifier: Modifier = Modifier,
) {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(SCHEDULE_CLOCK_MILLIS)
            now = Instant.now()
        }
    }
    val rows = remember(schedule.programmes, now) { schedule.programmes?.let { scheduleRows(it, now) } }
    // Read once, on the first answer: the focus must not jump when a row turns
    // « En cours » under the viewer.
    val arrival = remember(schedule.channelId, rows != null) { rows?.let { scheduleArrivalIndex(it, now) } }
    var focusedIndex by remember(schedule.channelId) { mutableIntStateOf(-1) }
    val requesters = remember(schedule.channelId, rows?.size) { List(rows?.size ?: 0) { FocusRequester() } }
    val panelRequester = remember { FocusRequester() }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = ((arrival ?: 0) - 2).coerceAtLeast(0))

    // Seat the focus: on the row last held, else the arrival row, else the
    // panel itself, so a loading or empty schedule still holds the keys.
    LaunchedEffect(schedule.channelId, covered, rows?.size) {
        if (covered) return@LaunchedEffect
        val target = focusedIndex.takeIf { it in requesters.indices } ?: arrival
        repeat(SCHEDULE_FOCUS_TRIES) {
            val requester = target?.let(requesters::getOrNull) ?: panelRequester
            if (runCatching { requester.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
            delay(SCHEDULE_FOCUS_RETRY_MILLIS)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SCHEDULE_SCRIM)
                .focusProperties { canFocus = false },
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(SCHEDULE_WIDTH)
                .background(SCHEDULE_BACKGROUND)
                .focusGroup()
                // ◀ ▶ have nowhere to go: the panel is modal. ▲ ▼ move in the list.
                .onPreviewKeyEvent { event ->
                    event.type == KeyEventType.KeyDown &&
                        (event.key == Key.DirectionLeft || event.key == Key.DirectionRight)
                }
                .padding(start = 28.dp, end = 24.dp, top = 27.dp, bottom = 27.dp),
        ) {
            val kicker = listOfNotNull(
                schedule.channelNumber?.let { "%03d".format(it) },
                schedule.channelName?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (kicker.isNotEmpty()) {
                Text(
                    text = kicker,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = LumoColors.OnDarkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = stringResource(R.string.feature_live_tv_schedule_title),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.5.sp, fontWeight = FontWeight.SemiBold),
                color = LumoColors.OnDark,
                modifier = Modifier.padding(top = 3.dp, bottom = 17.dp),
            )
            when {
                rows == null -> ScheduleMessage(stringResource(R.string.feature_live_tv_schedule_loading), panelRequester)
                rows.isEmpty() -> ScheduleMessage(stringResource(R.string.feature_live_tv_schedule_empty), panelRequester)
                else -> LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    itemsIndexed(rows, key = { _, p -> p.id }) { index, programme ->
                        ScheduleRow(
                            programme = programme,
                            moment = momentOf(programme, now),
                            focusRequester = requesters[index],
                            onFocused = { focusedIndex = index },
                            onClick = { onPick(programme, momentOf(programme, Instant.now())) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleMessage(text: String, focusRequester: FocusRequester) {
    // Focusable, so a loading or empty schedule still holds the remote's keys.
    Text(
        text = text,
        modifier = Modifier.focusRequester(focusRequester).focusable(),
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
        color = LumoColors.OnDarkMuted,
    )
}

/** `.sched-item`: start, title, « En cours » on now; an aired one at 55 %. */
@Composable
private fun ScheduleRow(
    programme: EpgProgramme,
    moment: ProgrammeMoment,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (moment == ProgrammeMoment.Past && !focused) PAST_ALPHA else 1f)
            .focusRequester(focusRequester)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .lumoTvControlFocus(focused, shape = ROW_SHAPE, rest = LumoColors.Surface, scale = LumoFocus.RowScale)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .heightIn(min = 38.dp)
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = formatTimeOfDay(programme.startsAt),
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
            color = lumoTvOnControl(focused, LumoColors.OnDarkMuted, muted = true),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(52.dp),
        )
        Text(
            text = programme.title,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 12.sp),
            color = lumoTvOnControl(focused, LumoColors.OnDark),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (moment == ProgrammeMoment.Current) {
            Text(
                text = stringResource(R.string.feature_live_tv_schedule_now),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.5.sp),
                color = if (focused) LumoColors.OnAccent else LumoColors.Accent,
                maxLines = 1,
            )
        }
    }
}

/** `.panel.wide`: 780 px on the canvas. */
private val SCHEDULE_WIDTH = 390.dp

/** `.panel` background `#16141d`. */
private val SCHEDULE_BACKGROUND = Color(0xFF16141D)

/** `.layer-scrim`. */
private val SCHEDULE_SCRIM = Color(0x99050408)

/** `.item`: 20 px corners. */
private val ROW_SHAPE = RoundedCornerShape(10.dp)

/** `.sched-item.past { opacity: .55 }`. */
private const val PAST_ALPHA = 0.55f

private const val SCHEDULE_CLOCK_MILLIS = 30_000L
private const val SCHEDULE_FOCUS_TRIES = 20
private const val SCHEDULE_FOCUS_RETRY_MILLIS = 50L
