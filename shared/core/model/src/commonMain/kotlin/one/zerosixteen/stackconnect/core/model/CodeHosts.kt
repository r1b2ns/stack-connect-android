package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * A code host (GitHub, GitLab, Azure DevOps). Raw values are persisted (accounts, snapshots, push subscriptions)
 * and must never change.
 */
@Serializable(with = CodeHostKind.Serializer::class)
enum class CodeHostKind(override val raw: String) : RawValued {
    GITHUB("github"),
    GITLAB("gitlab"),
    AZURE_DEV_OPS("azureDevOps"),
    UNKNOWN("unknown"),
    ;

    internal object Serializer : RawEnumSerializer<CodeHostKind>("CodeHostKind", entries, UNKNOWN)

    companion object {
        fun fromRaw(raw: String?): CodeHostKind = Serializer.fromRaw(raw)
    }
}

/** Who the token belongs to, read when the token is validated. */
@Serializable
data class CodeHostUser(
    /** The login (GitHub, GitLab) or the organization (Azure DevOps). */
    val login: String,
    val displayName: String? = null,
    /**
     * Azure DevOps: the token owner's identity id (`connectionData`), what a pull request's reviewers are keyed
     * by.
     */
    val id: String? = null,
)

@Serializable(with = CodeRepositoryVisibility.Serializer::class)
enum class CodeRepositoryVisibility(override val raw: String) : RawValued {
    PUBLIC("public"),
    PRIVATE("private"),
    INTERNAL("internal"),
    ;

    internal object Serializer : RawEnumSerializer<CodeRepositoryVisibility>("CodeRepositoryVisibility", entries, PRIVATE)

    companion object {
        fun fromRaw(raw: String?): CodeRepositoryVisibility = Serializer.fromRaw(raw)
    }
}

/**
 * A source repository of a code host account, normalized across GitHub, GitLab and Azure DevOps. Persisted in
 * the account's repository cache (`CodeRepositoryListCache`), never with a token.
 */
@Serializable
data class CodeRepository(
    val host: CodeHostKind,
    /** The host's own identifier: GitHub's numeric id, GitLab's project id, Azure DevOps' repository GUID. */
    val externalId: String,
    val fullPath: String,
    val name: String,
    /** The branch name without `refs/heads/` ("main"). null for an empty repository. */
    val defaultBranch: String? = null,
    val webUrl: String? = null,
    val visibility: CodeRepositoryVisibility,
    val lastActivityAt: Instant? = null,
    val summary: String? = null,
)

/**
 * Where a pipeline run is. Persisted in caches (Today snapshot, repository list cache): decoding is tolerant, an
 * unknown raw value (written by a newer version) reads as `QUEUED` instead of failing the whole cache.
 */
@Serializable(with = CodePipelineState.Serializer::class)
enum class CodePipelineState(override val raw: String) : RawValued {
    QUEUED("queued"),
    RUNNING("running"),
    COMPLETED("completed"),
    ;

    internal object Serializer : RawEnumSerializer<CodePipelineState>("CodePipelineState", entries, QUEUED)

    companion object {
        fun fromRaw(raw: String?): CodePipelineState = Serializer.fromRaw(raw)
    }
}

/**
 * How a completed run ended. Tolerant decoding like `CodePipelineState`: an unknown raw value reads as
 * `NEUTRAL`.
 */
@Serializable(with = CodePipelineConclusion.Serializer::class)
enum class CodePipelineConclusion(override val raw: String) : RawValued {
    SUCCEEDED("succeeded"),
    FAILED("failed"),
    CANCELLED("cancelled"),
    SKIPPED("skipped"),
    NEUTRAL("neutral"),
    ;

    internal object Serializer : RawEnumSerializer<CodePipelineConclusion>("CodePipelineConclusion", entries, NEUTRAL)

    companion object {
        fun fromRaw(raw: String?): CodePipelineConclusion = Serializer.fromRaw(raw)
    }
}

/** What started a run. Tolerant decoding (it's cached with the run): an unknown raw value reads as `OTHER`. */
@Serializable(with = CodePipelineTrigger.Serializer::class)
enum class CodePipelineTrigger(override val raw: String) : RawValued {
    PUSH("push"),
    PULL_REQUEST("pullRequest"),
    MANUAL("manual"),
    SCHEDULE("schedule"),
    OTHER("other"),
    ;

    internal object Serializer : RawEnumSerializer<CodePipelineTrigger>("CodePipelineTrigger", entries, OTHER)

    companion object {
        fun fromRaw(raw: String?): CodePipelineTrigger = Serializer.fromRaw(raw)
    }
}

/** The latest CI run of a branch: a GitHub Actions workflow run, a GitLab pipeline or an Azure DevOps build. */
@Serializable
data class CodePipelineRun(
    val id: String,
    /** The workflow / definition name, when the host gives one. */
    val name: String? = null,
    val branch: String? = null,
    val commitSha: String? = null,
    val state: CodePipelineState,
    /** null until `state` is `COMPLETED`. */
    val conclusion: CodePipelineConclusion? = null,
    /** The host's own words, kept for the detail ("in_progress", "manual"). */
    val rawStatus: String,
    val startedAt: Instant? = null,
    val finishedAt: Instant? = null,
    val webUrl: String? = null,
    val workflowId: String? = null,
    val title: String? = null,
    /**
     * Who triggered it (GitHub `actor.login`, GitLab `user.username`, Azure DevOps `requestedFor.displayName`),
     * when the host gives it.
     */
    val author: String? = null,
    val runNumber: String? = null,
    /** What started it (push, pull request, by hand, schedule), when the host says. */
    val trigger: CodePipelineTrigger? = null,
    val pullRequestNumber: Int? = null,
    val workflowPath: String? = null,
)

/**
 * Where a live CI run stands, in a few segments: its stages (GitLab, Azure DevOps) or, on a host without stages
 * (GitHub), its jobs. Stored by the sync for the runs still queued or running (`CodeHostRepositorySnapshot.
 */
@Serializable
data class CodePipelineRunProgress(
    val runId: String,
    /** In the host's order; at most `maxSegments`. */
    val segments: List<CodePipelineRunSegment> = emptyList(),
    /** Segments are stages (`true`) or jobs (`false`). */
    val isStages: Boolean = false,
    val fetchedAt: Instant,
) {
    /** Where the run is: what runs, else what failed, else what waits for an approval, else what starts next. */
    val current: CodePipelineRunSegment?
        get() = listOf(
            setOf(CodePipelineJobDisplayState.RUNNING),
            setOf(CodePipelineJobDisplayState.FAILED),
            setOf(CodePipelineJobDisplayState.MANUAL),
            setOf(CodePipelineJobDisplayState.QUEUED, CodePipelineJobDisplayState.WAITING),
        ).firstNotNullOfOrNull { wanted -> segments.firstOrNull { it.state in wanted } }

    val isRunning: Boolean get() = segments.any { it.state == CodePipelineJobDisplayState.RUNNING }

    /** Nothing runs and someone has to approve what comes next. */
    val awaitsApproval: Boolean get() = !isRunning && segments.any { it.state == CodePipelineJobDisplayState.MANUAL }
}

/** How a pull / merge request left the open list. */
@Serializable(with = CodePullRequestClosure.Serializer::class)
enum class CodePullRequestClosure(override val raw: String) : RawValued {
    MERGED("merged"),
    CLOSED("closed"),
    ;

    internal object Serializer : RawEnumSerializer<CodePullRequestClosure>("CodePullRequestClosure", entries, CLOSED)

    companion object {
        fun fromRaw(raw: String?): CodePullRequestClosure = Serializer.fromRaw(raw)
    }
}

/** An open GitHub pull request, GitLab merge request or Azure DevOps pull request. */
@Serializable
data class CodePullRequest(
    /** The number people see: GitHub `number`, GitLab `iid`, Azure DevOps `pullRequestId`. */
    val number: Int,
    val title: String,
    val author: String? = null,
    val createdAt: Instant? = null,
    val webUrl: String? = null,
    val isDraft: Boolean = false,
    val sourceBranch: String? = null,
    val targetBranch: String? = null,
    val requestedReviewers: List<String>? = null,
    /**
     * The source branch's head commit (GitHub `head.sha`, GitLab `sha`, Azure DevOps `lastMergeSourceCommit`),
     * for the list's CI dot.
     */
    val headSha: String? = null,
    /** How it left the open list (the list's Closed chip); null while open. */
    val closure: CodePullRequestClosure? = null,
    /** When it was merged or closed. */
    val closedAt: Instant? = null,
)

@Serializable
data class CodeTag(
    /** Without `refs/tags/` ("v2.6.0"). */
    val name: String,
    /** The commit the tag points to (peeled for annotated tags). */
    val commitSha: String? = null,
    val date: Instant? = null,
    /** The first line of the tagged commit's message, when known. */
    val commitTitle: String? = null,
    /** The tagged commit's author, when known. */
    val commitAuthor: String? = null,
    /** An annotated tag's message (GitLab), trimmed; null for a lightweight tag or when the host doesn't list it. */
    val message: String? = null,
    /**
     * A release is attached to the tag (GitHub releases, GitLab `release`); null when the host can't tell (Azure
     * DevOps).
     */
    val hasRelease: Boolean? = null,
    /** The tag's page on its host. */
    val webUrl: String? = null,
)

/**
 * A comment on a pull / merge request of a watched repository : a GitHub issue (conversation) or review (diff)
 * comment, a GitLab merge request note (system notes left out) or an Azure DevOps pull request thread comment
 * (system …
 */
@Serializable
data class CodeComment(
    val id: String,
    /** The pull / merge request it belongs to (GitHub `number`, GitLab `iid`, Azure DevOps `pullRequestId`). */
    val pullRequestNumber: Int,
    /** A login (GitHub, GitLab) or a display name (Azure DevOps). */
    val author: String? = null,
    /** The start of the body (`excerptLimit`), trimmed. */
    val body: String,
    /** The file a review (diff) comment is on, when it is one. */
    val filePath: String? = null,
    val line: Int? = null,
    val createdAt: Instant,
    val webUrl: String? = null,
)

/** What happened on a watched repository. */
@Serializable(with = CodeActivityKind.Serializer::class)
enum class CodeActivityKind(override val raw: String) : RawValued {
    PUSH("push"),
    MERGE("merge"),
    PULL_REQUEST_OPENED("pullRequestOpened"),
    TAG("tag"),
    RELEASE("release"),
    COMMENT("comment"),
    UNKNOWN("unknown"),
    ;

    internal object Serializer : RawEnumSerializer<CodeActivityKind>("CodeActivityKind", entries, UNKNOWN)

    companion object {
        fun fromRaw(raw: String?): CodeActivityKind = Serializer.fromRaw(raw)
    }
}

/**
 * One event of a watched repository's activity: a GitHub repository event, a GitLab project event, an Azure
 * DevOps push or completed pull request. Stored by the sync in `CodeHostRepositorySnapshot.events`.
 */
@Serializable
data class CodeActivityEvent(
    /** Unique in its repository, stable across syncs. */
    val id: String,
    val kind: CodeActivityKind,
    /** Who did it: a login (GitHub, GitLab) or a display name (Azure DevOps). */
    val actor: String? = null,
    /** The branch (push, merge target) or tag (tag, release), without `refs/heads/` / `refs/tags/`. */
    val ref: String? = null,
    /** The pull request's title, the release's name or the pushed commit's title, when known. */
    val title: String? = null,
    /** The pull / merge request's number (merge, opened, comment). */
    val number: Int? = null,
    val date: Instant,
    val webUrl: String? = null,
    val commitCount: Int? = null,
)

/** The row extras of a repository, loaded after the list. */
@Serializable
data class CodeRepositorySummary(
    /**
     * The latest run on the default branch; null when the repository has none (or CI isn't readable with the
     * token).
     */
    val latestRun: CodePipelineRun? = null,
    val openPullRequestCount: Int? = null,
    val loadedAt: Instant,
    /**
     * `openPullRequestCount` is "at least" ("100+"): one page was read. null in caches written before it existed
     * (exact then).
     */
    val openPullRequestCountIsLowerBound: Boolean? = null,
)

/**
 * The repositories of one code host account, as last synced (offline-first: the account screen shows them before
 * the network answers). Saved through the database under `coderepos.{accountId}`; removed by
 * `AccountCascadeDeleter`.
 */
@Serializable
data class CodeRepositoryListCache(
    val accountId: String,
    val repositories: List<CodeRepository> = emptyList(),
    /**
     * What the list loaded lazily per repository (latest run on the default branch, open pull request count),
     * keyed by `CodeRepository.id`.
     */
    val summaries: Map<String, CodeRepositorySummary> = emptyMap(),
    val fetchedAt: Instant,
)

/** When the repositories of an account were last read: their rows and their extras are stored apart. */
@Serializable
data class CodeRepositoryListState(val fetchedAt: Instant)

/**
 * What the sync stored of one code host account for Today: who the token belongs to (for "awaiting your
 * review"), which repositories it watches and when the host last asked to slow down. Saved under
 * `codehost.<accountId>.account`; removed with the account.
 */
@Serializable
data class CodeHostAccountSnapshot(
    val accountId: String,
    val user: CodeHostUser? = null,
    val userFetchedAt: Instant? = null,
    /** `CodeRepository.id`s, in watch order. */
    val watchedRepositoryIds: List<String> = emptyList(),
    val syncedAt: Instant? = null,
    /** The host answered "slow down": no call before this time. */
    val rateLimitedUntil: Instant? = null,
)

/**
 * What the sync stored of one watched repository for Today : its CI runs of the last 24 hours (every branch),
 * its open pull / merge requests with their requested reviewers, its tags with the time each was first seen and
 * (phase 3) its recent pull request comments and activity events.
 */
@Serializable
data class CodeHostRepositorySnapshot(
    val accountId: String,
    val repository: CodeRepository,
    /** Newest first. */
    val runs: List<CodePipelineRun> = emptyList(),
    val pullRequests: List<CodePullRequest> = emptyList(),
    val tags: List<CodeTag> = emptyList(),
    /**
     * Tag name → when a sync first saw it; `distantPast` for the tags already there at the repository's first
     * sync (not "new").
     */
    val tagsFirstSeenAt: Map<String, Instant> = emptyMap(),
    val fetchedAt: Instant,
    /** Comments on pull / merge requests (phase 3), newest first, at most `CodeHostAccountSync.activityCap`. */
    val comments: List<CodeComment>? = null,
    /** When the comments were last read (the next sync asks from there). */
    val commentsFetchedAt: Instant? = null,
    /**
     * Pushes, merges, opened pull requests, tags and releases (phase 3), newest first, at most
     * `CodeHostAccountSync.activityCap`.
     */
    val events: List<CodeActivityEvent>? = null,
    val eventsFetchedAt: Instant? = null,
    val runProgress: Map<String, CodePipelineRunProgress>? = null,
)

val CodeHostKind.providerType: ProviderType
    get() = when (this) {
        CodeHostKind.GITHUB -> ProviderType.GITHUB
        CodeHostKind.GITLAB -> ProviderType.GITLAB
        CodeHostKind.AZURE_DEV_OPS -> ProviderType.AZURE_DEV_OPS
        CodeHostKind.UNKNOWN -> ProviderType.UNKNOWN
    }

/** "github:owner/name": what subscriptions, snapshots and annotations use to name a repository. */
val CodeRepository.id: String get() = "${host.raw}:$fullPath"

/** Queued or running. */
val CodePipelineRun.isLive: Boolean get() = state != CodePipelineState.COMPLETED

/** One stage (or job, on hosts without stages) of a live run. */
@Serializable
data class CodePipelineRunSegment(
    val name: String? = null,
    val state: CodePipelineJobDisplayState,
    /** The job running in the stage, when its name adds something. */
    val job: String? = null,
    /** How many items this segment folds together when the run has too many. */
    val foldedCount: Int? = null,
)

@Serializable(with = CodePipelineJobDisplayState.Serializer::class)
enum class CodePipelineJobDisplayState(override val raw: String) : RawValued {
    SUCCEEDED("succeeded"),
    FAILED("failed"),
    RUNNING("running"),
    QUEUED("queued"),
    WAITING("waiting"),
    MANUAL("manual"),
    NOT_RUN("notRun"),
    CANCELLED("cancelled"),
    SKIPPED("skipped"),
    NEUTRAL("neutral"),
    ;

    internal object Serializer :
        RawEnumSerializer<CodePipelineJobDisplayState>("CodePipelineJobDisplayState", entries, QUEUED)
}

/** Why a job that has not started is held. */
@Serializable(with = CodePipelineJobHold.Serializer::class)
enum class CodePipelineJobHold(override val raw: String) : RawValued {
    PREVIOUS_STAGE("previousStage"),
    MANUAL_APPROVAL("manualApproval"),
    ;

    internal object Serializer : RawEnumSerializer<CodePipelineJobHold>("CodePipelineJobHold", entries, PREVIOUS_STAGE)
}

@Serializable
data class CodePipelineStep(
    val number: Int,
    val name: String,
    val state: CodePipelineState,
    val conclusion: CodePipelineConclusion? = null,
    val logId: String? = null,
    val errorMessages: List<String> = emptyList(),
)

@Serializable
data class CodePipelineJob(
    val id: String,
    val runId: String,
    val name: String,
    /** GitLab and Azure DevOps group jobs in stages; `null` on GitHub. */
    val stage: String? = null,
    val state: CodePipelineState,
    val conclusion: CodePipelineConclusion? = null,
    val rawStatus: String,
    val startedAt: Instant? = null,
    val finishedAt: Instant? = null,
    val webUrl: String? = null,
    val steps: List<CodePipelineStep> = emptyList(),
    val allowsFailure: Boolean = false,
    val hold: CodePipelineJobHold? = null,
    val waitsFor: List<String>? = null,
    /** Known from the workflow file, not created by the host yet. */
    val isPlaceholder: Boolean? = null,
    val attempt: Int? = null,
)
