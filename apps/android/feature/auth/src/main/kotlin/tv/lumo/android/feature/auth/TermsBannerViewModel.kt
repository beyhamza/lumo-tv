package tv.lumo.android.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tv.lumo.android.core.data.LumoError
import tv.lumo.android.core.data.LumoResult
import tv.lumo.android.core.data.repository.TermsRepository
import tv.lumo.android.core.data.valueOrNull
import tv.lumo.android.network.generated.model.ErrorCode

/**
 * The invitation to accept the terms of use (ADR 0016).
 *
 * Whether to invite is the server's answer. No answer draws no banner: this is an
 * invitation and never a condition, so an outage has nothing to say here.
 */
@HiltViewModel
class TermsBannerViewModel @Inject constructor(
    private val terms: TermsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(TermsBannerState())
    val state: StateFlow<TermsBannerState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            val version = terms.versionToAccept().valueOrNull()
            _state.update { it.copy(versionToAccept = version) }
        }
    }

    /** Off screen: the next account signed in on this phone must not see this one's banner. */
    fun forget() = _state.update { TermsBannerState() }

    fun accept() {
        val current = _state.value
        val version = current.versionToAccept ?: return
        if (current.accepting) return

        _state.update { it.copy(accepting = true, failure = null) }

        viewModelScope.launch {
            when (val result = terms.accept(version)) {
                is LumoResult.Success -> _state.update {
                    TermsBannerState(versionToAccept = result.value)
                }

                is LumoResult.Failure -> {
                    val failure = result.error.asFailure()
                    // Another version came out meanwhile: the banner now names that one.
                    val next = if (failure == TermsBannerFailure.Changed) {
                        terms.versionToAccept().valueOrNull()
                    } else {
                        version
                    }
                    _state.update {
                        it.copy(versionToAccept = next, accepting = false, failure = failure)
                    }
                }
            }
        }
    }
}

data class TermsBannerState(
    /** Null draws nothing. */
    val versionToAccept: UUID? = null,
    val accepting: Boolean = false,
    val failure: TermsBannerFailure? = null,
)

enum class TermsBannerFailure { Changed, NotSaved }

private fun LumoError.asFailure(): TermsBannerFailure =
    if (this is LumoError.Api && code == ErrorCode.LEGAL_VERSION_NOT_CURRENT) {
        TermsBannerFailure.Changed
    } else {
        TermsBannerFailure.NotSaved
    }
