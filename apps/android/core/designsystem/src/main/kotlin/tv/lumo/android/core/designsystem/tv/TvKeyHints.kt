package tv.lumo.android.core.designsystem.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import tv.lumo.android.core.designsystem.R
import tv.lumo.android.core.designsystem.theme.LumoColors
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * One key and what it does, for the hint strip at the foot of the TV screen
 * (S18-04, `.hints` in `docs/design/prototypes/tv/tv.css`).
 *
 * @param key what is printed on the key's chip: `OK`, `▲▼`, `Retour`…
 * @param label what pressing it does, here.
 */
@Immutable
data class TvKeyHint(val key: String, val label: String)

/**
 * Which hints the strip shows: those of the element under the remote, or the
 * shell's defaults when that element published none.
 *
 * An element publishes its hints while it holds the focus ([tvKeyHints]) and takes
 * them back when it loses it. The owner check is what keeps that order-proof:
 * however the platform sequences one element's blur and the next one's focus, an
 * element only ever takes back its own hints.
 */
@Stable
class TvKeyHintsState {
    var current: List<TvKeyHint>? by mutableStateOf(null)
        private set
    private var owner: Any? = null

    internal fun show(token: Any, hints: List<TvKeyHint>) {
        owner = token
        current = hints
    }

    internal fun clear(token: Any) {
        if (owner === token) {
            owner = null
            current = null
        }
    }
}

/** The strip's state, provided by the TV shell. `null` outside it: hints are then a no-op. */
val LocalTvKeyHints = staticCompositionLocalOf<TvKeyHintsState?> { null }

/**
 * Publishes [hints] in the strip while this element holds the focus.
 *
 * Put it on the focus target itself (next to its `onFocusChanged`), not on a
 * container: a container that has focus somewhere inside it would speak for
 * children that have hints of their own.
 */
fun Modifier.tvKeyHints(hints: List<TvKeyHint>): Modifier = composed {
    val state = LocalTvKeyHints.current
    if (state == null) {
        Modifier
    } else {
        val token = remember { Any() }
        val current by rememberUpdatedState(hints)
        DisposableEffect(state, token) { onDispose { state.clear(token) } }
        Modifier.onFocusChanged {
            if (it.isFocused) state.show(token, current) else state.clear(token)
        }
    }
}

/** The default hints: what `OK` and `BACK` do almost everywhere. */
@Composable
fun tvDefaultKeyHints(): List<TvKeyHint> = listOf(
    TvKeyHint("OK", stringResource(R.string.lumo_tv_hint_open)),
    TvKeyHint(stringResource(R.string.lumo_tv_key_back), stringResource(R.string.lumo_tv_hint_go_back)),
)

/** `OK` and a label: the most common hint. */
fun tvOkHint(label: String): TvKeyHint = TvKeyHint("OK", label)

/** The remote's Menu key and a label: a card's options (S18-05, decided in S18-00). */
@Composable
fun tvMenuHint(label: String): TvKeyHint = TvKeyHint(stringResource(R.string.lumo_tv_key_menu), label)

/**
 * The remote's Menu key on a card: its options (S18-05, decided in S18-00).
 *
 * Acted on when the key is released, and both edges consumed, so that the
 * platform does not read the same press as its own.
 */
fun Modifier.tvMenuKey(onMenu: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    if (event.key != Key.Menu) return@onPreviewKeyEvent false
    if (event.type == KeyEventType.KeyUp) onMenu()
    true
}

/** A long press on `OK` and a label: the one gesture the screens do not draw. */
@Composable
fun tvHoldOkHint(label: String): TvKeyHint = TvKeyHint(stringResource(R.string.lumo_tv_key_hold_ok), label)

/**
 * The hint strip, bottom right: a dark pill of key chips and what they do.
 *
 * Drawn over the content without taking any focus, by the shell; hidden on the
 * players, where nothing may sit over the picture (US-10).
 */
@Composable
fun LumoTvKeyHints(state: TvKeyHintsState, modifier: Modifier = Modifier) {
    val hints = state.current ?: tvDefaultKeyHints()
    Row(
        modifier = modifier
            .background(HINTS_BACKGROUND, CircleShape)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        hints.forEach { hint ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = hint.key,
                    style = KEY_STYLE,
                    color = LumoColors.OnDark,
                    maxLines = 1,
                    modifier = Modifier
                        .border(0.75.dp, KEY_BORDER, KEY_SHAPE)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
                Text(text = hint.label, style = LABEL_STYLE, color = LumoColors.OnDarkMuted, maxLines = 1)
            }
        }
    }
}

/**
 * The clock, top right of every navigation screen (`.clock` in the prototype):
 * hours and minutes in the device's own format, redrawn on the minute.
 */
@Composable
fun LumoTvClock(modifier: Modifier = Modifier) {
    val formatter = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) }
    val now by produceState(LocalTime.now()) {
        while (true) {
            value = LocalTime.now()
            // Wake on the next minute rather than every second: the clock shows
            // minutes, and a recomposition a second over a whole screen is waste.
            delay((60 - value.second) * 1000L - value.nano / 1_000_000L + 50L)
        }
    }
    Text(
        text = now.format(formatter),
        style = CLOCK_STYLE,
        color = LumoColors.OnDarkMuted,
        modifier = modifier,
    )
}

// The prototype in pixels of a 1080p frame, halved (S18-01): labels 20 px, key
// chips 17 px semibold in a 1.5 px border at 30 % white, 8 px round; the pill is
// ink at 88 %, 10 × 22 px of padding, 28 px between hints; the clock is 26 px mono.
private val HINTS_BACKGROUND = LumoColors.Ink.copy(alpha = 0.88f)
private val KEY_BORDER = Color.White.copy(alpha = 0.3f)
private val KEY_SHAPE = RoundedCornerShape(4.dp)
private val KEY_STYLE = TextStyle(fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.04.em)
private val LABEL_STYLE = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Normal)
private val CLOCK_STYLE = TextStyle(fontSize = 13.sp, fontFamily = FontFamily.Monospace)
