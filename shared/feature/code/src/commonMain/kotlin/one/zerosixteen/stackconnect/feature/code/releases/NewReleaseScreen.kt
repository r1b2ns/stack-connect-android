package one.zerosixteen.stackconnect.feature.code.releases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackDoneState
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberGuardedClose
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.model.CodeRelease
import one.zerosixteen.stackconnect.core.model.CodeReleaseLink
import one.zerosixteen.stackconnect.core.model.CodeReleaseLinkKind
import one.zerosixteen.stackconnect.core.model.CodeVersionBump
import one.zerosixteen.stackconnect.core.model.CodeVersionSuggestion
import one.zerosixteen.stackconnect.core.model.CodeVersionSuggestions
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_new_release_azure_button
import one.zerosixteen.stackconnect.core.resources.code_new_release_azure_footer
import one.zerosixteen.stackconnect.core.resources.code_new_release_azure_message
import one.zerosixteen.stackconnect.core.resources.code_new_release_azure_title
import one.zerosixteen.stackconnect.core.resources.code_new_release_continue
import one.zerosixteen.stackconnect.core.resources.code_new_release_done
import one.zerosixteen.stackconnect.core.resources.code_new_release_done_draft
import one.zerosixteen.stackconnect.core.resources.code_new_release_done_draft_message
import one.zerosixteen.stackconnect.core.resources.code_new_release_done_existing_tag
import one.zerosixteen.stackconnect.core.resources.code_new_release_done_new_tag
import one.zerosixteen.stackconnect.core.resources.code_new_release_done_scheduled
import one.zerosixteen.stackconnect.core.resources.code_new_release_open
import one.zerosixteen.stackconnect.core.resources.code_new_release_publish
import one.zerosixteen.stackconnect.core.resources.code_new_release_read_only_github
import one.zerosixteen.stackconnect.core.resources.code_new_release_read_only_gitlab
import one.zerosixteen.stackconnect.core.resources.code_new_release_save_draft
import one.zerosixteen.stackconnect.core.resources.code_new_release_step_label
import one.zerosixteen.stackconnect.core.resources.code_new_release_step_notes
import one.zerosixteen.stackconnect.core.resources.code_new_release_step_options
import one.zerosixteen.stackconnect.core.resources.code_new_release_step_progress
import one.zerosixteen.stackconnect.core.resources.code_new_release_step_review
import one.zerosixteen.stackconnect.core.resources.code_new_release_step_tag
import one.zerosixteen.stackconnect.core.resources.code_new_release_title
import one.zerosixteen.stackconnect.core.resources.code_new_release_to_review
import one.zerosixteen.stackconnect.core.resources.code_new_tag_read_only_title
import one.zerosixteen.stackconnect.core.resources.code_new_tag_update_token
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.asDateTime
import one.zerosixteen.stackconnect.feature.code.list.host
import one.zerosixteen.stackconnect.feature.code.refs.RefRow
import one.zerosixteen.stackconnect.feature.code.refs.previewBranches
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

@Immutable
internal class NewReleaseActions(
    val onClose: () -> Unit,
    val onBack: () -> Unit,
    val onNext: () -> Unit,
    val onMode: (TagMode) -> Unit,
    val onSuggest: (CodeVersionSuggestion) -> Unit,
    val onBranch: (RefRow) -> Unit,
    val onTag: (RefRow) -> Unit,
    val onPrevious: (RefRow?) -> Unit,
    val onGenerate: () -> Unit,
    val extras: ReleaseExtrasActions,
    val onReload: () -> Unit,
    val onUpdateToken: () -> Unit,
    val onOpen: (CodeRelease) -> Unit,
)

@Immutable
internal class NewReleaseFields(val name: TextFieldState, val message: TextFieldState, val title: TextFieldState, val notes: TextFieldState)

private val ReleaseStep.title: StringResource
    get() = when (this) {
        ReleaseStep.TAG -> Res.string.code_new_release_step_tag
        ReleaseStep.NOTES -> Res.string.code_new_release_step_notes
        ReleaseStep.OPTIONS -> Res.string.code_new_release_step_options
        ReleaseStep.REVIEW -> Res.string.code_new_release_step_review
    }

/** Back goes to the step before, and out of the first one. While the host works, nothing leaves. */
@Composable
internal fun NewReleaseScreen(
    state: NewReleaseState,
    fields: NewReleaseFields,
    hasChanges: Boolean,
    actions: NewReleaseActions,
    snackbar: StackSnackbarState,
) {
    val phase = state.phase
    val isEditing = phase == NewReleasePhase.Editing
    val isFirst = state.step == ReleaseStep.TAG || phase is NewReleasePhase.Published
    val close = rememberGuardedClose(hasChanges && isEditing, actions.onClose)
    StackBackHandler(isEnabled = !isFirst || phase == NewReleasePhase.Publishing) { if (isEditing) actions.onBack() }
    StackScaffold(
        topBar = {
            StackTopAppBar(
                stringResource(Res.string.code_new_release_title),
                onBack = {
                    when {
                        phase == NewReleasePhase.Publishing -> Unit
                        isFirst -> close()
                        else -> actions.onBack()
                    }
                },
                isClose = isFirst,
                scrollBehavior = it,
            )
        },
        snackbar = snackbar,
        bottomBar = { if (phase !is NewReleasePhase.Published) Forward(state, actions.onNext) },
    ) { padding ->
        if (phase is NewReleasePhase.Published) {
            Published(state, phase.release, actions.onOpen, Modifier.padding(padding))
            return@StackScaffold
        }
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            Progress(state.step)
            key(state.step) {
                StackFormColumn(PaddingValues(bottom = padding.calculateBottomPadding())) {
                    if (state.isReadOnly) ReadOnly(state.host, actions.onUpdateToken)
                    when (state.step) {
                        ReleaseStep.TAG -> TagStep(state, fields, actions)
                        ReleaseStep.NOTES -> NotesStep(state, fields, actions)
                        ReleaseStep.OPTIONS -> OptionsStep(state, actions.extras)
                        ReleaseStep.REVIEW -> ReviewStep(state, fields)
                    }
                }
            }
        }
    }
}

@Composable
private fun Forward(state: NewReleaseState, onNext: () -> Unit) = StackFlowActions(
    stringResource(
        when {
            state.step == ReleaseStep.OPTIONS -> Res.string.code_new_release_to_review
            state.step != ReleaseStep.REVIEW -> Res.string.code_new_release_continue
            state.extras.isDraft -> Res.string.code_new_release_save_draft
            else -> Res.string.code_new_release_publish
        },
    ),
    onNext,
    isPrimaryBusy = state.phase == NewReleasePhase.Publishing,
    isPrimaryEnabled = state.step != ReleaseStep.REVIEW || !state.isReadOnly,
)

@Composable
private fun Progress(step: ReleaseStep) = Column(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    val number = step.ordinal + 1
    StackStepProgress(number, ReleaseStep.entries.size, stringResource(Res.string.code_new_release_step_progress, number.toString()))
    Text(
        stringResource(Res.string.code_new_release_step_label, number.toString(), stringResource(step.title)),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
    )
}

@Composable
private fun ReadOnly(host: CodeHostKind, onUpdateToken: () -> Unit) = StackMessageCard(
    stringResource(
        if (host == CodeHostKind.GITLAB) Res.string.code_new_release_read_only_gitlab else Res.string.code_new_release_read_only_github,
    ),
    title = stringResource(Res.string.code_new_tag_read_only_title),
    tone = StatusTone.WARNING,
    actions = { StackButton(stringResource(Res.string.code_new_tag_update_token), onUpdateToken, emphasis = ButtonEmphasis.TEXT) },
)

@Composable
private fun Published(state: NewReleaseState, release: CodeRelease, onOpen: (CodeRelease) -> Unit, modifier: Modifier) {
    val extras = state.extras
    StackDoneState(
        stringResource(if (extras.isDraft) Res.string.code_new_release_done_draft else Res.string.code_new_release_done, release.title),
        when {
            extras.isDraft -> {
                stringResource(Res.string.code_new_release_done_draft_message)
            }

            extras.isScheduled -> {
                stringResource(Res.string.code_new_release_done_scheduled, extras.date.asDateTime())
            }

            state.mode == TagMode.NEW -> {
                stringResource(Res.string.code_new_release_done_new_tag, release.tagName, state.branch?.name.orEmpty())
            }

            else -> {
                stringResource(Res.string.code_new_release_done_existing_tag, release.tagName)
            }
        },
        stringResource(Res.string.code_new_release_open),
        { onOpen(release) },
        modifier,
    )
}

/** Azure DevOps has none: what comes closest is a tag with a message. */
@Composable
internal fun NoReleasesScreen(onClose: () -> Unit, onNewTag: () -> Unit) = StackScaffold(
    topBar = {
        StackTopAppBar(stringResource(Res.string.code_new_release_title), onBack = onClose, isClose = true, scrollBehavior = it)
    },
) { padding ->
    StackEmptyState(
        stringResource(Res.string.code_new_release_azure_title),
        Modifier.padding(padding),
        message = stringResource(Res.string.code_new_release_azure_message),
        icon = StackIcons.Sell,
        actionText = stringResource(Res.string.code_new_release_azure_button),
        onAction = onNewTag,
        extra = { StackSectionFooter(stringResource(Res.string.code_new_release_azure_footer)) },
    )
}

private val previewState = NewReleaseState(
    CodeHostKind.GITHUB,
    "northwind-labs/trailhead-ios",
    newName = "v3.2.1",
    suggestions = CodeVersionSuggestions(
        "v3.2.0",
        listOf(CodeVersionSuggestion(CodeVersionBump.PATCH, "v3.2.1"), CodeVersionSuggestion(CodeVersionBump.MINOR, "v3.3.0")),
    ),
    branches = Part(previewBranches, isLoading = false),
    branch = previewBranches.first(),
    tags = Part(listOf(RefRow(CodeRef("v3.2.0", CodeRefKind.TAG), "8db10b9c2f", hasRelease = true)), isLoading = false),
    extras = ReleaseExtras(date = Clock.System.now()),
)
private val previewGitLab = previewState.copy(
    host = CodeHostKind.GITLAB,
    extras = ReleaseExtras(
        date = Clock.System.now(),
        isScheduled = true,
        milestones = listOf("3.3", "3.4"),
        chosenMilestones = setOf("3.3"),
        links = listOf(CodeReleaseLink("trailhead.apk", "https://example.com/trailhead.apk", CodeReleaseLinkKind.PACKAGE)),
    ),
)

@Composable
private fun Preview(state: NewReleaseState) = PreviewTheme {
    NewReleaseScreen(
        state,
        NewReleaseFields(TextFieldState("v3.2.1"), TextFieldState(), TextFieldState("v3.2.1"), TextFieldState("- Maps work offline")),
        false,
        NewReleaseActions({}, {}, {}, {}, {}, {}, {}, {}, {}, ReleaseExtrasActions({}, {}, {}, {}, {}, {}, {}, {}, {}), {}, {}, {}),
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun TagPreview() = Preview(previewState)

@StackScreenPreview
@Composable
private fun NotesPreview() = Preview(previewState.copy(step = ReleaseStep.NOTES, isReadOnly = true))

@StackScreenPreview
@Composable
private fun OptionsPreview() = Preview(previewState.copy(step = ReleaseStep.OPTIONS))

@StackScreenPreview
@Composable
private fun GitLabOptionsPreview() = Preview(previewGitLab.copy(step = ReleaseStep.OPTIONS))

@StackScreenPreview
@Composable
private fun ReviewPreview() = Preview(previewGitLab.copy(step = ReleaseStep.REVIEW, isBlocked = true))

@StackScreenPreview
@Composable
private fun PublishedPreview() = Preview(previewState.copy(phase = NewReleasePhase.Published(previewReleases.first())))

@StackScreenPreview
@Composable
private fun NoReleasesPreview() = PreviewTheme { NoReleasesScreen({}, {}) }
