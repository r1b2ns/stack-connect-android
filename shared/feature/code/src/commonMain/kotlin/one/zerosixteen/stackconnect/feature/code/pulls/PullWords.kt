package one.zerosixteen.stackconnect.feature.code.pulls

import androidx.compose.runtime.Composable
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePullRequestState
import one.zerosixteen.stackconnect.core.model.CodeReviewSummary
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_pr_review_approved_count
import one.zerosixteen.stackconnect.core.resources.code_pr_review_changes_requested
import one.zerosixteen.stackconnect.core.resources.code_pr_review_conflicts
import one.zerosixteen.stackconnect.core.resources.code_pr_review_pending
import one.zerosixteen.stackconnect.core.resources.code_pr_review_waiting
import one.zerosixteen.stackconnect.core.resources.code_pr_state_closed
import one.zerosixteen.stackconnect.core.resources.code_pr_state_draft
import one.zerosixteen.stackconnect.core.resources.code_pr_state_merged
import one.zerosixteen.stackconnect.core.resources.code_pr_state_open
import org.jetbrains.compose.resources.stringResource

/** `#48`, or `!48` where a pull request and an issue may have the same number. */
internal fun CodeHostKind.pullReference(number: Int): String = if (this == CodeHostKind.GITHUB) "#$number" else "!$number"

/** GitHub and GitLab each have a word for it, the texts of GitLab end the same way. */
internal fun <T> CodeHostKind.pullWord(other: T, gitLab: T): T = if (this == CodeHostKind.GITLAB) gitLab else other

/** The one thing to know about the reviews of a pull request, in a list. */
enum class PullReview { YOURS, CONFLICTS, CHANGES_REQUESTED, APPROVED, WAITING }

internal fun CodeReviewSummary.review(): PullReview = when {
    awaitsViewer -> PullReview.YOURS
    hasConflicts == true -> PullReview.CONFLICTS
    changesRequested -> PullReview.CHANGES_REQUESTED
    approvals > 0 -> PullReview.APPROVED
    else -> PullReview.WAITING
}

@Composable
internal fun PullReviewLabel(review: PullReview, approvals: Int) = when (review) {
    PullReview.YOURS -> StackStatusLabel(stringResource(Res.string.code_pr_review_pending), StatusTone.INFO)
    PullReview.CONFLICTS -> StackStatusLabel(stringResource(Res.string.code_pr_review_conflicts), StatusTone.WARNING)
    PullReview.CHANGES_REQUESTED -> StackStatusLabel(stringResource(Res.string.code_pr_review_changes_requested), StatusTone.ERROR)
    PullReview.APPROVED -> StackStatusLabel(stringResource(Res.string.code_pr_review_approved_count, approvals), StatusTone.SUCCESS)
    PullReview.WAITING -> StackStatusLabel(stringResource(Res.string.code_pr_review_waiting), StatusTone.NEUTRAL)
}

@Composable
internal fun PullStateLabel(state: CodePullRequestState) = when (state) {
    CodePullRequestState.OPEN -> StackStatusLabel(
        stringResource(Res.string.code_pr_state_open),
        StatusTone.SUCCESS,
        icon = StackIcons.GitPullRequest,
    )

    CodePullRequestState.DRAFT -> StackStatusLabel(
        stringResource(Res.string.code_pr_state_draft),
        StatusTone.NEUTRAL,
        icon = StackIcons.GitPullRequest,
    )

    CodePullRequestState.MERGED -> StackStatusLabel(
        stringResource(Res.string.code_pr_state_merged),
        StatusTone.MERGED,
        icon = StackIcons.Merge,
    )

    CodePullRequestState.CLOSED -> StackStatusLabel(
        stringResource(Res.string.code_pr_state_closed),
        StatusTone.ERROR,
        icon = StackIcons.Close,
    )
}
