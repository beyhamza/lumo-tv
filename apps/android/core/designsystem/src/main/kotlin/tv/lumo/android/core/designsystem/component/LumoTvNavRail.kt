package tv.lumo.android.core.designsystem.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import tv.lumo.android.core.common.navigation.LumoDestination
import tv.lumo.android.core.designsystem.R
import tv.lumo.android.core.designsystem.theme.LumoBrush
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoMotion
import tv.lumo.android.core.designsystem.theme.LumoTypeScale
import tv.lumo.android.core.designsystem.tv.LumoTvFocusColors
import tv.lumo.android.core.designsystem.tv.TvKeyHint
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.tvKeyHints
import tv.lumo.android.core.designsystem.tv.tvOkHint
import tv.lumo.android.core.designsystem.tv.tvOverscanEdges

/**
 * The television's side rail (docs/architecture.md §3), collapsible as the
 * prototype draws it (S18-03, `docs/design/prototypes/tv/tv.css`, `.rail`).
 *
 * **At rest** it is a strip of icons, [LumoTvRailCollapsedWidth] wide, over the
 * left edge of the screen; the content starts after it and is never covered.
 * **While the remote is in it** it opens over the content, the labels fade in,
 * and [onExpandedChange] lets the shell dim what is underneath so the eye follows
 * the focus. The rail is drawn *over* the content rather than beside it, so
 * opening it moves nothing: a screen that reflowed each time the remote went left
 * would lose the card somebody was coming back to.
 *
 * Three properties matter more than how it looks:
 *
 * - **Every entry is reachable with the D-pad.** One column: `UP`/`DOWN` walk it,
 *   `RIGHT` leaves for the content. `UP`/`DOWN` never change the screen; `OK`
 *   does. Nothing is reachable only by a pointer (US-10).
 * - **Focus and selection are drawn differently.** Focus is the light fill and
 *   dark ink of every TV control (S18-02); the open destination is cyan ink and
 *   the brand bar on its left edge. A rail that drew both alike would look as if
 *   it moved when the user is only browsing it.
 * - **`LEFT` from the content comes back to the open entry**, not to whichever
 *   one is level with the card the remote left (BUG-S11-06-07).
 *
 * The rail carries overscan on its outer edges, where a television crops.
 *
 * @param destinations the entries at the head of the rail, in order.
 * @param icon the icon of a destination. A function rather than a field of
 * [LumoDestination]: features describe a destination, the shell decides how it
 * is drawn.
 * @param footDestinations the entries pinned to its foot, above [footer]:
 * Settings, in the prototype.
 * @param focus lets the shell move the focus into the rail, on an entry of its
 * choice: `BACK` from the content opens the rail on the active entry (S18-06).
 * @param footer what the shell pins to the very foot of the rail — the source
 * switcher (US-018). It is told whether the rail is open, so it can show its
 * text only then. It stays in the rail's single column: `DOWN` from the last
 * entry reaches it, `RIGHT` leaves for the content.
 */
@Composable
fun LumoTvNavRail(
    destinations: List<LumoDestination>,
    selectedRoute: String?,
    onSelect: (LumoDestination) -> Unit,
    icon: (LumoDestination) -> ImageVector,
    modifier: Modifier = Modifier,
    footDestinations: List<LumoDestination> = emptyList(),
    onExpandedChange: (Boolean) -> Unit = {},
    focus: LumoTvRailFocus? = null,
    footer: @Composable ColumnScope.(expanded: Boolean) -> Unit = {},
) {
    val all = destinations + footDestinations
    val selectedIndex = all.indexOfFirst { it.route == selectedRoute }
    val requesters = remember(all) { all.map { FocusRequester() } }
    SideEffect {
        focus?.onFocus = { route ->
            val index = all.indexOfFirst { it.route == route }
            val target = requesters.getOrNull(index) ?: requesters.getOrNull(selectedIndex)
            target != null && runCatching { target.requestFocus() }.getOrDefault(false)
        }
    }
    var expanded by remember { mutableStateOf(false) }

    val width by animateDpAsState(
        if (expanded) RAIL_EXPANDED_WIDTH else LumoTvRailCollapsedWidth,
        tween(LumoMotion.BaseMillis, easing = LumoMotion.Ease),
        label = "railWidth",
    )
    val entryWidth by animateDpAsState(
        if (expanded) ENTRY_EXPANDED_WIDTH else ENTRY_HEIGHT,
        tween(LumoMotion.BaseMillis, easing = LumoMotion.Ease),
        label = "railEntryWidth",
    )
    val textAlpha by animateFloatAsState(
        if (expanded) 1f else 0f,
        tween(LumoMotion.BaseMillis, easing = LumoMotion.Ease),
        label = "railTextAlpha",
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(width)
            // Ink behind the icons, fading out at the rail's edge: the content
            // shows through the fade instead of stopping at a hard line.
            .background(
                Brush.horizontalGradient(
                    0f to LumoColors.Ink.copy(alpha = 0.99f),
                    0.76f to LumoColors.Ink.copy(alpha = 0.97f),
                    1f to LumoColors.Ink.copy(alpha = 0f),
                ),
            )
            .tvOverscanEdges(start = true, top = true, bottom = true)
            .onFocusChanged {
                if (it.hasFocus != expanded) {
                    expanded = it.hasFocus
                    onExpandedChange(it.hasFocus)
                }
            }
            // `LEFT` from the content comes back to the entry that is open, not
            // to whichever one happens to be level with the card the remote left
            // (BUG-S11-06-07): re-entering a zone lands on its current entry
            // (docs/design/tv-focus-map.md). With no entry open — a detail
            // screen — the geometric search applies.
            .focusProperties {
                onEnter = {
                    val target = requesters.getOrNull(selectedIndex)
                    if (requestedFocusDirection == FocusDirection.Left && target != null) {
                        target.requestFocus()
                    }
                }
            }
            .focusGroup(),
        verticalArrangement = Arrangement.spacedBy(RAIL_GAP),
    ) {
        RailLogo(textAlpha = textAlpha)

        all.forEachIndexed { index, destination ->
            if (index == destinations.size) Spacer(modifier = Modifier.weight(1f))
            LumoTvNavRailItem(
                destination = destination,
                icon = icon(destination),
                selected = index == selectedIndex,
                focusRequester = requesters[index],
                width = entryWidth,
                textAlpha = textAlpha,
                onSelect = { onSelect(destination) },
            )
        }
        if (footDestinations.isEmpty()) Spacer(modifier = Modifier.weight(1f))

        Column(modifier = Modifier.width(entryWidth)) {
            footer(expanded)
        }
    }
}

/**
 * The shell's way to put the focus on an entry of [LumoTvNavRail] (S18-06).
 *
 * A handle rather than a requester per entry: the rail owns its requesters, and
 * the shell only ever needs "this entry, or the open one".
 */
@Stable
class LumoTvRailFocus {
    internal var onFocus: (route: String?) -> Boolean = { false }

    /**
     * Focuses the entry of [route], or the open entry when [route] has none.
     * False when the rail is not on screen to take it.
     */
    fun focusEntry(route: String?): Boolean = onFocus(route)
}

/**
 * The mark at the head of the rail, and the name beside it while the rail is
 * open. Not a target: the remote has nothing to do there.
 */
@Composable
private fun RailLogo(textAlpha: Float) {
    Row(
        modifier = Modifier
            .height(ENTRY_HEIGHT)
            .clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(LOGO_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(ENTRY_HEIGHT)
                .clip(ENTRY_SHAPE)
                .background(LumoBrush.Brand),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "L",
                style = LumoTypeScale.tv.title.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                color = LumoColors.OnAccent,
            )
        }
        Text(
            text = "Lumo",
            style = LumoTypeScale.tv.title.copy(fontWeight = FontWeight.SemiBold),
            color = LumoColors.OnDark,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.alpha(textAlpha),
        )
    }
    Spacer(modifier = Modifier.height(LOGO_BOTTOM_GAP))
}

@Composable
private fun LumoTvNavRailItem(
    destination: LumoDestination,
    icon: ImageVector,
    selected: Boolean,
    focusRequester: FocusRequester,
    width: Dp,
    textAlpha: Float,
    onSelect: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val hints = listOf(
        TvKeyHint("▲▼", stringResource(R.string.lumo_tv_hint_choose)),
        tvOkHint(stringResource(R.string.lumo_tv_hint_open)),
        TvKeyHint("▶", stringResource(R.string.lumo_tv_hint_to_content)),
    )

    // Focus is the light fill and dark ink; selection is cyan ink and the brand
    // bar. Never a cyan fill: the charter keeps the accent out of backgrounds.
    val ink = when {
        focused -> LumoTvFocusColors.Content
        selected -> LumoColors.Accent
        else -> LumoColors.OnDarkMuted
    }
    val bar: Brush? = when {
        !selected -> null
        focused -> SolidColor(LumoTvFocusColors.Content)
        else -> LumoBrush.BrandVertical
    }

    Row(
        modifier = Modifier
            .width(width)
            .height(ENTRY_HEIGHT)
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused }
            .tvKeyHints(hints)
            .lumoTvControlFocus(
                focused,
                shape = ENTRY_SHAPE,
                rest = Color.Transparent,
                scale = RAIL_FOCUS_SCALE,
            )
            .drawBehind {
                if (bar != null) {
                    val inset = size.height * BAR_INSET_FRACTION
                    drawRoundRect(
                        brush = bar,
                        topLeft = Offset(0f, inset),
                        size = Size(BAR_WIDTH.toPx(), size.height - 2 * inset),
                        cornerRadius = CornerRadius(BAR_WIDTH.toPx()),
                    )
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onSelect,
            )
            .padding(horizontal = ENTRY_PADDING),
        horizontalArrangement = Arrangement.spacedBy(ICON_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(ICON_SIZE),
        )
        // The label stays in the tree while the rail is shut — only its alpha
        // changes — so a screen reader names every entry, open or not.
        Text(
            text = stringResource(destination.titleRes),
            style = LumoTypeScale.tv.body.copy(fontWeight = FontWeight.Medium),
            color = ink,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier.alpha(textAlpha),
        )
    }
}

/**
 * The rail's width at rest, and so where the content starts (`LumoTvApp`). The
 * open rail is drawn over the content and moves nothing.
 */
val LumoTvRailCollapsedWidth = 100.dp

// The prototype's rail in pixels of a 1080p frame, halved (S18-01): 200 px shut,
// 520 px open; an entry is 64 px tall and 340 px wide open, 20 px round, 17 px of
// padding, its icon 30 px and 22 px from the label; 8 px between entries and
// 36 px under the logo; the active bar is 4 px wide and stops 18 px short of each
// end of its entry.
private val RAIL_EXPANDED_WIDTH = 260.dp
private val ENTRY_HEIGHT = 32.dp
private val ENTRY_EXPANDED_WIDTH = 170.dp
private val ENTRY_SHAPE = RoundedCornerShape(10.dp)
private val ENTRY_PADDING = 8.5.dp
private val ICON_SIZE = 15.dp
private val ICON_GAP = 11.dp
private val LOGO_GAP = 7.dp
private val RAIL_GAP = 4.dp
private val LOGO_BOTTOM_GAP = 10.dp
private val BAR_WIDTH = 2.dp
private const val BAR_INSET_FRACTION = 18f / 64f

/** `.rail-item.is-focus` in the prototype: a little less than a button's. */
private const val RAIL_FOCUS_SCALE = 1.04f
