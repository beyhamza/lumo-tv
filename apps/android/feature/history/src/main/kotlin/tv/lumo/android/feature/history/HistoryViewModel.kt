package tv.lumo.android.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import tv.lumo.android.core.data.ActiveSourceState
import tv.lumo.android.core.data.LumoError
import tv.lumo.android.core.data.LumoResult
import tv.lumo.android.core.data.model.Channel
import tv.lumo.android.core.data.model.ContinueItem
import tv.lumo.android.core.data.model.VodItem
import tv.lumo.android.core.data.repository.ActiveSourceRepository
import tv.lumo.android.core.data.repository.WatchHistoryRepository
import tv.lumo.android.core.data.repository.WatchedTitles

/**
 * The History tab of the television's library (S21-02): the titles in progress,
 * the channels watched recently and the finished films of the **active source**.
 *
 * The three sections are drawn together, once both reads have answered: a section
 * that arrived late above the focused one would push it down under the remote.
 * A later read refreshes in place, and a failed one keeps what is on screen.
 */
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val history: WatchHistoryRepository,
    private val activeSource: ActiveSourceRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(HistoryState())
    val state: StateFlow<HistoryState> = _state.asStateFlow()

    private var reading: Job? = null

    init {
        viewModelScope.launch {
            history.recentChannels().collect { channels -> _state.update { it.copy(accountChannels = channels) } }
        }
        viewModelScope.launch {
            activeSource.state
                .map { source ->
                    when (source) {
                        ActiveSourceState.Loading -> HistoryState()
                        is ActiveSourceState.Selected -> HistoryState(sourceId = source.sourceId)
                        else -> HistoryState(phase = HistoryPhase.NoSource)
                    }
                }
                .distinctUntilChanged()
                .collect { fresh ->
                    reading?.cancel()
                    _state.update { fresh.copy(accountChannels = it.accountChannels) }
                    if (fresh.sourceId != null) read()
                }
        }
    }

    /** Back on screen: a film just finished has changed section. */
    fun refresh() {
        if (_state.value.sourceId == null || reading?.isActive == true) return
        read()
    }

    private fun read() {
        val sourceId = _state.value.sourceId ?: return
        reading = viewModelScope.launch {
            // Its failure is not reported: the cache answers, as on the home screen.
            val channels = launch { history.refreshRecentChannels() }
            var result: LumoResult<WatchedTitles>? = null
            val titles = launch { result = history.watched(sourceId) }
            joinAll(channels, titles)

            _state.update { state ->
                if (state.sourceId != sourceId) return@update state
                when (val answer = result) {
                    is LumoResult.Success -> state.copy(
                        phase = HistoryPhase.Ready,
                        inProgress = answer.value.inProgress,
                        finishedFilms = answer.value.finishedFilms,
                        failure = null,
                    )
                    is LumoResult.Failure -> state.copy(
                        phase = HistoryPhase.Ready,
                        failure = if (answer.error is LumoError.Offline) HistoryFailure.Offline else HistoryFailure.Other,
                    )
                    null -> state
                }
            }
        }
    }
}

enum class HistoryPhase {
    /** Nothing to show yet. Never drawn as an empty history. */
    Loading,
    Ready,
    NoSource,
}

/** Why the titles could not be read. The channels come from the cache and stay. */
enum class HistoryFailure { Offline, Other }

data class HistoryState(
    val sourceId: String? = null,
    val phase: HistoryPhase = HistoryPhase.Loading,
    val inProgress: List<ContinueItem> = emptyList(),
    /** The account's channels, every source; what is drawn is [channels]. */
    val accountChannels: List<Channel> = emptyList(),
    val finishedFilms: List<VodItem> = emptyList(),
    val failure: HistoryFailure? = null,
) {
    /** The channels of the source being browsed (US-018). */
    val channels: List<Channel> get() = accountChannels.filter { it.sourceId == sourceId }

    val nothing: Boolean get() = inProgress.isEmpty() && channels.isEmpty() && finishedFilms.isEmpty()

    /** Every card, in reading order: what the focus can be given to. */
    val keys: List<String>
        get() = inProgress.map { it.key } + channels.map { channelKey(it.id) } + finishedFilms.map { finishedKey(it.id) }
}

internal fun channelKey(id: String): String = "channel:$id"

/** Not `film:`, the key of a film in progress: the same film may be started again. */
internal fun finishedKey(id: String): String = "finished:$id"
