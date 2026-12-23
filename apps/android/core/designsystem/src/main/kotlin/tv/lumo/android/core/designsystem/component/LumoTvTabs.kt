package tv.lumo.android.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import tv.lumo.android.core.designsystem.R
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.lumoTvOnControl
import tv.lumo.android.core.designsystem.tv.tvKeyHints
import tv.lumo.android.core.designsystem.tv.tvOkHint

/** One tab: its label, and the count beside it when one is known. */
@Immutable
data class LumoTvTab(val label: String, val count: Int? = null)

/**
 * `.lib-tabs`: the tabs at the head of a television screen (S21-02).
 *
 * `OK` opens a tab; moving along the row changes nothing on screen. Whatever the
 * card the remote comes up from, the row is entered on the **open** tab
 * ([selectedFocus]), not on the one that happens to be above.
 */
@Composable
fun LumoTvTabRow(
    tabs: List<LumoTvTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    selectedFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .focusProperties { onEnter = { selectedFocus.requestFocus() } }
            .focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tabs.forEachIndexed { index, tab ->
            Tab(
                tab = tab,
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                modifier = if (index == selectedIndex) Modifier.focusRequester(selectedFocus) else Modifier,
            )
        }
    }
}

@Composable
private fun Tab(tab: LumoTvTab, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .tvKeyHints(listOf(tvOkHint(stringResource(R.string.lumo_tv_hint_show))))
            .lumoTvControlFocus(
                focused,
                shape = LumoTvShapes.pill,
                rest = if (selected) LumoColors.SurfaceRaised else Color.Transparent,
                scale = LumoFocus.ControlScale,
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .semantics { this.selected = selected }
            .height(30.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = tab.label,
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = lumoTvOnControl(focused, if (selected) LumoColors.OnDark else LumoColors.OnDarkMuted),
            maxLines = 1,
        )
        tab.count?.let {
            Text(
                text = it.toString(),
                style = TextStyle(fontSize = 9.sp, fontFamily = FontFamily.Monospace),
                color = lumoTvOnControl(focused, LumoColors.OnDarkMuted, muted = true),
                maxLines = 1,
            )
        }
    }
}
