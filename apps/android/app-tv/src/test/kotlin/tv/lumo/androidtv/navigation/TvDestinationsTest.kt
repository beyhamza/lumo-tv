package tv.lumo.androidtv.navigation

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import tv.lumo.android.core.data.AppStart
import tv.lumo.android.feature.auth.AuthDestination
import tv.lumo.android.feature.favorites.FavoritesDestination
import tv.lumo.android.feature.favorites.FavoritesTvDestination
import tv.lumo.android.feature.home.HomeDestination
import tv.lumo.android.feature.live.LiveDestination
import tv.lumo.android.feature.search.SearchDestination
import tv.lumo.android.feature.series.SeriesDestination
import tv.lumo.android.feature.settings.SettingsDestination
import tv.lumo.android.feature.source.SourceDestination
import tv.lumo.android.feature.vod.VodDestination
import tv.lumo.android.feature.watchlist.WatchlistDestination

/**
 * What the rail offers, and where the television opens (US-13, US-017).
 *
 * <h2>The reversal cost more to accept here, and it is still right</h2>
 *
 * The earliest version of this file proved the films entry was absent on a source
 * with no films, and argued that it weighed more on a television than on a phone:
 * a rail entry is a **mandatory stop on the way down**, so a door onto an empty
 * room costs every viewer a press, on every journey.
 *
 * That cost is real. It is also the smaller one. Hiding the films is what made
 * somebody with a hundred and forty thousand of them conclude the feature did not
 * exist — and on a television there is nowhere else to go and look, no second
 * screen, no address bar. A press spent reaching a grid that explains itself beats
 * a feature nobody can find.
 *
 * What is guarded is the line that survived: an *empty* catalogue is a reply and
 * belongs in the rail; an *unbuilt* screen is a promise and does not. Series
 * crossed that line with `S6-06`, "My library" with US-017 and Search with
 * S10-02 — each by gaining a screen, which is the rule the right way round. There
 * is no placeholder destination left for this file to keep out.
 *
 * <h2>And because every entry is a stop, the rail does not grow for free</h2>
 *
 * US-017 added Home and My library, S10-02 added Search. Each arrival was argued
 * for; US-022 added My list, the eighth, and this file is what notices a ninth. S18-03
 * reordered the rail to the prototype's; My list leaves it with S18-05.
 */
class TvDestinationsTest {

    @Test
    fun `the rail offers Search, Home, the three catalogues, My library, My list and Settings, in that order`() {
        // The prototype's order (S18-03, decided in S18-00).
        assertThat(TvDestinations.map { it.route }).containsExactly(
            SearchDestination.route,
            HomeDestination.route,
            LiveDestination.route,
            VodDestination.route,
            SeriesDestination.route,
            FavoritesDestination.route,
            WatchlistDestination.route,
            SettingsDestination.route,
        ).inOrder()
    }

    @Test
    fun `My list sits right after My library, the two halves of the library together`() {
        val routes = TvDestinations.map { it.route }

        assertThat(routes.indexOf(WatchlistDestination.route))
            .isEqualTo(routes.indexOf(FavoritesDestination.route) + 1)
    }

    @Test
    fun `Live is one press below Home, and the catalogues sit together under it`() {
        val routes = TvDestinations.map { it.route }
        val home = routes.indexOf(HomeDestination.route)

        // `LEFT` from the content lands on the open entry, Home in the common
        // case, so Search above it costs nothing: Live is still one `DOWN` away.
        // A rail that reorders itself between two releases moves a target from
        // under somebody who has learnt where it was; this one moved once, to the
        // prototype's order.
        assertThat(routes[home + 1]).isEqualTo(LiveDestination.route)
        assertThat(routes[home + 2]).isEqualTo(VodDestination.route)
        assertThat(routes[home + 3]).isEqualTo(SeriesDestination.route)
    }

    @Test
    fun `Settings is pinned to the foot of the rail, and is the only entry there`() {
        assertThat(TvRailFoot.map { it.route }).containsExactly(SettingsDestination.route)
        assertThat(TvDestinations.last().route).isEqualTo(SettingsDestination.route)
    }

    @Test
    fun `every entry of the rail has an icon`() {
        TvDestinations.forEach { destination -> tvRailIcon(destination) }
    }

    @Test
    fun `My library is the favourites route under the television's own label`() {
        // Two labels for two surfaces (decisions table), one route for both
        // applications: a deep link or a bug report reads the same wherever it
        // came from.
        assertThat(FavoritesTvDestination.route).isEqualTo(FavoritesDestination.route)
        assertThat(FavoritesTvDestination.titleRes).isNotEqualTo(FavoritesDestination.titleRes)
        assertThat(TvDestinations).contains(FavoritesTvDestination)
    }

    @Test
    fun `the source screen left the rail`() {
        // Still in the graph, and reached from the switcher at the foot of the
        // rail and from Settings.
        assertThat(TvDestinations.map { it.route }).doesNotContain(SourceDestination.route)
    }

    @Test
    fun `Search heads the rail`() {
        // A rail entry is a promise, and Search kept it in S10-02 by gaining
        // `SearchTvScreen`. It moved to the head with S18-03, where the
        // prototype and the web both put it.
        assertThat(TvDestinations.first().route).isEqualTo(SearchDestination.route)
    }

    // ---- where the television opens ------------------------------------------

    @Test
    fun `a signed-in set with a source lands on Home`() {
        assertThat(tvStartRoute(AppStart.Ready)).isEqualTo(HomeDestination.route)
    }

    @Test
    fun `the screen a session opens on is a rail entry, so BACK from any other entry returns to it`() {
        // The rail pops to the graph's start destination, Home. It being a rail
        // entry is what makes "BACK goes Home, BACK on Home leaves" true — and
        // BACK is a key people press repeatedly to get out (US-10). It no longer
        // heads the rail: Search does, since S18-03.
        assertThat(TvDestinations.map { it.route }).contains(tvStartRoute(AppStart.Ready))
    }

    @Test
    fun `the three other situations open where they always did`() {
        assertThat(tvStartRoute(AppStart.Loading)).isNull()
        // The activation code, never a sign-in form (US-05).
        assertThat(tvStartRoute(AppStart.SignedOut)).isEqualTo(AuthDestination.route)
        assertThat(tvStartRoute(AppStart.NeedsSource)).isEqualTo(SourceDestination.route)
    }
}
