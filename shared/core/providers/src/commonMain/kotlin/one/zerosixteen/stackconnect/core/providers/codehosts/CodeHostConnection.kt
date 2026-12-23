package one.zerosixteen.stackconnect.core.providers.codehosts

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.CodeActivityEvent
import one.zerosixteen.stackconnect.core.model.CodeComment
import one.zerosixteen.stackconnect.core.model.CodeHostCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodePipelineJob
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeTag
import one.zerosixteen.stackconnect.core.providers.errors.ErrorText
import one.zerosixteen.stackconnect.core.providers.errors.text
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.answered_with_an_error_try_again_later
import one.zerosixteen.stackconnect.core.resources.asked_to_slow_down_try_again_in_a_few
import one.zerosixteen.stackconnect.core.resources.asked_to_slow_down_try_again_in_min
import one.zerosixteen.stackconnect.core.resources.code_write_error_rejected
import one.zerosixteen.stackconnect.core.resources.couldnt_reach_try_again
import one.zerosixteen.stackconnect.core.resources.didnt_accept_this_token_check_that_its
import one.zerosixteen.stackconnect.core.resources.no_azure_devops_organization_with_this
import one.zerosixteen.stackconnect.core.resources.no_gitlab_instance_answered_at_this
import one.zerosixteen.stackconnect.core.resources.sent_an_answer_stackconnect_couldnt_read
import one.zerosixteen.stackconnect.core.resources.this_repository_isnt_reachable_anymore
import one.zerosixteen.stackconnect.core.resources.this_token_is_missing_a_permission_give
import one.zerosixteen.stackconnect.core.resources.this_token_is_missing_a_permission_give_5fdb
import one.zerosixteen.stackconnect.core.resources.youre_offline_connect_to_the_internet
import kotlin.math.ceil
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.DurationUnit
import kotlin.time.Instant

// What the account wizard, the sync and the Now board need of a code host. Browsing, reviews, issues and the feed get
// their own interfaces with the clients of the core that serve them.

interface CodeHostAccess {
    val host: CodeHostKind

    suspend fun currentUser(): Outcome<CodeHostUser>

    /** Every repository the token reaches, the most recently active first. */
    suspend fun repositories(): Outcome<List<CodeRepository>>
}

interface CodeHostPipelines {
    /** `null` when the repository has no runs. */
    suspend fun latestPipelineRun(repository: CodeRepository, branch: String?): Outcome<CodePipelineRun?>

    suspend fun recentPipelineRuns(repository: CodeRepository, since: Instant): Outcome<List<CodePipelineRun>>

    suspend fun pipelineRun(id: String, repository: CodeRepository): Outcome<CodePipelineRun?>

    suspend fun pipelineJobs(run: CodePipelineRun, repository: CodeRepository): Outcome<List<CodePipelineJob>>

    /** The end of the log around the error, without secrets. */
    suspend fun failingLogExcerpt(job: CodePipelineJob, repository: CodeRepository): Outcome<String?>
}

interface CodeHostPullRequests {
    suspend fun openPullRequests(repository: CodeRepository): Outcome<List<CodePullRequest>>

    suspend fun openPullRequestCount(repository: CodeRepository): Outcome<CodePullRequestCount>

    /** Newest first, at most 30, merged or closed. */
    suspend fun recentlyClosedPullRequests(repository: CodeRepository): Outcome<List<CodePullRequest>>

    suspend fun pullRequestComments(
        repository: CodeRepository,
        since: Instant,
        pullRequests: List<CodePullRequest>,
    ): Outcome<List<CodeComment>>
}

interface CodeHostHistory {
    suspend fun tags(repository: CodeRepository): Outcome<List<CodeTag>>

    suspend fun activity(repository: CodeRepository, since: Instant): Outcome<List<CodeActivityEvent>>
}

interface CodeHostConnection :
    CodeHostAccess,
    CodeHostPipelines,
    CodeHostPullRequests,
    CodeHostHistory,
    AutoCloseable

/** [isLowerBound]: the host tells only that there are at least this many. */
data class CodePullRequestCount(val count: Int, val isLowerBound: Boolean = false)

/** Connections from credentials that are not saved yet. */
interface CodeHostConnectionFactory {
    fun codeHost(credentials: CodeHostCredentials): CodeHostConnection
}

/** The connections of the saved accounts. Shared: do not close them. */
interface CodeHostConnections {
    suspend fun codeHost(accountId: String): Outcome<CodeHostConnection>
}

val CodeHostKind.displayName: String
    get() = when (this) {
        CodeHostKind.GITHUB -> "GitHub"
        CodeHostKind.GITLAB -> "GitLab"
        CodeHostKind.AZURE_DEV_OPS -> "Azure DevOps"
        CodeHostKind.UNKNOWN -> ""
    }

/** What only some hosts have. The entry is hidden where it is missing. */
enum class CodeHostCapability {
    REPOSITORY_EXTRAS,
    README,
    STARRED_LIST,
    WATCHED_LIST,
    GLOBAL_SEARCH,
    STAR,
    WATCH,
    FORK,
    RELEASES,
    CONTRIBUTORS,
    ISSUES,
    ACTIVITY_FEED,
    INBOX,
    PUSH_DETAIL,

    /** GitHub: a notification can be silenced. */
    INBOX_MUTE,

    /** Notifications are read or unread. */
    INBOX_READ_STATE,
}

val CodeHostKind.capabilities: Set<CodeHostCapability>
    get() = when (this) {
        CodeHostKind.GITHUB -> CodeHostCapability.entries.toSet()

        CodeHostKind.GITLAB -> CodeHostCapability.entries.toSet() - CodeHostCapability.INBOX_MUTE

        CodeHostKind.AZURE_DEV_OPS -> setOf(
            CodeHostCapability.README,
            CodeHostCapability.FORK,
            CodeHostCapability.ISSUES,
            CodeHostCapability.INBOX,
            CodeHostCapability.PUSH_DETAIL,
        )

        CodeHostKind.UNKNOWN -> emptySet()
    }

/** Turns the answers of a code host into words that say what to do. */
class CodeHostErrors(private val host: CodeHostKind) {
    /** Where the call was made changes what "not found" means. */
    enum class Operation {
        /** Checking a token: the address or the organization may be wrong. */
        CONNECT,
        READ,

        /** Restarting, cancelling or starting a run. */
        CHANGE_RUN,
    }

    fun text(error: AppError, operation: Operation = Operation.READ): ErrorText = ErrorText(title(error, operation))

    @Suppress("CyclomaticComplexMethod")
    private fun title(error: AppError, operation: Operation): UiText = when (error) {
        is AppError.Offline -> {
            UiText.of(Res.string.youre_offline_connect_to_the_internet)
        }

        is AppError.Network -> {
            UiText.of(Res.string.couldnt_reach_try_again, host.displayName)
        }

        is AppError.Unauthorized -> {
            UiText.of(Res.string.didnt_accept_this_token_check_that_its, host.displayName)
        }

        is AppError.Forbidden -> {
            missingScope
        }

        is AppError.NotFound -> {
            notFound(operation)
        }

        is AppError.RateLimited -> {
            error.retryAfter?.takeIf { it.isPositive() }?.let { wait ->
                UiText.of(Res.string.asked_to_slow_down_try_again_in_min, host.displayName, wait.coerceAtLeast(1.minutes).roundedUpMinutes)
            } ?: UiText.of(Res.string.asked_to_slow_down_try_again_in_a_few, host.displayName)
        }

        is AppError.Server -> {
            if (operation == Operation.CHANGE_RUN && error.status in clientErrors) {
                rejected
            } else {
                UiText.of(Res.string.answered_with_an_error_try_again_later, host.displayName, error.status)
            }
        }

        is AppError.InvalidResponse -> {
            UiText.of(Res.string.sent_an_answer_stackconnect_couldnt_read, host.displayName)
        }

        is AppError.Refused -> {
            if (error.reason == Reason.SCOPE_MISSING) missingScope else error.sharedText
        }

        is AppError.Validation -> {
            if (operation == Operation.CHANGE_RUN) rejected else error.sharedText
        }

        is AppError.Unsupported, is AppError.Storage, is AppError.Unknown -> {
            error.sharedText
        }
    }

    private val rejected: UiText get() = UiText.of(Res.string.code_write_error_rejected, host.displayName)

    private val missingScope: UiText
        get() = if (host == CodeHostKind.AZURE_DEV_OPS) {
            UiText.of(Res.string.this_token_is_missing_a_permission_give_5fdb)
        } else {
            UiText.of(Res.string.this_token_is_missing_a_permission_give)
        }

    private fun notFound(operation: Operation): UiText = when {
        operation == Operation.CONNECT && host == CodeHostKind.AZURE_DEV_OPS -> {
            UiText.of(Res.string.no_azure_devops_organization_with_this)
        }

        operation == Operation.CONNECT && host == CodeHostKind.GITLAB -> {
            UiText.of(Res.string.no_gitlab_instance_answered_at_this)
        }

        else -> {
            UiText.of(Res.string.this_repository_isnt_reachable_anymore)
        }
    }

    private val Duration.roundedUpMinutes: Int get() = ceil(toDouble(DurationUnit.MINUTES)).toInt()

    private companion object {
        val clientErrors = 400..499
    }
}

private val AppError.sharedText: UiText get() = text.title
