package one.zerosixteen.stackconnect.feature.appstoreteam

import one.zerosixteen.stackconnect.core.appstoreui.appStoreUiModule
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.feature.appstoreteam.users.InviteViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UserDependencies
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UserDetailViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UsersViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

/** The team of an App Store Connect account: its people, TestFlight, the signing and the analytics. */
val appStoreTeamModule: Module = module {
    includes(appStoreUiModule)
    single { AppStoreTeamEntry() } bind FeatureEntry::class
    single { UserDependencies(get(), get()) }
    viewModel { (accountId: String) -> UsersViewModel(accountId, get(), get()) }
    viewModel { (accountId: String, userId: String) -> UserDetailViewModel(accountId, userId, get(), get()) }
    viewModel { (accountId: String) -> InviteViewModel(accountId, get(), get()) }
}
