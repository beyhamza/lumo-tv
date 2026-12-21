package tv.lumo.android.feature.search

import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tv.lumo.android.core.data.ActiveSourceState
import tv.lumo.android.core.data.LumoResult
import tv.lumo.android.core.data.model.CataloguePresence
import tv.lumo.android.core.data.model.SearchFilter
import tv.lumo.android.core.data.model.SearchPage
import tv.lumo.android.core.data.model.SearchResults
import tv.lumo.android.core.data.repository.ActiveSourceRepository
import tv.lumo.android.core.data.repository.InMemoryRecentSearchesRepository
import tv.lumo.android.core.data.repository.SearchRepository
import tv.lumo.android.core.designsystem.theme.LumoTvTheme
import tv.lumo.android.feature.search.R as FeatureSearchR

/**
 * The television search's D-pad journey, on a television (S10-05, SR-13, S21-01).
 *
 * <p>Since S21-01 the field is a display and the on-screen keyboard is the input,
 * as the prototype draws it. This test drives the real [SearchTvScreen] over a
 * real [SearchViewModel] whose repository answers "nothing matched", and pins
 * the journey: arrival on `a`, OK types, ▶ from the last column reaches the
 * filters, BACK comes back to the last key, « Tout effacer » empties the text.
 */
@RunWith(AndroidJUnit4::class)
class SearchTvFocusTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val allFilter = context.getString(FeatureSearchR.string.feature_search_tv_filter_all)
    private val clearAll = context.getString(FeatureSearchR.string.feature_search_tv_clear_all)
    private val invitation = context.getString(FeatureSearchR.string.feature_search_invitation)

    /** The screen's engine, kept so a test can submit or observe it. */
    private lateinit var viewModel: SearchViewModel

    /** Arrival seats the focus on the first key and nothing else (SR-13). */
    @Test
    fun onArrivalTheFirstKeyHasTheFocus() {
        launch()

        compose.waitUntil(timeoutMillis = 5_000) { focused("a") }
        compose.onNodeWithText("a").assertIsFocused()
    }

    /** OK on a key types its letter. */
    @Test
    fun okOnAKeyTypesItsLetter() {
        launch()
        compose.waitUntil(timeoutMillis = 5_000) { focused("a") }

        compose.onNodeWithText("a").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()

        compose.runOnIdle { assertEquals("a", viewModel.state.value.query) }
    }

    /** ▶ from the last column of the keyboard reaches the filters, BACK comes back. */
    @Test
    fun rightFromTheLastColumnReachesTheFiltersAndBackReturnsToTheKey() {
        launch()
        compose.waitUntil(timeoutMillis = 5_000) { focused("a") }

        repeat(LAST_COLUMN) {
            compose.onNodeWithText(ROW[it].toString()).performKeyInput { pressKey(Key.DirectionRight) }
            compose.waitForIdle()
        }
        compose.onNodeWithText(ROW[LAST_COLUMN].toString()).assertIsFocused()

        compose.onNodeWithText(ROW[LAST_COLUMN].toString()).performKeyInput { pressKey(Key.DirectionRight) }
        compose.waitForIdle()
        compose.onNodeWithText(allFilter).assertIsFocused()

        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
        compose.onNodeWithText(ROW[LAST_COLUMN].toString()).assertIsFocused()
    }

    /** « Tout effacer » empties the text, and the empty field invites again. */
    @Test
    fun clearAllEmptiesTheQuery() {
        launch()
        typeNoResult()

        compose.onNodeWithText(clearAll).performClick()
        compose.waitForIdle()

        compose.runOnIdle { assertEquals("", viewModel.state.value.query) }
        compose.onNodeWithText(invitation).assertIsDisplayed()
    }

    private fun focused(text: String): Boolean =
        compose.onAllNodes(hasText(text) and isFocused()).fetchSemanticsNodes().isNotEmpty()

    /** Runs the real screen over a view model whose three sections answer empty. */
    private fun launch() {
        val engine = SearchViewModel(EmptySearchRepository(), FakeActiveSource(), InMemoryRecentSearchesRepository())
        viewModel = engine
        compose.setContent {
            LumoTvTheme {
                SearchTvScreen(
                    onPlayChannel = { _, _ -> },
                    onOpenFilm = {},
                    onOpenSeries = {},
                    viewModel = engine,
                )
            }
        }
        compose.waitForIdle()
    }

    /**
     * Puts the screen in the completed global no-result state.
     *
     * The text is set on the engine rather than typed: the question here is where
     * the D-pad seats the focus, and a `performTextInput` would open the platform
     * IME, whose closing commit re-schedules the search and puts the engine back
     * on the virtual clock. The query itself is the unit suite's subject.
     */
    private fun typeNoResult() {
        compose.runOnIdle {
            viewModel.onQueryChanged("zz", composing = false)
            viewModel.onSearchSubmitted()
        }
        compose.waitForIdle()
        compose.waitUntil(timeoutMillis = 5_000) { viewModel.state.value.noResults }
    }

    private companion object {
        const val ROW = "abcdefg"
        const val LAST_COLUMN = 6
    }

    /** Every requested section says "nothing matched" — the global no-result state. */
    private class EmptySearchRepository : SearchRepository {

        override suspend fun search(
            sourceId: String,
            query: String,
            filter: SearchFilter,
            page: Int,
            size: Int,
            present: CataloguePresence,
        ): SearchResults = SearchResults(
            channels = present.channels.takeIf { filter.includes(SearchFilter.Channels) }
                ?.let { LumoResult.Success(SearchPage(emptyList(), 0)) },
            films = present.films.takeIf { filter.includes(SearchFilter.Films) }
                ?.let { LumoResult.Success(SearchPage(emptyList(), 0)) },
            series = present.series.takeIf { filter.includes(SearchFilter.Series) }
                ?.let { LumoResult.Success(SearchPage(emptyList(), 0)) },
        )

        override suspend fun cataloguePresence(sourceId: String): CataloguePresence = CataloguePresence.all
    }

    /** One selected source, signed in; the screen only needs its identifier. */
    private class FakeActiveSource : ActiveSourceRepository {

        private val mutable = MutableStateFlow<ActiveSourceState>(
            ActiveSourceState.Selected(sourceId = "s1", source = null, sources = emptyList()),
        )

        override val state: StateFlow<ActiveSourceState> = mutable.asStateFlow()

        override val accountId: Flow<String?> = flowOf("acc")

        override suspend fun select(sourceId: String) = Unit

        override suspend fun refresh() = Unit

        override suspend fun onSourceGone(sourceId: String) = Unit
    }
}
