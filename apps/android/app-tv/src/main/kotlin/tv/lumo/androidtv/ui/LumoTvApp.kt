package tv.lumo.androidtv.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import tv.lumo.android.core.data.AppStart
import tv.lumo.android.core.designsystem.R as DesignR
import tv.lumo.android.core.designsystem.component.LocalLumoTvSourcesPage
import tv.lumo.android.core.designsystem.component.LumoTvConfirmDialog
import tv.lumo.android.core.designsystem.component.LumoTvNavRail
import tv.lumo.android.core.designsystem.component.LumoTvRailCollapsedWidth
import tv.lumo.android.core.designsystem.component.LumoTvRailFocus
import tv.lumo.android.core.designsystem.component.LumoWordmark
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoMotion
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing
import tv.lumo.android.core.designsystem.tv.LocalTvKeyHints
import tv.lumo.android.core.designsystem.tv.LocalTvTopLevelBack
import tv.lumo.android.core.designsystem.tv.LumoTvClock
import tv.lumo.android.core.designsystem.tv.LumoTvKeyHints
import tv.lumo.android.core.designsystem.tv.TvKeyHintsState
import tv.lumo.android.core.designsystem.tv.tvOverscanEdges
import tv.lumo.android.feature.home.HomeDestination
import tv.lumo.android.feature.live.PlayerDestination
import tv.lumo.android.feature.series.EpisodePlayerDestination
import tv.lumo.android.feature.series.SeriesDetailDestination
import tv.lumo.android.feature.settings.BuildConfig
import tv.lumo.android.feature.settings.SettingsLinks
import tv.lumo.android.feature.source.SourceDestination
import tv.lumo.android.feature.source.switcher.SourceSwitcherTv
import tv.lumo.android.feature.vod.VodDetailDestination
import tv.lumo.android.feature.vod.VodPlayerDestination
import tv.lumo.androidtv.navigation.LumoTvNavHost
import tv.lumo.androidtv.navigation.TvBack
import tv.lumo.androidtv.navigation.TvDestinations
import tv.lumo.androidtv.navigation.TvRailFoot
import tv.lumo.androidtv.navigation.leaveDetailOfPreviousSource
import tv.lumo.androidtv.navigation.switchTopLevelTo
import tv.lumo.androidtv.navigation.tvBack
import tv.lumo.androidtv.navigation.tvRailIcon
import tv.lumo.androidtv.navigation.tvStartRoute

/**
 * The television shell: a rail on the left, content to its right.
 *
 * The rail sits on the left and not in a bottom bar, and that is the point —
 * Compose's focus search follows the visual arrangement, so a rail beside the
 * content is what makes `RIGHT` move into the content and `LEFT` come back. A
 * bottom bar on a television would be reachable only by walking `DOWN` past
 * everything on the screen. Since S18-03 the rail is drawn over the content's
 * left edge and opens over it while the remote is in it ([LumoTvNavRail]).
 *
 * The start destination and the graph key work exactly as on the phone, and for
 * the same reasons — see `LumoMobileApp`. The one that matters more here: after a
 * sign-out, `BACK` is a physical key people press repeatedly, and it must not
 * walk back into an account that is gone.
 */
@Composable
fun LumoTvApp(
    startState: AppStart,
    navController: NavHostController = rememberNavController(),
) {
    val startRoute = tvStartRoute(startState)

    if (startRoute == null) {
        // The splash of the TV canvas: the mark, and three dots that say
        // something is being read. No focus, no interaction — the session is
        // being decrypted and the graph will replace this on its own.
        Splash()
        return
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // No rail for a signed-out set, for the same reason as the phone's bar —
    // and one more that is particular to a television: the rail is the first
    // thing the D-pad lands on, so an activation screen behind a rail of
    // destinations that all refuse is a screen whose one useful control is the
    // hardest to reach (US-10).
    //
    // And none over a video. US-10 asks for full screen and for no overlay at
    // rest, and a rail down the left is both — plus a focus target competing with
    // the picture for a D-pad that should only be listening for OK and BACK.
    val signedIn = startState != AppStart.SignedOut
    val showRail = signedIn && currentRoute !in PLAYER_ROUTES && currentRoute !in SHEET_ROUTES
    // A sheet covers the rail and the clock but keeps the key hints, which the
    // prototype draws over it (`.stage:has(.layer.is-sheet) .hints`).
    val showHints = signedIn && currentRoute !in PLAYER_ROUTES
    var railOpen by remember { mutableStateOf(false) }
    // The content dims while the rail is open, so the eye follows the focus
    // (`.rail.is-open ~ .screen` in the prototype).
    val contentAlpha by animateFloatAsState(
        if (showRail && railOpen) DIMMED_CONTENT_ALPHA else 1f,
        tween(LumoMotion.BaseMillis, easing = LumoMotion.Ease),
        label = "contentAlpha",
    )

    // The key hints follow the focus: each focused element publishes its own
    // (S18-04), and the strip falls back to "OK Open · Back Go back".
    val keyHints = remember { TvKeyHintsState() }

    // `BACK` at the root of a rail destination (S18-06): the rail, then Home, then
    // "Quit Lumo?". Provided to the destinations, which claim it first so that
    // their own steps back still come before it (`TvTopLevelBackHandler`).
    val railFocus = remember { LumoTvRailFocus() }
    val contentFocus = remember { FocusRequester() }
    var askingToQuit by remember { mutableStateOf(false) }
    // Set by "BACK from the rail, outside Home": the Home entry takes the focus
    // once Home is on screen. Asked at once, the request is lost while the rail
    // and the destinations change under it.
    var focusHomeEntry by remember { mutableStateOf(false) }
    val activity = LocalActivity.current
    // One lambda for the life of the shell, reading the state when called: a new
    // one per recomposition would be a new value of a static local, and recompose
    // every screen each time the rail opens.
    val route by rememberUpdatedState(currentRoute)
    val back = remember(navController, railFocus) {
        {
            when (tvBack(railFocused = railOpen, currentRoute = route)) {
                TvBack.OpenRail -> railFocus.focusEntry(route)
                TvBack.OpenHome -> {
                    navController.switchTopLevelTo(HomeDestination)
                    focusHomeEntry = true
                }
                TvBack.AskToQuit -> askingToQuit = true
            }
            Unit
        }
    }
    val topLevelBack: (() -> Unit)? = if (showRail) back else null

    LaunchedEffect(focusHomeEntry, currentRoute) {
        if (!focusHomeEntry || currentRoute != HomeDestination.route) return@LaunchedEffect
        // Two frames: one for Home to be composed, one for the rail to draw it open.
        withFrameNanos { }
        withFrameNanos { }
        railFocus.focusEntry(HomeDestination.route)
        focusHomeEntry = false
    }

    // Where a source is added, for every "no source" screen (S21-04).
    val language = LocalConfiguration.current.locales[0].language
    val sourcesPage = remember(language) { SettingsLinks.sourcesUrlOf(BuildConfig.ACTIVATION_URL, language) }

    CompositionLocalProvider(
        LocalTvKeyHints provides keyHints,
        LocalTvTopLevelBack provides topLevelBack,
        LocalLumoTvSourcesPage provides sourcesPage,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LumoColors.Ink),
        ) {
            // The content starts where the shut rail ends and never moves: the open
            // rail is drawn over it.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = if (showRail) LumoTvRailCollapsedWidth else 0.dp)
                    .graphicsLayer { alpha = contentAlpha }
                    .restoreFocusOnKeys(contentFocus),
            ) {
                key(startRoute) {
                    LumoTvNavHost(
                        navController = navController,
                        startDestination = startRoute,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            if (showRail) {
                LumoTvNavRail(
                    destinations = TvDestinations - TvRailFoot.toSet(),
                    footDestinations = TvRailFoot,
                    selectedRoute = currentRoute,
                    onSelect = { navController.switchTopLevelTo(it) },
                    icon = ::tvRailIcon,
                    onExpandedChange = { railOpen = it },
                    focus = railFocus,
                    // The source being browsed, at the foot of the rail (US-018).
                    // Inside the rail rather than beside it, so it opens no focus
                    // zone of its own: `DOWN` past the last entry reaches it, `RIGHT`
                    // leaves for the content. Written in `feature:source`; the shell
                    // only places it and owns what a change of source does to the
                    // back stack.
                    footer = { expanded ->
                        SourceSwitcherTv(
                            expanded = expanded,
                            onSwitched = { navController.leaveDetailOfPreviousSource() },
                            onLastSourceLost = { navController.switchTopLevelTo(SourceDestination) },
                            // "My sources" (US-024): choose and refresh, and where
                            // the rest is done. It left the rail with US-017 and is
                            // reached from here and from Settings.
                            onOpenSources = { navController.switchTopLevelTo(SourceDestination) },
                        )
                    },
                )

                // The clock and the key hints of the prototype, on every navigation
                // screen and on none of the players: the rail's rule, for the same
                // reason (US-10). Neither takes the focus.
                LumoTvClock(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .tvOverscanEdges(top = true, end = true),
                )
            }
            if (showHints) {
                LumoTvKeyHints(
                    state = keyHints,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .tvOverscanEdges(end = true)
                        .padding(bottom = HINTS_BOTTOM),
                )
            }

            // The prototype's `quitDialog`. The focus opens on "Stay", the answer
            // that costs nothing, and `BACK` stays; the rail keeps the focus it had.
            if (askingToQuit) {
                LumoTvConfirmDialog(
                    title = stringResource(DesignR.string.lumo_tv_quit_title),
                    message = stringResource(DesignR.string.lumo_tv_quit_message),
                    confirmLabel = stringResource(DesignR.string.lumo_tv_quit_leave),
                    cancelLabel = stringResource(DesignR.string.lumo_tv_quit_stay),
                    onConfirm = {
                        askingToQuit = false
                        activity?.finish()
                    },
                    onCancel = {
                        askingToQuit = false
                        railFocus.focusEntry(HomeDestination.route)
                    },
                )
            }
        }
    }
}

/**
 * `TV1 — Splash` in the canvas: the mark centred on ink, a row of three dots
 * under it with the first one lit. It is on screen for the time it takes to read
 * an encrypted DataStore, which is short enough that the dots do not animate —
 * a loader that has time to spin is a loader that should not exist.
 */
@Composable
private fun Splash() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LumoColors.Ink),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.xl),
        ) {
            LumoWordmark(height = 44.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.sm)) {
                repeat(3) { index ->
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (index == 0) LumoColors.Accent else LumoColors.SurfaceRaised),
                    )
                }
            }
        }
    }
}

/**
 * The prototype's `RIGHT` from the rail: back on the card the remote left, not on
 * whichever one is level with the rail entry.
 *
 * `Modifier.focusRestorer` does it for every way in, a screen's own request
 * included. A destination asking for the focus on arrival was sent to the last
 * card of the screen being left; that card went away with it, and the focus fell
 * on the rail's first entry (S21-03, seen on the emulator). So only a key press
 * restores, and a request lands where it was aimed.
 */
private fun Modifier.restoreFocusOnKeys(content: FocusRequester): Modifier = this
    .focusRequester(content)
    .focusProperties {
        onEnter = { if (requestedFocusDirection != FocusDirection.Enter) content.restoreFocusedChild() }
        onExit = { content.saveFocusedChild() }
    }
    .focusGroup()

/**
 * The two full-screen players.
 *
 * A set rather than a second `||`: the list grows with every surface that fills
 * the panel, and what it feeds is the decision of whether a rail of focus targets
 * sits down the left of somebody's film.
 */
/** `.hints { bottom: 26px }` in the prototype, halved: inside the overscan, on purpose — it is a hint, not a target. */
private val HINTS_BOTTOM = 13.dp

/** `.rail.is-open ~ .screen { opacity: .45 }` in the prototype. */
private const val DIMMED_CONTENT_ALPHA = 0.45f

/**
 * The full-screen sheets (S20-02, S20-03): they cover the rail, as in the prototype
 * (`.layer.is-sheet`). BACK closes them and the rail is there again.
 */
private val SHEET_ROUTES = setOf(
    VodDetailDestination.route,
    SeriesDetailDestination.route,
)

private val PLAYER_ROUTES = setOf(
    PlayerDestination.route,
    VodPlayerDestination.route,
    // Added after being forgotten: an episode played with the rail down its left,
    // a stack of focus targets over the picture that US-10 says must be alone.
    EpisodePlayerDestination.route,
)
