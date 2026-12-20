package tv.lumo.android.core.designsystem.component

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import tv.lumo.android.core.designsystem.theme.LumoBrush
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoMotion
import tv.lumo.android.core.designsystem.tv.LumoTvFocusColors

/*
 * The full-screen sheet of a film or a series (S20-02), as the prototype draws it
 * (`tv/vod.css`, `.sheet-page`). Prototype pixels ÷ 2.
 */

/**
 * The sheet's background: the source's own poster, cropped over the right two
 * thirds and faded into the ink on the left and at the bottom (`.sp-bg`).
 *
 * The contract has no backdrop image, so this is the poster and nothing else —
 * never a picture of ours (CLAUDE.md, règle 2). No poster, no background: the ink.
 * Blurred where the platform can (API 31+), because a portrait poster stretched
 * over a landscape area shows its pixels; dimmed below that.
 */
@Composable
fun BoxScope.LumoTvSheetBackdrop(posterUrl: String?) {
    if (posterUrl == null) return
    Box(
        modifier = Modifier
            .align(Alignment.CenterEnd)
            .fillMaxHeight()
            .fillMaxWidth(BACKDROP_WIDTH_FRACTION),
    ) {
        AsyncImage(
            model = posterUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier.blur(BACKDROP_BLUR)
                    } else {
                        Modifier.graphicsLayer { alpha = BACKDROP_DIM_ALPHA }
                    },
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to LumoColors.Ink,
                        0.3f to LumoColors.Ink.copy(alpha = 0.75f),
                        0.7f to Color.Transparent,
                    ),
                )
                .background(
                    Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        0.92f to LumoColors.Ink,
                    ),
                ),
        )
    }
}

/**
 * A sheet action, a pill (`.btn`, 32 dp high, 12 sp).
 *
 * [primary] is the one that says what it will do (Watch, Resume at 52:00, Watch
 * again): cyan tinted at rest, cyan when focused. The others are a surface at
 * rest and white when focused. Both grow by 6 %.
 *
 * A busy action stays focusable and ignores presses (S20-01): one that lost its
 * focusability while focused would throw the focus somewhere else.
 */
@Composable
fun LumoTvSheetButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val grown by animateFloatAsState(
        targetValue = if (focused) BUTTON_SCALE else 1f,
        animationSpec = tween(LumoMotion.FastMillis, easing = LumoMotion.Ease),
        label = "lumo-tv-sheet-button",
    )
    val fill = when {
        focused && primary -> LumoColors.Accent
        focused -> LumoTvFocusColors.Fill
        primary -> LumoTvFocusColors.PrimaryRest
        else -> LumoColors.SurfaceRaised
    }
    val ink = when {
        focused -> LumoTvFocusColors.Content
        primary -> LumoColors.Accent
        else -> LumoColors.OnDark
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer {
                scaleX = grown
                scaleY = grown
                alpha = if (enabled) 1f else DISABLED_ALPHA
            }
            .height(BUTTON_HEIGHT)
            .clip(CircleShape)
            .background(fill)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (enabled) onClick()
            }
            .padding(horizontal = BUTTON_PADDING),
    ) {
        Text(text = label, color = ink, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/**
 * The progress line under the synopsis (`.sp-prog`): a 120 dp bar and a text,
 * or the text alone ("Seen").
 */
@Composable
fun LumoTvSheetProgress(text: String, modifier: Modifier = Modifier, fraction: Float? = null) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (fraction != null) {
            Box(
                modifier = Modifier
                    .width(PROGRESS_WIDTH)
                    .height(PROGRESS_HEIGHT)
                    .clip(RoundedCornerShape(PROGRESS_HEIGHT))
                    .background(Color.White.copy(alpha = 0.18f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction.coerceIn(MIN_FRACTION, 1f))
                        .clip(RoundedCornerShape(PROGRESS_HEIGHT))
                        .background(LumoBrush.Brand),
                )
            }
            Spacer(Modifier.width(9.dp))
        }
        Text(text = text, color = LumoColors.OnDarkMuted, fontSize = 11.sp)
    }
}

/** `.sp-bg { inset: 0 0 0 34% }`. */
private const val BACKDROP_WIDTH_FRACTION = 0.66f
private val BACKDROP_BLUR = 24.dp
private const val BACKDROP_DIM_ALPHA = 0.55f

private val BUTTON_HEIGHT = 32.dp
private val BUTTON_PADDING = 15.dp
private const val BUTTON_SCALE = 1.06f
private const val DISABLED_ALPHA = 0.45f

private val PROGRESS_WIDTH = 120.dp
private val PROGRESS_HEIGHT = 3.dp
private const val MIN_FRACTION = 0.04f
