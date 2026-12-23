package one.zerosixteen.stackconnect.core.appstoreui

import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.network.HttpClientFactory
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** The parts the features of App Store Connect share. Each of them includes it. */
val appStoreUiModule: Module = module {
    single { StoreAccess(get(), get()) }
    single<RemoteFiles> { HttpRemoteFiles(get<HttpClientFactory>().create()) }
    viewModel { (accountId: String, appId: String, platform: AppPlatform) ->
        AvailableBuildsViewModel(accountId, appId, platform, get(), get())
    }
}
