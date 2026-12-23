package one.zerosixteen.stackconnect.feature.code.issues

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodeIssue
import one.zerosixteen.stackconnect.core.model.CodeIssueDraft
import one.zerosixteen.stackconnect.core.model.CodeIssueFilter
import one.zerosixteen.stackconnect.core.model.CodeLabel
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors.Operation
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_issues_create_failed
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.Viewers

sealed interface NewIssuePhase {
    data object Editing : NewIssuePhase

    data object Creating : NewIssuePhase

    data class Created(val number: Int, val title: String) : NewIssuePhase
}

@Immutable
data class NewIssueState(
    val host: CodeHostKind,
    val path: String,
    val labels: Part<List<CodeLabel>> = Part.idle(),
    val chosenLabels: Set<String> = emptySet(),
    /** Azure DevOps. */
    val type: String = WORK_ITEM_TYPES.first(),
    /** Who the token belongs to: the only one that can be assigned. */
    val me: CodeHostUser? = null,
    val isMine: Boolean = false,
    val isReadOnly: Boolean = false,
    val showsProblems: Boolean = false,
    val phase: NewIssuePhase = NewIssuePhase.Editing,
)

/** The names are those of the host, in every language. */
internal val WORK_ITEM_TYPES = listOf("Bug", "User Story", "Task", "Feature")

class NewIssueViewModel(
    target: RepositoryRef,
    hosts: CodeHosts,
    private val store: IssueStore,
    private val viewers: Viewers,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_NEW_ISSUE, target) {
    private val current = MutableStateFlow(NewIssueState(host, target.path))
    val state: StateFlow<NewIssueState> = current.asStateFlow()
    val title = TextFieldState()
    val body = TextFieldState()
    val hasChanges: Boolean get() = title.text.isNotBlank() || body.text.isNotBlank()

    init {
        viewModelScope.launch {
            val me = viewers.of(accountId)
            current.update { it.copy(me = me) }
        }
        viewModelScope.launch {
            val denied = hosts.connection(accountId).getOrNull()?.deniedWrites ?: return@launch
            denied.collect { writes -> current.update { it.copy(isReadOnly = CodeHostWrite.ISSUES in writes) } }
        }
        if (!host.isAzure) loadLabels()
    }

    fun loadLabels() {
        viewModelScope.launch {
            current.update { it.copy(labels = it.labels.loading()) }
            val labels = ask { issues.labels(it) }
            current.update { it.copy(labels = it.labels.with(labels, host)) }
        }
    }

    fun toggleLabel(label: CodeLabel) = current.update {
        it.copy(chosenLabels = if (label.name in it.chosenLabels) it.chosenLabels - label.name else it.chosenLabels + label.name)
    }

    fun setType(type: String) = current.update { it.copy(type = type) }

    fun setMine(isMine: Boolean) = current.update { it.copy(isMine = isMine) }

    fun create() {
        val form = current.value
        val name = title.text.toString().trim()
        if (name.isEmpty()) {
            current.update { it.copy(showsProblems = true) }
            return
        }
        if (isWriting.value || form.phase != NewIssuePhase.Editing) return
        current.update { it.copy(phase = NewIssuePhase.Creating, showsProblems = false) }
        val draft = CodeIssueDraft(
            name,
            body.text.toString().trim(),
            form.chosenLabels.toList(),
            listOfNotNull(form.me?.takeIf { form.isMine }?.let { if (host.isAzure) it.displayName ?: it.login else it.login }),
            form.type.takeIf { host.isAzure },
        )
        write(
            CodeHostWrite.ISSUES,
            AnalyticsAction.CREATE_ISSUE,
            Operation.REVIEW,
            mapOf(AnalyticsParameterKey.KIND to host.raw.analytics),
            onFailure = { current.update { it.copy(phase = NewIssuePhase.Editing) } },
            failureTitle = Res.string.code_issues_create_failed,
            recover = { created(draft, newerThan = known()) },
            change = { issues.create(it, draft) },
        ) { issue ->
            store.changed(target, issue)
            current.update { it.copy(phase = NewIssuePhase.Created(issue.number, issue.title)) }
        }
    }

    private fun known(): Int = store.issues.value.keys
        .filter { it.target == target }
        .maxOfOrNull { it.number } ?: 0

    /** After an answer that never came: the issue with these words that was not there before. */
    private suspend fun created(draft: CodeIssueDraft, newerThan: Int): Outcome<CodeIssue>? {
        val filter = if (host.isAzure) CodeIssueFilter.NEW else CodeIssueFilter.OPEN
        return ask { issues.list(it, filter, viewers.of(accountId)) }
            .getOrNull()
            ?.items
            ?.firstOrNull { it.number > newerThan && it.title == draft.title }
            ?.let { Outcome.Success(it) }
    }
}
