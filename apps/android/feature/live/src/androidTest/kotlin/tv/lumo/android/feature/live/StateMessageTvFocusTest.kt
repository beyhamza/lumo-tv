package tv.lumo.android.feature.live

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.lumo.android.core.designsystem.component.LumoTvButton
import tv.lumo.android.core.designsystem.component.LumoTvStateMessage
import tv.lumo.android.core.designsystem.theme.LumoTvTheme

/**
 * Where the remote lands on a full-screen message (S21-04). The message starts at the
 * content's left edge, under the **open** rail: its first button ends before the rail
 * does, and a plain focus search skips it.
 */
@RunWith(AndroidJUnit4::class)
class StateMessageTvFocusTest {

    @get:Rule
    val compose = createComposeRule()

    private fun show(takesFocus: Boolean) = compose.setContent {
        LumoTvTheme {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().padding(start = 42.dp)) {
                    LumoTvStateMessage(
                        title = "Outage",
                        body = "Body",
                        actionLabel = "Retry",
                        secondaryActionLabel = "Change source",
                        takesFocus = takesFocus,
                    )
                }
                // The rail's entry, open: wider than the space kept for the shut one.
                LumoTvButton(text = "Rail", onClick = {}, modifier = Modifier.width(130.dp))
            }
        }
    }

    @Test
    fun right_from_the_open_rail_lands_on_the_primary_action() {
        show(takesFocus = false)
        compose.onNodeWithText("Rail").requestFocus()
        compose.onNodeWithText("Retry").assertIsNotFocused()

        compose.onNodeWithText("Rail").performKeyInput { pressKey(Key.DirectionRight) }
        compose.onNodeWithText("Retry").assertIsFocused()

        compose.onNodeWithText("Retry").performKeyInput { pressKey(Key.DirectionRight) }
        compose.onNodeWithText("Change source").assertIsFocused()
    }

    @Test
    fun the_primary_action_takes_the_focus_on_arrival_when_asked() {
        show(takesFocus = true)
        compose.waitForIdle()
        compose.onNodeWithText("Retry").assertIsFocused()
    }
}
