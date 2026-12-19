package tv.lumo.androidtv.navigation

import tv.lumo.android.feature.home.HomeDestination

/** What `BACK` does at the root of a destination of the rail (S18-06). */
enum class TvBack {
    /** From the content: the rail opens, on the active entry. */
    OpenRail,

    /** From the rail, outside Home: Home opens, the focus stays in the rail on its entry. */
    OpenHome,

    /** From the rail on Home: "Quit Lumo?", the focus on "Stay". */
    AskToQuit,
}

/**
 * The prototype's `FOCUS.onBack` (`docs/design/prototypes/tv/app.js`), as a pure
 * function: the part with a wrong answer, kept where a test can reach it.
 *
 * Only asked at the root of a rail destination: a detail screen, a sheet or a
 * screen's own step back answers `BACK` before the shell does (`TvTopLevelBack`).
 *
 * @param railFocused whether the focus is in the rail.
 * @param currentRoute the destination on screen.
 */
fun tvBack(railFocused: Boolean, currentRoute: String?): TvBack = when {
    !railFocused -> TvBack.OpenRail
    currentRoute != HomeDestination.route -> TvBack.OpenHome
    else -> TvBack.AskToQuit
}
