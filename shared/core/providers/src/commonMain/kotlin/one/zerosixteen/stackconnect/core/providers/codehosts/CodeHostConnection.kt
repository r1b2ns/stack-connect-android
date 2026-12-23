package one.zerosixteen.stackconnect.core.providers.codehosts

import kotlinx.coroutines.flow.StateFlow
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.CodeHostCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostUser

/**
 * One account of GitHub, GitLab or Azure DevOps. The three have the same areas; what only some of them have is in
 * [capabilities].
 *
 * Failures: a token that is not accepted is `Unauthorized`, one that lacks a permission `Forbidden`, and what a host
 * refuses for a reason of its own is `Refused`. [CodeHostErrors] has the texts.
 */
interface CodeHostConnection : AutoCloseable {
    val host: CodeHostKind

    val capabilities: Set<CodeHostCapability> get() = host.capabilities

    /**
     * The changes this token was refused, until one of the same kind works. The user can replace the token: that opens
     * another connection, which starts with none.
     */
    val deniedWrites: StateFlow<Set<CodeHostWrite>>

    /** Who the token belongs to. Also how to check that a token works. */
    suspend fun currentUser(): Outcome<CodeHostUser>

    val repositories: CodeHostRepositories
    val history: CodeHostHistory
    val contents: CodeHostContents
    val pipelines: CodeHostPipelines
    val deployments: CodeHostDeployments
    val pullRequests: CodeHostPullRequests
    val issues: CodeHostIssues
    val releases: CodeHostReleases
    val feed: CodeHostFeed
    val settings: CodeHostRepositorySettings
    val webhooks: CodeHostWebhooks
}

/** The changes that need a permission of their own in a token. */
enum class CodeHostWrite {
    /** Star, watch, fork. */
    DISCOVERY,
    TAGS_AND_RELEASES,

    /** Run, restart and cancel. */
    PIPELINES,
    DEPLOYMENTS,

    /** Comments and reviews of pull requests. */
    REVIEWS,
    MERGE,
    ISSUES,
    INBOX,
    SETTINGS,
    WEBHOOKS,
}

/** [isLowerBound]: the host tells only that there are at least this many. */
data class CodePullRequestCount(val count: Int, val isLowerBound: Boolean = false)

/** Connections from credentials that are not saved yet: close them after use. */
interface CodeHostConnectionFactory {
    /**
     * [accountId] is what the network audit finds the name of the account by; leave it out before the account exists. A
     * host this version cannot connect to answers `Refused(HOST_NOT_AVAILABLE)` to every call.
     */
    fun codeHost(credentials: CodeHostCredentials, accountId: String? = null): CodeHostConnection
}

/**
 * The connections of the saved accounts, one for each: it keeps what was read, so asking again costs nothing when nothing
 * changed. Shared: do not close them, and do not keep one for long, since new credentials open another.
 */
interface CodeHostConnections {
    /** `Refused(MISSING_CREDENTIALS)` without usable credentials, `Storage` while the device is locked. */
    suspend fun codeHost(accountId: String): Outcome<CodeHostConnection>
}

val CodeHostKind.displayName: String
    get() = when (this) {
        CodeHostKind.GITHUB -> "GitHub"
        CodeHostKind.GITLAB -> "GitLab"
        CodeHostKind.AZURE_DEV_OPS -> "Azure DevOps"
        CodeHostKind.UNKNOWN -> ""
    }
