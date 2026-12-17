package tv.lumo.android.core.designsystem.tv

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import tv.lumo.android.core.designsystem.theme.LUMO_TV_OVERSCAN_FRACTION
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.theme.LumoMotion
import tv.lumo.android.core.designsystem.theme.LumoTvShapes

/**
 * The focus of a **card** — a poster, a channel tile, a landscape "continue"
 * card: the prototype's `.card.is-focus`. The card grows to [LumoFocus.Scale]
 * and a cyan outline is drawn [LumoFocus.BorderOffset] outside it; its picture
 * does not change colour, because a poster is the content and a white fill over
 * it would hide the very thing being chosen.
 *
 * Everything else that takes the focus — a button, a chip, a tab, a rail entry,
 * a list row — uses [lumoTvControlFocus] instead (S18-02). The two together are
 * the whole focus language of the television; no screen draws a third.
 *
 * The outline sits [LumoFocus.BorderOffset] outside the content, as the charter's
 * `outlineOffset` says: a border drawn flush against a card's edge reads as part
 * of the card, one drawn a few pixels out reads as a cursor around it.
 */
@Composable
fun Modifier.lumoTvFocus(
    focused: Boolean,
    shape: Shape = LumoTvShapes.medium,
): Modifier {
    val scale by animateFloatAsState(
        targetValue = if (focused) LumoFocus.Scale else 1f,
        animationSpec = tween(LumoMotion.FastMillis, easing = LumoMotion.Ease),
        label = "lumo-tv-focus-scale",
    )
    val outline by animateColorAsState(
        targetValue = if (focused) LumoColors.Accent else LumoColors.Accent.copy(alpha = 0f),
        animationSpec = tween(LumoMotion.FastMillis, easing = LumoMotion.Ease),
        label = "lumo-tv-focus-outline",
    )

    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .border(width = LumoFocus.BorderWidth, color = outline, shape = shape)
        .padding(LumoFocus.BorderOffset)
}

/**
 * The focus of a **control** — the prototype's `.btn.is-focus`, `.chip.is-focus`,
 * `.rail-item.is-focus`, `.st-row.is-focus`: the control fills with the light
 * text colour ([LumoTvFocusColors.Fill]), its ink turns dark
 * ([LumoTvFocusColors.Content], the caller's part, through [lumoTvOnControl]),
 * and it grows slightly.
 *
 * This replaces both the cyan outline and the cyan fill earlier screens used on
 * controls. A light block on a dark screen is the strongest contrast the palette
 * has, it reads the same on a washed-out panel and for a colour-blind viewer, and
 * it leaves cyan for what the charter gives it: selection ("this is open") and
 * the card outline.
 *
 * The modifier clips to [shape] and draws the background itself — at rest
 * [rest], focused [focusedFill] — so the caller must not draw one after it.
 * [scale] depends on the width of the control: [LumoFocus.ControlScale] for a
 * button or a chip, [LumoFocus.RowScale] for a list row, [LumoFocus.WideRowScale]
 * for a row that spans the screen. A wide row scaled like a button would push
 * its ends past the overscan margin.
 */
@Composable
fun Modifier.lumoTvControlFocus(
    focused: Boolean,
    shape: Shape = LumoTvShapes.pill,
    rest: Color = LumoColors.Surface,
    focusedFill: Color = LumoTvFocusColors.Fill,
    scale: Float = LumoFocus.ControlScale,
): Modifier {
    val grown by animateFloatAsState(
        targetValue = if (focused) scale else 1f,
        animationSpec = tween(LumoMotion.FastMillis, easing = LumoMotion.Ease),
        label = "lumo-tv-control-scale",
    )
    val fill by animateColorAsState(
        targetValue = if (focused) focusedFill else rest,
        animationSpec = tween(LumoMotion.FastMillis, easing = LumoMotion.Ease),
        label = "lumo-tv-control-fill",
    )

    return this
        .graphicsLayer {
            scaleX = grown
            scaleY = grown
        }
        .clip(shape)
        .background(fill)
}

/**
 * The ink of a control's text: [rest] at rest, [LumoTvFocusColors.Content] or,
 * for secondary text, [LumoTvFocusColors.ContentMuted] when focused.
 */
fun lumoTvOnControl(focused: Boolean, rest: Color, muted: Boolean = false): Color = when {
    !focused -> rest
    muted -> LumoTvFocusColors.ContentMuted
    else -> LumoTvFocusColors.Content
}

/** The colours of [lumoTvControlFocus], from the prototype's `.is-focus` rules. */
object LumoTvFocusColors {
    /** `--text` as a background: `#F2F0F7`. */
    val Fill: Color = LumoColors.OnDark

    /** `--on-accent`: the dark ink on a light or cyan fill. */
    val Content: Color = LumoColors.OnAccent

    /** `rgba(13, 12, 18, .7)`: secondary text (a count, a time) on a focused control. */
    val ContentMuted: Color = LumoColors.OnAccent.copy(alpha = 0.7f)

    /** `.btn.primary` at rest: the accent at 16 %, with accent ink. */
    val PrimaryRest: Color = LumoColors.Accent.copy(alpha = 0.16f)

    /** `.btn.primary.is-focus`: the one place a control fills with the accent. */
    val PrimaryFill: Color = LumoColors.Accent

    /** `.st-row.danger.is-focus`: a destructive row fills with the error colour. */
    val DangerFill: Color = LumoColors.Error
}

@Composable
fun Modifier.tvOverscan(): Modifier = tvOverscanEdges(
    start = true,
    top = true,
    end = true,
    bottom = true,
)

/**
 * Overscan on the chosen edges only.
 *
 * A screen applies it on its outer edges, and a rail or a panel on the edges
 * that touch the bezel — never on the edge facing another element, where the
 * margin would be wasted width.
 */
@Composable
fun Modifier.tvOverscanEdges(
    start: Boolean = false,
    top: Boolean = false,
    end: Boolean = false,
    bottom: Boolean = false,
): Modifier {
    val configuration = LocalConfiguration.current
    val horizontal = (configuration.screenWidthDp * LUMO_TV_OVERSCAN_FRACTION).dp
    val vertical = (configuration.screenHeightDp * LUMO_TV_OVERSCAN_FRACTION).dp

    return padding(
        start = if (start) horizontal else 0.dp,
        top = if (top) vertical else 0.dp,
        end = if (end) horizontal else 0.dp,
        bottom = if (bottom) vertical else 0.dp,
    )
}
