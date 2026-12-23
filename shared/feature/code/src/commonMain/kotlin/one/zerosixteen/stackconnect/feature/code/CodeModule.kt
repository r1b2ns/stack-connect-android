package one.zerosixteen.stackconnect.feature.code

import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.model.CodePushReference
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.RemoteRunLookup
import one.zerosixteen.stackconnect.feature.code.browsing.RefSelections
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RunLookup
import one.zerosixteen.stackconnect.feature.code.common.Viewers
import one.zerosixteen.stackconnect.feature.code.feed.FeedDependencies
import one.zerosixteen.stackconnect.feature.code.feed.FeedTargets
import one.zerosixteen.stackconnect.feature.code.feed.FeedViewModel
import one.zerosixteen.stackconnect.feature.code.feed.InboxCounts
import one.zerosixteen.stackconnect.feature.code.feed.PushViewModel
import one.zerosixteen.stackconnect.feature.code.files.FileViewModel
import one.zerosixteen.stackconnect.feature.code.files.FilesViewModel
import one.zerosixteen.stackconnect.feature.code.files.ReadmeViewModel
import one.zerosixteen.stackconnect.feature.code.files.Readmes
import one.zerosixteen.stackconnect.feature.code.files.RepositoryImageFetchers
import one.zerosixteen.stackconnect.feature.code.history.CommitCheckReader
import one.zerosixteen.stackconnect.feature.code.history.CommitFileViewModel
import one.zerosixteen.stackconnect.feature.code.history.CommitViewModel
import one.zerosixteen.stackconnect.feature.code.history.CommitsViewModel
import one.zerosixteen.stackconnect.feature.code.history.HistoryStore
import one.zerosixteen.stackconnect.feature.code.home.ForkViewModel
import one.zerosixteen.stackconnect.feature.code.home.RepositoryHomeDependencies
import one.zerosixteen.stackconnect.feature.code.home.RepositoryHomeViewModel
import one.zerosixteen.stackconnect.feature.code.home.RepositoryProjectsViewModel
import one.zerosixteen.stackconnect.feature.code.issues.IssueDependencies
import one.zerosixteen.stackconnect.feature.code.issues.IssueStore
import one.zerosixteen.stackconnect.feature.code.issues.IssueViewModel
import one.zerosixteen.stackconnect.feature.code.issues.IssuesViewModel
import one.zerosixteen.stackconnect.feature.code.issues.NewIssueViewModel
import one.zerosixteen.stackconnect.feature.code.list.HiddenRepositoriesViewModel
import one.zerosixteen.stackconnect.feature.code.list.NotImportedRepositoriesViewModel
import one.zerosixteen.stackconnect.feature.code.list.RepositoryListDependencies
import one.zerosixteen.stackconnect.feature.code.list.RepositoryListViewModel
import one.zerosixteen.stackconnect.feature.code.merge.MergeDependencies
import one.zerosixteen.stackconnect.feature.code.merge.MergeViewModel
import one.zerosixteen.stackconnect.feature.code.people.ContributorsViewModel
import one.zerosixteen.stackconnect.feature.code.pulls.PullDependencies
import one.zerosixteen.stackconnect.feature.code.pulls.PullDetailViewModel
import one.zerosixteen.stackconnect.feature.code.pulls.PullListViewModel
import one.zerosixteen.stackconnect.feature.code.pulls.PullRequestStore
import one.zerosixteen.stackconnect.feature.code.refs.BranchesViewModel
import one.zerosixteen.stackconnect.feature.code.refs.NewTagViewModel
import one.zerosixteen.stackconnect.feature.code.refs.TagsViewModel
import one.zerosixteen.stackconnect.feature.code.releases.NewReleaseViewModel
import one.zerosixteen.stackconnect.feature.code.releases.ReleaseStore
import one.zerosixteen.stackconnect.feature.code.releases.ReleaseViewModel
import one.zerosixteen.stackconnect.feature.code.releases.ReleasesViewModel
import one.zerosixteen.stackconnect.feature.code.review.ComposerViewModel
import one.zerosixteen.stackconnect.feature.code.review.PullFileViewModel
import one.zerosixteen.stackconnect.feature.code.review.PullFilesViewModel
import one.zerosixteen.stackconnect.feature.code.review.ReviewViewModel
import one.zerosixteen.stackconnect.feature.code.runs.RunScope
import one.zerosixteen.stackconnect.feature.code.runs.RunStore
import one.zerosixteen.stackconnect.feature.code.runs.RunViewModel
import one.zerosixteen.stackconnect.feature.code.runs.RunWorkflowViewModel
import one.zerosixteen.stackconnect.feature.code.runs.RunsViewModel
import one.zerosixteen.stackconnect.feature.code.settings.SettingsViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

/** The code hosts: repositories, their code and history, the feed and the settings. */
val codeModule: Module = module {
    single { CodeEntry() } bind FeatureEntry::class
    single { CodeHosts(get(), get(), get()) }
    single { InboxCounts(get(), get(), get()) }
    single { RefSelections() }
    single { RepositoryHomeDependencies(get(), get(), get(), get(), get(), get()) }
    viewModel { (target: RepositoryRef) -> RepositoryHomeViewModel(target, get(), get()) }
    viewModel { (target: RepositoryRef) -> ForkViewModel(get(), get(), target) }
    viewModel { (target: RepositoryRef) -> RepositoryProjectsViewModel(target, get(), get(), get()) }
    viewModel { (accountId: String) ->
        RepositoryListViewModel(accountId, RepositoryListDependencies(get(), get(), get(), get(), get(), get(), get()), get())
    }
    viewModel { (accountId: String) -> HiddenRepositoriesViewModel(accountId, get(), get()) }
    viewModel { (accountId: String) -> NotImportedRepositoriesViewModel(accountId, get(), get(), get(), get(), get()) }
    single { HistoryStore(get()) }
    single { CommitCheckReader(get(), get()) }
    viewModel { (target: RepositoryRef, reference: CodeRef) -> CommitsViewModel(target, reference, get(), get(), get()) }
    viewModel { (target: RepositoryRef, sha: String) -> CommitViewModel(target, sha, get(), get(), get(), get()) }
    viewModel { (target: RepositoryRef, sha: String, path: String) -> CommitFileViewModel(target, sha, path, get(), get(), get()) }
    viewModel { (target: RepositoryRef) -> BranchesViewModel(target, get(), get(), get(), get()) }
    viewModel { (target: RepositoryRef) -> TagsViewModel(target, get(), get(), get()) }
    viewModel { (target: RepositoryRef) -> NewTagViewModel(target, get(), get(), get()) }
    single { RepositoryImageFetchers(get()) }
    single { Readmes(get()) }
    single<RemoteRunLookup> { RunLookup(get()) }
    viewModel { (target: RepositoryRef, reference: CodeRef, path: String) -> FilesViewModel(target, reference, path, get(), get()) }
    viewModel { (target: RepositoryRef, reference: CodeRef, path: String) -> FileViewModel(target, reference, path, get(), get()) }
    viewModel { (target: RepositoryRef) -> ReadmeViewModel(target, get(), get(), get()) }
    viewModel { (target: RepositoryRef) -> ContributorsViewModel(target, get(), get()) }
    single { Viewers(get()) }
    single { PullRequestStore(get(), get(), get(ApplicationScope)) }
    single { PullDependencies(get(), get(), get(), get()) }
    viewModel { (target: RepositoryRef) -> PullListViewModel(target, get(), get(), get(), get()) }
    viewModel { (target: RepositoryRef, number: Int) -> PullDetailViewModel(target, number, get(), get(), get()) }
    viewModel { (target: RepositoryRef, number: Int) -> PullFilesViewModel(target, number, get(), get(), get()) }
    viewModel { (target: RepositoryRef, number: Int, path: String) -> PullFileViewModel(target, number, path, get(), get(), get()) }
    viewModel { (target: RepositoryRef, number: Int) -> ComposerViewModel(target, number, get(), get(), get()) }
    viewModel { (target: RepositoryRef, number: Int) -> ReviewViewModel(target, number, get(), get(), get()) }
    single { MergeDependencies(get(), get(), get()) }
    viewModel { (target: RepositoryRef, number: Int) -> MergeViewModel(target, number, get(), get(), get()) }
    single { IssueStore() }
    viewModel { (target: RepositoryRef) -> IssuesViewModel(target, get(), get(), get(), get(), get()) }
    viewModel { (target: RepositoryRef, number: Int) ->
        IssueViewModel(target, number, get(), IssueDependencies(get(), get(), get()), get())
    }
    viewModel { (target: RepositoryRef) -> NewIssueViewModel(target, get(), get(), get(), get()) }
    single { ReleaseStore() }
    viewModel { (target: RepositoryRef) -> ReleasesViewModel(target, get(), get(), get()) }
    // Koin does not pass a `null` on: an empty text stands for what a link does not say.
    viewModel { (target: RepositoryRef, tag: String, id: String) ->
        ReleaseViewModel(target, tag.ifEmpty { null }, id.ifEmpty { null }, get(), get(), get())
    }
    viewModel { (target: RepositoryRef, tag: String) -> NewReleaseViewModel(target, tag.ifEmpty { null }, get(), get(), get(), get()) }
    single { RunStore() }
    viewModel { (target: RepositoryRef, scope: RunScope, onlyFailed: Boolean) ->
        RunsViewModel(target, scope, onlyFailed, get(), get(), get(), get())
    }
    viewModel { (target: RepositoryRef, id: String, job: String) ->
        RunViewModel(target, id, job.ifEmpty { null }, get(), get(), get(), get(), getOrNull())
    }
    viewModel { (target: RepositoryRef, reference: CodeRef) -> RunWorkflowViewModel(target, reference, get(), get(), get(), get()) }
    single { FeedTargets(get()) }
    single { FeedDependencies(get(), get(), get(), get()) }
    viewModel { (accountId: String) -> FeedViewModel(accountId, get(), get()) }
    viewModel { (target: RepositoryRef, reference: CodePushReference) -> PushViewModel(target, reference, get(), get(), get(), get()) }
    viewModel { (target: RepositoryRef) -> SettingsViewModel(target, get(), get(), get(), get()) }
}
