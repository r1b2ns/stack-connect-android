package one.zerosixteen.stackconnect.feature.code.feed

import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.markdown.MarkdownAddress
import one.zerosixteen.stackconnect.core.model.CodeFeedTarget
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePushReference
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.navigation.CommitsRoute
import one.zerosixteen.stackconnect.core.navigation.IssueRoute
import one.zerosixteen.stackconnect.core.navigation.PipelineRunRoute
import one.zerosixteen.stackconnect.core.navigation.PipelineRunsRoute
import one.zerosixteen.stackconnect.core.navigation.PullRequestRoute
import one.zerosixteen.stackconnect.core.navigation.ReleaseRoute
import one.zerosixteen.stackconnect.core.navigation.ReleasesRoute
import one.zerosixteen.stackconnect.core.navigation.RepositoryRoute
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.feature.code.CommitRoute
import one.zerosixteen.stackconnect.feature.code.PushRoute
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.history.route

/** Where an event or an item of the inbox leads: a screen, or the page of the host. */
sealed interface FeedDestination {
    data class Screen(val route: Route) : FeedDestination

    data class Page(val url: String) : FeedDestination
}

/** Finds the screen of what the feed names. The repository may be one the account does not import. */
class FeedTargets(private val hosts: CodeHosts) {
    /** `null` when nothing can show it. */
    suspend fun find(accountId: String, host: CodeHostKind, path: String, target: CodeFeedTarget, webUrl: String?): FeedDestination? {
        val page = ((target as? CodeFeedTarget.Web)?.url ?: webUrl)?.let(MarkdownAddress::web)?.let { FeedDestination.Page(it) }
        if (target is CodeFeedTarget.Web) return page
        val repository = RepositoryRef(accountId, "${host.raw}:${(target as? CodeFeedTarget.Repository)?.path ?: path}")
        // A screen of a repository that cannot be read would only say so.
        val found = hosts.repository(repository).getOrNull() ?: return page
        return FeedDestination.Screen(route(repository.copy(id = found.id), target))
    }

    private suspend fun route(repository: RepositoryRef, target: CodeFeedTarget): Route {
        val (account, id) = repository
        return when (target) {
            is CodeFeedTarget.PullRequest -> PullRequestRoute(account, id, target.number, target.commentId, target.opensReview)

            is CodeFeedTarget.Issue -> IssueRoute(account, id, target.number)

            is CodeFeedTarget.Release -> release(repository, target)

            is CodeFeedTarget.Push -> target.reference.route(repository)

            is CodeFeedTarget.Run -> target.runId?.let { PipelineRunRoute(account, id, it, target.jobId) }
                ?: PipelineRunsRoute(account, id, onlyFailed = true)

            is CodeFeedTarget.Commit -> CommitRoute(account, id, target.sha)

            is CodeFeedTarget.Repository, is CodeFeedTarget.Web -> RepositoryRoute(account, id)
        }
    }

    /** A tag may have no release: then its history shows. */
    private suspend fun release(repository: RepositoryRef, target: CodeFeedTarget.Release): Route {
        val (account, id) = repository
        val tag = target.tag
        if (target.releaseId != null || tag == null) {
            return if (target.releaseId == null) ReleasesRoute(account, id) else ReleaseRoute(account, id, tag, target.releaseId)
        }
        val answer = hosts.ask(repository) { releases.byTag(it, tag) }
        val hasNone = answer is Outcome.Success && answer.value == null
        return if (hasNone) CommitsRoute(account, id, tag, refIsTag = true) else ReleaseRoute(account, id, tag)
    }

    private fun CodePushReference.route(repository: RepositoryRef) =
        PushRoute(repository.accountId, repository.id, branch, beforeSha, headSha, pushId, actor, date?.toEpochMilliseconds(), commitCount)
}
