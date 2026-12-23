package one.zerosixteen.stackconnect.core.providers.codehosts

import one.zerosixteen.stackconnect.core.model.CodeHostKind

/**
 * What only some hosts have: hide the entry where it is missing. Repositories, branches, tags, files, runs, pull
 * requests, issues, the inbox, forks, settings and webhooks are everywhere.
 *
 * The names are those of the core, which has the same table; a test compares them.
 */
enum class CodeHostCapability {
    /** Stars, forks, license, website and language of a repository. */
    REPOSITORY_EXTRAS,
    STARRING,
    WATCHING,

    /** Search every repository of the host. */
    REPOSITORY_SEARCH,
    CONTRIBUTORS,
    RELEASES,
    RELEASE_CREATION,
    RELEASE_LOOKUP_BY_ID,
    ACTIVITY_FEED,

    /** Notifications are read or unread. */
    INBOX_READ_STATE,

    /** A notification can be silenced. */
    INBOX_MUTING,
    SUB_ISSUES,

    /** Merge without waiting for the branch rules. */
    MERGE_BYPASS,

    /** Approve with suggestions, and wait for the author. */
    EXTENDED_REVIEW_VERDICTS,

    /** Answer the deployments a run waits for, by environment. */
    DEPLOYMENT_REVIEWS,

    /** Approve a blocked deployment, or start a manual job. */
    DEPLOYMENT_APPROVALS,

    /** Answer the approval check of a pipeline. */
    PIPELINE_APPROVALS,

    /** Webhooks belong to a project instead of a repository. */
    PROJECT_WEBHOOKS,
}

val CodeHostKind.capabilities: Set<CodeHostCapability>
    get() = when (this) {
        CodeHostKind.GITHUB -> gitHubCapabilities
        CodeHostKind.GITLAB -> gitLabCapabilities
        CodeHostKind.AZURE_DEV_OPS -> azureCapabilities
        CodeHostKind.UNKNOWN -> emptySet()
    }

private val gitHubAndGitLab = setOf(
    CodeHostCapability.REPOSITORY_EXTRAS,
    CodeHostCapability.STARRING,
    CodeHostCapability.WATCHING,
    CodeHostCapability.REPOSITORY_SEARCH,
    CodeHostCapability.CONTRIBUTORS,
    CodeHostCapability.RELEASES,
    CodeHostCapability.RELEASE_CREATION,
    CodeHostCapability.ACTIVITY_FEED,
    CodeHostCapability.INBOX_READ_STATE,
)

private val gitHubCapabilities = gitHubAndGitLab + setOf(
    CodeHostCapability.RELEASE_LOOKUP_BY_ID,
    CodeHostCapability.INBOX_MUTING,
    CodeHostCapability.SUB_ISSUES,
    CodeHostCapability.MERGE_BYPASS,
    CodeHostCapability.DEPLOYMENT_REVIEWS,
)

private val gitLabCapabilities = gitHubAndGitLab + CodeHostCapability.DEPLOYMENT_APPROVALS

private val azureCapabilities = setOf(
    CodeHostCapability.SUB_ISSUES,
    CodeHostCapability.MERGE_BYPASS,
    CodeHostCapability.EXTENDED_REVIEW_VERDICTS,
    CodeHostCapability.PIPELINE_APPROVALS,
    CodeHostCapability.PROJECT_WEBHOOKS,
)
