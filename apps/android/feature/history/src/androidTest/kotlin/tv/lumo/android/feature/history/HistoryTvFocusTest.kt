package tv.lumo.android.feature.history

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.lumo.android.core.data.model.Channel
import tv.lumo.android.core.designsystem.theme.LumoTvTheme

/** Where the focus lands on the library's History tab (S21-02). Fictional channels. */
@RunWith(AndroidJUnit4::class)
class HistoryTvFocusTest {

    @get:Rule
    val compose = createComposeRule()

    private var shown by mutableStateOf(true)

    @Test
    fun arrivalFocusesTheFirstCard() {
        launch(focusOnArrival = true)
        compose.onNodeWithText("Channel 0").assertIsFocused()
    }

    @Test
    fun openedByATabTheContentLeavesTheFocusAlone() {
        launch(focusOnArrival = false)
        compose.onNodeWithText("Channel 0").assertIsNotFocused()
    }

    @Test
    fun aReturnFocusesTheCardThatWasOpened() {
        launch(focusOnArrival = true)
        val card = compose.onNodeWithText("Channel 2")
        card.performSemanticsAction(SemanticsActions.RequestFocus)
        card.performClick()

        shown = false
        compose.waitForIdle()
        shown = true
        compose.waitForIdle()

        compose.onNodeWithText("Channel 2").assertIsFocused()
    }

    private fun launch(focusOnArrival: Boolean) {
        val state = HistoryState(
            sourceId = "source-1",
            phase = HistoryPhase.Ready,
            accountChannels = List(4) {
                Channel("c$it", "source-1", null, "Channel $it", null, null, null, false)
            },
        )
        compose.setContent {
            val holder = rememberSaveableStateHolder()
            LumoTvTheme {
                if (shown) {
                    holder.SaveableStateProvider("history") {
                        HistoryTvContent(state, HistoryActions({}, {}, { _, _ -> }), {}, focusOnArrival = focusOnArrival)
                    }
                }
            }
        }
        compose.waitForIdle()
    }
}
