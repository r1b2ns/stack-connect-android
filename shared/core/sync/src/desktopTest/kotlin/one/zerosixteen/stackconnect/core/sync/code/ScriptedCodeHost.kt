package one.zerosixteen.stackconnect.core.sync.code

import kotlinx.coroutines.flow.MutableStateFlow
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.CodeActivityEvent
import one.zerosixteen.stackconnect.core.model.CodeComment
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodePipelineJob
import one.zerosixteen.stackconnect.core.model.CodePipelineJobDisplayState
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineRunProgress
import one.zerosixteen.stackconnect.core.model.CodePipelineRunSegment
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.CodeTag
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostContents
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostDeployments
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostFeed
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostHistory
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostIssues
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostPipelines
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostPullRequests
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostReleases
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRepositories
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRepositorySettings
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWebhooks
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.providers.codehosts.CodePullRequestCount
import one.zerosixteen.stackconnect.core.sync.success
import java.lang.reflect.Proxy
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Instant

/** What the sync must not touch fails the test. */
private inline fun <reified T : Any> unused(): T = T::class.java.cast(
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ -> error("Not scripted: ${method.name}") },
)

internal fun codeRepository(name: String, activeAt: Instant? = null) = CodeRepository(
    host = CodeHostKind.GITHUB,
    externalId = name,
    fullPath = "northwind/$name",
    name = name,
    defaultBranch = "main",
    visibility = CodeRepositoryVisibility.PRIVATE,
    lastActivityAt = activeAt,
)

/** A connection that answers what a test tells it to. */
internal class ScriptedCodeHost : CodeHostConnection, CodeHostConnections {
    val calls = CopyOnWriteArrayList<String>()
    var connect: Outcome<Unit> = success(Unit)
    var user: Outcome<CodeHostUser> = success(CodeHostUser("dana"))
    var list: Outcome<List<CodeRepository>> = success(emptyList())

    /** By repository name. */
    var runs: (String) -> Outcome<List<CodePipelineRun>> = { success(emptyList()) }
    var pulls: (String) -> Outcome<List<CodePullRequest>> = { success(emptyList()) }
    var tags: Outcome<List<CodeTag>> = success(emptyList())
    var comments: Outcome<List<CodeComment>> = success(emptyList())
    var events: Outcome<List<CodeActivityEvent>> = success(emptyList())
    var jobs: Outcome<List<CodePipelineJob>> = success(emptyList())
    var latestRun: Outcome<CodePipelineRun?> = success(null)
    var openCount: Outcome<CodePullRequestCount> = success(CodePullRequestCount(0))

    fun count(call: String) = calls.count { it.startsWith(call) }

    override suspend fun codeHost(accountId: String): Outcome<CodeHostConnection> = when (val answer = connect) {
        is Outcome.Success -> success(this)
        is Outcome.Failure -> answer
    }

    override val host = CodeHostKind.GITHUB
    override val deniedWrites = MutableStateFlow(emptySet<CodeHostWrite>())

    override suspend fun currentUser() = user.also { calls += "user" }

    override val repositories = object : CodeHostRepositories by unused() {
        override suspend fun list() = list.also { calls += "list" }
    }
    override val history = object : CodeHostHistory by unused() {
        override suspend fun tags(repository: CodeRepository, withDetails: Boolean) = tags.also { calls += "tags ${repository.name}" }
    }
    override val pipelines = object : CodeHostPipelines by unused() {
        override suspend fun recentRuns(repository: CodeRepository, since: Instant) =
            runs(repository.name).also { calls += "runs ${repository.name} $since" }

        override suspend fun jobs(repository: CodeRepository, run: CodePipelineRun) = jobs.also { calls += "jobs ${run.id}" }

        override suspend fun latestRun(repository: CodeRepository, reference: CodeRef?) = latestRun.also {
            calls +=
                "latest ${repository.name}"
        }
    }
    override val pullRequests = object : CodeHostPullRequests by unused() {
        override suspend fun open(repository: CodeRepository) = pulls(repository.name).also { calls += "pulls ${repository.name}" }

        override suspend fun openCount(repository: CodeRepository) = openCount.also { calls += "count ${repository.name}" }

        override suspend fun commentsSince(repository: CodeRepository, since: Instant, pullRequests: List<CodePullRequest>) =
            comments.also { calls += "comments ${repository.name} $since" }
    }
    override val feed = object : CodeHostFeed by unused() {
        override suspend fun repositoryActivity(repository: CodeRepository, since: Instant) =
            events.also { calls += "events ${repository.name} $since" }
    }
    override val contents: CodeHostContents = unused()
    override val deployments: CodeHostDeployments = unused()
    override val issues: CodeHostIssues = unused()
    override val releases: CodeHostReleases = unused()
    override val settings: CodeHostRepositorySettings = unused()
    override val webhooks: CodeHostWebhooks = unused()

    override fun close() = error("The connections are shared")
}

/** One segment for each job: the core makes the real ones. */
internal val scriptedRules: CodeHostRules = object : CodeHostRules by unused() {
    override suspend fun runProgress(run: CodePipelineRun, jobs: List<CodePipelineJob>, fetchedAt: Instant) =
        CodePipelineRunProgress(
            run.id,
            jobs.map { CodePipelineRunSegment(it.name, CodePipelineJobDisplayState.RUNNING) },
            fetchedAt = fetchedAt,
        )
}
