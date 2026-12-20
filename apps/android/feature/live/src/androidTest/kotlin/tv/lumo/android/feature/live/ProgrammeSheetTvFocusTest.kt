package tv.lumo.android.feature.live

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.lumo.android.core.data.model.EpgProgramme
import tv.lumo.android.feature.live.R as FeatureLiveR

/**
 * The television's programme sheet (S19-05) on a real focus system.
 *
 * <p>The prototype's sheet always offers the channel's direct — « Regarder » on
 * now, « Regarder <chaîne> maintenant » otherwise — so at the programme's end
 * the action stays and only its label changes; the focus must stay on it. What
 * BUG-S9-06-01-01 pinned still holds: the focus cannot walk out of the dialog,
 * and a focus cleared from under it is taken back.
 */
@RunWith(AndroidJUnit4::class)
class ProgrammeSheetTvFocusTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val watchLabel = context.getString(FeatureLiveR.string.feature_live_tv_sheet_watch)
    private val watchChannelLabel =
        context.getString(FeatureLiveR.string.feature_live_tv_sheet_watch_channel, "Chaîne 1")
    private val closeLabel = context.getString(FeatureLiveR.string.feature_live_programme_close)
    private val pastNote = context.getString(FeatureLiveR.string.feature_live_tv_sheet_past)

    private val programme = EpgProgramme(
        id = "p1",
        startsAt = Instant.parse("2026-09-24T20:00:00Z"),
        endsAt = Instant.parse("2026-09-24T21:00:00Z"),
        title = "Le journal",
        description = "Le résumé du jour",
        category = "Info",
    )

    private val sheet = ProgrammeSheet(
        channelId = "c1",
        channelName = "Chaîne 1",
        programme = programme,
        channelNumber = 1,
    )

    /** At the end the action is relabelled, keeps the focus, and the note appears. */
    @Test
    fun atTheEnd_theActionIsRelabelledAndKeepsTheFocus() {
        val clock = mutableStateOf(Instant.parse("2026-09-24T20:30:00Z"))
        compose.setContent {
            ProgrammeSheetTv(sheet = sheet, now = clock.value, onClose = {}, onWatch = {}, onTimePassed = {})
        }

        compose.onNodeWithText(watchLabel).assertIsFocused()
        compose.onNodeWithText(pastNote).assertDoesNotExist()

        compose.runOnIdle { clock.value = Instant.parse("2026-09-24T21:00:00Z") }
        compose.waitForIdle()

        compose.onNodeWithText(watchChannelLabel).assertIsFocused()
        compose.onNodeWithText(pastNote).assertExists()
    }

    /** A programme still to come says when, and what Lumo will not do. */
    @Test
    fun aFutureProgramme_saysWhenItStarts() {
        val future = context.getString(
            FeatureLiveR.string.feature_live_tv_sheet_future,
            context.getString(FeatureLiveR.string.feature_live_duration_minutes, 30),
        )
        compose.setContent {
            ProgrammeSheetTv(
                sheet = sheet,
                now = Instant.parse("2026-09-24T19:30:00Z"),
                onClose = {},
                onWatch = {},
                onTimePassed = {},
            )
        }

        compose.onNodeWithText(future).assertExists()
        compose.onNodeWithText(watchChannelLabel).assertIsFocused()
    }

    /** The player is already on the channel: Fermer alone, and focused. */
    @Test
    fun withoutTheAction_theFocusIsOnClose() {
        compose.setContent {
            ProgrammeSheetTv(
                sheet = sheet,
                now = Instant.parse("2026-09-24T19:30:00Z"),
                onClose = {},
                onWatch = {},
                onTimePassed = {},
                offerWatch = false,
            )
        }

        compose.onNodeWithText(closeLabel).assertIsFocused()
        compose.onNodeWithText(watchChannelLabel).assertDoesNotExist()
    }

    /** The deferred clear of BUG-S9-06-01-01: the dialog takes the focus back. */
    @Test
    fun whenTheFocusSystemClearsTheFocus_theDialogReclaimsIt() {
        lateinit var focusManager: FocusManager
        compose.setContent {
            focusManager = LocalFocusManager.current
            ProgrammeSheetTv(
                sheet = sheet,
                now = Instant.parse("2026-09-24T20:30:00Z"),
                onClose = {},
                onWatch = {},
                onTimePassed = {},
            )
        }

        compose.onNodeWithText(watchLabel).assertIsFocused()

        compose.runOnIdle { focusManager.clearFocus() }
        compose.waitForIdle()

        compose.onNodeWithText(watchLabel).assertIsFocused()
    }

    /** ◀ ▶ move between the two buttons; nothing reaches what is drawn behind. */
    @Test
    fun theFocusCannotEscapeTheDialog() {
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().testTag("guide-behind").focusable())
                ProgrammeSheetTv(
                    sheet = sheet,
                    now = Instant.parse("2026-09-24T20:30:00Z"),
                    onClose = {},
                    onWatch = {},
                    onTimePassed = {},
                )
            }
        }

        compose.onNodeWithText(watchLabel).assertIsFocused()

        compose.onNodeWithText(watchLabel).performKeyInput { pressKey(Key.DirectionUp) }
        compose.onNodeWithText(watchLabel).assertIsFocused()
        compose.onNodeWithText(watchLabel).performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNodeWithText(watchLabel).assertIsFocused()
        compose.onNodeWithText(watchLabel).performKeyInput { pressKey(Key.DirectionRight) }
        compose.onNodeWithText(closeLabel).assertIsFocused()
        compose.onNodeWithText(closeLabel).performKeyInput { pressKey(Key.DirectionRight) }
        compose.onNodeWithText(closeLabel).assertIsFocused()
        compose.onNodeWithText(closeLabel).performKeyInput { pressKey(Key.DirectionLeft) }
        compose.onNodeWithText(watchLabel).assertIsFocused()

        compose.onNodeWithTag("guide-behind").assertIsNotFocused()
    }
}
