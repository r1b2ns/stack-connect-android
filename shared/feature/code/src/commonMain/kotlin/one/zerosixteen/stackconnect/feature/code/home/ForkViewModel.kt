package one.zerosixteen.stackconnect.feature.code.home

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.selected
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.CodeForkDestination
import one.zerosixteen.stackconnect.core.model.CodeForkDestinationKind
import one.zerosixteen.stackconnect.core.model.CodeForkRequest
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.providers.codehosts.namespace
import one.zerosixteen.stackconnect.feature.code.browsing.with
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.Problem
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.lacksPermission
import one.zerosixteen.stackconnect.feature.code.common.toProblem
import one.zerosixteen.stackconnect.feature.code.diff.change

/** Where the fork is, from the form to the repository that opens. */
@Immutable
sealed interface ForkPhase {
    data object Editing : ForkPhase

    data object Creating : ForkPhase

    data class Done(val id: String, val path: String) : ForkPhase

    data class Failed(val problem: Problem) : ForkPhase
}

@Immutable
data class ForkState(
    val host: CodeHostKind,
    val sourceName: String = "",
    val destinations: Part<List<CodeForkDestination>> = Part(),
    val selected: CodeForkDestination? = null,
    val defaultBranchOnly: Boolean = true,
    val phase: ForkPhase = ForkPhase.Editing,
    /** Shown after a try to create it. */
    val showsNameError: Boolean = false,
) {
    val canPickBranches: Boolean get() = host != CodeHostKind.AZURE_DEV_OPS
}

class ForkViewModel(hosts: CodeHosts, tracker: AnalyticsTracker, target: RepositoryRef) :
    RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_FORK, target) {
    val name = TextFieldState()
    private val current = MutableStateFlow(ForkState(target.host))
    val state: StateFlow<ForkState> = current.asStateFlow()

    /** A name that was not typed follows the destination. */
    private var suggestedName = ""

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            current.update { it.copy(destinations = it.destinations.loading()) }
            val outcome = ask { repository ->
                current.update { it.copy(sourceName = repository.name) }
                repositories.forkDestinations(repository)
            }
            current.update { it.copy(destinations = it.destinations.with(outcome, host)) }
            outcome.getOrNull()?.firstOrNull { !it.isDisabled }?.let(::choose)
        }
    }

    fun select(destination: CodeForkDestination) {
        tap(
            AnalyticsButton.FORK_DESTINATION,
            details = mapOf(
                AnalyticsParameterKey.KIND to destination.kind.name
                    .lowercase()
                    .analytics,
            ),
        )
        choose(destination)
    }

    private fun choose(destination: CodeForkDestination) {
        val source = current.value.sourceName
        val suggestion = if (destination.isSource) "$source-fork" else source
        if (name.text.isEmpty() || name.text.toString() == suggestedName) name.setTextAndPlaceCursorAtEnd(suggestion)
        suggestedName = suggestion
        current.update { it.copy(selected = destination) }
    }

    fun setDefaultBranchOnly(isOn: Boolean) {
        tap(AnalyticsButton.FORK_DEFAULT_BRANCH_ONLY, details = mapOf(AnalyticsParameterKey.ENABLED to isOn.analytics))
        current.update { it.copy(defaultBranchOnly = isOn) }
    }

    fun create() {
        if (isWriting.value || current.value.phase is ForkPhase.Done) return
        val destination = current.value.selected ?: return
        val typed = name.text.trim().toString()
        if (!isValidName(typed)) {
            current.update { it.copy(showsNameError = true) }
            return
        }
        tap(AnalyticsButton.CREATE_FORK)
        current.update { it.copy(phase = ForkPhase.Creating, showsNameError = false) }
        write(
            CodeHostWrite.DISCOVERY,
            AnalyticsAction.FORK_REPOSITORY,
            onFailure = { error ->
                val phase = if (error.lacksPermission) ForkPhase.Editing else ForkPhase.Failed(error.toProblem(host))
                current.update { it.copy(phase = phase) }
            },
            change = { repository ->
                val request = CodeForkRequest(
                    namespace = destination.id.takeIf { destination.kind != CodeForkDestinationKind.PERSONAL },
                    name = typed,
                    defaultBranchOnly = current.value.canPickBranches && current.value.defaultBranchOnly,
                )
                when (val fork = repositories.fork(repository, request)) {
                    is Outcome.Success -> repositories.waitForFork(fork.value)
                    is Outcome.Failure -> fork
                }
            },
        ) { fork ->
            hosts.remember(accountId, fork)
            current.update { it.copy(phase = ForkPhase.Done(fork.id, fork.fullPath)) }
        }
    }

    fun edit() = current.update { it.copy(phase = ForkPhase.Editing) }

    companion object {
        fun isValidName(name: String): Boolean = name.isNotEmpty() && '/' !in name
    }
}
