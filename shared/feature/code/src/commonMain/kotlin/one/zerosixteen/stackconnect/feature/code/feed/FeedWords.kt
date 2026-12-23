package one.zerosixteen.stackconnect.feature.code.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.CodeFeedEvent
import one.zerosixteen.stackconnect.core.model.CodeFeedEventKind
import one.zerosixteen.stackconnect.core.model.CodeFeedTarget
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeInboxItem
import one.zerosixteen.stackconnect.core.model.CodeInboxReason
import one.zerosixteen.stackconnect.core.model.CodeInboxSubjectKind
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_feed_event_branch_created
import one.zerosixteen.stackconnect.core.resources.code_feed_event_fork
import one.zerosixteen.stackconnect.core.resources.code_feed_event_issue_closed
import one.zerosixteen.stackconnect.core.resources.code_feed_event_issue_comment
import one.zerosixteen.stackconnect.core.resources.code_feed_event_issue_opened
import one.zerosixteen.stackconnect.core.resources.code_feed_event_merge_request_approved
import one.zerosixteen.stackconnect.core.resources.code_feed_event_merge_request_closed
import one.zerosixteen.stackconnect.core.resources.code_feed_event_merge_request_comment
import one.zerosixteen.stackconnect.core.resources.code_feed_event_merge_request_merged
import one.zerosixteen.stackconnect.core.resources.code_feed_event_merge_request_opened
import one.zerosixteen.stackconnect.core.resources.code_feed_event_pull_request_closed
import one.zerosixteen.stackconnect.core.resources.code_feed_event_pull_request_comment
import one.zerosixteen.stackconnect.core.resources.code_feed_event_pull_request_merged
import one.zerosixteen.stackconnect.core.resources.code_feed_event_pull_request_opened
import one.zerosixteen.stackconnect.core.resources.code_feed_event_pull_request_review
import one.zerosixteen.stackconnect.core.resources.code_feed_event_push
import one.zerosixteen.stackconnect.core.resources.code_feed_event_push_many
import one.zerosixteen.stackconnect.core.resources.code_feed_event_push_one
import one.zerosixteen.stackconnect.core.resources.code_feed_event_release_published
import one.zerosixteen.stackconnect.core.resources.code_feed_event_star
import one.zerosixteen.stackconnect.core.resources.code_feed_event_tag_created
import one.zerosixteen.stackconnect.core.resources.code_feed_filter_all
import one.zerosixteen.stackconnect.core.resources.code_feed_filter_merge_requests
import one.zerosixteen.stackconnect.core.resources.code_feed_filter_pull_requests
import one.zerosixteen.stackconnect.core.resources.code_feed_filter_releases
import one.zerosixteen.stackconnect.core.resources.code_feed_filter_stars_and_forks
import one.zerosixteen.stackconnect.core.resources.code_feed_inbox_filter_builds
import one.zerosixteen.stackconnect.core.resources.code_feed_inbox_filter_my_pull_requests
import one.zerosixteen.stackconnect.core.resources.code_feed_inbox_filter_participating
import one.zerosixteen.stackconnect.core.resources.code_feed_inbox_filter_pending_todos
import one.zerosixteen.stackconnect.core.resources.code_feed_inbox_filter_review
import one.zerosixteen.stackconnect.core.resources.code_feed_inbox_filter_unread
import one.zerosixteen.stackconnect.core.resources.code_feed_inbox_filter_work_items
import one.zerosixteen.stackconnect.core.resources.code_feed_reason_approval_required
import one.zerosixteen.stackconnect.core.resources.code_feed_reason_assigned
import one.zerosixteen.stackconnect.core.resources.code_feed_reason_author
import one.zerosixteen.stackconnect.core.resources.code_feed_reason_build_failed
import one.zerosixteen.stackconnect.core.resources.code_feed_reason_ci_failed
import one.zerosixteen.stackconnect.core.resources.code_feed_reason_comment
import one.zerosixteen.stackconnect.core.resources.code_feed_reason_mention
import one.zerosixteen.stackconnect.core.resources.code_feed_reason_other
import one.zerosixteen.stackconnect.core.resources.code_feed_reason_pipeline_failed
import one.zerosixteen.stackconnect.core.resources.code_feed_reason_review_requested
import one.zerosixteen.stackconnect.core.resources.code_feed_reason_state_change
import one.zerosixteen.stackconnect.core.resources.code_feed_reason_vote_requested
import one.zerosixteen.stackconnect.core.resources.code_feed_reason_watching
import one.zerosixteen.stackconnect.core.resources.code_feed_reason_your_pull_request
import one.zerosixteen.stackconnect.core.resources.code_feed_someone
import one.zerosixteen.stackconnect.core.resources.code_feed_tab_notifications
import one.zerosixteen.stackconnect.core.resources.code_feed_tab_pending
import one.zerosixteen.stackconnect.core.resources.code_feed_tab_todo
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** "**avery-j** opened pull request **#42**". The order of the words is the language's: the names go where it puts them. */
@Composable
internal fun sentence(event: CodeFeedEvent, host: CodeHostKind): AnnotatedString {
    val count = (event.target as? CodeFeedTarget.Push)?.reference?.commitCount
    return filled(
        stringResource(event.kind.sentence(host, count)),
        event.actor,
        event.subject ?: event.repositoryPath.substringAfterLast('/'),
        count,
    )
}

/** Writes the names in bold into a sentence with `{actor}`, `{subject}` and `{count}`. */
@Composable
internal fun filled(template: String, actor: String?, subject: String, count: Int? = null): AnnotatedString {
    val someone = stringResource(Res.string.code_feed_someone)
    return remember(template, actor, subject, count, someone) {
        buildAnnotatedString {
            var at = 0
            for (match in places.findAll(template)) {
                append(template.substring(at, match.range.first))
                when (match.groupValues[1]) {
                    "count" -> append(count.toString())
                    "actor" -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(actor ?: someone) }
                    else -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(subject) }
                }
                at = match.range.last + 1
            }
            append(template.substring(at))
        }
    }
}

private val places = Regex("\\{(actor|subject|count)\\}")

internal fun pushSentence(count: Int?): StringResource = when (count) {
    null, 0 -> Res.string.code_feed_event_push
    1 -> Res.string.code_feed_event_push_one
    else -> Res.string.code_feed_event_push_many
}

@Suppress("CyclomaticComplexMethod")
private fun CodeFeedEventKind.sentence(host: CodeHostKind, commits: Int?): StringResource {
    val isGitLab = host == CodeHostKind.GITLAB
    return when (this) {
        CodeFeedEventKind.PULL_REQUEST_OPENED -> {
            if (isGitLab) Res.string.code_feed_event_merge_request_opened else Res.string.code_feed_event_pull_request_opened
        }

        CodeFeedEventKind.PULL_REQUEST_MERGED -> {
            if (isGitLab) Res.string.code_feed_event_merge_request_merged else Res.string.code_feed_event_pull_request_merged
        }

        CodeFeedEventKind.PULL_REQUEST_CLOSED -> {
            if (isGitLab) Res.string.code_feed_event_merge_request_closed else Res.string.code_feed_event_pull_request_closed
        }

        CodeFeedEventKind.PULL_REQUEST_COMMENT -> {
            if (isGitLab) Res.string.code_feed_event_merge_request_comment else Res.string.code_feed_event_pull_request_comment
        }

        CodeFeedEventKind.PULL_REQUEST_REVIEW -> {
            if (isGitLab) Res.string.code_feed_event_merge_request_approved else Res.string.code_feed_event_pull_request_review
        }

        CodeFeedEventKind.ISSUE_OPENED -> {
            Res.string.code_feed_event_issue_opened
        }

        CodeFeedEventKind.ISSUE_CLOSED -> {
            Res.string.code_feed_event_issue_closed
        }

        CodeFeedEventKind.ISSUE_COMMENT -> {
            Res.string.code_feed_event_issue_comment
        }

        CodeFeedEventKind.RELEASE_PUBLISHED -> {
            Res.string.code_feed_event_release_published
        }

        CodeFeedEventKind.PUSH -> {
            pushSentence(commits)
        }

        CodeFeedEventKind.BRANCH_CREATED -> {
            Res.string.code_feed_event_branch_created
        }

        CodeFeedEventKind.TAG_CREATED -> {
            Res.string.code_feed_event_tag_created
        }

        CodeFeedEventKind.STAR -> {
            Res.string.code_feed_event_star
        }

        CodeFeedEventKind.FORK -> {
            Res.string.code_feed_event_fork
        }
    }
}

/** The small mark on the avatar: what was done, without reading. */
internal val CodeFeedEventKind.mark: Pair<DrawableResource, StatusTone>
    get() = when (this) {
        CodeFeedEventKind.PULL_REQUEST_OPENED -> StackIcons.GitPullRequest to StatusTone.SUCCESS
        CodeFeedEventKind.PULL_REQUEST_MERGED -> StackIcons.Merge to StatusTone.MERGED
        CodeFeedEventKind.PULL_REQUEST_CLOSED -> StackIcons.Close to StatusTone.ERROR
        CodeFeedEventKind.PULL_REQUEST_REVIEW -> StackIcons.Check to StatusTone.SUCCESS
        CodeFeedEventKind.PULL_REQUEST_COMMENT, CodeFeedEventKind.ISSUE_COMMENT -> StackIcons.ChatFilled to StatusTone.NEUTRAL
        CodeFeedEventKind.ISSUE_OPENED -> StackIcons.Adjust to StatusTone.SUCCESS
        CodeFeedEventKind.ISSUE_CLOSED -> StackIcons.CheckCircle to StatusTone.MERGED
        CodeFeedEventKind.RELEASE_PUBLISHED -> StackIcons.Package2 to StatusTone.WARNING
        CodeFeedEventKind.PUSH -> StackIcons.ArrowUpward to StatusTone.INFO
        CodeFeedEventKind.BRANCH_CREATED -> StackIcons.GitBranch to StatusTone.INFO
        CodeFeedEventKind.TAG_CREATED -> StackIcons.Sell to StatusTone.WARNING
        CodeFeedEventKind.STAR -> StackIcons.StarFilled to StatusTone.WARNING
        CodeFeedEventKind.FORK -> StackIcons.GitFork to StatusTone.NEUTRAL
    }

internal val CodeInboxItem.mark: Pair<DrawableResource, StatusTone>
    get() = when {
        reason == CodeInboxReason.CI_FAILED -> StackIcons.CancelFilled to StatusTone.ERROR
        reason == CodeInboxReason.MENTION || reason == CodeInboxReason.COMMENT -> StackIcons.ChatFilled to StatusTone.MERGED
        subjectKind == CodeInboxSubjectKind.PULL_REQUEST -> StackIcons.GitPullRequest to StatusTone.SUCCESS
        subjectKind == CodeInboxSubjectKind.ISSUE -> StackIcons.Adjust to StatusTone.SUCCESS
        subjectKind == CodeInboxSubjectKind.RELEASE -> StackIcons.Package2 to StatusTone.WARNING
        subjectKind == CodeInboxSubjectKind.COMMIT -> StackIcons.Commit to StatusTone.INFO
        subjectKind == CodeInboxSubjectKind.RUN -> StackIcons.BoltFilled to StatusTone.WARNING
        subjectKind == CodeInboxSubjectKind.DISCUSSION -> StackIcons.ForumFilled to StatusTone.INFO
        else -> StackIcons.NotificationsFilled to StatusTone.NEUTRAL
    }

internal fun CodeInboxReason.label(host: CodeHostKind): Pair<StringResource, StatusTone> {
    val isAzure = host == CodeHostKind.AZURE_DEV_OPS
    return when (this) {
        CodeInboxReason.REVIEW_REQUESTED -> {
            (if (isAzure) Res.string.code_feed_reason_vote_requested else Res.string.code_feed_reason_review_requested) to StatusTone.INFO
        }

        CodeInboxReason.CI_FAILED -> {
            when (host) {
                CodeHostKind.GITLAB -> Res.string.code_feed_reason_pipeline_failed
                CodeHostKind.AZURE_DEV_OPS -> Res.string.code_feed_reason_build_failed
                else -> Res.string.code_feed_reason_ci_failed
            } to StatusTone.ERROR
        }

        CodeInboxReason.MENTION -> {
            Res.string.code_feed_reason_mention to StatusTone.MERGED
        }

        CodeInboxReason.AUTHOR -> {
            if (isAzure) {
                Res.string.code_feed_reason_your_pull_request to StatusTone.WARNING
            } else {
                Res.string.code_feed_reason_author to StatusTone.NEUTRAL
            }
        }

        CodeInboxReason.WATCHING -> {
            Res.string.code_feed_reason_watching to StatusTone.SUCCESS
        }

        CodeInboxReason.ASSIGNED -> {
            Res.string.code_feed_reason_assigned to StatusTone.INFO
        }

        CodeInboxReason.COMMENT -> {
            Res.string.code_feed_reason_comment to StatusTone.NEUTRAL
        }

        CodeInboxReason.STATE_CHANGE -> {
            Res.string.code_feed_reason_state_change to StatusTone.NEUTRAL
        }

        CodeInboxReason.APPROVAL_REQUIRED -> {
            Res.string.code_feed_reason_approval_required to StatusTone.SUCCESS
        }

        CodeInboxReason.OTHER -> {
            Res.string.code_feed_reason_other to StatusTone.NEUTRAL
        }
    }
}

internal fun ActivityFilter.title(host: CodeHostKind): StringResource = when (this) {
    ActivityFilter.ALL -> {
        Res.string.code_feed_filter_all
    }

    ActivityFilter.RELEASES -> {
        Res.string.code_feed_filter_releases
    }

    ActivityFilter.STARS_AND_FORKS -> {
        Res.string.code_feed_filter_stars_and_forks
    }

    ActivityFilter.PULL_REQUESTS -> {
        if (host == CodeHostKind.GITLAB) Res.string.code_feed_filter_merge_requests else Res.string.code_feed_filter_pull_requests
    }
}

internal fun InboxFilter.title(host: CodeHostKind): StringResource = when (this) {
    InboxFilter.UNREAD -> {
        if (host == CodeHostKind.GITLAB) Res.string.code_feed_inbox_filter_pending_todos else Res.string.code_feed_inbox_filter_unread
    }

    InboxFilter.PARTICIPATING -> {
        Res.string.code_feed_inbox_filter_participating
    }

    InboxFilter.ALL -> {
        Res.string.code_feed_filter_all
    }

    InboxFilter.REVIEW -> {
        Res.string.code_feed_inbox_filter_review
    }

    InboxFilter.MINE -> {
        Res.string.code_feed_inbox_filter_my_pull_requests
    }

    InboxFilter.WORK_ITEMS -> {
        Res.string.code_feed_inbox_filter_work_items
    }

    InboxFilter.BUILDS -> {
        Res.string.code_feed_inbox_filter_builds
    }
}

/** The inbox as its host calls it. */
internal val CodeHostKind.inboxTitle: StringResource
    get() = when (this) {
        CodeHostKind.GITLAB -> Res.string.code_feed_tab_todo
        CodeHostKind.AZURE_DEV_OPS -> Res.string.code_feed_tab_pending
        else -> Res.string.code_feed_tab_notifications
    }
