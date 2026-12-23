package one.zerosixteen.stackconnect.feature.code.merge

import one.zerosixteen.stackconnect.core.catalog.text
import one.zerosixteen.stackconnect.core.designsystem.component.CheckMark
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeMergeBlock
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.model.CodeReviewVerdict
import one.zerosixteen.stackconnect.core.model.CodeReviewer
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_approvals
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_approvals_missing
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_approvals_missing_count
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_approvals_none
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_approvals_ok
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_behind_detail
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_changes_requested
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_checks
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_checks_failing
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_checks_none
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_checks_none_on_merge_request
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_checks_none_on_pull_request
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_checks_not_required
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_checks_passed
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_checks_pending
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_checks_running_not_required
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_conflicts
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_conflicts_detail
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_draft
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_draft_detail
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_no_conflicts
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_no_conflicts_detail
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_other
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_other_code
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_other_detail
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_policy
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_policy_detail
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_policy_unnamed
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_threads
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_threads_detail
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_unknown
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_unknown_detail
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_up_to_date
import one.zerosixteen.stackconnect.core.resources.code_merge_ready_up_to_date_detail
import one.zerosixteen.stackconnect.core.resources.code_merge_reason_behind
import one.zerosixteen.stackconnect.core.resources.code_merge_reason_changes_requested
import one.zerosixteen.stackconnect.core.resources.code_merge_reason_checks_failing
import one.zerosixteen.stackconnect.core.resources.code_merge_reason_checks_pending
import one.zerosixteen.stackconnect.core.resources.code_merge_reason_conflicts
import one.zerosixteen.stackconnect.core.resources.code_merge_reason_draft
import one.zerosixteen.stackconnect.core.resources.code_merge_reason_draft_gitlab
import one.zerosixteen.stackconnect.core.resources.code_merge_reason_threads
import one.zerosixteen.stackconnect.feature.code.history.CommitChecks
import one.zerosixteen.stackconnect.feature.code.pulls.pullWord
import org.jetbrains.compose.resources.StringResource

/** One line of what a merge needs. */
data class ReadyRow(val mark: CheckMark?, val title: UiText, val detail: UiText)

private fun row(mark: CheckMark?, title: StringResource, detail: UiText) = ReadyRow(mark, UiText.of(title), detail)

private fun row(mark: CheckMark?, title: StringResource, detail: StringResource) = row(mark, title, UiText.of(detail))

/** What stands in the way of the merge, and what does not. */
internal fun CodePullRequestDetail.readiness(host: CodeHostKind, checks: CommitChecks?, reviewers: List<CodeReviewer>): List<ReadyRow> {
    if (mergeability.isUnknown) {
        val detail = UiText.of(Res.string.code_merge_ready_unknown_detail, host.displayName, host.displayName)
        return listOf(row(CheckMark.UNKNOWN, Res.string.code_merge_ready_unknown, detail))
    }
    val blocks = mergeability.blocks
    return buildList {
        if (CodeMergeBlock.Draft in
            blocks
        ) {
            add(row(CheckMark.BLOCKING, Res.string.code_merge_ready_draft, Res.string.code_merge_ready_draft_detail))
        }
        add(checksRow(host, blocks, checks))
        add(approvalsRow(blocks, reviewers))
        if (CodeMergeBlock.Conflicts in blocks) {
            val detail = UiText.of(Res.string.code_merge_ready_conflicts_detail, targetBranch)
            add(row(CheckMark.BLOCKING, Res.string.code_merge_ready_conflicts, detail))
        } else {
            add(row(CheckMark.DONE, Res.string.code_merge_ready_no_conflicts, Res.string.code_merge_ready_no_conflicts_detail))
        }
        val isBehind = CodeMergeBlock.BehindTarget in blocks
        add(
            ReadyRow(
                if (isBehind) CheckMark.ATTENTION else CheckMark.DONE,
                UiText.of(Res.string.code_merge_ready_up_to_date, targetBranch),
                if (isBehind) {
                    UiText.of(Res.string.code_merge_ready_behind_detail, targetBranch)
                } else {
                    UiText.of(Res.string.code_merge_ready_up_to_date_detail)
                },
            ),
        )
        if (CodeMergeBlock.UnresolvedThreads in blocks) {
            add(row(CheckMark.BLOCKING, Res.string.code_merge_ready_threads, Res.string.code_merge_ready_threads_detail))
        }
        for (block in blocks) otherRow(block, host)?.let(::add)
    }
}

private fun otherRow(block: CodeMergeBlock, host: CodeHostKind): ReadyRow? = when (block) {
    is CodeMergeBlock.Policy -> row(CheckMark.BLOCKING, Res.string.code_merge_ready_policy, block.text)
    is CodeMergeBlock.Other -> row(CheckMark.BLOCKING, Res.string.code_merge_ready_other, block.text(host))
    else -> null
}

private val CodeMergeBlock.Policy.text: UiText
    get() = if (name.isBlank()) {
        UiText.of(
            Res.string.code_merge_ready_policy_unnamed,
        )
    } else {
        UiText.of(Res.string.code_merge_ready_policy_detail, name)
    }

private fun CodeMergeBlock.Other.text(host: CodeHostKind): UiText = code?.ifBlank { null }?.let {
    UiText.of(Res.string.code_merge_ready_other_code, host.displayName, it, host.displayName)
} ?: UiText.of(Res.string.code_merge_ready_other_detail, host.displayName, host.displayName)

private fun checksRow(host: CodeHostKind, blocks: List<CodeMergeBlock>, checks: CommitChecks?): ReadyRow {
    val (mark, text) = when {
        CodeMergeBlock.ChecksFailing in blocks -> {
            CheckMark.BLOCKING to Res.string.code_merge_ready_checks_failing
        }

        CodeMergeBlock.ChecksPending in blocks -> {
            CheckMark.ATTENTION to Res.string.code_merge_ready_checks_pending
        }

        checks == null -> {
            null to host.pullWord(
                Res.string.code_merge_ready_checks_none_on_pull_request,
                Res.string.code_merge_ready_checks_none_on_merge_request,
            )
        }

        checks.status == CodePipelineStatus.SUCCEEDED -> {
            CheckMark.DONE to Res.string.code_merge_ready_checks_passed
        }

        checks.status == CodePipelineStatus.FAILED -> {
            CheckMark.ATTENTION to Res.string.code_merge_ready_checks_not_required
        }

        checks.status == CodePipelineStatus.RUNNING || checks.status == CodePipelineStatus.QUEUED -> {
            CheckMark.ATTENTION to Res.string.code_merge_ready_checks_running_not_required
        }

        else -> {
            CheckMark.DONE to Res.string.code_merge_ready_checks_none
        }
    }
    return row(mark, Res.string.code_merge_ready_checks, text)
}

private fun approvalsRow(blocks: List<CodeMergeBlock>, reviewers: List<CodeReviewer>): ReadyRow {
    val missing = blocks.firstNotNullOfOrNull { it as? CodeMergeBlock.ApprovalsMissing }
    val approvers = reviewers
        .filter { it.verdict == CodeReviewVerdict.APPROVED || it.verdict == CodeReviewVerdict.APPROVED_WITH_SUGGESTIONS }
        .map { it.displayName ?: it.login ?: it.id }
    val (mark, text) = when {
        CodeMergeBlock.ChangesRequested in blocks -> CheckMark.BLOCKING to UiText.of(Res.string.code_merge_ready_changes_requested)
        missing != null -> CheckMark.BLOCKING to missing.text
        approvers.isNotEmpty() -> CheckMark.DONE to UiText.of(Res.string.code_merge_ready_approvals_ok, approvers.joinToString())
        else -> CheckMark.DONE to UiText.of(Res.string.code_merge_ready_approvals_none)
    }
    return row(mark, Res.string.code_merge_ready_approvals, text)
}

private val CodeMergeBlock.ApprovalsMissing.text: UiText
    get() = missing?.let { UiText.of(Res.plurals.code_merge_ready_approvals_missing_count, it, it) }
        ?: UiText.of(Res.string.code_merge_ready_approvals_missing)

/** What to do about each thing that blocks the merge. */
internal fun CodePullRequestDetail.blockedReasons(host: CodeHostKind): List<UiText> = mergeability.blocks.mapNotNull { block ->
    when (block) {
        CodeMergeBlock.NotOpen -> {
            null
        }

        CodeMergeBlock.Draft -> {
            if (host == CodeHostKind.GITLAB) {
                UiText.of(Res.string.code_merge_reason_draft_gitlab)
            } else {
                UiText.of(Res.string.code_merge_reason_draft, host.displayName)
            }
        }

        CodeMergeBlock.Conflicts -> {
            UiText.of(Res.string.code_merge_reason_conflicts, host.displayName)
        }

        CodeMergeBlock.ChecksFailing -> {
            UiText.of(Res.string.code_merge_reason_checks_failing)
        }

        CodeMergeBlock.ChecksPending -> {
            UiText.of(Res.string.code_merge_reason_checks_pending)
        }

        is CodeMergeBlock.ApprovalsMissing -> {
            block.text
        }

        CodeMergeBlock.ChangesRequested -> {
            UiText.of(Res.string.code_merge_reason_changes_requested)
        }

        CodeMergeBlock.BehindTarget -> {
            UiText.of(Res.string.code_merge_reason_behind, sourceBranch, targetBranch)
        }

        CodeMergeBlock.UnresolvedThreads -> {
            UiText.of(Res.string.code_merge_reason_threads)
        }

        is CodeMergeBlock.Policy -> {
            block.text
        }

        is CodeMergeBlock.Other -> {
            block.text(host)
        }
    }
}
