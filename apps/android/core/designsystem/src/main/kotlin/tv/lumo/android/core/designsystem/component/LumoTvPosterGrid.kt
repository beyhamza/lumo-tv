package tv.lumo.android.core.designsystem.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import tv.lumo.android.core.designsystem.R
import tv.lumo.android.core.designsystem.theme.LumoBrush
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.lumoTvFocus
import tv.lumo.android.core.designsystem.tv.lumoTvOnControl

/*
 * The films and series grids of the television (S20-01, prototype `tv/vod.js`
 * `gridScreen`, `tv/vod.css` `.vg-*`). Prototype pixels on 1920 × 1080, halved.
 *
 * Shared by both grids: the two screens are the same screen over two catalogues,
 * and a viewer who learnt one has learnt the other.
 */

/**
 * `.vg-head`: the title, the filter pill and the count, on one line.
 *
 * One pill where the prototype draws two: the contract has no sort (S20-00,
 * US-029), so the second pill would open onto nothing.
 */
@Composable
fun LumoTvGridHeader(
    title: String,
    filterLabel: String,
    countLabel: String?,
    onFilter: () -> Unit,
    modifier: Modifier = Modifier,
    filterFocusRequester: FocusRequester? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(15.dp),
    ) {
        Text(
            text = title,
            style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.44).sp),
            color = LumoColors.OnDark,
            maxLines = 1,
        )
        LumoTvPill(
            label = filterLabel,
            onClick = onFilter,
            focusRequester = filterFocusRequester,
        )
        trailing()
        Spacer(modifier = Modifier.weight(1f))
        countLabel?.let {
            Text(
                text = it,
                style = TextStyle(fontSize = 9.5.sp, fontFamily = FontFamily.Monospace),
                color = MUTED,
                maxLines = 1,
            )
        }
    }
}

/** `.pill` with its `▾`: a filter that opens a panel. */
@Composable
fun LumoTvPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .lumoTvControlFocus(focused, shape = CircleShape, rest = LumoColors.Surface, scale = LumoFocus.ControlScale)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .height(27.dp)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        val color = lumoTvOnControl(focused, LumoColors.OnDarkMuted)
        Text(
            text = label,
            style = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = PILL_MAX_TEXT),
        )
        Text(text = "▾", style = TextStyle(fontSize = 10.5.sp), color = color)
    }
}

/**
 * `.vg-info`: the title and the line of facts of the poster under the focus.
 * The poster does not have to carry them all.
 */
@Composable
fun LumoTvGridInfo(title: String?, meta: String?, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().height(20.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        if (title != null) {
            Text(
                text = title,
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = LumoColors.OnDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (!meta.isNullOrEmpty()) {
            Text(
                text = meta,
                style = TextStyle(fontSize = 11.sp),
                color = LumoColors.OnDarkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * `.vg-grid .card.poster`: 196 × 294 on the canvas.
 *
 * ✓ in the corner for a title of My list, a bar along the bottom for one that is
 * started, « Vu » for a finished film. OK opens; Menu, when given, opens the
 * options. A null [title] is a window Paging has not loaded: drawn at full size,
 * never focusable.
 */
@Composable
fun LumoTvGridPoster(
    posterUrl: String?,
    title: String?,
    inList: Boolean,
    progress: Float?,
    seen: Boolean,
    seenLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onMenu: (() -> Unit)? = null,
    onFocused: () -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    val loaded = title != null
    Box(
        modifier = modifier
            .size(POSTER_WIDTH, POSTER_HEIGHT)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .onKeyEvent { event ->
                val menu = onMenu
                if (menu == null || !loaded || event.key != Key.Menu) return@onKeyEvent false
                if (event.type == KeyEventType.KeyUp) menu()
                true
            }
            .lumoTvFocus(focused)
            .clickable(
                enabled = loaded,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        LumoPoster(
            posterUrl = posterUrl,
            title = title.orEmpty(),
            shape = LumoTvShapes.medium,
            modifier = Modifier.fillMaxSize(),
        ) {
            PosterMarks(inList = inList, progress = progress, seen = seen, seenLabel = seenLabel)
        }
    }
}

@Composable
private fun BoxScope.PosterMarks(inList: Boolean, progress: Float?, seen: Boolean, seenLabel: String) {
    if (inList) {
        // `.in-list`
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(17.dp)
                .background(MARK_BACKGROUND, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "✓",
                style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = LumoColors.Accent,
            )
        }
    }
    if (seen) {
        // `.seen-tag`
        Text(
            text = seenLabel,
            style = TextStyle(fontSize = 8.sp, fontWeight = FontWeight.SemiBold),
            color = LumoColors.OnDarkMuted,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
                .background(SEEN_BACKGROUND, RoundedCornerShape(4.dp))
                .padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
    if (progress != null) {
        // `.bar.mini`
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 6.dp, end = 6.dp, bottom = 6.dp)
                .fillMaxWidth()
                .height(2.5.dp)
                .background(BAR_TRACK, CircleShape),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceIn(MIN_PROGRESS, 1f))
                    .background(LumoBrush.Brand, CircleShape),
            )
        }
    }
}

/**
 * `.panel`: the right-hand panel the grids open for a filter or for a poster's
 * options. The scrim and the panel take the whole screen; ◀ ▶ stay inside.
 */
@Composable
fun LumoTvSidePanel(
    kicker: String?,
    title: String,
    modifier: Modifier = Modifier,
    width: Dp = PANEL_WIDTH,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PANEL_SCRIM)
                .focusProperties { canFocus = false },
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(width)
                .background(PANEL_BACKGROUND)
                .focusGroup()
                .onPreviewKeyEvent { event ->
                    event.type == KeyEventType.KeyDown &&
                        (event.key == Key.DirectionLeft || event.key == Key.DirectionRight)
                }
                .padding(start = 28.dp, end = 24.dp, top = 27.dp, bottom = 27.dp),
        ) {
            if (!kicker.isNullOrBlank()) {
                Text(
                    text = kicker,
                    style = TextStyle(fontSize = 12.sp),
                    color = LumoColors.OnDarkMuted,
                    maxLines = 1,
                )
            }
            Text(
                text = title,
                style = TextStyle(fontSize = 17.5.sp, fontWeight = FontWeight.SemiBold),
                color = LumoColors.OnDark,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp, bottom = 17.dp),
            )
            content()
        }
    }
}

/** `.item`: its cyan icon, its label, and the muted count or note on the right. */
@Composable
fun LumoTvPanelItem(
    icon: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sub: String? = null,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    onFocusChange: (Boolean) -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                focused = it.isFocused
                onFocusChange(it.isFocused)
            }
            .lumoTvControlFocus(focused, shape = ITEM_SHAPE, rest = LumoColors.Surface, scale = LumoFocus.RowScale)
            // Focusable while disabled: an entry that goes busy under the focus
            // must keep it, or the focus falls out of the panel into the rail.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { if (enabled) onClick() }
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .heightIn(min = 38.dp)
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = icon,
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = if (focused) LumoColors.OnAccent else LumoColors.Accent,
            modifier = Modifier.width(17.dp),
        )
        Text(
            text = label,
            style = TextStyle(fontSize = 12.sp),
            color = lumoTvOnControl(focused, LumoColors.OnDark),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        sub?.let {
            Text(
                text = it,
                style = TextStyle(fontSize = 10.sp, fontFamily = FontFamily.Monospace),
                color = lumoTvOnControl(focused, LumoColors.OnDarkMuted, muted = true),
                maxLines = 1,
            )
        }
    }
}

/**
 * Menu on a poster: open its sheet, and add it to My list or take it out
 * (S20-01). The membership is read when the menu opens; until it is known the
 * entry says « Ma liste… » and does nothing.
 */
@Composable
fun LumoTvGridMenu(
    kicker: String,
    openLabel: String,
    onOpen: () -> Unit,
    watchlist: LumoWatchlistButtonState,
    onToggleWatchlist: () -> Unit,
    onRetryWatchlist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val first = remember { FocusRequester() }
    var landed by remember { mutableStateOf(false) }
    LumoTvPanelFocus(first) { landed }
    LumoTvSidePanel(kicker = kicker, title = stringResource(R.string.lumo_tv_grid_menu_title), modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            LumoTvPanelItem(
                icon = "▶",
                label = openLabel,
                onClick = onOpen,
                focusRequester = first,
                onFocusChange = { if (it) landed = true },
            )
            LumoTvPanelItem(
                icon = if (watchlist.inList == true) "−" else "+",
                label = stringResource(
                    when (watchlist.inList) {
                        null -> R.string.lumo_watchlist_checking
                        true -> R.string.lumo_watchlist_remove
                        false -> R.string.lumo_watchlist_add
                    },
                ),
                enabled = watchlist.enabled && watchlist.inList != null,
                onClick = onToggleWatchlist,
            )
            if (watchlist.retryable) {
                LumoTvPanelItem(
                    icon = "↻",
                    label = stringResource(R.string.lumo_watchlist_retry),
                    onClick = onRetryWatchlist,
                )
            }
        }
        watchlist.note?.let { note ->
            Text(
                text = noteText(note),
                style = TextStyle(fontSize = 10.5.sp),
                color = if (note == LumoWatchlistNote.Offline) LumoColors.OnDarkMuted else LumoColors.Error,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

/**
 * `.vg-vp` and `.vg-grid`: seven posters a row, the focused row kept second so
 * that the one before it stays in view above. [item] draws the poster at an
 * index; the caller gives it its focus requester. [footer] spans the last row.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LumoTvPosterGridLayout(
    count: Int,
    key: (Int) -> Any,
    state: LazyGridState,
    modifier: Modifier = Modifier,
    footer: (@Composable () -> Unit)? = null,
    item: @Composable (index: Int) -> Unit,
) {
    val pitch = with(LocalDensity.current) { (GRID_PADDING + POSTER_HEIGHT + LumoTvGridRowGap).toPx() }
    val spec = remember(pitch) { SecondRowSpec(pitch) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(LumoTvGridColumns),
            state = state,
            horizontalArrangement = Arrangement.spacedBy(LumoTvGridColumnGap),
            verticalArrangement = Arrangement.spacedBy(LumoTvGridRowGap),
            contentPadding = PaddingValues(GRID_PADDING),
            modifier = modifier
                .fillMaxSize()
                .padding(start = LumoTvGridContentStart - GRID_PADDING, end = LumoTvGridContentEnd - GRID_PADDING),
        ) {
            items(count = count, key = key) { index -> item(index) }
            footer?.let { item(span = { GridItemSpan(maxLineSpan) }) { it() } }
        }
    }
}

/** The first item of the row before [index]'s: where a return scrolls the grid. */
fun lumoTvGridScrollTarget(index: Int, columns: Int = LumoTvGridColumns): Int =
    (index / columns - 1).coerceAtLeast(0) * columns

/** Scrolls so that the item asking to be seen starts at [targetOffset]. */
@OptIn(ExperimentalFoundationApi::class)
private class SecondRowSpec(private val targetOffset: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        offset - targetOffset
}

/** `--content-x` minus the rail: 232 − 200 px. Where the header and the posters start. */
val LumoTvGridContentStart: Dp = 16.dp

/** `--safe-x`: 96 px. The grid screens draw their own end margin. */
val LumoTvGridContentEnd: Dp = 48.dp

/** `.vg-vp` padding: room for the focus scale. */
private val GRID_PADDING = 12.dp

/**
 * Puts the focus on [target] when a panel opens, and keeps asking until it is
 * really there ([landed]).
 *
 * A first request can succeed and still not land: when the element that had the
 * focus sits outside the content (the rail) or loses it as the panel opens, the
 * shell's `focusRestorer` redirects the request to the last poster. A second
 * request, from inside the content, goes through.
 */
@Composable
fun LumoTvPanelFocus(target: FocusRequester, landed: () -> Boolean) {
    val current by rememberUpdatedState(landed)
    LaunchedEffect(target) {
        repeat(PANEL_FOCUS_TRIES) {
            if (current()) return@LaunchedEffect
            runCatching { target.requestFocus() }
            delay(PANEL_FOCUS_RETRY_MILLIS)
        }
    }
}

/** Width of a grid poster: `196px`. */
val LumoTvGridPosterWidth: Dp = 98.dp

/** Columns of the grid: seven, as the prototype. */
const val LumoTvGridColumns = 7

/** Gaps between posters: `column-gap: 36px; row-gap: 44px`. */
val LumoTvGridColumnGap: Dp = 18.dp
val LumoTvGridRowGap: Dp = 22.dp

private val POSTER_WIDTH = LumoTvGridPosterWidth
private val POSTER_HEIGHT = 147.dp
private val PILL_MAX_TEXT = 180.dp
private val MUTED = Color(0xFF7D7A8C)
private val MARK_BACKGROUND = Color(0xB30D0C12)
private val SEEN_BACKGROUND = Color(0xBF0D0C12)
private val BAR_TRACK = Color(0x2EFFFFFF)
private val PANEL_WIDTH = 320.dp
private val PANEL_BACKGROUND = Color(0xFF16141D)
private val PANEL_SCRIM = Color(0x99050408)
private val ITEM_SHAPE = RoundedCornerShape(10.dp)
private const val DISABLED_ALPHA = 0.45f
internal const val PANEL_FOCUS_TRIES = 20
internal const val PANEL_FOCUS_RETRY_MILLIS = 50L

/** A started title always shows a sliver, as the prototype's `Math.max(4, …)`. */
private const val MIN_PROGRESS = 0.04f
