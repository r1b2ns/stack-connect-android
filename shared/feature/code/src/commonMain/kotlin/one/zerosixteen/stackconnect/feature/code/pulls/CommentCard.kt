package one.zerosixteen.stackconnect.feature.code.pulls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.LocalItemName
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.markdown.StackMarkdown
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.monospace
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeReviewComment
import one.zerosixteen.stackconnect.core.model.CodeReviewLinePosition
import one.zerosixteen.stackconnect.core.model.CodeReviewThread
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_issues_someone
import one.zerosixteen.stackconnect.core.resources.code_pr_conversation_line
import one.zerosixteen.stackconnect.core.resources.code_pr_conversation_outdated
import one.zerosixteen.stackconnect.core.resources.code_pr_conversation_resolved
import one.zerosixteen.stackconnect.core.resources.code_pr_reviewer_you
import one.zerosixteen.stackconnect.core.resources.code_review_reply
import one.zerosixteen.stackconnect.feature.code.common.ago
import org.jetbrains.compose.resources.stringResource

/** A comment of a pull request, in its conversation or under a line of the diff. */
@Composable
internal fun CommentCard(
    comment: CodeReviewComment,
    host: CodeHostKind,
    modifier: Modifier = Modifier,
    isReply: Boolean = false,
    /** Where it was made, when the screen does not show the line. */
    location: CodeReviewLinePosition? = null,
    onOpenLocation: (() -> Unit)? = null,
    badges: (@Composable () -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
) = Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
    Column(Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), itemVerticalAlignment = Alignment.CenterVertically) {
            if (isReply) StackIcon(StackIcons.Reply, stringResource(Res.string.code_review_reply), size = Sizes.icon)
            Text(comment.authorName, style = MaterialTheme.typography.titleSmall)
            comment.createdAt?.let {
                Text(it.ago(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            badges?.invoke()
        }
        location?.let { Location(it, onOpenLocation) }
        if (comment.body.isBlank()) {
            comment.verdict?.let { VerdictLine(it, host) }
        } else {
            SelectionContainer { StackMarkdown(comment.body) }
        }
        actions?.let { CompositionLocalProvider(LocalItemName provides comment.authorName, it) }
    }
}

@Composable
private fun Location(position: CodeReviewLinePosition, onOpen: (() -> Unit)?) {
    val line = position.newLine ?: position.oldLine
    val file = position.path.substringAfterLast('/')
    val text = if (line == null) file else stringResource(Res.string.code_pr_conversation_line, file, line)
    if (onOpen == null) {
        Text(text, style = MaterialTheme.typography.bodySmall.monospace(), color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        StackButton(text, onOpen, emphasis = ButtonEmphasis.TEXT, size = ButtonSize.EXTRA_SMALL, icon = StackIcons.Code)
    }
}

internal val CodeReviewComment.authorName: String
    @Composable get() = if (isViewer) {
        stringResource(Res.string.code_pr_reviewer_you)
    } else {
        author
            ?: stringResource(Res.string.code_issues_someone)
    }

/** What is only true of a whole thread shows on its first comment. */
@Composable
internal fun ThreadBadges(thread: CodeReviewThread) {
    if (thread.isOutdated) StackStatusLabel(stringResource(Res.string.code_pr_conversation_outdated), StatusTone.NEUTRAL)
    if (thread.isResolved == true) StackStatusLabel(stringResource(Res.string.code_pr_conversation_resolved), StatusTone.MERGED)
}
