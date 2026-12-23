package tv.lumo.android.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.lumo.android.core.common.playback.SubtitleSize
import tv.lumo.android.core.common.playback.TrackPreferences
import tv.lumo.android.core.data.repository.PlaybackSettings
import tv.lumo.android.core.designsystem.theme.LumoTvTheme

/** Where the remote goes between the sections, their content and the choices (S21-03). */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SettingsTvFocusTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf(
        SettingsUiState(
            signedIn = true,
            activationUrl = "https://lumo.example/activate",
            devices = DevicesState.Unavailable,
            playback = PlaybackSettings(tracks = TrackPreferences("fr", true, "fr")),
        ),
    )

    @Test
    fun arrivalIsOnTheFirstSection() {
        launch()
        section(R.string.feature_settings_menu_account).assertIsFocused()
    }

    @Test
    fun rightEntersOnTheFirstRowWhateverTheSectionIsLevelWith() {
        launch()
        // The last entry is level with the third row of its section.
        repeat(4) { press(Key.DirectionDown) }
        section(R.string.feature_settings_menu_about).assertIsFocused()
        press(Key.DirectionRight)
        row(R.string.feature_settings_guides).assertIsFocused()
    }

    @Test
    fun leftReturnsToTheOpenSectionFromAnyRow() {
        openPlayback()
        press(Key.DirectionRight)
        repeat(5) { press(Key.DirectionDown) }
        row(R.string.feature_settings_tv_live_preview).assertIsFocused()

        press(Key.DirectionLeft)
        section(R.string.feature_settings_menu_playback).assertIsFocused().assertIsSelected()
    }

    @Test
    fun theEdgesOfTheContentHoldTheFocus() {
        openPlayback()
        press(Key.DirectionRight)
        press(Key.DirectionUp)
        row(R.string.feature_settings_audio_language).assertIsFocused()
        repeat(8) { press(Key.DirectionDown) }
        row(R.string.feature_settings_tv_live_preview).assertIsFocused()
    }

    @Test
    fun theSizeListOpensOnTheStoredSizeAndGivesTheFocusBack() {
        var chosen: SubtitleSize? = null
        openPlayback(SettingsTvActions(onSubtitleSize = { chosen = it }))
        press(Key.DirectionRight)
        repeat(3) { press(Key.DirectionDown) }
        row(R.string.feature_settings_tv_subtitle_size).assertIsFocused()

        press(Key.DirectionCenter)
        compose.onNodeWithTag(CHOOSER_TAG).assertExists()
        choice(R.string.feature_settings_tv_size_medium).assertIsFocused()

        repeat(4) { press(Key.DirectionDown) }
        choice(R.string.feature_settings_tv_size_very_large).assertIsFocused()

        press(Key.DirectionCenter)
        compose.onNodeWithTag(CHOOSER_TAG).assertDoesNotExist()
        row(R.string.feature_settings_tv_subtitle_size).assertIsFocused()
        assertEquals(SubtitleSize.VeryLarge, chosen)
    }

    @Test
    fun aRetryKeepsTheRemoteInTheContent() {
        launch(SettingsTvActions(onRetryDevices = { state = state.copy(devices = DevicesState.Loading) }))
        press(Key.DirectionRight)
        row(R.string.feature_settings_devices_unavailable).assertIsFocused()

        press(Key.DirectionCenter)
        row(R.string.feature_settings_devices_loading).assertIsFocused()

        state = state.copy(devices = DevicesState.Loaded(emptyList()))
        compose.waitForIdle()
        row(R.string.feature_settings_tv_account_sign_out).assertIsFocused()
    }

    private fun openPlayback(actions: SettingsTvActions = SettingsTvActions()) {
        launch(actions)
        section(R.string.feature_settings_menu_playback).performSemanticsAction(SemanticsActions.RequestFocus)
        compose.waitForIdle()
    }

    private fun launch(actions: SettingsTvActions = SettingsTvActions()) {
        compose.setContent { LumoTvTheme { SettingsTvContent(state = state, actions = actions) } }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onNode(isFocused()).performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun text(id: Int) = compose.activity.getString(id)
    private fun section(id: Int) = compose.onNode(hasText(text(id)) and isSelectable())
    private fun row(id: Int) = compose.onNode(hasText(text(id)) and hasClickAction())
    private fun choice(id: Int) = compose.onNode(hasText(text(id)) and hasClickAction() and hasNoValue())
    private fun hasNoValue() = hasText(text(R.string.feature_settings_tv_subtitle_size)).not()
}
