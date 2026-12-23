package one.zerosixteen.stackconnect.feature.code

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostIssues
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostPipelines
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostPullRequests
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostReleases

/** A host that makes what it is asked and whose answer never comes, or that fails halfway. */
class LostAnswers(
    private val real: CodeHostConnections,
    private val pullRequests: (CodeHostPullRequests) -> CodeHostPullRequests = { it },
    private val releases: (CodeHostReleases) -> CodeHostReleases = { it },
    private val issues: (CodeHostIssues) -> CodeHostIssues = { it },
    private val pipelines: (CodeHostPipelines) -> CodeHostPipelines = { it },
) : CodeHostConnections {
    override suspend fun codeHost(accountId: String): Outcome<CodeHostConnection> = real.codeHost(accountId).map { connection ->
        object : CodeHostConnection by connection {
            override val pullRequests = this@LostAnswers.pullRequests(connection.pullRequests)
            override val releases = this@LostAnswers.releases(connection.releases)
            override val issues = this@LostAnswers.issues(connection.issues)
            override val pipelines = this@LostAnswers.pipelines(connection.pipelines)
        }
    }
}

val lost: Outcome.Failure = Outcome.Failure(AppError.Network())
