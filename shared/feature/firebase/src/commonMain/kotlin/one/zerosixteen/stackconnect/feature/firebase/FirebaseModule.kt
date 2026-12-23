package one.zerosixteen.stackconnect.feature.firebase

import one.zerosixteen.stackconnect.core.appstoreui.appStoreUiModule
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.now.nowDataModule
import one.zerosixteen.stackconnect.feature.firebase.analytics.DashboardViewModel
import one.zerosixteen.stackconnect.feature.firebase.apps.AppDetailViewModel
import one.zerosixteen.stackconnect.feature.firebase.apps.AppEvents
import one.zerosixteen.stackconnect.feature.firebase.apps.AppListViewModel
import one.zerosixteen.stackconnect.feature.firebase.apps.NewAppViewModel
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.config.ConditionEditorViewModel
import one.zerosixteen.stackconnect.feature.firebase.config.ConditionListViewModel
import one.zerosixteen.stackconnect.feature.firebase.config.ParameterListViewModel
import one.zerosixteen.stackconnect.feature.firebase.config.ParameterViewModel
import one.zerosixteen.stackconnect.feature.firebase.config.RemoteConfigRepository
import one.zerosixteen.stackconnect.feature.firebase.data.ServiceOrder
import one.zerosixteen.stackconnect.feature.firebase.history.ComparisonViewModel
import one.zerosixteen.stackconnect.feature.firebase.history.ContentsViewModel
import one.zerosixteen.stackconnect.feature.firebase.history.RemoteConfigVersions
import one.zerosixteen.stackconnect.feature.firebase.history.ValueViewModel
import one.zerosixteen.stackconnect.feature.firebase.history.VersionDetailViewModel
import one.zerosixteen.stackconnect.feature.firebase.history.VersionListViewModel
import one.zerosixteen.stackconnect.feature.firebase.messaging.Campaigns
import one.zerosixteen.stackconnect.feature.firebase.messaging.MessagingViewModel
import one.zerosixteen.stackconnect.feature.firebase.messaging.NewCampaignViewModel
import one.zerosixteen.stackconnect.feature.firebase.project.ProjectDetailViewModel
import one.zerosixteen.stackconnect.feature.firebase.projects.ProjectListViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

/** Firebase: the projects of an account, their apps, Remote Config, Cloud Messaging and Google Analytics. */
val firebaseModule: Module = module {
    includes(appStoreUiModule, nowDataModule)
    single { FirebaseEntry() } bind FeatureEntry::class
    single { FirebaseAccess(get(), get(), get(), get(), get(), get()) }
    single { ServiceOrder(get()) }
    single { AppEvents() }
    single { RemoteConfigVersions(get(), get(ApplicationScope)) }
    single { Campaigns(get(), get<StackDatabase>().campaignDao(), get()) }
    single { RemoteConfigRepository(get(), get(), get(ApplicationScope)) }
    viewModel { (accountId: String) -> ProjectListViewModel(accountId, get(), get(), get(), get()) }
    viewModel { (accountId: String, projectId: String) -> ProjectDetailViewModel(accountId, projectId, get(), get(), get(), get()) }
    viewModel { (accountId: String, projectId: String) -> AppListViewModel(accountId, projectId, get(), get(), get(), get(), get()) }
    viewModel { (accountId: String, projectId: String, appId: String) ->
        AppDetailViewModel(accountId, projectId, appId, get(), get(), get(), get())
    }
    viewModel { (accountId: String, projectId: String) -> NewAppViewModel(accountId, projectId, get(), get(), get(), get()) }
    viewModel { (accountId: String, projectId: String) -> ParameterListViewModel(accountId, projectId, get(), get(), get()) }
    viewModel { parameters ->
        ParameterViewModel(parameters[0], parameters[1], parameters.values[2] as String?, get(), get(), get())
    }
    viewModel { (accountId: String, projectId: String) -> ConditionListViewModel(accountId, projectId, get(), get(), get()) }
    viewModel { parameters ->
        ConditionEditorViewModel(parameters[0], parameters[1], parameters.values[2] as String?, get(), get(), get(), get())
    }
    history()
    viewModel { (accountId: String, projectId: String) -> MessagingViewModel(accountId, projectId, get(), get(), get(), get(), get()) }
    viewModel { (accountId: String, projectId: String) -> NewCampaignViewModel(accountId, projectId, get(), get(), get(), get()) }
    viewModel { (accountId: String, projectId: String) -> DashboardViewModel(accountId, projectId, get(), get(), get(), get()) }
}

private fun Module.history() {
    viewModel { (accountId: String, projectId: String, isPicker: Boolean) ->
        VersionListViewModel(accountId, projectId, isPicker, get(), get(), get())
    }
    viewModel { (accountId: String, projectId: String, number: String) ->
        VersionDetailViewModel(accountId, projectId, number, get(), get(), get())
    }
    viewModel { parameters ->
        ComparisonViewModel(parameters[0], parameters[1], parameters[2], parameters[3], get(), get(), get())
    }
    viewModel { parameters ->
        ValueViewModel(parameters[0], parameters[1], parameters.values[2] as String?, parameters[3], parameters[4], get(), get(), get())
    }
    viewModel { parameters ->
        ContentsViewModel(parameters[0], parameters[1], parameters[2], parameters.values[3] as String?, get(), get(), get())
    }
}
