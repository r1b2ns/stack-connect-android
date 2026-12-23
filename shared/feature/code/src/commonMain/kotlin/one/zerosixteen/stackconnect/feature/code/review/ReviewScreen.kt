package one.zerosixteen.stackconnect.feature.code.review

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackDoneState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackOverflowMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeReviewDraftComment
import one.zerosixteen.stackconnect.core.model.CodeReviewLinePosition
import one.zerosixteen.stackconnect.core.model.CodeReviewLineSide
import one.zerosixteen.stackconnect.core.model.CodeReviewSubmissionVerdict
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_code_review_needs_text
import one.zerosixteen.stackconnect.core.resources.code_review_error_head_changed
import one.zerosixteen.stackconnect.core.resources.code_review_error_title
import one.zerosixteen.stackconnect.core.resources.code_review_note_azure_votes
import one.zerosixteen.stackconnect.core.resources.code_review_note_gitlab
import one.zerosixteen.stackconnect.core.resources.code_review_reload
import one.zerosixteen.stackconnect.core.resources.code_review_sent_approve
import one.zerosixteen.stackconnect.core.resources.code_review_sent_approve_gitlab
import one.zerosixteen.stackconnect.core.resources.code_review_sent_approve_none
import one.zerosixteen.stackconnect.core.resources.code_review_sent_approve_none_gitlab
import one.zerosixteen.stackconnect.core.resources.code_review_sent_approve_with_suggestions
import one.zerosixteen.stackconnect.core.resources.code_review_sent_comment
import one.zerosixteen.stackconnect.core.resources.code_review_sent_comment_none
import one.zerosixteen.stackconnect.core.resources.code_review_sent_reject
import one.zerosixteen.stackconnect.core.resources.code_review_sent_reject_none
import one.zerosixteen.stackconnect.core.resources.code_review_sent_request_changes
import one.zerosixteen.stackconnect.core.resources.code_review_sent_request_changes_none
import one.zerosixteen.stackconnect.core.resources.code_review_sent_title
import one.zerosixteen.stackconnect.core.resources.code_review_sent_wait_for_author
import one.zerosixteen.stackconnect.core.resources.code_review_sheet_location
import one.zerosixteen.stackconnect.core.resources.code_review_sheet_no_pending
import one.zerosixteen.stackconnect.core.resources.code_review_sheet_pending_header
import one.zerosixteen.stackconnect.core.resources.code_review_sheet_summary
import one.zerosixteen.stackconnect.core.resources.code_review_sheet_summary_placeholder
import one.zerosixteen.stackconnect.core.resources.code_review_sheet_summary_placeholder_gitlab
import one.zerosixteen.stackconnect.core.resources.code_review_sheet_title
import one.zerosixteen.stackconnect.core.resources.code_review_sheet_verdict
import one.zerosixteen.stackconnect.core.resources.code_review_submit_comment
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_approve
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_approve_help
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_approve_own
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_approve_own_gitlab
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_approve_with_suggestions
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_approve_with_suggestions_help
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_comment
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_comment_help
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_reject
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_reject_own
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_request_changes
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_request_changes_help
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_request_changes_help_gitlab
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_request_changes_own
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_request_changes_own_gitlab
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_wait_for_author
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_wait_for_author_help
import one.zerosixteen.stackconnect.core.resources.code_review_verdict_wait_for_author_own
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.feature.code.list.host
import one.zerosixteen.stackconnect.feature.code.pulls.pullReference
import one.zerosixteen.stackconnect.feature.code.pulls.pullWord
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

@Immutable
internal class ReviewActions(
    val onClose: () -> Unit,
    val onOpen: (CodeReviewDraftComment) -> Unit,
    val onDelete: (CodeReviewDraftComment) -> Unit,
    val onVerdict: (CodeReviewSubmissionVerdict) -> Unit,
    val onSubmit: () -> Unit,
    val onReload: () -> Unit,
    val onDismissHeadChanged: () -> Unit,
)

/** Closing loses nothing: the comments and the summary are on the device. */
@Composable
internal fun ReviewScreen(
    state: ReviewState,
    summary: TextFieldState,
    actions: ReviewActions,
    snackbar: StackSnackbarState,
) = StackFormDialog(
    stringResource(Res.string.code_review_sheet_title, state.host.pullReference(state.number)),
    onClose = actions.onClose,
    confirmText = null,
    onConfirm = {},
    hasChanges = false,
    isSaving = state.phase == ReviewPhase.Sending,
    snackbar = snackbar,
    bottomBar = {
        if (state.phase !is ReviewPhase.Sent) {
            StackActionBar {
                StackButton(
                    stringResource(state.verdict.submitText(state.host)),
                    actions.onSubmit,
                    Modifier.weight(1f),
                    isBusy = state.phase == ReviewPhase.Sending,
                    isDestructive = state.verdict == CodeReviewSubmissionVerdict.REQUEST_CHANGES,
                )
            }
        }
    },
) { padding ->
    val phase = state.phase
    if (phase is ReviewPhase.Sent) {
        StackDoneState(
            stringResource(Res.string.code_review_sent_title),
            sentText(phase, state.host),
            stringResource(Res.string.done),
            actions.onClose,
            Modifier.padding(padding),
        )
        return@StackFormDialog
    }
    val isEnabled = phase == ReviewPhase.Editing
    StackFormColumn(padding) {
        PendingComments(state.comments, isEnabled, actions)
        StackTextField(
            summary,
            stringResource(Res.string.code_review_sheet_summary),
            placeholder = stringResource(
                state.host.pullWord(
                    Res.string.code_review_sheet_summary_placeholder,
                    Res.string.code_review_sheet_summary_placeholder_gitlab,
                ),
            ),
            errorText = stringResource(Res.string.android_code_review_needs_text).takeIf { state.showsEmpty && summary.text.isBlank() },
            enabled = isEnabled,
            minLines = 3,
            maxLines = 8,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
        Verdicts(state, isEnabled, actions.onVerdict)
    }
    if (state.isHeadChanged) {
        StackConfirmDialog(
            stringResource(Res.string.code_review_error_title),
            stringResource(Res.string.code_review_error_head_changed),
            stringResource(Res.string.code_review_reload),
            actions.onReload,
            actions.onDismissHeadChanged,
        )
    }
}

@Composable
private fun PendingComments(comments: List<CodeReviewDraftComment>, isEnabled: Boolean, actions: ReviewActions) = Column {
    StackSectionHeader(stringResource(Res.string.code_review_sheet_pending_header, comments.size))
    if (comments.isEmpty()) StackPlaceholderRow(stringResource(Res.string.code_review_sheet_no_pending))
    comments.forEachIndexed { index, comment ->
        val delete = StackAction(stringResource(Res.string.delete), StackIcons.Delete, isEnabled) { actions.onDelete(comment) }
        key(comment.id) {
            StackSwipeRow(endAction = delete) {
                StackListRow(
                    comment.body,
                    overline = stringResource(
                        Res.string.code_review_sheet_location,
                        comment.position.path.substringAfterLast('/'),
                        comment.position.newLine ?: comment.position.oldLine ?: 0,
                    ),
                    trailing = { StackOverflowMenu(listOf(listOf(delete))) },
                    onClick = { actions.onOpen(comment) },
                    enabled = isEnabled,
                    position = RowPosition(index, comments.size),
                )
            }
        }
    }
}

@Composable
private fun Verdicts(state: ReviewState, isEnabled: Boolean, onVerdict: (CodeReviewSubmissionVerdict) -> Unit) =
    Column(Modifier.selectableGroup()) {
        StackSectionHeader(stringResource(Res.string.code_review_sheet_verdict))
        state.verdicts.forEachIndexed { index, verdict ->
            val isBlocked = state.isOwn && verdict != CodeReviewSubmissionVerdict.COMMENT
            StackRadioRow(
                stringResource(verdict.title(state.host)),
                verdict == state.verdict,
                { onVerdict(verdict) },
                subtitle = stringResource(if (isBlocked) verdict.ownText(state.host) else verdict.help(state.host)),
                enabled = isEnabled && !isBlocked,
                position = RowPosition(index, state.verdicts.size),
            )
        }
        when {
            state.host == CodeHostKind.AZURE_DEV_OPS -> {
                StackSectionFooter(stringResource(Res.string.code_review_note_azure_votes))
            }

            state.host == CodeHostKind.GITLAB && state.verdict == CodeReviewSubmissionVerdict.REQUEST_CHANGES -> {
                StackSectionFooter(stringResource(Res.string.code_review_note_gitlab))
            }
        }
    }

private fun CodeReviewSubmissionVerdict.title(host: CodeHostKind): StringResource = when (this) {
    CodeReviewSubmissionVerdict.COMMENT -> {
        Res.string.code_review_verdict_comment
    }

    CodeReviewSubmissionVerdict.APPROVE -> {
        Res.string.code_review_verdict_approve
    }

    CodeReviewSubmissionVerdict.APPROVE_WITH_SUGGESTIONS -> {
        Res.string.code_review_verdict_approve_with_suggestions
    }

    CodeReviewSubmissionVerdict.WAIT_FOR_AUTHOR -> {
        Res.string.code_review_verdict_wait_for_author
    }

    CodeReviewSubmissionVerdict.REQUEST_CHANGES -> {
        if (host == CodeHostKind.AZURE_DEV_OPS) Res.string.code_review_verdict_reject else Res.string.code_review_verdict_request_changes
    }
}

private fun CodeReviewSubmissionVerdict.submitText(host: CodeHostKind): StringResource =
    if (this == CodeReviewSubmissionVerdict.COMMENT) Res.string.code_review_submit_comment else title(host)

private fun CodeReviewSubmissionVerdict.help(host: CodeHostKind): StringResource = when (this) {
    CodeReviewSubmissionVerdict.COMMENT -> {
        Res.string.code_review_verdict_comment_help
    }

    CodeReviewSubmissionVerdict.APPROVE -> {
        Res.string.code_review_verdict_approve_help
    }

    CodeReviewSubmissionVerdict.APPROVE_WITH_SUGGESTIONS -> {
        Res.string.code_review_verdict_approve_with_suggestions_help
    }

    CodeReviewSubmissionVerdict.WAIT_FOR_AUTHOR -> {
        Res.string.code_review_verdict_wait_for_author_help
    }

    CodeReviewSubmissionVerdict.REQUEST_CHANGES -> {
        host.pullWord(Res.string.code_review_verdict_request_changes_help, Res.string.code_review_verdict_request_changes_help_gitlab)
    }
}

private fun CodeReviewSubmissionVerdict.ownText(host: CodeHostKind): StringResource = when (this) {
    CodeReviewSubmissionVerdict.WAIT_FOR_AUTHOR -> Res.string.code_review_verdict_wait_for_author_own

    CodeReviewSubmissionVerdict.REQUEST_CHANGES -> when (host) {
        CodeHostKind.AZURE_DEV_OPS -> Res.string.code_review_verdict_reject_own
        CodeHostKind.GITLAB -> Res.string.code_review_verdict_request_changes_own_gitlab
        else -> Res.string.code_review_verdict_request_changes_own
    }

    else -> host.pullWord(Res.string.code_review_verdict_approve_own, Res.string.code_review_verdict_approve_own_gitlab)
}

@Composable
private fun sentText(sent: ReviewPhase.Sent, host: CodeHostKind): String {
    val count = sent.commentCount
    val isGitLab = host == CodeHostKind.GITLAB
    val (none, some) = when (sent.verdict) {
        CodeReviewSubmissionVerdict.COMMENT -> {
            Res.string.code_review_sent_comment_none to Res.plurals.code_review_sent_comment
        }

        CodeReviewSubmissionVerdict.APPROVE -> {
            if (isGitLab) {
                Res.string.code_review_sent_approve_none_gitlab to Res.plurals.code_review_sent_approve_gitlab
            } else {
                Res.string.code_review_sent_approve_none to Res.plurals.code_review_sent_approve
            }
        }

        CodeReviewSubmissionVerdict.APPROVE_WITH_SUGGESTIONS -> {
            Res.string.code_review_sent_approve_with_suggestions to null
        }

        CodeReviewSubmissionVerdict.WAIT_FOR_AUTHOR -> {
            Res.string.code_review_sent_wait_for_author to null
        }

        CodeReviewSubmissionVerdict.REQUEST_CHANGES -> {
            if (host == CodeHostKind.AZURE_DEV_OPS) {
                Res.string.code_review_sent_reject_none to Res.plurals.code_review_sent_reject
            } else {
                Res.string.code_review_sent_request_changes_none to Res.plurals.code_review_sent_request_changes
            }
        }
    }
    return if (count == 0 || some == null) stringResource(none) else pluralStringResource(some, count, count)
}

private val previewState = ReviewState(
    CodeHostKind.GITHUB,
    48,
    listOf(
        CodeReviewDraftComment(
            "p",
            CodeReviewLinePosition("Map.swift", newLine = 2, side = CodeReviewLineSide.NEW),
            "Why 12?",
            Clock.System.now(),
        ),
    ),
    CodeReviewSubmissionVerdict.APPROVE,
)
private val noActions = ReviewActions({}, {}, {}, {}, {}, {}, {})

@StackScreenPreview
@Composable
private fun ReviewPreview() = PreviewTheme { ReviewScreen(previewState, TextFieldState(), noActions, rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun OwnReviewPreview() = PreviewTheme {
    ReviewScreen(
        previewState.copy(host = CodeHostKind.AZURE_DEV_OPS, isOwn = true, verdict = CodeReviewSubmissionVerdict.COMMENT),
        TextFieldState(),
        noActions,
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun ReviewSentPreview() = PreviewTheme {
    val phase = ReviewPhase.Sent(CodeReviewSubmissionVerdict.APPROVE, 2)
    ReviewScreen(previewState.copy(phase = phase), TextFieldState(), noActions, rememberStackSnackbarState())
}
