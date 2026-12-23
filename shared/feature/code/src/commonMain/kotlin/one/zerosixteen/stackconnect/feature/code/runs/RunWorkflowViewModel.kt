package one.zerosixteen.stackconnect.feature.code.runs

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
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
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeWorkflow
import one.zerosixteen.stackconnect.core.model.CodeWorkflowInput
import one.zerosixteen.stackconnect.core.model.CodeWorkflowInputKind
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors.Operation
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.Problem
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.lacksPermission
import one.zerosixteen.stackconnect.feature.code.common.toProblem
import one.zerosixteen.stackconnect.feature.code.refs.RefRow
import one.zerosixteen.stackconnect.feature.code.refs.toRow
import kotlin.time.Clock

/** An input of a workflow with what was typed or chosen: `true` and `false` for a switch. */
@Immutable
class RunInput(val input: CodeWorkflowInput) {
    private val start = input.defaultValue.orEmpty().ifEmpty { if (input.kind == CodeWorkflowInputKind.BOOLEAN) "false" else "" }
    val value = TextFieldState(start)
    val text: String get() = value.text.toString()
    val isChanged: Boolean get() = text != start
}

/** A variable of a pipeline. Its value may be a secret: it is only sent. */
@Immutable
class RunVariable(val id: Int) {
    val key = TextFieldState()
    val value = TextFieldState()
}

@Immutable
data class RunWorkflowState(
    val host: CodeHostKind,
    val reference: CodeRef,
    val branches: Part<List<RefRow>> = Part(),
    val workflows: Part<List<CodeWorkflow>> = Part(),
    val workflow: CodeWorkflow? = null,
    val inputs: List<RunInput> = emptyList(),
    val variables: List<RunVariable> = emptyList(),
    /** Names of the inputs the host would not take; empty until the user tried to run it. */
    val wrong: Set<String> = emptySet(),
    val isStarting: Boolean = false,
    val startProblem: Problem? = null,
) {
    val hasChanges: Boolean
        get() = inputs.any { it.isChanged } || variables.any { it.key.text.isNotEmpty() || it.value.text.isNotEmpty() }
}

/** Starts a workflow or a pipeline by hand. */
class RunWorkflowViewModel(
    target: RepositoryRef,
    reference: CodeRef,
    hosts: CodeHosts,
    private val rules: CodeHostRules,
    private val store: RunStore,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_RUN_WORKFLOW, target) {
    private val current = MutableStateFlow(RunWorkflowState(host, reference))
    val state: StateFlow<RunWorkflowState> = current.asStateFlow()
    private var nextVariable = 0
    private var hasTried = false
    private var loading: Job? = null

    init {
        loadWorkflows()
        viewModelScope.launch {
            val branches = ask { history.branches(it) }.map { list -> list.map { it.toRow() } }
            current.update { state ->
                // The tag whose runs are open is no branch, and can run too.
                val here = RefRow(reference).takeIf { row -> branches.getOrNull().orEmpty().none { it.reference == row.reference } }
                val rows = listOfNotNull(here) + branches.getOrNull().orEmpty()
                state.copy(branches = Part(rows, isLoading = false))
            }
        }
        viewModelScope.launch {
            current.map { it.inputs }.distinctUntilChanged().collectLatest { inputs ->
                snapshotFlow { inputs.map { it.text } }.collectLatest {
                    if (hasTried) {
                        val _ = validate()
                    }
                }
            }
        }
    }

    fun loadWorkflows() {
        loading?.cancel()
        current.update { it.copy(workflows = it.workflows.loading()) }
        loading = viewModelScope.launch {
            val reference = current.value.reference
            val workflows = ask { pipelines.workflows(it, reference) }
            current.update { it.copy(workflows = it.workflows.with(workflows, host)) }
            workflows.getOrNull()?.let { all -> select(all.firstOrNull { it.id == current.value.workflow?.id } ?: all.firstOrNull()) }
        }
    }

    fun setBranch(branch: RefRow) {
        if (branch.reference == current.value.reference) return
        current.update { it.copy(reference = branch.reference, workflows = Part(), startProblem = null) }
        loadWorkflows()
    }

    fun setWorkflow(workflow: CodeWorkflow) {
        if (workflow.id != current.value.workflow?.id) select(workflow)
    }

    private fun select(workflow: CodeWorkflow?) {
        hasTried = false
        current.update {
            it.copy(
                workflow = workflow,
                inputs = workflow?.inputs.orEmpty().map(::RunInput),
                variables = emptyList(),
                wrong = emptySet(),
                startProblem = null,
            )
        }
    }

    fun set(input: RunInput, value: String) = input.value.setTextAndPlaceCursorAtEnd(value)

    fun addVariable() {
        tap(AnalyticsButton.ADD_VARIABLE)
        current.update { it.copy(variables = it.variables + RunVariable(nextVariable++)) }
    }

    fun removeVariable(variable: RunVariable) {
        tap(AnalyticsButton.REMOVE_VARIABLE)
        current.update { it.copy(variables = it.variables - variable) }
    }

    private suspend fun validate(): Boolean {
        val wrong = current.value.inputs
            .filterNot { rules.inputAccepts(it.input, it.text) }
            .map { it.input.name }
            .toSet()
        current.update { it.copy(wrong = wrong) }
        return wrong.isEmpty()
    }

    /** Only what has a value is sent; of two variables with one name, the last. */
    private fun RunWorkflowState.values(): Map<String, String> =
        inputs.filter { it.text.isNotEmpty() }.associate { it.input.name to it.text } +
            variables.filter { it.key.text.isNotBlank() }.associate {
                it.key.text
                    .toString()
                    .trim() to it.value.text.toString()
            }

    fun start(onStarted: (run: CodePipelineRun?, workflow: String) -> Unit) {
        val form = current.value
        val workflow = form.workflow ?: return
        if (form.isStarting) return
        tap(AnalyticsButton.START_RUN)
        hasTried = true
        current.update { it.copy(isStarting = true, startProblem = null) }
        viewModelScope.launch {
            if (validate()) {
                send(form, workflow, onStarted)
            } else {
                current.update { it.copy(isStarting = false) }
            }
        }
    }

    private fun send(form: RunWorkflowState, workflow: CodeWorkflow, onStarted: (CodePipelineRun?, String) -> Unit) {
        val values = form.values()
        val since = Clock.System.now()
        val known = store.idsOf(target)
        write<CodePipelineRun?>(
            CodeHostWrite.PIPELINES,
            AnalyticsAction.RUN_WORKFLOW,
            Operation.CHANGE_RUN,
            mapOf(AnalyticsParameterKey.KIND to host.raw.analytics, AnalyticsParameterKey.COUNT to values.size.analytics),
            onFailure = { error ->
                val problem = error.toProblem(host, Operation.CHANGE_RUN).takeUnless { error.lacksPermission }
                current.update { it.copy(isStarting = false, startProblem = problem) }
            },
            recover = {
                ask { Outcome.Success(startedRun(it, form.reference, workflow.id, known, since)) }.getOrNull()?.let { Outcome.Success(it) }
            },
            handles = { !it.lacksPermission },
            change = { pipelines.dispatch(it, workflow, form.reference, values) },
        ) { run ->
            current.update { it.copy(isStarting = false) }
            onStarted(run, workflow.name)
        }
    }
}
