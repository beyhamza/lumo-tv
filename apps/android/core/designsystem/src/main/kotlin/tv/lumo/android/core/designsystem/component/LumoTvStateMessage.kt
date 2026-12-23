package tv.lumo.android.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import tv.lumo.android.core.designsystem.R
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing

/**
 * [LumoStateMessage] for a television, as the prototype draws its messages
 * (S21-04, `.act` in `parcours/parcours.css`): a large title on the content's left
 * edge, the fact of the moment, a sentence, the actions, and on the right a QR code
 * when the way on is on a phone.
 *
 * The button is what makes this a screen and not a poster: a content area with
 * no focus target leaves the rail as the only place the remote can be, and `RIGHT`
 * from it as a key that does nothing (docs/design/tv-focus-map.md, rule 1). It
 * takes the focus on arrival only when the screen says so ([takesFocus]): elsewhere
 * the viewer came from the rail and is still there; `RIGHT` finds it. Two buttons sit on one line, the primary first:
 * `RIGHT` from the rail lands on it, `RIGHT` again reaches the second.
 *
 * A caller that must **give the focus back** after the viewer acted — a retry that
 * falls back into the same error — passes the requesters of the two actions.
 *
 * @param busy something is running and will end by itself: a spinner before the
 *   [detail], or before the body when there is none.
 * @param link a page to open on a phone, drawn as a QR code with its address.
 * @param takesFocus the primary action takes the focus on arrival: nothing else on
 *   the screen answers a key.
 * @param actionFocusRequester the primary action's node, when a caller needs to
 *   restore the focus there after an action that came back to this screen.
 * @param secondaryActionFocusRequester the same, for the quieter second way on.
 */
@Composable
fun LumoTvStateMessage(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    isError: Boolean = false,
    busy: Boolean = false,
    link: LumoTvStateLink? = null,
    takesFocus: Boolean = false,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    secondaryActionLabel: String? = null,
    onSecondaryAction: () -> Unit = {},
    actionFocusRequester: FocusRequester? = null,
    secondaryActionFocusRequester: FocusRequester? = null,
) {
    val ownFocus = remember { FocusRequester() }
    val primaryFocus = actionFocusRequester ?: ownFocus
    var landed by remember { mutableStateOf(false) }
    if (takesFocus && actionLabel != null) LumoTvPanelFocus(primaryFocus) { landed }

    // Scrollable rather than squashed: a Column measured against a bounded height
    // shrinks its own children when the copy does not fit (the two actions
    // collapsed to 18 px on the 1080p error screen, BUG-S9-06-03-01). The Box hands
    // the content its intrinsic height up to the height available, and lets it
    // scroll past that rather than compress.
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = LumoTvGridContentStart, end = LumoTvSpacing.lg)
                .padding(vertical = LumoTvSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(LINK_GUTTER),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                // Weighted, so the QR code is measured first.
                modifier = Modifier
                    .weight(1f, fill = false)
                    .widthIn(max = TEXT_WIDTH),
                verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.displayMedium,
                    color = LumoColors.OnDark,
                )
                detail?.let {
                    Busy(busy) {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isError) LumoColors.Error else LumoColors.Accent,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
                Busy(busy && detail == null) {
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = LumoColors.OnDarkMuted,
                    )
                }
                if (actionLabel != null || secondaryActionLabel != null) {
                    Row(
                        // Room for the focus: a scrolling parent clips to its bounds.
                        modifier = Modifier
                            .padding(start = LumoTvSpacing.xs, top = LumoTvSpacing.sm)
                            // The open rail is drawn over the first button, so `RIGHT`
                            // from it would skip to the second: enter by the primary.
                            .focusProperties {
                                onEnter = {
                                    if (requestedFocusDirection == FocusDirection.Right && actionLabel != null) {
                                        primaryFocus.requestFocus()
                                    }
                                }
                            }
                            .focusGroup(),
                        horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
                    ) {
                        if (actionLabel != null) {
                            LumoTvButton(
                                text = actionLabel,
                                onClick = onAction,
                                primary = true,
                                focusRequester = primaryFocus,
                                modifier = Modifier.onFocusChanged { if (it.isFocused) landed = true },
                            )
                        }
                        if (secondaryActionLabel != null) {
                            LumoTvButton(
                                text = secondaryActionLabel,
                                onClick = onSecondaryAction,
                                focusRequester = secondaryActionFocusRequester,
                            )
                        }
                    }
                }
            }
            link?.let { LumoTvLinkCode(it) }
        }
    }
}

/** A page for a phone. [label] is the address as somebody would type it. */
data class LumoTvStateLink(val url: String, val caption: String, val label: String? = null)

/** `.act-right`: the QR code, what scanning it does, and the address for a phone that will not scan. */
@Composable
fun LumoTvLinkCode(link: LumoTvStateLink, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.width(LINK_WIDTH),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
    ) {
        LumoTvQrCode(content = link.url, size = QR_SIZE)
        Text(
            text = link.caption,
            style = MaterialTheme.typography.bodySmall,
            color = LumoColors.OnDarkMuted,
            textAlign = TextAlign.Center,
        )
        link.label?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = LumoColors.Accent,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Where a source is added, on the website: provided by the shell, which knows the
 * site's address, to screens in features that do not. Null draws no QR code.
 */
val LocalLumoTvSourcesPage = staticCompositionLocalOf<String?> { null }

/**
 * An account with no source yet, the same on every screen that needs one
 * (S21-04). A television never types a source (docs/architecture.md §5): it shows
 * where one is added, and the one thing it can do is look again.
 */
@Composable
fun LumoTvNoSourceMessage(
    onCheckAgain: () -> Unit,
    modifier: Modifier = Modifier,
    takesFocus: Boolean = false,
) {
    LumoTvStateMessage(
        title = stringResource(R.string.lumo_tv_no_source_title),
        body = stringResource(R.string.lumo_tv_no_source_body),
        modifier = modifier,
        link = LocalLumoTvSourcesPage.current?.let { url ->
            LumoTvStateLink(
                url = url,
                caption = stringResource(R.string.lumo_tv_no_source_scan),
                label = url.substringAfter("://"),
            )
        },
        actionLabel = stringResource(R.string.lumo_tv_no_source_check),
        onAction = onCheckAgain,
        takesFocus = takesFocus,
    )
}

/** `.spin`: a ring with a cyan quarter, one turn in 900 ms. */
@Composable
fun LumoTvSpinner(modifier: Modifier = Modifier, size: Dp = 15.dp) {
    val turn by rememberInfiniteTransition(label = "spinner").animateFloat(
        initialValue = 0f,
        targetValue = FULL_TURN,
        animationSpec = infiniteRepeatable(tween(SPIN_MILLIS, easing = LinearEasing), RepeatMode.Restart),
        label = "turn",
    )
    Canvas(modifier = modifier.size(size).graphicsLayer { rotationZ = turn }) {
        val width = this.size.minDimension * RING_SHARE
        val inset = width / 2
        val arc = Size(this.size.width - width, this.size.height - width)
        val origin = Offset(inset, inset)
        drawArc(LumoColors.OnDark.copy(alpha = 0.15f), 0f, FULL_TURN, false, origin, arc, style = Stroke(width))
        drawArc(LumoColors.Accent, -135f, 90f, false, origin, arc, style = Stroke(width, cap = StrokeCap.Round))
    }
}

@Composable
private fun Busy(busy: Boolean, content: @Composable () -> Unit) {
    if (!busy) return content()
    Row(
        horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.sm + LumoTvSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LumoTvSpinner()
        content()
    }
}

/** `.act-p { max-width: 980px }`, halved like every figure here. */
private val TEXT_WIDTH = 490.dp

/** `.act-right { width: 380px }` and its 340 px code. */
private val LINK_WIDTH = 190.dp
private val QR_SIZE = 170.dp

/** `.act { gap: 120px }`. */
private val LINK_GUTTER = 60.dp

private const val SPIN_MILLIS = 900
private const val FULL_TURN = 360f

/** `.spin { width: 56px; border: 5px }`. */
private const val RING_SHARE = 0.1f
