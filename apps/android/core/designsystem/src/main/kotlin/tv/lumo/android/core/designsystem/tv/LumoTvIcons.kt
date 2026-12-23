package tv.lumo.android.core.designsystem.tv

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The television rail's icons (S18-03), drawn for Lumo.
 *
 * Line icons on a 24-unit grid, stroked at 1.8 with round ends, as the prototype
 * draws them (`docs/design/prototypes/tv/app.js`, `ICONS`); its circles and
 * rounded rectangles are written here as paths. No icon set is bundled, and no
 * third-party brand mark is ever drawn (CLAUDE.md rule 2).
 *
 * The stroke is black and means nothing: whoever draws the icon tints it, so
 * one vector serves the rest, focus and selection colours alike.
 */
object LumoTvIcons {
    val Search: ImageVector = lineIcon(
        "Search",
        "M4 11a7 7 0 1 0 14 0a7 7 0 1 0 -14 0z",
        "M20 20l-4 -4",
    )

    val Home: ImageVector = lineIcon(
        "Home",
        "M3 11l9 -7 9 7v9a1 1 0 0 1 -1 1h-5v-6h-6v6H4a1 1 0 0 1 -1 -1z",
    )

    val Live: ImageVector = lineIcon(
        "Live",
        "M5 6h14a2 2 0 0 1 2 2v9a2 2 0 0 1 -2 2H5a2 2 0 0 1 -2 -2V8a2 2 0 0 1 2 -2z",
        "M8 2l4 4 4 -4",
    )

    val Films: ImageVector = lineIcon(
        "Films",
        "M5 4h14a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2H5a2 2 0 0 1 -2 -2V6a2 2 0 0 1 2 -2z",
        "M7 4v16M17 4v16M3 9h4M3 15h4M17 9h4M17 15h4",
    )

    val Series: ImageVector = lineIcon(
        "Series",
        "M4 8h11a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2H4a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2z",
        "M6 4h13a3 3 0 0 1 3 3v9",
    )

    val Library: ImageVector = lineIcon(
        "Library",
        "M6 3h12v18l-6 -4 -6 4z",
    )

    val Settings: ImageVector = lineIcon(
        "Settings",
        "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z",
        "M12 2v3M12 19v3M4.9 4.9l2.1 2.1M17 17l2.1 2.1M2 12h3M19 12h3M4.9 19.1L7 17M17 7l2.1 -2.1",
    )

    // The sections of Settings (S21-03). The prototype writes them as characters
    // (◉ ≡ ▶ ◐ ?), which a television's font may lack or draw as emoji.
    val Account: ImageVector = lineIcon(
        "Account",
        "M8 8a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z",
        "M4 21c0 -4 3.6 -7 8 -7s8 3 8 7",
    )

    val Sources: ImageVector = lineIcon(
        "Sources",
        "M4 6h16M4 12h16M4 18h16",
    )

    val Playback: ImageVector = lineIcon(
        "Playback",
        "M7 4l13 8 -13 8z",
    )

    val Application: ImageVector = lineIcon(
        "Application",
        "M5 4h14a2 2 0 0 1 2 2v9a2 2 0 0 1 -2 2H5a2 2 0 0 1 -2 -2V6a2 2 0 0 1 2 -2z",
        "M8 21h8",
    )

    val Help: ImageVector = lineIcon(
        "Help",
        "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0z",
        "M9.5 9.5a2.5 2.5 0 1 1 3.5 2.3c-0.7 0.3 -1 0.8 -1 1.7",
        "M12 17v0.01",
    )
}

private fun lineIcon(name: String, vararg paths: String): ImageVector {
    val builder = ImageVector.Builder(
        name = "LumoTv.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
    paths.forEach { data ->
        builder.addPath(
            pathData = addPathNodes(data),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    return builder.build()
}
