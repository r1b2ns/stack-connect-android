package one.zerosixteen.stackconnect.feature.googleplay

import one.zerosixteen.stackconnect.core.appstoreui.appStoreUiModule
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.GooglePlayReleaseRoute
import one.zerosixteen.stackconnect.feature.googleplay.app.AppViewModel
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayAccess
import one.zerosixteen.stackconnect.feature.googleplay.list.AddAppViewModel
import one.zerosixteen.stackconnect.feature.googleplay.list.AppListDependencies
import one.zerosixteen.stackconnect.feature.googleplay.list.AppListViewModel
import one.zerosixteen.stackconnect.feature.googleplay.sections.AppInfoViewModel
import one.zerosixteen.stackconnect.feature.googleplay.sections.EditReads
import one.zerosixteen.stackconnect.feature.googleplay.sections.StoreListingsViewModel
import one.zerosixteen.stackconnect.feature.googleplay.tracks.ReleaseViewModel
import one.zerosixteen.stackconnect.feature.googleplay.tracks.TracksViewModel
import one.zerosixteen.stackconnect.feature.googleplay.users.InviteViewModel
import one.zerosixteen.stackconnect.feature.googleplay.users.UserViewModel
import one.zerosixteen.stackconnect.feature.googleplay.users.UsersDependencies
import one.zerosixteen.stackconnect.feature.googleplay.users.UsersViewModel
import one.zerosixteen.stackconnect.feature.googleplay.writes.ReleaseWriteDependencies
import one.zerosixteen.stackconnect.feature.googleplay.writes.ReleaseWriteViewModel
import one.zerosixteen.stackconnect.feature.googleplay.writes.WriteTask
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

/** The apps of Google Play and the people of their developer account. */
val googlePlayModule: Module = module {
    includes(appStoreUiModule)
    single { GooglePlayEntry() } bind FeatureEntry::class
    single { PlayAccess(get(), get(), get()) }
    single { EditReads() }
    single { AppListDependencies(get(), get(), get(), get()) }
    single { ReleaseWriteDependencies(get(), get(), get(), get()) }
    single { UsersDependencies(get(), get(), get(), get(), get()) }
    viewModel { (accountId: String) -> AppListViewModel(accountId, get(), get()) }
    viewModel { (accountId: String) -> AddAppViewModel(accountId, get(), get(), get(), get(), get()) }
    viewModel { (accountId: String, packageName: String) -> AppViewModel(accountId, packageName, get(), get(), get()) }
    viewModel { (accountId: String, packageName: String) -> AppInfoViewModel(accountId, packageName, get(), get(), get(), get()) }
    viewModel { (accountId: String, packageName: String) -> StoreListingsViewModel(accountId, packageName, get(), get(), get(), get()) }
    viewModel { (accountId: String, packageName: String) -> TracksViewModel(accountId, packageName, get(), get(), get(), get()) }
    viewModel { (route: GooglePlayReleaseRoute) -> ReleaseViewModel(route, get(), get(), get()) }
    viewModel { (task: WriteTask) -> ReleaseWriteViewModel(task, get(), get()) }
    viewModel { (accountId: String) -> UsersViewModel(accountId, get(), get()) }
    viewModel { (accountId: String, email: String) -> UserViewModel(accountId, email, get(), get()) }
    viewModel { (accountId: String) -> InviteViewModel(accountId, get(), get()) }
}
