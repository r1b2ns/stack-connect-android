package one.zerosixteen.stackconnect.feature.code

import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.feature.code.browsing.RefSelections
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.feed.InboxCounts
import one.zerosixteen.stackconnect.feature.code.home.ForkViewModel
import one.zerosixteen.stackconnect.feature.code.home.RepositoryHomeDependencies
import one.zerosixteen.stackconnect.feature.code.home.RepositoryHomeViewModel
import one.zerosixteen.stackconnect.feature.code.home.RepositoryProjectsViewModel
import one.zerosixteen.stackconnect.feature.code.list.HiddenRepositoriesViewModel
import one.zerosixteen.stackconnect.feature.code.list.NotImportedRepositoriesViewModel
import one.zerosixteen.stackconnect.feature.code.list.RepositoryListDependencies
import one.zerosixteen.stackconnect.feature.code.list.RepositoryListViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

/** The code hosts: repositories, their code and history, the feed and the settings. */
val codeModule: Module = module {
    single { CodeEntry() } bind FeatureEntry::class
    single { CodeHosts(get(), get()) }
    single { InboxCounts(get(), get(), get()) }
    single { RefSelections() }
    single { RepositoryHomeDependencies(get(), get(), get(), get()) }
    viewModel { (target: RepositoryRef) -> RepositoryHomeViewModel(target, get(), get()) }
    viewModel { (target: RepositoryRef) -> ForkViewModel(get(), get(), target) }
    viewModel { (target: RepositoryRef) -> RepositoryProjectsViewModel(target, get(), get(), get()) }
    viewModel { (accountId: String) ->
        RepositoryListViewModel(accountId, RepositoryListDependencies(get(), get(), get(), get(), get(), get()), get())
    }
    viewModel { (accountId: String) -> HiddenRepositoriesViewModel(accountId, get(), get()) }
    viewModel { (accountId: String) -> NotImportedRepositoriesViewModel(accountId, get(), get(), get(), get()) }
}
