package tv.lumo.androidtv.navigation

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import tv.lumo.android.feature.home.HomeDestination
import tv.lumo.android.feature.live.LiveDestination
import tv.lumo.android.feature.settings.SettingsDestination

/** `BACK` at the root of a rail destination, as the prototype has it (S18-06). */
class TvBackTest {

    @Test
    fun `from the content, BACK opens the rail, Home included`() {
        assertThat(tvBack(railFocused = false, currentRoute = LiveDestination.route)).isEqualTo(TvBack.OpenRail)
        assertThat(tvBack(railFocused = false, currentRoute = HomeDestination.route)).isEqualTo(TvBack.OpenRail)
    }

    @Test
    fun `from the rail outside Home, BACK opens Home`() {
        assertThat(tvBack(railFocused = true, currentRoute = LiveDestination.route)).isEqualTo(TvBack.OpenHome)
        assertThat(tvBack(railFocused = true, currentRoute = SettingsDestination.route)).isEqualTo(TvBack.OpenHome)
    }

    @Test
    fun `from the rail on Home, BACK asks before quitting`() {
        assertThat(tvBack(railFocused = true, currentRoute = HomeDestination.route)).isEqualTo(TvBack.AskToQuit)
    }
}
