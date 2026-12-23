package one.zerosixteen.stackconnect.feature.code

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import one.zerosixteen.stackconnect.core.navigation.CodeFeedRoute
import one.zerosixteen.stackconnect.core.navigation.CommitsRoute
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.IssueRoute
import one.zerosixteen.stackconnect.core.navigation.IssuesRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NewReleaseRoute
import one.zerosixteen.stackconnect.core.navigation.PipelineRunRoute
import one.zerosixteen.stackconnect.core.navigation.PipelineRunsRoute
import one.zerosixteen.stackconnect.core.navigation.PullRequestRoute
import one.zerosixteen.stackconnect.core.navigation.PullRequestsRoute
import one.zerosixteen.stackconnect.core.navigation.ReleaseRoute
import one.zerosixteen.stackconnect.core.navigation.ReleasesRoute
import one.zerosixteen.stackconnect.core.navigation.RepositoriesRoute
import one.zerosixteen.stackconnect.core.navigation.RepositoryRoute
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.feed.Feed
import one.zerosixteen.stackconnect.feature.code.feed.Push
import one.zerosixteen.stackconnect.feature.code.files.FileContents
import one.zerosixteen.stackconnect.feature.code.files.FilePanes
import one.zerosixteen.stackconnect.feature.code.files.Readme
import one.zerosixteen.stackconnect.feature.code.history.CommitFile
import one.zerosixteen.stackconnect.feature.code.history.CommitPanes
import one.zerosixteen.stackconnect.feature.code.history.CommitWithFiles
import one.zerosixteen.stackconnect.feature.code.home.RepositoryHome
import one.zerosixteen.stackconnect.feature.code.issues.Issue
import one.zerosixteen.stackconnect.feature.code.issues.IssuePanes
import one.zerosixteen.stackconnect.feature.code.list.HiddenRepositories
import one.zerosixteen.stackconnect.feature.code.list.NotImportedRepositories
import one.zerosixteen.stackconnect.feature.code.list.RepositoryListPanes
import one.zerosixteen.stackconnect.feature.code.people.Contributors
import one.zerosixteen.stackconnect.feature.code.pulls.Pull
import one.zerosixteen.stackconnect.feature.code.pulls.PullPanes
import one.zerosixteen.stackconnect.feature.code.refs.Branches
import one.zerosixteen.stackconnect.feature.code.refs.Tags
import one.zerosixteen.stackconnect.feature.code.releases.NewRelease
import one.zerosixteen.stackconnect.feature.code.releases.Release
import one.zerosixteen.stackconnect.feature.code.releases.ReleasePanes
import one.zerosixteen.stackconnect.feature.code.review.PullFile
import one.zerosixteen.stackconnect.feature.code.review.PullFilePanes
import one.zerosixteen.stackconnect.feature.code.runs.Run
import one.zerosixteen.stackconnect.feature.code.runs.RunPanes
import one.zerosixteen.stackconnect.feature.code.runs.RunScope
import one.zerosixteen.stackconnect.feature.code.settings.RepositorySettings

/** The screens of the code hosts. */
internal class CodeEntry : FeatureEntry {
    override fun NavGraphBuilder.screens(navigator: Navigator) {
        composable<RepositoriesRoute> { RepositoryListPanes(it.toRoute<RepositoriesRoute>().accountId, navigator) }
        composable<HiddenRepositoriesRoute> { HiddenRepositories(it.toRoute<HiddenRepositoriesRoute>().accountId, navigator) }
        composable<NotImportedRepositoriesRoute> {
            NotImportedRepositories(it.toRoute<NotImportedRepositoriesRoute>().accountId, navigator)
        }
        composable<RepositoryRoute> { entry ->
            entry.toRoute<RepositoryRoute>().let {
                RepositoryHome(
                    RepositoryRef(it.accountId, it.repositoryId),
                    navigator,
                    navigator::back,
                )
            }
        }
        composable<CommitsRoute> { entry ->
            entry.toRoute<CommitsRoute>().let {
                CommitPanes(RepositoryRef(it.accountId, it.repositoryId), codeRef(it.refName, it.refIsTag), navigator)
            }
        }
        composable<CommitRoute> { entry ->
            entry.toRoute<CommitRoute>().let { CommitWithFiles(RepositoryRef(it.accountId, it.repositoryId), it.sha, navigator) }
        }
        composable<FileDiffRoute> { entry ->
            entry.toRoute<FileDiffRoute>().let {
                CommitFile(RepositoryRef(it.accountId, it.repositoryId), it.sha, it.path, navigator, navigator::back)
            }
        }
        composable<BranchesRoute> { entry ->
            entry.toRoute<BranchesRoute>().let { Branches(RepositoryRef(it.accountId, it.repositoryId), navigator) }
        }
        composable<TagsRoute> { entry ->
            entry.toRoute<TagsRoute>().let { Tags(RepositoryRef(it.accountId, it.repositoryId), navigator, it.createsTag) }
        }
        files(navigator)
        about(navigator)
        pullRequests(navigator)
        issues(navigator)
        releases(navigator)
        runs(navigator)
    }

    private fun NavGraphBuilder.runs(navigator: Navigator) {
        composable<PipelineRunsRoute> { entry ->
            entry.toRoute<PipelineRunsRoute>().let { route ->
                val scope = RunScope(route.refName?.let { codeRef(it, route.refIsTag) }, route.commitSha)
                RunPanes(RepositoryRef(route.accountId, route.repositoryId), scope, route.onlyFailed, navigator)
            }
        }
        composable<PipelineRunRoute> { entry ->
            entry.toRoute<PipelineRunRoute>().let {
                Run(RepositoryRef(it.accountId, it.repositoryId), it.runId, it.jobId, navigator, navigator::back)
            }
        }
    }

    private fun NavGraphBuilder.releases(navigator: Navigator) {
        composable<ReleasesRoute> { entry ->
            entry.toRoute<ReleasesRoute>().let { ReleasePanes(RepositoryRef(it.accountId, it.repositoryId), navigator) }
        }
        composable<ReleaseRoute> { entry ->
            entry.toRoute<ReleaseRoute>().let {
                Release(RepositoryRef(it.accountId, it.repositoryId), it.tag, it.releaseId, navigator, navigator::back)
            }
        }
        composable<NewReleaseRoute> { entry ->
            entry.toRoute<NewReleaseRoute>().let { NewRelease(RepositoryRef(it.accountId, it.repositoryId), it.tag, navigator) }
        }
    }

    private fun NavGraphBuilder.issues(navigator: Navigator) {
        composable<IssuesRoute> { entry ->
            entry.toRoute<IssuesRoute>().let { IssuePanes(RepositoryRef(it.accountId, it.repositoryId), navigator) }
        }
        composable<IssueRoute> { entry ->
            entry.toRoute<IssueRoute>().let { Issue(RepositoryRef(it.accountId, it.repositoryId), it.number, navigator, navigator::back) }
        }
    }

    private fun NavGraphBuilder.pullRequests(navigator: Navigator) {
        composable<PullRequestsRoute> { entry ->
            entry.toRoute<PullRequestsRoute>().let { PullPanes(RepositoryRef(it.accountId, it.repositoryId), navigator) }
        }
        composable<PullRequestRoute> { entry ->
            entry.toRoute<PullRequestRoute>().let {
                Pull(RepositoryRef(it.accountId, it.repositoryId), it.number, navigator, navigator::back, it.commentId, it.opensReview)
            }
        }
        composable<PullFilesRoute> { entry ->
            entry.toRoute<PullFilesRoute>().let { PullFilePanes(RepositoryRef(it.accountId, it.repositoryId), it.number, navigator) }
        }
        composable<PullFileRoute> { entry ->
            entry.toRoute<PullFileRoute>().let {
                PullFile(RepositoryRef(it.accountId, it.repositoryId), it.number, it.path, navigator, navigator::back)
            }
        }
    }

    private fun NavGraphBuilder.files(navigator: Navigator) {
        composable<FilesRoute> { entry ->
            entry.toRoute<FilesRoute>().let {
                FilePanes(RepositoryRef(it.accountId, it.repositoryId), codeRef(it.refName, it.refIsTag), it.path, navigator)
            }
        }
        composable<FileRoute> { entry ->
            entry.toRoute<FileRoute>().let {
                FileContents(
                    RepositoryRef(it.accountId, it.repositoryId),
                    codeRef(it.refName, it.refIsTag),
                    it.path,
                    navigator,
                    navigator::back,
                )
            }
        }
        composable<ReadmeRoute> { entry ->
            entry.toRoute<ReadmeRoute>().let { Readme(RepositoryRef(it.accountId, it.repositoryId), navigator) }
        }
    }

    private fun NavGraphBuilder.about(navigator: Navigator) {
        composable<ContributorsRoute> { entry ->
            entry.toRoute<ContributorsRoute>().let { Contributors(RepositoryRef(it.accountId, it.repositoryId), navigator) }
        }
        composable<CodeFeedRoute> { Feed(it.toRoute<CodeFeedRoute>().accountId, navigator) }
        composable<PushRoute> { entry ->
            entry.toRoute<PushRoute>().let { Push(RepositoryRef(it.accountId, it.repositoryId), it.reference, navigator) }
        }
        composable<RepositorySettingsRoute> { entry ->
            entry.toRoute<RepositorySettingsRoute>().let { RepositorySettings(RepositoryRef(it.accountId, it.repositoryId), navigator) }
        }
    }
}
