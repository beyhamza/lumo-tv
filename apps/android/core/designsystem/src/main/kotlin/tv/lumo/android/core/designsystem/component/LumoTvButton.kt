package tv.lumo.android.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.tv.material3.Text
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing
import tv.lumo.android.core.designsystem.theme.LumoTypeScale
import tv.lumo.android.core.designsystem.tv.LumoTvFocusColors
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus

/**
 * A pill button for the television, as the canvas draws every control that is
 * pressed with OK: `Réessayer`, `Chaîne suivante`, `Pause`, `Sous-titres`.
 *
 * One look for every state the D-pad can put it in, and no other:
 *
 * - at rest, a plain pill with light ink, or, when [primary], a pill tinted with
 *   the accent and accent ink — the primary is the answer the screen expects;
 * - focused, the control focus (`lumoTvControlFocus`): the light fill with dark
 *   ink, slightly larger; the primary fills with the accent instead, the one
 *   cyan fill the prototype allows (`.btn.primary.is-focus`).
 *
 * `clickable` alone: it makes the pill focusable and binds the centre key. A
 * second `focusable()` would put two targets on one button (AGENTS.md §6).
 */
@Composable
fun LumoTvButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    focusRequester: FocusRequester? = null,
    enabled: Boolean = true,
) {
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    Text(
        text = text,
        style = LumoTypeScale.tv.label,
        color = when {
            !enabled -> LumoColors.OnDarkMuted
            focused -> LumoTvFocusColors.Content
            primary -> LumoColors.Accent
            else -> LumoColors.OnDark
        },
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .lumoTvControlFocus(
                focused,
                shape = LumoTvShapes.pill,
                rest = if (primary) LumoTvFocusColors.PrimaryRest else LumoColors.Surface,
                focusedFill = if (primary) LumoTvFocusColors.PrimaryFill else LumoTvFocusColors.Fill,
                scale = LumoFocus.ControlScale,
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = LumoTvSpacing.lg, vertical = LumoTvSpacing.sm + LumoTvSpacing.xs),
    )
}
