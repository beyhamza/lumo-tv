package tv.lumo.android.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import tv.lumo.android.core.designsystem.component.LumoTvButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.Text as TvText
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.delay
import tv.lumo.android.core.data.model.EpgProgramme
import tv.lumo.android.core.designsystem.format.formatTimeOfDay
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoShapes
import tv.lumo.android.core.designsystem.theme.LumoSpacing
import tv.lumo.android.core.designsystem.theme.LumoTvShapes

/**
 * The programme detail sheet (US-16, S9-06-01, GD-07/08).
 *
 * <h2>What it is, and where it opens</h2>
 *
 * Selecting a programme **in the Guide** opens a compact sheet without leaving
 * the guide (`docs/design/0.2.0/direct-guide.md`, "Fiche de programme"): a dialog
 * in the middle of the television since S19-05 ([ProgrammeSheetTv]), a panel from
 * the bottom on the phone. The Chaînes
 * view keeps its immediate playback — only the Guide goes through information
 * first. The sheet is the [ProgrammeSheet] value [LiveState.programmeSheet]
 * holds, so Back and the source switch close it with no separate state.
 *
 * <h2>Three moments, and the action that follows</h2>
 *
 * A programme is [ProgrammeMoment.Current] from its start **inclusive** to its
 * end **exclusive** — the same half-open rule the grid uses. Only a current
 * programme offers "Regarder en direct"; a future or past one is information
 * only. Two acceptances are pinned here rather than left to a thumb:
 *
 * - **GD-07** — when the end is reached while the sheet is open, the action is
 *   removed and a focus that was on it joins **Fermer**; the sheet stays open on
 *   the same programme, whose title never changes underneath the viewer.
 * - **GD-08** — a future programme that becomes current gains the action without
 *   taking the focus, and the moment is read **again** when the action is
 *   pressed ([watchAllowed]), so a sheet left open past the end cannot play.
 *
 * The television no longer follows GD-07/08 since S19-05: its action is the
 * channel's direct and never leaves the sheet (see [ProgrammeSheetTv]). The phone
 * keeps both rules.
 *
 * Everything below [ProgrammeSheet] as a value is a function of instants, so the
 * two rules are plain unit tests ([ProgrammeSheetTest]).
 */

/** Which of the three moments a programme is in at an instant (GD-07/08). */
enum class ProgrammeMoment {

    /** Not started yet. Information only. */
    Future,

    /** Between its start (inclusive) and its end (exclusive). */
    Current,

    /** Over. Information only: the direct never replays (guide-interactions.md). */
    Past,
}

/**
 * The moment of [programme] at [now].
 *
 * Start inclusive, end exclusive: at 21:00 exactly a `20:00–21:00` programme is
 * over, and the `21:00–` one is current. Instants only, never local hours.
 */
fun momentOf(programme: EpgProgramme, now: Instant): ProgrammeMoment = when {
    now.isBefore(programme.startsAt) -> ProgrammeMoment.Future
    now.isBefore(programme.endsAt) -> ProgrammeMoment.Current
    else -> ProgrammeMoment.Past
}

/** The action "Regarder en direct" is offered for a current programme and no other. */
fun watchAvailable(moment: ProgrammeMoment): Boolean = moment == ProgrammeMoment.Current

/**
 * GD-08: whether the watch action may run when it is pressed.
 *
 * The moment is read **again** at that instant, from the real clock, so a sheet
 * left open across the programme's end refuses the action even if the panel has
 * not recomposed yet.
 */
fun watchAllowed(programme: EpgProgramme, now: Instant): Boolean =
    watchAvailable(momentOf(programme, now))

/**
 * GD-08: where the television's focus arrives when the sheet opens.
 *
 * The action when the programme is current, Fermer otherwise — and the moment
 * is read on the caller's clock, never a fresh [Instant.now] (review D3). When
 * the programme is [ProgrammeMoment.Future] the sheet is information only, so
 * the focus starts on Fermer and *stays* there when the programme becomes
 * current: it gains the action without taking the focus.
 */
fun sheetArrivalFocus(programme: EpgProgramme, now: Instant): ProgrammeSheetFocus =
    if (watchAvailable(momentOf(programme, now))) {
        ProgrammeSheetFocus.Watch
    } else {
        ProgrammeSheetFocus.Close
    }

/** Where the television's focus sits inside the sheet. */
enum class ProgrammeSheetFocus { Watch, Close }

/**
 * GD-07: where the focus goes when the moment changes.
 *
 * A focus on the action that has just disappeared moves to **Fermer**; any other
 * place stays where it is, and the sheet is never closed for the viewer.
 */
fun sheetFocusAfter(
    moment: ProgrammeMoment,
    focused: ProgrammeSheetFocus,
): ProgrammeSheetFocus =
    if (focused == ProgrammeSheetFocus.Watch && !watchAvailable(moment)) {
        ProgrammeSheetFocus.Close
    } else {
        focused
    }

/** The programme whose sheet is open, and the channel it is being shown on. */
data class ProgrammeSheet(
    val channelId: String,
    val channelName: String?,
    val programme: EpgProgramme,
    /** The provider's number, for the sheet's kicker (S19-05). */
    val channelNumber: Int? = null,
)

/** The programme's full range, both labels printed in the device's zone. */
@Composable
internal fun programmeTimeRange(programme: EpgProgramme): String =
    "${formatTimeOfDay(programme.startsAt)} – ${formatTimeOfDay(programme.endsAt)}"

/**
 * The television's sheet (S19-05, prototype `live.js`, `programmeSheet`).
 *
 * A dialog in the middle of the screen, over the guide, the schedule or the
 * player: the channel's number and name, the title, the day and the slot, the
 * description — and, for a programme that is not on now, **what Lumo cannot
 * do**, said rather than hidden: no reminder and no recording before it starts,
 * no catch-up once it has aired.
 *
 * <h2>The action is always there</h2>
 *
 * The prototype offers « Regarder » for the programme on now and « Regarder
 * <chaîne> maintenant » for any other: the direct of the channel, never the
 * programme itself. So the action never leaves the sheet; at the programme's
 * start or end only its label changes, and the focus stays where it is — the
 * GD-07 move to Fermer belonged to an action that disappeared. The phone keeps
 * the S9-06 rules ([ProgrammeSheetMobile]).
 *
 * [offerWatch] is false in the player, which is already on the channel.
 *
 * The focus is a prisoner of the dialog (BUG-S9-06-01-01): ◀ ▶ move between the
 * two buttons, ▲ ▼ are swallowed, and a focus cleared from under the dialog is
 * taken back.
 */
@Composable
internal fun ProgrammeSheetTv(
    sheet: ProgrammeSheet,
    now: Instant,
    onClose: () -> Unit,
    onWatch: (ProgrammeSheet) -> Unit,
    onTimePassed: () -> Unit,
    modifier: Modifier = Modifier,
    offerWatch: Boolean = true,
) {
    val moment = momentOf(sheet.programme, now)
    val watchRequester = remember { FocusRequester() }
    val closeRequester = remember { FocusRequester() }
    var focused by remember(sheet.programme.id, offerWatch) {
        mutableStateOf(if (offerWatch) ProgrammeSheetFocus.Watch else ProgrammeSheetFocus.Close)
    }
    var focusInside by remember(sheet.programme.id) { mutableStateOf(false) }

    SheetTick(sheet.programme, now, onTimePassed)

    // Arrival on the action, as the prototype seats it (its first control).
    LaunchedEffect(sheet.programme.id, offerWatch) {
        withFrameNanos { }
        runCatching { requesterFor(focused, watchRequester, closeRequester).requestFocus() }
    }
    // The trap: a focus cleared from under the open dialog is taken back.
    LaunchedEffect(focusInside) {
        if (focusInside) return@LaunchedEffect
        withFrameNanos { }
        runCatching { requesterFor(focused, watchRequester, closeRequester).requestFocus() }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SHEET_SCRIM)
                .focusProperties { canFocus = false }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .width(SHEET_WIDTH)
                .clip(SHEET_SHAPE)
                .background(SHEET_BACKGROUND)
                .onFocusChanged { focusInside = it.hasFocus }
                .focusGroup()
                .onPreviewKeyEvent { event -> sheetKey(event, offerWatch, watchRequester, closeRequester) }
                .padding(horizontal = 30.dp, vertical = 28.dp),
        ) {
            val kicker = listOfNotNull(
                sheet.channelNumber?.let { "%03d".format(it) },
                sheet.channelName?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (kicker.isNotEmpty()) {
                TvText(
                    text = kicker,
                    style = TvMaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = LumoColors.OnDarkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TvText(
                text = sheet.programme.title,
                style = TvMaterialTheme.typography.titleLarge.copy(fontSize = 17.5.sp, fontWeight = FontWeight.SemiBold),
                color = LumoColors.OnDark,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp, bottom = 7.dp),
            )
            TvText(
                text = "${sheetDayLabel(sheet.programme.startsAt)} · ${programmeTimeRange(sheet.programme)}",
                style = TvMaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                color = LumoColors.OnDarkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 9.dp),
            )
            sheet.programme.description?.takeIf { it.isNotBlank() }?.let { description ->
                TvText(
                    text = description,
                    style = TvMaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = LumoColors.OnDarkMuted,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }
            sheetNote(sheet.programme, moment, now)?.let { note ->
                TvText(
                    text = note,
                    style = TvMaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                    color = LumoColors.OnDark,
                    modifier = Modifier
                        .padding(bottom = 18.dp)
                        .fillMaxWidth()
                        .clip(LumoTvShapes.medium)
                        .background(LumoColors.Surface)
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                )
            }
            Row(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (offerWatch) {
                    LumoTvButton(
                        text = watchLabel(sheet, moment),
                        primary = true,
                        focusRequester = watchRequester,
                        onClick = { onWatch(sheet) },
                        modifier = Modifier.onFocusChanged { if (it.isFocused) focused = ProgrammeSheetFocus.Watch },
                    )
                }
                LumoTvButton(
                    text = stringResource(R.string.feature_live_programme_close),
                    focusRequester = closeRequester,
                    onClick = onClose,
                    modifier = Modifier.onFocusChanged { if (it.isFocused) focused = ProgrammeSheetFocus.Close },
                )
            }
        }
    }
}

/** « Regarder » on now, « Regarder <chaîne> maintenant » otherwise (prototype). */
@Composable
private fun watchLabel(sheet: ProgrammeSheet, moment: ProgrammeMoment): String {
    val name = sheet.channelName?.takeIf { it.isNotBlank() }
    return when {
        moment == ProgrammeMoment.Current || name == null -> stringResource(R.string.feature_live_tv_sheet_watch)
        else -> stringResource(R.string.feature_live_tv_sheet_watch_channel, name)
    }
}

/** What Lumo cannot do for this programme, or null for the one on now. */
@Composable
private fun sheetNote(programme: EpgProgramme, moment: ProgrammeMoment, now: Instant): String? = when (moment) {
    ProgrammeMoment.Future -> stringResource(
        R.string.feature_live_tv_sheet_future,
        durationLabel(minutesUntilStart(programme, now)),
    )
    ProgrammeMoment.Past -> stringResource(R.string.feature_live_tv_sheet_past)
    ProgrammeMoment.Current -> null
}

/** The day of the programme, « lundi 21 », in the device's zone and language. */
@Composable
private fun sheetDayLabel(startsAt: Instant): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(startsAt, locale) {
        DateTimeFormatter.ofPattern("EEEE d", locale).format(startsAt.atZone(ZoneId.systemDefault()))
    }
}

/**
 * The phone's bottom panel (S9-06-01).
 *
 * On a phone the selection happens inside the channel's day
 * (`direct-guide.md`), and Back closes this panel before it climbs the Guide.
 */
@Composable
internal fun ProgrammeSheetMobile(
    sheet: ProgrammeSheet,
    now: Instant,
    onClose: () -> Unit,
    onWatch: (ProgrammeSheet) -> Unit,
    onTimePassed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val moment = momentOf(sheet.programme, now)

    SheetEndTick(sheet.programme, now, onTimePassed)

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(LumoShapes.medium)
                .background(MaterialTheme.colorScheme.surface)
                .padding(LumoSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(LumoSpacing.md),
        ) {
            sheet.channelName?.takeIf { it.isNotBlank() }?.let { channel ->
                Text(
                    text = channel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = sheet.programme.title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = programmeTimeRange(sheet.programme),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            sheet.programme.description?.takeIf { it.isNotBlank() }?.let { description ->
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (watchAvailable(moment)) {
                Text(
                    text = stringResource(R.string.feature_live_programme_watch),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .clip(LumoShapes.medium)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable { onWatch(sheet) }
                        .padding(horizontal = LumoSpacing.md, vertical = LumoSpacing.sm),
                )
            }
            Text(
                text = stringResource(R.string.feature_live_programme_close),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(LumoShapes.medium)
                    .clickable(onClick = onClose)
                    .padding(horizontal = LumoSpacing.md, vertical = LumoSpacing.sm),
            )
        }
    }
}

/**
 * "Le temps qui passe" (S9-06-01): wake exactly when [programme] ends, so the
 * sheet re-reads its moment without polling.
 *
 * Keyed on `now` too: once the caller has advanced its clock past the end, the
 * remaining delay is negative and the effect completes instead of rescheduling.
 */
@Composable
private fun SheetEndTick(programme: EpgProgramme, now: Instant, onTimePassed: () -> Unit) {
    LaunchedEffect(programme.id, programme.endsAt, now) {
        val remaining = Duration.between(now, programme.endsAt).toMillis()
        if (remaining > 0) {
            delay(remaining + SHEET_TICK_GRACE_MILLIS)
            onTimePassed()
        }
    }
}

/**
 * "Le temps qui passe" on the television (S19-05): wake when the label or the
 * note must change — every minute before the start (« Commence dans 12 min »),
 * at the start, at the end — so the sheet re-reads its moment without polling.
 */
@Composable
private fun SheetTick(programme: EpgProgramme, now: Instant, onTimePassed: () -> Unit) {
    LaunchedEffect(programme.id, programme.startsAt, programme.endsAt, now) {
        val next = when (momentOf(programme, now)) {
            ProgrammeMoment.Future -> minOf(programme.startsAt, now.plusSeconds(60))
            ProgrammeMoment.Current -> programme.endsAt
            ProgrammeMoment.Past -> return@LaunchedEffect
        }
        val remaining = Duration.between(now, next).toMillis()
        delay(remaining.coerceAtLeast(0) + SHEET_TICK_GRACE_MILLIS)
        onTimePassed()
    }
}

/**
 * The remote inside the dialog: ◀ reaches the action, ▶ reaches Fermer, and the
 * vertical keys are swallowed so the focus never escapes to what is drawn
 * behind. Back is left through on purpose — the screen closes the sheet on it.
 */
private fun sheetKey(
    event: KeyEvent,
    offerWatch: Boolean,
    watchRequester: FocusRequester,
    closeRequester: FocusRequester,
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    return when (event.key) {
        Key.DirectionLeft -> {
            if (offerWatch) runCatching { watchRequester.requestFocus() }
            true
        }

        Key.DirectionRight -> {
            runCatching { closeRequester.requestFocus() }
            true
        }

        Key.DirectionUp, Key.DirectionDown -> true

        else -> false
    }
}

/** The requester of the dialog entry the focus is on. */
private fun requesterFor(
    target: ProgrammeSheetFocus,
    watch: FocusRequester,
    close: FocusRequester,
): FocusRequester = if (target == ProgrammeSheetFocus.Watch) watch else close

/** `.dialog.sheet`: 1040 px on the canvas. */
private val SHEET_WIDTH = 520.dp

/** `--r-lg`: 30 px. */
private val SHEET_SHAPE = RoundedCornerShape(15.dp)

/** `.dialog` background `#1a1822`. */
private val SHEET_BACKGROUND = Color(0xFF1A1822)

/** `.layer-scrim`: `rgba(5, 4, 8, .6)`. */
private val SHEET_SCRIM = Color(0x99050408)

/** A short grace so "the end" is unambiguously past when the clock is re-read. */
private const val SHEET_TICK_GRACE_MILLIS = 50L
