package tv.lumo.android.feature.history

import com.google.common.truth.Truth.assertThat
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import tv.lumo.android.core.data.ActiveSourceState
import tv.lumo.android.core.data.LumoError
import tv.lumo.android.core.data.LumoResult
import tv.lumo.android.core.data.model.Channel
import tv.lumo.android.core.data.model.VodItem
import tv.lumo.android.core.data.repository.ActiveSourceRepository
import tv.lumo.android.core.data.repository.WatchHistoryRepository
import tv.lumo.android.core.data.repository.WatchedTitles

/** The library's History tab (S21-02): never an empty history that is only a failure. */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {

    private val scheduler = TestCoroutineScheduler()
    private val repo = FakeHistory()
    private val active = FakeActiveSource()

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher(scheduler))

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `loading is not an empty history`() = runTest(scheduler) {
        val gate = CompletableDeferred<Unit>()
        repo.gate = gate
        val vm = HistoryViewModel(repo, active)
        advanceUntilIdle()
        assertThat(vm.state.value.phase).isEqualTo(HistoryPhase.Loading)

        gate.complete(Unit)
        advanceUntilIdle()
        assertThat(vm.state.value.phase).isEqualTo(HistoryPhase.Ready)
        assertThat(vm.state.value.nothing).isTrue()
    }

    @Test
    fun `only the channels of the active source`() = runTest(scheduler) {
        repo.channels.value = listOf(channel("a", "source-1"), channel("b", "source-2"))
        val vm = HistoryViewModel(repo, active)
        advanceUntilIdle()
        assertThat(vm.state.value.channels.map { it.id }).containsExactly("a")

        active.active.value = selected("source-2")
        advanceUntilIdle()
        assertThat(vm.state.value.channels.map { it.id }).containsExactly("b")
        assertThat(repo.asked).containsExactly("source-1", "source-2").inOrder()
    }

    @Test
    fun `a failed refresh keeps what is on screen and says so`() = runTest(scheduler) {
        repo.answer = LumoResult.Success(WatchedTitles(emptyList(), listOf(film("f"))))
        val vm = HistoryViewModel(repo, active)
        advanceUntilIdle()

        repo.answer = LumoResult.Failure(LumoError.Offline(IOException("no network")))
        vm.refresh()
        advanceUntilIdle()

        assertThat(vm.state.value.finishedFilms.map { it.id }).containsExactly("f")
        assertThat(vm.state.value.failure).isEqualTo(HistoryFailure.Offline)
    }

    @Test
    fun `no source is its own state`() = runTest(scheduler) {
        active.active.value = ActiveSourceState.None
        val vm = HistoryViewModel(repo, active)
        advanceUntilIdle()

        assertThat(vm.state.value.phase).isEqualTo(HistoryPhase.NoSource)
        assertThat(repo.asked).isEmpty()
    }

    @Test
    fun `an empty section takes no place in the page`() {
        val state = HistoryState(
            sourceId = "source-1",
            accountChannels = listOf(channel("a", "source-1")),
            finishedFilms = listOf(film("f")),
        )
        assertThat(state.sectionOf(channelKey("a"))).isEqualTo(0)
        assertThat(state.sectionOf(finishedKey("f"))).isEqualTo(1)
    }

    @Test
    fun `no time left and no bar without a known length`() {
        assertThat(minutesLeft(1_000, null)).isNull()
        assertThat(fractionOf(1_000, null)).isNull()
        assertThat(fractionOf(0, 100)).isNull()
        assertThat(minutesLeft(0, 30_000)).isEqualTo(1)
        assertThat(minutesLeft(600_000, 3_600_000)).isEqualTo(50)
        assertThat(fractionOf(25, 100)).isEqualTo(0.25f)
    }

    private class FakeHistory : WatchHistoryRepository {
        val channels = MutableStateFlow<List<Channel>>(emptyList())
        var answer: LumoResult<WatchedTitles> = LumoResult.Success(WatchedTitles(emptyList(), emptyList()))
        var gate: CompletableDeferred<Unit>? = null
        val asked = mutableListOf<String>()

        override fun recentChannels(): Flow<List<Channel>> = channels
        override suspend fun refreshRecentChannels(): LumoResult<Unit> = LumoResult.Success(Unit)
        override suspend fun watched(sourceId: String): LumoResult<WatchedTitles> {
            asked += sourceId
            gate?.await()
            return answer
        }
    }

    private class FakeActiveSource : ActiveSourceRepository {
        val active = MutableStateFlow(selected("source-1"))
        override val state: StateFlow<ActiveSourceState> = active
        override val accountId: Flow<String?> = MutableStateFlow("account-1")
        override suspend fun select(sourceId: String) = Unit
        override suspend fun refresh() = Unit
        override suspend fun onSourceGone(sourceId: String) = Unit
    }
}

private fun selected(id: String): ActiveSourceState =
    ActiveSourceState.Selected(id, source = null, sources = emptyList())

private fun film(id: String) = VodItem(
    id = id,
    sourceId = "source-1",
    categoryId = null,
    name = "Film $id",
    posterUrl = null,
    year = null,
    durationSeconds = null,
    rating = null,
    plot = null,
    isAdult = false,
)

private fun channel(id: String, source: String) = Channel(
    id = id,
    sourceId = source,
    categoryId = null,
    name = "Channel $id",
    logoUrl = null,
    number = null,
    quality = null,
    isAdult = false,
)
