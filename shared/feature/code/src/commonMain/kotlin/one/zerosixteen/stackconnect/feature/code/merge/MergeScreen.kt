package one.zerosixteen.stackconnect.feature.code.merge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardCapitalization
import one.zerosixteen.stackconnect.core.catalog.text
import one.zerosixteen.stackconnect.core.designsystem.code.StackMergeDiagram
import one.zerosixteen.stackconnect.core.designsystem.component.CheckMark
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackChecklistRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackDoneState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeMergeMethod
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.providers.codehosts.takesMessage
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_code_merge_processing_title
import one.zerosixteen.stackconnect.core.resources.android_code_merge_queued_title
import one.zerosixteen.stackconnect.core.resources.android_code_merge_reason_needed
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.code_merge_bypass_alert_message
import one.zerosixteen.stackconnect.core.resources.code_merge_bypass_alert_message_azure
import one.zerosixteen.stackconnect.core.resources.code_merge_bypass_alert_title
import one.zerosixteen.stackconnect.core.resources.code_merge_bypass_alert_title_azure
import one.zerosixteen.stackconnect.core.resources.code_merge_bypass_reason_header
import one.zerosixteen.stackconnect.core.resources.code_merge_bypass_reason_placeholder
import one.zerosixteen.stackconnect.core.resources.code_merge_bypass_toggle
import one.zerosixteen.stackconnect.core.resources.code_merge_bypass_toggle_azure
import one.zerosixteen.stackconnect.core.resources.code_merge_bypass_warning
import one.zerosixteen.stackconnect.core.resources.code_merge_bypass_warning_azure
import one.zerosixteen.stackconnect.core.resources.code_merge_commit_body_placeholder
import one.zerosixteen.stackconnect.core.resources.code_merge_commit_header
import one.zerosixteen.stackconnect.core.resources.code_merge_commit_message_placeholder
import one.zerosixteen.stackconnect.core.resources.code_merge_commit_title_placeholder
import one.zerosixteen.stackconnect.core.resources.code_merge_delete_branch
import one.zerosixteen.stackconnect.core.resources.code_merge_delete_branch_host_managed
import one.zerosixteen.stackconnect.core.resources.code_merge_done_back
import one.zerosixteen.stackconnect.core.resources.code_merge_done_back_gitlab
import one.zerosixteen.stackconnect.core.resources.code_merge_done_deleted
import one.zerosixteen.stackconnect.core.resources.code_merge_done_kept
import one.zerosixteen.stackconnect.core.resources.code_merge_done_title
import one.zerosixteen.stackconnect.core.resources.code_merge_done_title_gitlab
import one.zerosixteen.stackconnect.core.resources.code_merge_error_head_changed
import one.zerosixteen.stackconnect.core.resources.code_merge_mark_blocking
import one.zerosixteen.stackconnect.core.resources.code_merge_mark_neutral
import one.zerosixteen.stackconnect.core.resources.code_merge_mark_ok
import one.zerosixteen.stackconnect.core.resources.code_merge_mark_unknown
import one.zerosixteen.stackconnect.core.resources.code_merge_mark_warning
import one.zerosixteen.stackconnect.core.resources.code_merge_method_header
import one.zerosixteen.stackconnect.core.resources.code_merge_read_only_note
import one.zerosixteen.stackconnect.core.resources.code_merge_sheet_title
import one.zerosixteen.stackconnect.core.resources.code_merge_sheet_title_azure
import one.zerosixteen.stackconnect.core.resources.code_review_error_title
import one.zerosixteen.stackconnect.core.resources.code_review_reload
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.feed.mark
import one.zerosixteen.stackconnect.feature.code.list.host
import one.zerosixteen.stackconnect.feature.code.pulls.MergeProgress
import one.zerosixteen.stackconnect.feature.code.pulls.previewDetail
import one.zerosixteen.stackconnect.feature.code.pulls.pullReference
import one.zerosixteen.stackconnect.feature.code.pulls.pullWord
import one.zerosixteen.stackconnect.feature.code.review.isHeadChanged
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Immutable
internal class MergeActions(
    val onClose: () -> Unit,
    /** Back to the list, once it is merged. */
    val onLeave: () -> Unit,
    val onMethod: (CodeMergeMethod) -> Unit,
    val onBypass: (Boolean) -> Unit,
    val onDeleteBranch: (Boolean) -> Unit,
    /** Whether the form is complete. */
    val onCheck: () -> Boolean,
    val onMerge: () -> Unit,
    val onReload: () -> Unit,
    val onDismissHeadChanged: () -> Unit,
    val onRetry: () -> Unit,
    val onUpdateToken: () -> Unit,
)

@Immutable
internal class MergeFields(val title: TextFieldState, val body: TextFieldState, val bypassReason: TextFieldState)

/** The form is the confirmation. Only a merge past the rules asks again. */
@Composable
internal fun MergeScreen(state: MergeState, fields: MergeFields, actions: MergeActions, snackbar: StackSnackbarState) {
    var isConfirming by rememberSaveable { mutableStateOf(false) }
    val reference = state.host.pullReference(state.number)
    val isAzure = state.host == CodeHostKind.AZURE_DEV_OPS
    StackFormDialog(
        stringResource(if (isAzure) Res.string.code_merge_sheet_title_azure else Res.string.code_merge_sheet_title, reference),
        onClose = {
            when (state.phase) {
                MergePhase.Merging -> Unit
                is MergePhase.Merged -> actions.onLeave()
                else -> actions.onClose()
            }
        },
        confirmText = null,
        onConfirm = {},
        hasChanges = false,
        isSaving = state.phase == MergePhase.Merging,
        snackbar = snackbar,
        bottomBar = {
            if (state.detail.value != null && (state.phase == MergePhase.Editing || state.phase == MergePhase.Merging)) {
                MergeBar(state) {
                    if (!state.bypasses) {
                        actions.onMerge()
                    } else if (actions.onCheck()) {
                        isConfirming = true
                    }
                }
            }
        },
    ) { padding ->
        when (val phase = state.phase) {
            is MergePhase.Merged -> Merged(state, phase, actions.onLeave, Modifier.padding(padding))

            is MergePhase.InProgress -> InProgress(state.host, phase.progress, actions.onClose, Modifier.padding(padding))

            else -> PartContent(
                state.detail,
                actions.onRetry,
                actions.onUpdateToken,
                padding,
            ) { MergeForm(state, it, fields, actions, padding) }
        }
    }
    if (isConfirming) {
        val goal = state.detail.value
            ?.targetBranch
            .orEmpty()
        StackConfirmDialog(
            stringResource(if (isAzure) Res.string.code_merge_bypass_alert_title_azure else Res.string.code_merge_bypass_alert_title),
            stringResource(
                if (isAzure) Res.string.code_merge_bypass_alert_message_azure else Res.string.code_merge_bypass_alert_message,
                reference,
                goal,
            ),
            stringResource(state.method.confirmText(state.host, bypasses = true)),
            {
                isConfirming = false
                actions.onMerge()
            },
            { isConfirming = false },
            isDestructive = true,
        )
    }
    if (state.isHeadChanged) {
        StackConfirmDialog(
            stringResource(Res.string.code_review_error_title),
            stringResource(Res.string.code_merge_error_head_changed),
            stringResource(Res.string.code_review_reload),
            actions.onReload,
            actions.onDismissHeadChanged,
        )
    }
}

@Composable
private fun MergeBar(state: MergeState, onMerge: () -> Unit) = StackActionBar {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        val detail = state.detail.value
        if (!state.canMerge) {
            detail?.blockedReasons(state.host).orEmpty().forEach { StackNoticeRow(it.asString(), tone = StatusTone.WARNING) }
        } else if (state.isReadOnly) {
            StackNoticeRow(stringResource(Res.string.code_merge_read_only_note), icon = StackIcons.Lock)
        }
        StackButton(
            stringResource(state.method.confirmText(state.host, state.bypasses)),
            onMerge,
            Modifier.fillMaxWidth(),
            icon = StackIcons.Merge,
            enabled = state.canMerge,
            isBusy = state.phase == MergePhase.Merging,
            isDestructive = state.bypasses,
        )
    }
}

@Composable
private fun MergeForm(
    state: MergeState,
    detail: CodePullRequestDetail,
    fields: MergeFields,
    actions: MergeActions,
    padding: PaddingValues,
) {
    val isEnabled = state.phase == MergePhase.Editing
    StackFormColumn(padding) {
        Column {
            state.readiness.forEachIndexed { index, row ->
                StackChecklistRow(
                    row.title.asString(),
                    row.mark,
                    stringResource(row.mark.label),
                    detail = row.detail.asString(),
                    position = RowPosition(index, state.readiness.size),
                )
            }
        }
        if (state.offersBypass) Bypass(state, fields.bypassReason, isEnabled, actions.onBypass)
        Method(state, detail, isEnabled, actions.onMethod)
        if (state.method.takesMessage) Message(state.host, fields, isEnabled)
        if (state.offersDeletion) {
            Column {
                StackToggleRow(
                    stringResource(Res.string.code_merge_delete_branch),
                    state.isDeletionManaged || state.deletesBranch,
                    actions.onDeleteBranch,
                    subtitle = detail.sourceBranch,
                    enabled = isEnabled && !state.isDeletionManaged,
                    position = RowPosition(0, 1),
                )
                if (state.isDeletionManaged) StackSectionFooter(stringResource(Res.string.code_merge_delete_branch_host_managed))
            }
        }
    }
}

private val CheckMark?.label: StringResource
    get() = when (this) {
        CheckMark.DONE -> Res.string.code_merge_mark_ok
        CheckMark.ATTENTION -> Res.string.code_merge_mark_warning
        CheckMark.BLOCKING -> Res.string.code_merge_mark_blocking
        CheckMark.UNKNOWN -> Res.string.code_merge_mark_unknown
        null -> Res.string.code_merge_mark_neutral
    }

@Composable
private fun Bypass(state: MergeState, reason: TextFieldState, isEnabled: Boolean, onBypass: (Boolean) -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        val isAzure = state.host == CodeHostKind.AZURE_DEV_OPS
        StackToggleRow(
            stringResource(if (isAzure) Res.string.code_merge_bypass_toggle_azure else Res.string.code_merge_bypass_toggle),
            state.bypasses,
            onBypass,
            leading = { StackIcon(StackIcons.GppMaybeFilled, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            enabled = isEnabled,
            position = RowPosition(0, 1),
        )
        if (!state.bypasses) return@Column
        StackMessageCard(
            stringResource(if (isAzure) Res.string.code_merge_bypass_warning_azure else Res.string.code_merge_bypass_warning),
            tone = StatusTone.WARNING,
        )
        if (isAzure) {
            StackTextField(
                reason,
                stringResource(Res.string.code_merge_bypass_reason_header),
                supportingText = stringResource(Res.string.code_merge_bypass_reason_placeholder),
                errorText = stringResource(Res.string.android_code_merge_reason_needed).takeIf {
                    state.showsReasonNeeded &&
                        reason.text.isBlank()
                },
                enabled = isEnabled,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
        }
    }

@Composable
private fun Method(state: MergeState, detail: CodePullRequestDetail, isEnabled: Boolean, onMethod: (CodeMergeMethod) -> Unit) = Column {
    StackSectionHeader(stringResource(Res.string.code_merge_method_header))
    val methods = detail.allowedMergeMethods
    val names = methods.associateWith { stringResource(it.title(state.host)) }
    val help = state.method.help(state.host, detail.targetBranch).asString()
    when {
        methods.size <= 1 -> Text(stringResource(state.method.title(state.host)), style = MaterialTheme.typography.bodyLarge)

        // Four names do not fit side by side on a phone, nor do three in a large text.
        methods.size > SIDE_BY_SIDE || isLargeText -> Column(Modifier.selectableGroup()) {
            methods.forEachIndexed { index, method ->
                StackRadioRow(
                    names.getValue(method),
                    method == state.method,
                    { onMethod(method) },
                    enabled = isEnabled,
                    position = RowPosition(index, methods.size),
                )
            }
        }

        else -> StackSegmentedChoice(methods, state.method, { names.getValue(it) }, onMethod, enabled = isEnabled)
    }
    StackMergeDiagram(
        state.method.diagram,
        detail.targetBranch,
        detail.sourceBranch,
        help,
        Modifier.fillMaxWidth().padding(vertical = Spacing.m),
    )
    StackSectionFooter(help)
}

private const val SIDE_BY_SIDE = 3

@Composable
private fun Message(
    host: CodeHostKind,
    fields: MergeFields,
    isEnabled: Boolean,
) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
    StackSectionHeader(stringResource(Res.string.code_merge_commit_header))
    val sentences = KeyboardOptions(KeyboardCapitalization.Sentences)
    if (host.hasMergeTitle) {
        StackTextField(
            fields.title,
            stringResource(Res.string.code_merge_commit_title_placeholder),
            enabled = isEnabled,
            maxLines = 2,
            keyboardOptions = sentences,
        )
        StackTextField(
            fields.body,
            stringResource(Res.string.code_merge_commit_body_placeholder),
            enabled = isEnabled,
            minLines = 2,
            maxLines = 6,
            keyboardOptions = sentences,
        )
    } else {
        StackTextField(
            fields.title,
            stringResource(Res.string.code_merge_commit_message_placeholder),
            enabled = isEnabled,
            minLines = 2,
            maxLines = 8,
            keyboardOptions = sentences,
        )
    }
}

@Composable
private fun InProgress(host: CodeHostKind, progress: MergeProgress, onClose: () -> Unit, modifier: Modifier) = StackDoneState(
    stringResource(
        if (progress ==
            MergeProgress.QUEUED
        ) {
            Res.string.android_code_merge_queued_title
        } else {
            Res.string.android_code_merge_processing_title
        },
    ),
    progress.text(host).asString(),
    stringResource(Res.string.done),
    onClose,
    modifier,
    tone = StatusTone.INFO,
    icon = StackIcons.ScheduleFilled,
)

@Composable
private fun Merged(state: MergeState, phase: MergePhase.Merged, onLeave: () -> Unit, modifier: Modifier) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(Unit) { haptics.performHapticFeedback(HapticFeedbackType.Confirm) }
    val detail = state.detail.value ?: return
    StackDoneState(
        stringResource(
            state.host.pullWord(Res.string.code_merge_done_title, Res.string.code_merge_done_title_gitlab),
            state.host.pullReference(state.number),
        ),
        stringResource(
            if (phase.isBranchDeleted) Res.string.code_merge_done_deleted else Res.string.code_merge_done_kept,
            detail.targetBranch,
            detail.sourceBranch,
        ),
        stringResource(state.host.pullWord(Res.string.code_merge_done_back, Res.string.code_merge_done_back_gitlab)),
        onLeave,
        modifier,
        tone = StatusTone.MERGED,
        icon = StackIcons.Merge,
    )
}

private val previewState = MergeState(
    CodeHostKind.GITHUB,
    48,
    Part(previewDetail, isLoading = false),
    previewDetail.readiness(CodeHostKind.GITHUB, null, emptyList()),
    CodeMergeMethod.SQUASH,
    offersBypass = true,
    bypasses = true,
)
private val noActions = MergeActions({}, {}, {}, {}, {}, { true }, {}, {}, {}, {}, {})
private val previewFields = MergeFields(TextFieldState("Keep the camera (#48)"), TextFieldState(), TextFieldState())

@StackScreenPreview
@Composable
private fun MergeBypassPreview() = PreviewTheme { MergeScreen(previewState, previewFields, noActions, rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun MergeBlockedPreview() = PreviewTheme {
    MergeScreen(previewState.copy(bypasses = false, offersBypass = false), previewFields, noActions, rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun MergedPreview() = PreviewTheme {
    MergeScreen(
        previewState.copy(phase = MergePhase.Merged(isBranchDeleted = true)),
        previewFields,
        noActions,
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun MergeQueuedPreview() = PreviewTheme {
    MergeScreen(
        previewState.copy(phase = MergePhase.InProgress(MergeProgress.QUEUED)),
        previewFields,
        noActions,
        rememberStackSnackbarState(),
    )
}
