package one.zerosixteen.stackconnect.feature.code.pulls

import androidx.compose.runtime.Composable
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeReviewVerdict
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_pr_verdict_approved
import one.zerosixteen.stackconnect.core.resources.code_pr_verdict_approved_with_suggestions
import one.zerosixteen.stackconnect.core.resources.code_pr_verdict_changes_requested
import one.zerosixteen.stackconnect.core.resources.code_pr_verdict_commented
import one.zerosixteen.stackconnect.core.resources.code_pr_verdict_line_approved
import one.zerosixteen.stackconnect.core.resources.code_pr_verdict_line_approved_with_suggestions
import one.zerosixteen.stackconnect.core.resources.code_pr_verdict_line_changes_requested
import one.zerosixteen.stackconnect.core.resources.code_pr_verdict_line_commented
import one.zerosixteen.stackconnect.core.resources.code_pr_verdict_line_rejected
import one.zerosixteen.stackconnect.core.resources.code_pr_verdict_line_waiting_for_author
import one.zerosixteen.stackconnect.core.resources.code_pr_verdict_pending
import one.zerosixteen.stackconnect.core.resources.code_pr_verdict_rejected
import one.zerosixteen.stackconnect.core.resources.code_pr_verdict_waiting_for_author
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun VerdictLabel(verdict: CodeReviewVerdict, host: CodeHostKind) {
    val text = when (verdict) {
        CodeReviewVerdict.APPROVED -> {
            Res.string.code_pr_verdict_approved
        }

        CodeReviewVerdict.APPROVED_WITH_SUGGESTIONS -> {
            Res.string.code_pr_verdict_approved_with_suggestions
        }

        CodeReviewVerdict.CHANGES_REQUESTED -> {
            if (host.rejects) Res.string.code_pr_verdict_rejected else Res.string.code_pr_verdict_changes_requested
        }

        CodeReviewVerdict.WAITING_FOR_AUTHOR -> {
            Res.string.code_pr_verdict_waiting_for_author
        }

        CodeReviewVerdict.COMMENTED -> {
            Res.string.code_pr_verdict_commented
        }

        CodeReviewVerdict.PENDING -> {
            Res.string.code_pr_verdict_pending
        }
    }
    StackStatusLabel(stringResource(text), verdict.tone, icon = verdict.icon)
}

/** What a review without a text says. */
@Composable
internal fun VerdictLine(verdict: CodeReviewVerdict, host: CodeHostKind) {
    val text = when (verdict) {
        CodeReviewVerdict.APPROVED -> {
            Res.string.code_pr_verdict_line_approved
        }

        CodeReviewVerdict.APPROVED_WITH_SUGGESTIONS -> {
            Res.string.code_pr_verdict_line_approved_with_suggestions
        }

        CodeReviewVerdict.CHANGES_REQUESTED -> {
            if (host.rejects) Res.string.code_pr_verdict_line_rejected else Res.string.code_pr_verdict_line_changes_requested
        }

        CodeReviewVerdict.WAITING_FOR_AUTHOR -> {
            Res.string.code_pr_verdict_line_waiting_for_author
        }

        CodeReviewVerdict.COMMENTED, CodeReviewVerdict.PENDING -> {
            Res.string.code_pr_verdict_line_commented
        }
    }
    StackStatusLabel(
        stringResource(text),
        if (verdict ==
            CodeReviewVerdict.COMMENTED
        ) {
            StatusTone.INFO
        } else {
            verdict.tone
        },
        icon = verdict.icon,
    )
}

/** Azure DevOps has a vote against where the others ask for changes. */
private val CodeHostKind.rejects: Boolean get() = this == CodeHostKind.AZURE_DEV_OPS

private val CodeReviewVerdict.tone: StatusTone
    get() = when (this) {
        CodeReviewVerdict.APPROVED, CodeReviewVerdict.APPROVED_WITH_SUGGESTIONS -> StatusTone.SUCCESS
        CodeReviewVerdict.CHANGES_REQUESTED -> StatusTone.ERROR
        CodeReviewVerdict.WAITING_FOR_AUTHOR -> StatusTone.WARNING
        CodeReviewVerdict.COMMENTED -> StatusTone.NEUTRAL
        CodeReviewVerdict.PENDING -> StatusTone.INFO
    }

private val CodeReviewVerdict.icon: DrawableResource
    get() = when (this) {
        CodeReviewVerdict.APPROVED, CodeReviewVerdict.APPROVED_WITH_SUGGESTIONS -> StackIcons.CheckCircleFilled
        CodeReviewVerdict.CHANGES_REQUESTED -> StackIcons.ErrorFilled
        CodeReviewVerdict.WAITING_FOR_AUTHOR, CodeReviewVerdict.PENDING -> StackIcons.ScheduleFilled
        CodeReviewVerdict.COMMENTED -> StackIcons.ChatFilled
    }
