package tv.lumo.android.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.lumoTvOnControl

/**
 * The guide's category chooser (S19-03), opened by the category pill of its bar:
 * the prototype's `gcat` dialog. The entries are the channel list's, in its order
 * ([liveCategoriesOf]), and choosing one changes the **same** filter — the Guide
 * and the Chaînes view never disagree on what is shown.
 *
 * A dialog window, so the focus cannot leave it for the grid underneath and
 * `BACK` closes it without changing anything. `UP` and `DOWN` walk the entries
 * and stop at the ends; the open one takes the focus on arrival.
 */
@Composable
internal fun GuideCategorySheet(
    entries: List<LiveCategory>,
    selected: CatalogueFilter,
    onSelect: (CatalogueFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    val open = remember { FocusRequester() }
    val target = entries.firstOrNull { it.filter == selected } ?: entries.firstOrNull()

    LaunchedEffect(target?.key) {
        if (target == null) return@LaunchedEffect
        withFrameNanos { }
        runCatching { open.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .width(SHEET_WIDTH)
                .clip(LumoTvShapes.large)
                .background(SHEET_BACKGROUND)
                .padding(horizontal = 30.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Text(
                text = stringResource(R.string.feature_live_guide_category_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 17.5.sp, fontWeight = FontWeight.SemiBold),
                color = LumoColors.OnDark,
            )
            Column(
                modifier = Modifier
                    .heightIn(max = SHEET_LIST_MAX_HEIGHT)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                entries.forEach { entry ->
                    CategoryItem(
                        label = entry.label(),
                        count = entry.count,
                        checked = entry.filter == selected,
                        onClick = { onSelect(entry.filter) },
                        modifier = if (entry.key == target?.key) Modifier.focusRequester(open) else Modifier,
                    )
                }
            }
        }
    }
}

/** `.item` of the prototype: a tick for the open one, the name, the count. */
@Composable
private fun CategoryItem(
    label: String,
    count: Int?,
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .onFocusChanged { focused = it.isFocused }
            .lumoTvControlFocus(focused, shape = ITEM_SHAPE, rest = LumoColors.Surface, scale = LumoFocus.RowScale)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (checked) "✓" else "",
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = lumoTvOnControl(focused, LumoColors.Accent),
            modifier = Modifier.width(17.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 12.sp),
            color = lumoTvOnControl(focused, LumoColors.OnDark),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        count?.let {
            Text(
                text = it.toString(),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace, fontSize = 10.5.sp),
                color = lumoTvOnControl(focused, LumoColors.OnDarkMuted, muted = true),
            )
        }
    }
}

// The prototype's `.dialog` and `.item`, in pixels of a 1080p frame, halved.
private val SHEET_WIDTH = 430.dp
private val SHEET_LIST_MAX_HEIGHT = 330.dp
private val SHEET_BACKGROUND = Color(0xFF1A1822)
private val ITEM_SHAPE = RoundedCornerShape(10.dp)
