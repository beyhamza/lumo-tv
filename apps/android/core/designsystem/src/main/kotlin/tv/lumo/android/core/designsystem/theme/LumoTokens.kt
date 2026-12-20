package tv.lumo.android.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The design tokens, shared by both applications and mirrored on the web
 * (backlog S0-07, S2-00).
 *
 * <h2>Every value here comes from `docs/design/canvas/lumo-tokens.json`</h2>
 *
 * That file is the Spectre direction and it says of itself that no value may be
 * redefined anywhere else. This object is a transcription of it into Compose
 * types, not a second opinion about it. A colour invented here — however
 * reasonable — is a colour the next revision of the charter will not move, and
 * the phone will drift away from the television and from the site.
 *
 * Where a value is *derived* rather than transcribed, the derivation is written
 * next to it. There are three, and no others.
 *
 * <h2>Tokens, not styled components</h2>
 *
 * `LumoColors.Accent` means the same thing on the phone and on the television;
 * the component built from it does not — a TV card is bigger, carries a focus
 * state and is read from three metres away (docs/architecture.md §3). Sharing the
 * palette and diverging the components is the whole design strategy in one
 * sentence.
 *
 * <h2>Dark first, and light is not the product</h2>
 *
 * The charter scopes its light theme to `web marketing uniquement`. The phone
 * still follows the system setting, so a light scheme exists below — but it is
 * derived from the charter's marketing block, and its accent values are the ones
 * `apps/web` already derived and documented for the same reason: the Spectre
 * cyan and violet are tuned for a dark ground and fall under 3:1 on a light one.
 */
object LumoColors {
    // ---- Neutrals ----------------------------------------------------------

    /** `color.bg` — the application background. */
    val Ink = Color(0xFF0D0C12)

    /**
     * `color.surface-1`, flattened.
     *
     * The charter models elevation as layered transparency: 5 % white over the
     * background. Compose can express that literally, and it is the wrong choice
     * for a Material colour scheme — `surface` is handed to components that draw
     * it over arbitrary parents, so a translucent value composites against
     * whatever happens to be behind, not against `Ink`. The flattened result is
     * the same pixel in the case that matters and predictable in the ones that
     * do not.
     *
     * `5 % of #FFFFFF over #0D0C12` = `#19181E`.
     */
    val Surface = Color(0xFF19181E)

    /** `color.surface-2`, flattened the same way: 9 % white over the background. */
    val SurfaceRaised = Color(0xFF232227)

    /** `color.border`. */
    val Outline = Color(0xFF26232F)

    /**
     * What a modal layer puts over the screen behind it.
     *
     * Translucent rather than flattened, and this is the case where that is right:
     * a scrim exists precisely to composite against whatever is underneath. The
     * charter has no token for it — it describes pages, not television overlays —
     * so the value is [Ink] at the opacity that keeps a grid legible underneath
     * while leaving no doubt about which layer is taking key presses. At three
     * metres that doubt is the whole problem a scrim solves.
     */
    val Scrim = Ink.copy(alpha = 0.82f)

    // ---- Text --------------------------------------------------------------

    /** `color.text-primary` — 17.1:1 on [Ink], AAA. */
    val OnDark = Color(0xFFF2F0F7)

    /** `color.text-secondary` — 7.2:1 on [Ink], AAA. */
    val OnDarkMuted = Color(0xFFA29FB3)

    // ---- Brand -------------------------------------------------------------

    /**
     * `color.accent-cyan`.
     *
     * This is the focus signature of the product, on every surface: a focused
     * element is outlined in cyan and never in a variation of the background.
     */
    val Accent = Color(0xFF6EE7F0)

    /**
     * `color.accent-violet` — the second stop of `gradient-brand`.
     *
     * Only ever seen next to [Accent], in the brand disc and in a progress
     * fill: the charter reserves the gradient for the mark, the focus and
     * progression, and forbids it as a background.
     */
    val AccentViolet = Color(0xFFA78BFA)

    /**
     * Derived: [Accent] under the charter's `surface-3` overlay, 13 % toward
     * [Ink].
     *
     * The charter has no pressed accent, and its elevation model is the honest
     * place to get one from — pressed is `surface-3` everywhere else in the
     * system, so the same 13 % is applied to the accent rather than a darkening
     * chosen by eye.
     */
    val AccentPressed = Color(0xFF61CAD3)

    /** `color.on-accent` — the background colour, used as ink on cyan. */
    val OnAccent = Color(0xFF0D0C12)

    // ---- Status ------------------------------------------------------------

    /** `color.danger`. Used for a failed stream and a refused source alike. */
    val Error = Color(0xFFFF7A8A)

    /** Ink on danger, as everywhere else in the charter. */
    val OnError = Color(0xFF0D0C12)

    // ---- Light scheme, phone only ------------------------------------------
    // `color.light-theme` in the charter, whose scope is written into the token
    // file itself. The television never uses any of these.

    val LightSurface = Color(0xFFF7F6FA)
    val LightSurfaceRaised = Color(0xFFFFFFFF)
    val OnLight = Color(0xFF17141F)
    val OnLightMuted = Color(0xFF55516A)

    /**
     * Derived, and taken from `apps/web` rather than re-derived: the charter's
     * light block stops at four values, and the site had to invent a border for
     * the same block first. Same charter, same answer, one value.
     */
    val LightOutline = Color(0xFFE6E3EE)

    /**
     * Derived, and again the site's answer rather than a second one: the charter
     * defines `danger` for the dark theme only, and #FF7A8A on #F7F6FA is 2.5:1 —
     * unreadable. Same hue, darkened until it passes AA for body text.
     */
    val LightError = Color(0xFFC2334A)
}

/**
 * `gradient-brand` — `linear-gradient(90deg, #6EE7F0, #A78BFA)`, left to right.
 *
 * The charter reserves it for three uses, and this object is the only place it is
 * built: the brand mark, the active focus (the bar beside the open destination in
 * the TV rail, S18-03) and progress fills. **Never a background**: a gradient panel
 * behind text is the one thing the charter forbids outright.
 */
object LumoBrush {
    val Brand: Brush = Brush.horizontalGradient(listOf(LumoColors.Accent, LumoColors.AccentViolet))

    /** The same gradient, top to bottom: for a bar taller than it is wide, the rail's active mark. */
    val BrandVertical: Brush = Brush.verticalGradient(listOf(LumoColors.Accent, LumoColors.AccentViolet))
}

/** A 4 dp rhythm. Every margin in the product is a multiple of it. */
object LumoSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
}

/**
 * The television's spacing: the charter's `platforms.tv` spacing (the phone's
 * × 1.5, in pixels of a 1080p frame) converted to dp, which is × 0.75 of
 * [LumoSpacing] (S18-01).
 *
 * The figures in pixels are the ones the prototype is drawn with — a 24 px gap
 * between two cards, 34 px between two rows. Android TV lays a 1080p panel out
 * at 960 × 540 dp, so they are halved here, exactly like the type scale
 * ([LumoTvTypography]). TV screens take their margins from this object; a TV
 * screen that uses [LumoSpacing] is spaced for a phone held at arm's length,
 * which on a television is twice too loose.
 */
object LumoTvSpacing {
    val xxs = 1.5.dp
    val xs = 3.dp
    val sm = 6.dp
    val md = 12.dp
    val lg = 18.dp
    val xl = 24.dp
    val xxl = 36.dp
}

/**
 * `radius.sm`, `radius.md`, `radius.lg` — 8 / 14 / 20, as the charter writes
 * them and as the phone uses them.
 */
object LumoShapes {
    val small = RoundedCornerShape(8.dp)
    val medium = RoundedCornerShape(14.dp)
    val large = RoundedCornerShape(20.dp)
    val pill = RoundedCornerShape(999.dp)
}

/**
 * The same three radii × 1.5 — *"TV : radius × 1.5 (distance de visionnage
 * aplatit la perception des courbes)"*, `radius.$note` in the token file.
 *
 * Those are 12 / 21 / 30 px on a 1080p frame, as the prototype draws them, and
 * therefore 6 / 10.5 / 15 dp (S18-01: they used to be written as dp, twice the
 * charter's curve).
 *
 * A second object rather than a parameter: every television surface takes its
 * shapes from here and nowhere else, so a TV screen that imports [LumoShapes]
 * is a screen that forgot which panel it is drawn on.
 */
object LumoTvShapes {
    val small = RoundedCornerShape(6.dp)
    val medium = RoundedCornerShape(10.5.dp)
    val large = RoundedCornerShape(15.dp)
    val pill = RoundedCornerShape(999.dp)
}

/**
 * The TV focus language (S18-02), the prototype's, in two forms.
 *
 * docs/architecture.md §3 requires a focused element to be obvious through more
 * than one cue: colour alone disappears on a washed-out panel or for a
 * colour-blind viewer, scale alone is invisible in a dense grid.
 *
 * - **A control** (button, chip, tab, rail entry, list row) fills with the light
 *   text colour, its ink turns dark, and it grows by [ControlScale],
 *   [RowScale] or [WideRowScale] — `lumoTvControlFocus`. Contrast, a change of
 *   shape and scale: three cues, and the strongest contrast the palette has.
 * - **A card** (poster, channel tile) grows by [Scale] and takes a cyan outline
 *   [BorderOffset] outside it — `lumoTvFocus`. Its picture is the content, and is
 *   never covered.
 *
 * <h2>No shadow, and no cyan fill</h2>
 *
 * The charter's elevation principle reads *"Transparence superposée, jamais
 * d'ombre portée"*: no shadow is drawn anywhere on the television. Cyan marks
 * selection ("this is open") and the card outline; it fills only the one primary
 * button of a screen, as the prototype's `.btn.primary.is-focus` does. Until
 * S18-02 several screens filled focused chips and buttons with cyan, and a grid of
 * cyan tiles made "the remote is here" and "this is selected" look alike.
 */
object LumoFocus {
    /** `.card.is-focus { transform: scale(1.08) }`. */
    const val Scale = 1.08f

    /** A button, a chip, a tab: the prototype's 1.05–1.06. */
    const val ControlScale = 1.06f

    /** A list entry — a category, a channel row, a rail entry: the prototype's 1.03–1.04. */
    const val RowScale = 1.03f

    /** A row as wide as the content area, a settings row: the prototype's 1.015. */
    const val WideRowScale = 1.015f

    /**
     * The charter specifies a 2 px outline. This is the television, where the
     * charter multiplies radius and spacing by 1.5 for viewing distance: 3 px on
     * a 1080p frame, as the prototype draws it, which is 1.5 dp (S18-01; it was
     * 3 dp, a 6 px outline).
     */
    val BorderWidth = 1.5.dp

    /** The gap between the element and its outline: the prototype's 5 px, halved. */
    val BorderOffset = 2.5.dp

    /** `motion.duration-fast` — attached to the D-pad press, still readable. */
    const val AnimationMillis = LumoMotion.FastMillis
}

/**
 * The charter's motion tokens, as the prototype uses them.
 *
 * [FastMillis] for what follows a key press (focus, a press), [BaseMillis] for
 * what moves on screen because of it (a rail sliding, a row scrolling, a panel
 * opening), [SlowMillis] for what changes the whole screen (a sheet lifting its
 * top out of the way, `--slow`), and one curve for all three: [Ease], `cubic-bezier(.3, .7, 0, 1)`, which
 * starts fast and settles — the movement answers the key at once and lands softly.
 */
object LumoMotion {
    const val FastMillis = 120
    const val BaseMillis = 260
    const val SlowMillis = 420
    val Ease: Easing = CubicBezierEasing(0.3f, 0.7f, 0f, 1f)
}

/**
 * Overscan margin, as a fraction of each screen dimension.
 *
 * Televisions crop the edges of the picture — how much depends on the set, and
 * the viewer cannot turn it off on many of them. Five per cent on every side is
 * Google's guidance, the figure docs/architecture.md §3 fixes, and the charter's
 * `platforms.tv.safeArea`. Anything placed outside it may simply not exist for
 * some users.
 */
const val LUMO_TV_OVERSCAN_FRACTION = 0.05f
