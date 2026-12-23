package tv.lumo.android.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.Text as TvText
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoShapes
import tv.lumo.android.core.designsystem.theme.LumoSpacing
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing

/**
 * What a source is doing, drawn **over** the content and never instead of it.
 *
 * <h2>Why it is here</h2>
 *
 * It was private to the home screen, the only one that kept its content on
 * display while a source refreshed. Since lot C4 the channel, film and series
 * grids do too (US-024): four screens in four features that may not import each
 * other, drawing one thing. So the drawing moved down here, and the *meaning* —
 * which state, which sentence — stayed in `core:data` (`SourceNotice`), which
 * this module does not know. Hence plain strings: a design system that imported
 * the contract's enums to colour a card would be the dependency pointing the
 * wrong way.
 *
 * <h2>Compact on purpose</h2>
 *
 * It sits above a grid somebody came to browse. A title, the real step or the
 * reason, one quieter line, and at most one action — the screen where a source is
 * looked after.
 *
 * @param hint the quieter line: that playback waits for the end of a refresh,
 * or that the catalogue on screen may be out of date.
 * @param actionLabel null draws no button. The caller decides; on the phone a
 * failure always has one.
 * @param retryLabel a second control, drawn first: the one that asks the server
 * again. Only an outage has one (US-024, "Indisponibilité et hors ligne") —
 * "try again" beside "change source", the two ways on the story names.
 */
@Composable
fun LumoSourceNotice(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    isError: Boolean = false,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    retryLabel: String? = null,
    onRetry: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(LumoShapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(LumoSpacing.md)
            // Polite: a step that moves is read out when the reader is idle, and
            // never interrupts the channel name somebody is listening to.
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(LumoSpacing.xs),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        hint?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (retryLabel != null || actionLabel != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(LumoSpacing.sm)) {
                // Retrying is the answer the notice expects, so it is the filled
                // one; where a source is looked after is the quieter way out.
                if (retryLabel != null) {
                    Button(onClick = onRetry) { Text(retryLabel) }
                }
                if (actionLabel != null) {
                    OutlinedButton(onClick = onAction) { Text(actionLabel) }
                }
            }
        }
    }
}

/**
 * The same notice on a television.
 *
 * **Without an action it is text and not a focus stop**: there is nothing to
 * press, and a stop with nothing behind it is a dead end on the way `UP`. With
 * one it has exactly one control, to the right of the text so that the notice
 * costs a row of height and not two (docs/design/tv-focus-map.md, Home). An
 * outage has two, side by side on that same line — *try again*, then *change
 * source* — and `LEFT`/`RIGHT` walk between them.
 *
 * Since S21-04 it is the prototype's `.banner`: a round mark that says at a glance
 * what kind of news it is — cyan and turning while something runs, neutral for an
 * outage (the prototype's amber is not in the charter), red for a failure — then title and message as one run of text.
 *
 * @param compact the form for a **grid's header line**. A television grid has
 * the height of two rows of cards after overscan, and a card-sized notice above
 * it would push the second row off the panel — a row nobody sees is a row nobody
 * focuses. Compact drops the card and the padding, and says title, then message
 * and hint on one line, in the label size the header already uses.
 *
 * `runIn` sets title and message as one run of text, for a compact notice on a
 * line of its own: the full message in two or three lines next to its buttons,
 * where stacked lines would take the height of the grid below.
 */
@Composable
fun LumoTvSourceNotice(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    isError: Boolean = false,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    compact: Boolean = false,
    retryLabel: String? = null,
    onRetry: () -> Unit = {},
    runIn: Boolean = false,
) {
    Row(
        modifier = if (compact) {
            modifier
        } else {
            modifier
                .fillMaxWidth()
                .clip(LumoTvShapes.medium)
                .background(LumoColors.SurfaceRaised)
                .padding(horizontal = LumoTvSpacing.md, vertical = LumoTvSpacing.sm + LumoTvSpacing.xxs)
        },
        horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NoticeMark(
            color = when {
                isError -> LumoColors.Error
                retryLabel != null -> LumoColors.OnDark
                else -> LumoColors.Accent
            },
            running = !isError && retryLabel == null,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.xs),
        ) {
            if (runIn || !compact) {
                // Title and message as one run of text: a notice on a line of its
                // own under a header, where two stacked lines plus a third for the
                // message would take the height of the grid below
                // (BUG-R020-03-04). Still the title's colour, so it reads first.
                TvText(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                color = if (isError) LumoColors.Error else LumoColors.OnDark,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        ) {
                            append(title)
                        }
                        append("  ")
                        append(listOfNotNull(message, hint).joinToString(separator = " "))
                    },
                    // The body face, not the header's label: the label's tracking
                    // is what pushed the end of the message past three lines.
                    style = TvMaterialTheme.typography.bodyMedium,
                    color = LumoColors.OnDarkMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                TvText(
                    text = title,
                    style = TvMaterialTheme.typography.labelLarge,
                    color = if (isError) LumoColors.Error else LumoColors.OnDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TvText(
                    text = listOfNotNull(message, hint).joinToString(separator = " "),
                    style = TvMaterialTheme.typography.labelLarge,
                    color = LumoColors.OnDarkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (retryLabel != null) {
            LumoTvButton(text = retryLabel, onClick = onRetry, primary = true)
        }
        if (actionLabel != null) {
            LumoTvButton(text = actionLabel, onClick = onAction)
        }
    }
}

/** `.banner .ico`: the colour says the kind, and never alone — the title names it. */
@Composable
private fun NoticeMark(color: Color, running: Boolean) {
    if (running) {
        LumoTvSpinner(size = 14.dp)
        return
    }
    Box(
        modifier = Modifier
            .size(18.dp)
            .background(color.copy(alpha = 0.2f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        TvText(text = "!", style = TvMaterialTheme.typography.titleSmall, color = color)
    }
}
