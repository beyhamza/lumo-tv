package tv.lumo.android.core.designsystem.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Two type scales from one set of roles, both transcribed from
 * `docs/design/canvas/lumo-tokens.json`.
 *
 * The roles are shared; the sizes are not, and they must not be. A phone is read
 * at arm's length, a television from three metres (docs/architecture.md §3). The
 * charter fixes both scales rather than leaving the second to be guessed at: its
 * `platforms.tv` block multiplies the type scale by 1.75 and writes the results
 * down — 56 / 35 / 26 / 21 — with one line that is not a suggestion, **`body ≥
 * 24px non négociable à 3 m`**.
 *
 * <h2>The charter's TV figures are pixels of a 1080p frame, not sp (S18-01)</h2>
 *
 * 56 / 35 / 26 / 21 are measured on a 1920 × 1080 picture — the frame the
 * prototype (`docs/design/prototypes/tv/`) is drawn on, and the only one the
 * charter's `px` can mean on a television. Android TV lays a 1080p panel out at
 * 320 dpi, that is **960 × 540 dp**: one dp is two of those pixels. Until S18-01
 * the figures were written here as sp, which drew every TV text at twice the
 * charter's size — `Applicati…` in the settings menu, a five-line rail, a home
 * screen with room for two cards.
 *
 * The rule is therefore **charter or prototype pixels ÷ 2 = dp / sp**, and the
 * body floor survives it: 13 sp is 26 px, above `body ≥ 24px`. The roles the
 * charter does not name (headline, the small title, body and label) are taken
 * from the prototype by the same division; see [LumoTvTypography].
 *
 * <h2>The font family is the platform default, and that is a decision</h2>
 *
 * The charter asks for Sora, with `system-ui, sans-serif` as its own declared
 * fallback. Both applications take the fallback, deliberately:
 *
 * - embedding a family costs every user an APK download — on a TV box, over a
 *   connection nobody chose — for a difference that is not visible at three
 *   metres;
 * - the same face is already what the fallback in the charter names, so this is
 *   using the charter's second choice rather than ignoring it.
 *
 * The site keeps Sora, where a web font costs one cached request and the
 * marketing pages are the product's front door. The two platforms differ here on
 * purpose, and this comment is the record of it (S2-00).
 *
 * <h2>What a TextStyle cannot carry</h2>
 *
 * The charter's `detail` role is uppercase. Compose has no text transform on
 * [TextStyle] — the case change belongs to the call site, which is also where it
 * has to be, since uppercasing is a locale-sensitive operation and FR and EN do
 * not always agree about it.
 */
internal object LumoTypeScale {

    val mobile = LumoTypeSet(
        display = TextStyle(
            fontSize = 32.sp,
            lineHeight = 35.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.02).em,
        ),
        title = TextStyle(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        body = TextStyle(fontSize = 15.sp, lineHeight = 23.sp, fontWeight = FontWeight.Light),
        label = TextStyle(
            fontSize = 12.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.1.em,
        ),
    )

    /** The charter's TV scale, 56 / 35 / 26 / 21 px, halved into sp (see the class comment). */
    val tv = LumoTypeSet(
        display = TextStyle(
            fontSize = 28.sp,
            lineHeight = 31.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.02).em,
        ),
        title = TextStyle(fontSize = 17.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
        body = TextStyle(fontSize = 13.sp, lineHeight = 19.5.sp, fontWeight = FontWeight.Light),
        label = TextStyle(
            fontSize = 10.5.sp,
            lineHeight = 14.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.1.em,
        ),
    )
}

/**
 * Every role of the TV Material [androidx.tv.material3.Typography], so that no TV
 * text falls back to the library's defaults (S18-01: about twenty call sites used
 * `titleMedium`, `bodyMedium`, `labelMedium`… which the theme did not set, and
 * drew at sizes nobody had chosen).
 *
 * Each value is the prototype's size in pixels on 1920 × 1080, divided by two:
 *
 * | Role | Prototype | Used for |
 * |---|---|---|
 * | `displayLarge` | 64 px | the title of a film or series page |
 * | `displayMedium` | 56 px (charter `display`) | the home preview title |
 * | `displaySmall`, `headline*` | 44 px | a screen title (Films, Réglages) |
 * | `titleLarge` | 35 px (charter `title`) | panel, dialog and section headings |
 * | `titleMedium` | 30 px | the focused card's name, an account name |
 * | `titleSmall` | 22 px, semibold | a card or list item's name |
 * | `bodyLarge` | 26 px (charter `body`) | running text |
 * | `bodyMedium` | 24 px | secondary lines; the charter's body floor |
 * | `bodySmall` | 22 px | metadata next to something that already says it |
 * | `labelLarge` | 21 px (charter `detail`) | buttons, chips, rail entries, kickers |
 * | `labelMedium`, `labelSmall` | 19 / 18 px | counts and key hints |
 *
 * `bodySmall` and the two small labels sit under the 24 px body floor on
 * purpose: the prototype keeps them for metadata, counts and key hints, never
 * for a sentence someone has to read to understand the screen.
 */
internal object LumoTvTypography {
    private fun semibold(size: Float, line: Float, tracking: Float = 0f) = TextStyle(
        fontSize = size.sp,
        lineHeight = line.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = tracking.em,
        fontFamily = FontFamily.Default,
    )

    private fun text(size: Float, line: Float, weight: FontWeight, tracking: Float = 0f) = TextStyle(
        fontSize = size.sp,
        lineHeight = line.sp,
        fontWeight = weight,
        letterSpacing = tracking.em,
        fontFamily = FontFamily.Default,
    )

    fun typography(): androidx.tv.material3.Typography {
        val charter = LumoTypeScale.tv.withDefaultFamily()
        val screenTitle = semibold(22f, 25f, -0.02f)
        return androidx.tv.material3.Typography(
            displayLarge = semibold(32f, 35f, -0.02f),
            displayMedium = charter.display,
            displaySmall = screenTitle,
            headlineLarge = screenTitle,
            headlineMedium = semibold(20f, 24f, -0.01f),
            headlineSmall = semibold(18f, 22f),
            titleLarge = charter.title,
            titleMedium = semibold(15f, 19f),
            titleSmall = semibold(11f, 14f),
            bodyLarge = charter.body,
            bodyMedium = text(12f, 17f, FontWeight.Light),
            bodySmall = text(11f, 15f, FontWeight.Normal),
            labelLarge = charter.label,
            labelMedium = text(9.5f, 13f, FontWeight.Medium, 0.04f),
            labelSmall = text(9f, 12f, FontWeight.Medium, 0.04f),
        )
    }
}

internal data class LumoTypeSet(
    val display: TextStyle,
    val title: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
) {
    fun withDefaultFamily(): LumoTypeSet = copy(
        display = display.copy(fontFamily = FontFamily.Default),
        title = title.copy(fontFamily = FontFamily.Default),
        body = body.copy(fontFamily = FontFamily.Default),
        label = label.copy(fontFamily = FontFamily.Default),
    )
}
