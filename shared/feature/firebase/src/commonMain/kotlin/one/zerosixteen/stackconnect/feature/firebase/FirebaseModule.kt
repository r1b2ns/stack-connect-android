package one.zerosixteen.stackconnect.feature.firebase

import one.zerosixteen.stackconnect.core.appstoreui.appStoreUiModule
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.feature.firebase.apps.AppDetailViewModel
import one.zerosixteen.stackconnect.feature.firebase.apps.AppEvents
import one.zerosixteen.stackconnect.feature.firebase.apps.AppListViewModel
import one.zerosixteen.stackconnect.feature.firebase.apps.NewAppViewModel
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.data.FirebaseProjectRepository
import one.zerosixteen.stackconnect.feature.firebase.data.ServiceOrder
import one.zerosixteen.stackconnect.feature.firebase.project.ProjectDetailViewModel
import one.zerosixteen.stackconnect.feature.firebase.projects.ProjectListViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

/** Firebase: the projects of an account, their apps, Remote Config, Cloud Messaging and Google Analytics. */
val firebaseModule: Module = module {
    includes(appStoreUiModule)
    single { FirebaseEntry() } bind FeatureEntry::class
    single { FirebaseAccess(get(), get(), get(), get(), get(), get()) }
    single { FirebaseProjectRepository(get(), get(), get()) }
    single { ServiceOrder(get()) }
    single { AppEvents() }
    viewModel { (accountId: String) -> ProjectListViewModel(accountId, get(), get(), get(), get()) }
    viewModel { (accountId: String, projectId: String) -> ProjectDetailViewModel(accountId, projectId, get(), get(), get(), get()) }
    viewModel { (accountId: String, projectId: String) -> AppListViewModel(accountId, projectId, get(), get(), get(), get(), get()) }
    viewModel { (accountId: String, projectId: String, appId: String) ->
        AppDetailViewModel(accountId, projectId, appId, get(), get(), get(), get())
    }
    viewModel { (accountId: String, projectId: String) -> NewAppViewModel(accountId, projectId, get(), get(), get(), get()) }
}
