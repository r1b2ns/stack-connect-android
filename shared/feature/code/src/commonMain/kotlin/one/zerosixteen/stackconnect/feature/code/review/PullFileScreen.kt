package one.zerosixteen.stackconnect.feature.code.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.code.DiffHunk
import one.zerosixteen.stackconnect.core.designsystem.code.DiffLine
import one.zerosixteen.stackconnect.core.designsystem.code.DiffRows
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChip
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeReviewComment
import one.zerosixteen.stackconnect.core.model.CodeReviewDraftComment
import one.zerosixteen.stackconnect.core.model.CodeReviewLinePosition
import one.zerosixteen.stackconnect.core.model.CodeReviewLineSide
import one.zerosixteen.stackconnect.core.model.CodeReviewThread
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_review_composer_title
import one.zerosixteen.stackconnect.core.resources.code_review_outside_diff
import one.zerosixteen.stackconnect.core.resources.code_review_pending
import one.zerosixteen.stackconnect.core.resources.code_review_reply
import one.zerosixteen.stackconnect.core.resources.code_review_tap_line_hint
import one.zerosixteen.stackconnect.core.resources.code_review_viewed
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.edit
import one.zerosixteen.stackconnect.feature.code.diff.DiffContent
import one.zerosixteen.stackconnect.feature.code.diff.DiffLineActions
import one.zerosixteen.stackconnect.feature.code.diff.FileDiffActions
import one.zerosixteen.stackconnect.feature.code.diff.FileDiffScreen
import one.zerosixteen.stackconnect.feature.code.diff.FileDiffState
import one.zerosixteen.stackconnect.feature.code.diff.previewFiles
import one.zerosixteen.stackconnect.feature.code.list.host
import one.zerosixteen.stackconnect.feature.code.pulls.CommentCard
import one.zerosixteen.stackconnect.feature.code.pulls.ThreadBadges
import one.zerosixteen.stackconnect.feature.code.pulls.previewThreads
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

@Immutable
internal class PullFileActions(
    val diff: FileDiffActions,
    val onSetViewed: (Boolean) -> Unit,
    val onCompose: (ComposerRequest) -> Unit,
    val onDeletePending: (CodeReviewDraftComment) -> Unit,
    val onReview: () -> Unit,
)

@Composable
internal fun PullFileScreen(state: PullFileState, actions: PullFileActions, snackbar: StackSnackbarState) {
    val file = state.diff.file
    val host = state.diff.host
    val codeOf = (state.diff.content as? DiffContent.Lines)?.rows?.all.orEmpty()
    FileDiffScreen(
        state.diff,
        actions.diff,
        snackbar,
        DiffLineActions(
            stringResource(Res.string.code_review_composer_title).takeIf { state.canComment },
            if (state.canComment && file != null) {
                { row -> row.position(file)?.let { actions.onCompose(ComposerRequest.NewComment(it, row.text)) } }
            } else {
                null
            },
            annotatedIds = state.notes.keys,
        ) { row ->
            state.notes[row.id]?.let { notes ->
                Notes(notes, host, state.canComment, showsLocation = false, code = { row.text }, actions, Modifier.padding(Spacing.s))
            }
        },
        reviewCount = if (state.canComment) state.pendingCount else 0,
        onReview = actions.onReview,
    ) {
        StackFilterChip(stringResource(Res.string.code_review_viewed), state.isViewed, { actions.onSetViewed(!state.isViewed) })
        if (state.outside.threads.isNotEmpty() || state.outside.pending.isNotEmpty()) {
            // What is above the lines has the margin of the screen already.
            CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
                StackSectionHeader(stringResource(Res.string.code_review_outside_diff))
            }
            Notes(state.outside, host, state.canComment, showsLocation = true, code = { at ->
                codeOf.firstOrNull { it.newNumber == at?.newLine && at?.newLine != null }?.text
            }, actions)
        }
        if (state.canComment && state.diff.content is DiffContent.Lines) {
            Text(
                stringResource(Res.string.code_review_tap_line_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Notes(
    notes: LineNotes,
    host: CodeHostKind,
    canComment: Boolean,
    showsLocation: Boolean,
    code: (CodeReviewLinePosition?) -> String?,
    actions: PullFileActions,
    modifier: Modifier = Modifier,
) = Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
    for (thread in notes.threads) {
        thread.comments.forEachIndexed { index, comment ->
            CommentCard(
                comment,
                host,
                isReply = index > 0,
                location = thread.position.takeIf { showsLocation && index == 0 },
                badges = if (index == 0) ({ ThreadBadges(thread) }) else null,
                actions = if (index == thread.comments.lastIndex && thread.canReply && canComment) {
                    { ReplyButton { actions.onCompose(thread.toReply(code(thread.position))) } }
                } else {
                    null
                },
            )
        }
    }
    for (comment in notes.pending) Pending(comment, host, showsLocation, code(comment.position), actions)
}

@Composable
internal fun ReplyButton(onReply: () -> Unit) =
    StackButton(stringResource(Res.string.code_review_reply), onReply, emphasis = ButtonEmphasis.TEXT, icon = StackIcons.Reply)

internal fun CodeReviewThread.toReply(code: String? = null) =
    comments.last().let { ComposerRequest.Reply(id, it.author, it.body, code) }

@Composable
private fun Pending(
    comment: CodeReviewDraftComment,
    host: CodeHostKind,
    showsLocation: Boolean,
    code: String?,
    actions: PullFileActions,
) = CommentCard(
    CodeReviewComment(comment.id, body = comment.body, isViewer = true),
    host,
    location = comment.position.takeIf { showsLocation },
    badges = { StackStatusLabel(stringResource(Res.string.code_review_pending), StatusTone.WARNING, icon = StackIcons.ScheduleFilled) },
    actions = {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            StackButton(
                stringResource(Res.string.edit),
                { actions.onCompose(ComposerRequest.Edit(comment.id, comment.position, comment.body, code)) },
                emphasis = ButtonEmphasis.TEXT,
                icon = StackIcons.Edit,
            )
            StackButton(
                stringResource(Res.string.delete),
                { actions.onDeletePending(comment) },
                emphasis = ButtonEmphasis.TEXT,
                icon = StackIcons.Delete,
            )
        }
    },
)

private val previewRows = DiffRows.of(
    listOf(
        DiffHunk(
            "@@ -1,2 +1,3 @@ func start()",
            1,
            listOf(
                DiffLine(DiffLine.Kind.CONTEXT, 1, 1, "// The map and what lies on it."),
                DiffLine(DiffLine.Kind.ADDED, null, 2, "let maxRegions = 12"),
                DiffLine(DiffLine.Kind.REMOVED, 2, null, "map.cache.clear()"),
            ),
        ),
    ),
)
private val previewState = PullFileState(
    FileDiffState(CodeHostKind.GITHUB, previewFiles.first(), DiffContent.Lines(previewRows), 1, 4),
    48,
    notes = mapOf(
        2 to LineNotes(
            previewThreads.take(1).map { it.copy(isOutdated = false) },
            listOf(
                CodeReviewDraftComment(
                    "p",
                    CodeReviewLinePosition("Map.swift", newLine = 2, side = CodeReviewLineSide.NEW),
                    "Why 12?",
                    Clock.System.now(),
                ),
            ),
        ),
    ),
    outside = LineNotes(previewThreads.take(1)),
    canComment = true,
    pendingCount = 1,
)

@StackScreenPreview
@Composable
private fun PullFilePreview() = PreviewTheme {
    PullFileScreen(previewState, PullFileActions(FileDiffActions({}, {}, {}, {}, {}, {}, {}), {}, {}, {}, {}), rememberStackSnackbarState())
}
