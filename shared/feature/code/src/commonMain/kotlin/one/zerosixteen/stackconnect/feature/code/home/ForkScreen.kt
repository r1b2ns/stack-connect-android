package one.zerosixteen.stackconnect.feature.code.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackDoneState
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.CodeForkDestination
import one.zerosixteen.stackconnect.core.model.CodeForkDestinationKind
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_fork_name_invalid
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.code_fork_creates_path
import one.zerosixteen.stackconnect.core.resources.code_fork_creating_message
import one.zerosixteen.stackconnect.core.resources.code_fork_creating_title
import one.zerosixteen.stackconnect.core.resources.code_fork_default_branch_only
import one.zerosixteen.stackconnect.core.resources.code_fork_destination
import one.zerosixteen.stackconnect.core.resources.code_fork_done_title
import one.zerosixteen.stackconnect.core.resources.code_fork_edit
import one.zerosixteen.stackconnect.core.resources.code_fork_failed_title
import one.zerosixteen.stackconnect.core.resources.code_fork_footer_azure
import one.zerosixteen.stackconnect.core.resources.code_fork_footer_github
import one.zerosixteen.stackconnect.core.resources.code_fork_footer_gitlab
import one.zerosixteen.stackconnect.core.resources.code_fork_name
import one.zerosixteen.stackconnect.core.resources.code_fork_needs_writes
import one.zerosixteen.stackconnect.core.resources.code_fork_no_destinations
import one.zerosixteen.stackconnect.core.resources.code_fork_note_group
import one.zerosixteen.stackconnect.core.resources.code_fork_note_group_source
import one.zerosixteen.stackconnect.core.resources.code_fork_note_namespace
import one.zerosixteen.stackconnect.core.resources.code_fork_note_namespace_source
import one.zerosixteen.stackconnect.core.resources.code_fork_note_organization
import one.zerosixteen.stackconnect.core.resources.code_fork_note_organization_owner
import one.zerosixteen.stackconnect.core.resources.code_fork_note_personal
import one.zerosixteen.stackconnect.core.resources.code_fork_note_personal_owner
import one.zerosixteen.stackconnect.core.resources.code_fork_note_project
import one.zerosixteen.stackconnect.core.resources.code_fork_note_project_source
import one.zerosixteen.stackconnect.core.resources.code_fork_open
import one.zerosixteen.stackconnect.core.resources.code_fork_title
import one.zerosixteen.stackconnect.core.resources.code_new_tag_create
import one.zerosixteen.stackconnect.core.resources.try_again
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Where a fork goes and how it is called. While the host makes it, nothing closes it. */
@Composable
internal fun ForkScreen(
    state: ForkState,
    name: TextFieldState,
    onSelect: (CodeForkDestination) -> Unit,
    onSetDefaultBranchOnly: (Boolean) -> Unit,
    onCreate: () -> Unit,
    onEdit: () -> Unit,
    onReload: () -> Unit,
    onUpdateToken: () -> Unit,
    onOpenFork: (String) -> Unit,
    onClose: () -> Unit,
) = StackFormDialog(
    title = stringResource(Res.string.code_fork_title),
    onClose = onClose,
    confirmText = stringResource(Res.string.code_new_tag_create).takeIf { state.phase == ForkPhase.Editing && state.selected != null },
    onConfirm = onCreate,
    hasChanges = false,
    isSaving = state.phase == ForkPhase.Creating,
) { padding ->
    when (val phase = state.phase) {
        ForkPhase.Editing -> {
            ForkForm(state, name, onSelect, onSetDefaultBranchOnly, onReload, onUpdateToken, padding)
        }

        ForkPhase.Creating -> {
            StackEmptyState(
                stringResource(Res.string.code_fork_creating_title),
                Modifier.padding(padding),
                message = stringResource(Res.string.code_fork_creating_message, state.host.displayName),
            ) { StackProgress(stringResource(Res.string.code_fork_creating_title), size = Sizes.iconHero) }
        }

        is ForkPhase.Done -> {
            StackDoneState(
                stringResource(Res.string.code_fork_done_title),
                phase.path,
                stringResource(Res.string.code_fork_open),
                { onOpenFork(phase.id) },
                Modifier.padding(padding),
            )
        }

        is ForkPhase.Failed -> {
            StackEmptyState(
                stringResource(Res.string.code_fork_failed_title),
                Modifier.padding(padding),
                message = phase.problem.text.asString(),
                icon = StackIcons.Error,
                actionText = stringResource(Res.string.try_again),
                onAction = onCreate,
            ) { StackButton(stringResource(Res.string.code_fork_edit), onEdit, emphasis = ButtonEmphasis.TEXT) }
        }
    }
}

@Composable
private fun ForkForm(
    state: ForkState,
    name: TextFieldState,
    onSelect: (CodeForkDestination) -> Unit,
    onSetDefaultBranchOnly: (Boolean) -> Unit,
    onReload: () -> Unit,
    onUpdateToken: () -> Unit,
    padding: PaddingValues,
) {
    val destinations = state.destinations.value
    if (destinations == null) {
        PartContent(state.destinations, onReload, onUpdateToken, padding) { }
        return
    }
    if (destinations.isEmpty()) {
        StackEmptyState(stringResource(Res.string.code_fork_no_destinations), Modifier.padding(padding), icon = StackIcons.GitFork)
        return
    }
    StackFormColumn(padding) {
        Column(Modifier.selectableGroup()) {
            StackSectionHeader(stringResource(Res.string.code_fork_destination))
            destinations.forEachIndexed { index, destination ->
                StackRadioRow(
                    destination.name,
                    destination == state.selected,
                    { onSelect(destination) },
                    subtitle = stringResource(destination.note(state.host)),
                    enabled = !destination.isDisabled,
                    position = RowPosition(index, destinations.size),
                )
            }
            destinationFooter(state.host, destinations)?.let { StackSectionFooter(stringResource(it)) }
        }
        val path = listOfNotNull(
            state.selected?.path,
            name.text
                .trim()
                .toString()
                .ifEmpty { null },
        ).joinToString("/")
        StackTextField(
            name,
            stringResource(Res.string.code_fork_name),
            supportingText = stringResource(Res.string.code_fork_creates_path, path),
            errorText = stringResource(Res.string.android_fork_name_invalid)
                .takeIf { state.showsNameError && !ForkViewModel.isValidName(name.text.trim().toString()) },
            maxLines = 1,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        )
        if (state.canPickBranches) {
            StackToggleRow(
                stringResource(Res.string.code_fork_default_branch_only),
                state.defaultBranchOnly,
                onSetDefaultBranchOnly,
                position = RowPosition(0, 1),
            )
        }
        StackSectionFooter(stringResource(Res.string.code_fork_needs_writes))
    }
}

/** A project of Azure DevOps is named by an id nobody reads. */
private val CodeForkDestination.path: String get() = if (kind == CodeForkDestinationKind.PROJECT) name else id

private fun CodeForkDestination.note(host: CodeHostKind): StringResource = when (kind) {
    CodeForkDestinationKind.PERSONAL -> {
        when {
            host == CodeHostKind.GITLAB && isSource -> Res.string.code_fork_note_namespace_source
            host == CodeHostKind.GITLAB -> Res.string.code_fork_note_namespace
            isDisabled -> Res.string.code_fork_note_personal_owner
            else -> Res.string.code_fork_note_personal
        }
    }

    CodeForkDestinationKind.ORGANIZATION -> {
        if (isDisabled) Res.string.code_fork_note_organization_owner else Res.string.code_fork_note_organization
    }

    CodeForkDestinationKind.GROUP -> {
        if (isSource) Res.string.code_fork_note_group_source else Res.string.code_fork_note_group
    }

    CodeForkDestinationKind.PROJECT -> {
        if (isSource) Res.string.code_fork_note_project_source else Res.string.code_fork_note_project
    }
}

private fun destinationFooter(host: CodeHostKind, destinations: List<CodeForkDestination>): StringResource? = when (host) {
    CodeHostKind.GITHUB -> Res.string.code_fork_footer_github.takeIf { destinations.any { it.isDisabled } }
    CodeHostKind.GITLAB -> Res.string.code_fork_footer_gitlab
    CodeHostKind.AZURE_DEV_OPS -> Res.string.code_fork_footer_azure
    CodeHostKind.UNKNOWN -> null
}

@StackScreenPreview
@Composable
private fun ForkPreview() = PreviewTheme {
    val own = CodeForkDestination("northwind-labs", "northwind-labs", CodeForkDestinationKind.PERSONAL, isDisabled = true, isSource = true)
    val guild = CodeForkDestination("trail-guild", "Trail Guild", CodeForkDestinationKind.ORGANIZATION)
    ForkScreen(
        ForkState(CodeHostKind.GITHUB, "trailhead-ios", Part(listOf(own, guild), isLoading = false), guild),
        rememberTextFieldState("trailhead-ios"),
        {},
        {},
        {},
        {},
        {},
        {},
        {},
        {},
    )
}
