package tv.lumo.android.core.designsystem.tv

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * What `BACK` does at the root of a destination of the television's rail
 * (S18-06), as the prototype has it: from the content it opens the rail on the
 * active entry; from the rail, outside Home, it opens Home; from the rail on
 * Home, it asks whether to quit. The shell provides it; null where there is no
 * rail (signed out, a player), and `BACK` keeps its ordinary meaning there.
 */
val LocalTvTopLevelBack = staticCompositionLocalOf<(() -> Unit)?> { null }

/**
 * Claims `BACK` for the shell's rule ([LocalTvTopLevelBack]) on a destination of
 * the rail. Call it **first** in the destination's composable, before the screen.
 *
 * The order is the point. The back dispatcher asks the most recently added
 * callback first: registered before the screen, this one ranks under every
 * handler the screen adds for itself — a sheet to close, a Settings panel to
 * leave for its menu — and above the navigation host's own, which would pop
 * the destination for Home instead of opening the rail.
 */
@Composable
fun TvTopLevelBackHandler() {
    val onBack = LocalTvTopLevelBack.current ?: return
    BackHandler(onBack = onBack)
}
