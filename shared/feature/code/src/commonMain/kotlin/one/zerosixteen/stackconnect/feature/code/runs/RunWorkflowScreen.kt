package one.zerosixteen.stackconnect.feature.code.runs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackDropdownField
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeWorkflow
import one.zerosixteen.stackconnect.core.model.CodeWorkflowInput
import one.zerosixteen.stackconnect.core.model.CodeWorkflowInputKind
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_write_run_add_variable
import one.zerosixteen.stackconnect.core.resources.code_write_run_enter_number
import one.zerosixteen.stackconnect.core.resources.code_write_run_fill_required
import one.zerosixteen.stackconnect.core.resources.code_write_run_github_footnote
import one.zerosixteen.stackconnect.core.resources.code_write_run_inputs
import one.zerosixteen.stackconnect.core.resources.code_write_run_no_workflows
import one.zerosixteen.stackconnect.core.resources.code_write_run_no_workflows_azure
import one.zerosixteen.stackconnect.core.resources.code_write_run_no_workflows_github
import one.zerosixteen.stackconnect.core.resources.code_write_run_no_workflows_gitlab
import one.zerosixteen.stackconnect.core.resources.code_write_run_pipeline
import one.zerosixteen.stackconnect.core.resources.code_write_run_remove_variable
import one.zerosixteen.stackconnect.core.resources.code_write_run_run_on
import one.zerosixteen.stackconnect.core.resources.code_write_run_title_pipeline
import one.zerosixteen.stackconnect.core.resources.code_write_run_title_workflow
import one.zerosixteen.stackconnect.core.resources.code_write_run_variables
import one.zerosixteen.stackconnect.core.resources.code_write_run_variables_azure
import one.zerosixteen.stackconnect.core.resources.code_write_run_variables_gitlab
import one.zerosixteen.stackconnect.core.resources.code_write_run_workflow
import one.zerosixteen.stackconnect.core.resources.key
import one.zerosixteen.stackconnect.core.resources.value
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.history.summary
import one.zerosixteen.stackconnect.feature.code.list.host
import one.zerosixteen.stackconnect.feature.code.refs.BranchField
import one.zerosixteen.stackconnect.feature.code.refs.RefRow
import one.zerosixteen.stackconnect.feature.code.refs.previewBranches
import org.jetbrains.compose.resources.stringResource

@Immutable
internal class RunWorkflowActions(
    val onClose: () -> Unit,
    val onWorkflow: (CodeWorkflow) -> Unit,
    val onBranch: (RefRow) -> Unit,
    val onSet: (RunInput, String) -> Unit,
    val onAddVariable: () -> Unit,
    val onRemoveVariable: (RunVariable) -> Unit,
    val onStart: () -> Unit,
    val onRetry: () -> Unit,
)

@Composable
internal fun RunWorkflowScreen(state: RunWorkflowState, actions: RunWorkflowActions) {
    val isGitHub = state.host == CodeHostKind.GITHUB
    StackFormDialog(
        stringResource(if (isGitHub) Res.string.code_write_run_title_workflow else Res.string.code_write_run_title_pipeline),
        onClose = { if (!state.isStarting) actions.onClose() },
        confirmText = null,
        onConfirm = {},
        hasChanges = state.hasChanges && !state.isStarting,
        bottomBar = {
            if (state.workflow != null && !state.workflows.isLoading) {
                StackFlowActions(
                    stringResource(Res.string.code_write_run_run_on, state.reference.name),
                    actions.onStart,
                    isPrimaryBusy = state.isStarting,
                )
            }
        },
    ) { padding ->
        StackFormColumn(padding) {
            val isEnabled = !state.isStarting
            BranchField(
                state.branches,
                state.branches.value?.firstOrNull { it.reference == state.reference } ?: RefRow(state.reference),
                actions.onBranch,
                enabled = isEnabled,
            )
            val workflows = state.workflows.value
            when {
                state.workflows.isLoading -> StackLoading(Modifier.fillMaxWidth().padding(Spacing.l))
                state.workflows.problem != null -> ProblemRow(state.workflows.problem, onRetry = actions.onRetry)
                workflows.isNullOrEmpty() -> NothingToRun(state.host)
                else -> Form(state, workflows, isEnabled, actions)
            }
            state.startProblem?.let { ProblemRow(it) }
        }
    }
}

@Composable
private fun NothingToRun(host: CodeHostKind) = StackMessageCard(
    stringResource(
        when (host) {
            CodeHostKind.GITLAB -> Res.string.code_write_run_no_workflows_gitlab
            CodeHostKind.AZURE_DEV_OPS -> Res.string.code_write_run_no_workflows_azure
            else -> Res.string.code_write_run_no_workflows_github
        },
    ),
    title = stringResource(Res.string.code_write_run_no_workflows),
)

@Composable
private fun Form(state: RunWorkflowState, workflows: List<CodeWorkflow>, isEnabled: Boolean, actions: RunWorkflowActions) {
    val isGitHub = state.host == CodeHostKind.GITHUB
    StackDropdownField(
        stringResource(if (isGitHub) Res.string.code_write_run_workflow else Res.string.code_write_run_pipeline),
        workflows,
        state.workflow,
        CodeWorkflow::name,
        actions.onWorkflow,
        supportingText = stringResource(Res.string.code_write_run_github_footnote).takeIf { isGitHub },
        enabled = isEnabled,
    )
    if (state.inputs.isNotEmpty()) {
        StackSectionHeader(stringResource(Res.string.code_write_run_inputs))
        state.inputs.forEach { input -> InputField(input, input.input.name in state.wrong, isEnabled) { actions.onSet(input, it) } }
    }
    if (state.workflow?.acceptsVariables == true) Variables(state, isEnabled, actions)
}

/** The name is the one of the workflow's file, in every language. */
@Composable
private fun InputField(field: RunInput, isWrong: Boolean, isEnabled: Boolean, onSet: (String) -> Unit) {
    val input = field.input
    val summary = input.summary?.ifBlank { null }
    val isNumber = input.kind == CodeWorkflowInputKind.NUMBER
    val error = stringResource(
        if (isNumber && field.text.isNotEmpty()) Res.string.code_write_run_enter_number else Res.string.code_write_run_fill_required,
    ).takeIf { isWrong }
    when {
        input.kind == CodeWorkflowInputKind.BOOLEAN -> StackToggleRow(
            input.name,
            field.text == "true",
            { onSet(it.toString()) },
            subtitle = summary,
            enabled = isEnabled,
            position = RowPosition(0, 1),
        )

        input.kind == CodeWorkflowInputKind.CHOICE && input.options.isNotEmpty() -> StackDropdownField(
            input.name,
            input.options,
            field.text.takeIf { it in input.options },
            { it },
            onSet,
            supportingText = summary,
            errorText = error,
            enabled = isEnabled,
        )

        else -> StackTextField(
            field.value,
            input.name + if (input.isRequired) " *" else "",
            supportingText = summary,
            errorText = error,
            enabled = isEnabled,
            maxLines = 1,
            // Not the decimal keyboard: some have no minus.
            keyboardOptions = KeyboardOptions(
                KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = if (isNumber) KeyboardType.Number else KeyboardType.Text,
                imeAction = ImeAction.Next,
            ),
        )
    }
}

@Composable
private fun Variables(state: RunWorkflowState, isEnabled: Boolean, actions: RunWorkflowActions) = Column(
    verticalArrangement = Arrangement.spacedBy(Spacing.m),
) {
    StackSectionHeader(stringResource(Res.string.code_write_run_variables))
    val options = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Next)
    state.variables.forEach { variable ->
        key(variable.id) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                val half = Modifier.weight(1f)
                StackTextField(
                    variable.key,
                    stringResource(Res.string.key),
                    half,
                    enabled = isEnabled,
                    isMonospaced = true,
                    keyboardOptions = options,
                )
                StackTextField(
                    variable.value,
                    stringResource(Res.string.value),
                    half,
                    enabled = isEnabled,
                    isMonospaced = true,
                    keyboardOptions = options,
                )
                StackIconButton(
                    StackIcons.Delete,
                    stringResource(Res.string.code_write_run_remove_variable),
                    { actions.onRemoveVariable(variable) },
                    enabled = isEnabled,
                )
            }
        }
    }
    StackButton(
        stringResource(Res.string.code_write_run_add_variable),
        actions.onAddVariable,
        emphasis = ButtonEmphasis.TONAL,
        icon = StackIcons.Add,
        enabled = isEnabled,
    )
    StackSectionFooter(
        stringResource(
            if (state.host ==
                CodeHostKind.GITLAB
            ) {
                Res.string.code_write_run_variables_gitlab
            } else {
                Res.string.code_write_run_variables_azure
            },
        ),
    )
}

private val previewInputs = listOf(
    CodeWorkflowInput("version", "The version to release", CodeWorkflowInputKind.TEXT, isRequired = true),
    CodeWorkflowInput("track", null, CodeWorkflowInputKind.CHOICE, "beta", listOf("beta", "production")),
    CodeWorkflowInput("dry_run", "Builds without uploading", CodeWorkflowInputKind.BOOLEAN),
)
private val previewWorkflow = CodeWorkflow("1", "Release", inputs = previewInputs)
private val previewState = RunWorkflowState(
    CodeHostKind.GITHUB,
    previewBranches.first().reference,
    Part(previewBranches, isLoading = false),
    Part(listOf(previewWorkflow), isLoading = false),
    previewWorkflow,
    previewInputs.map(::RunInput),
    wrong = setOf("version"),
)
private val noActions = RunWorkflowActions({}, {}, {}, { _, _ -> }, {}, {}, {}, {})

@StackScreenPreview
@Composable
private fun RunWorkflowPreview() = PreviewTheme { RunWorkflowScreen(previewState, noActions) }

@StackScreenPreview
@Composable
private fun RunPipelinePreview() = PreviewTheme {
    val pipeline = CodeWorkflow("1", "Pipeline", acceptsVariables = true)
    val state = previewState.copy(
        host = CodeHostKind.GITLAB,
        workflows = Part(listOf(pipeline), isLoading = false),
        workflow = pipeline,
        inputs = emptyList(),
        variables = listOf(RunVariable(0)),
    )
    RunWorkflowScreen(state, noActions)
}
