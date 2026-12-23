package one.zerosixteen.stackconnect.feature.now

import one.zerosixteen.stackconnect.core.appstoreui.appStoreUiModule
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.now.nowDataModule
import one.zerosixteen.stackconnect.core.sync.PostSyncStep
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.deletion.ResetStep
import one.zerosixteen.stackconnect.feature.now.board.BannerSource
import one.zerosixteen.stackconnect.feature.now.board.NowBanners
import one.zerosixteen.stackconnect.feature.now.board.NowDependencies
import one.zerosixteen.stackconnect.feature.now.board.NowViewModel
import one.zerosixteen.stackconnect.feature.now.common.NowScreenDependencies
import one.zerosixteen.stackconnect.feature.now.common.WidgetRefresher
import one.zerosixteen.stackconnect.feature.now.edit.EditNowViewModel
import one.zerosixteen.stackconnect.feature.now.gallery.GalleryViewModel
import one.zerosixteen.stackconnect.feature.now.home.CustomizeViewModel
import one.zerosixteen.stackconnect.feature.now.home.HomeViewModel
import one.zerosixteen.stackconnect.feature.now.homescreen.HomeScreenCards
import one.zerosixteen.stackconnect.feature.now.homescreen.HomeScreenIconStep
import one.zerosixteen.stackconnect.feature.now.homescreen.HomeScreenKeeper
import one.zerosixteen.stackconnect.feature.now.homescreen.HomeScreenReset
import one.zerosixteen.stackconnect.feature.now.homescreen.HomeScreenStep
import one.zerosixteen.stackconnect.feature.now.list.ListSubject
import one.zerosixteen.stackconnect.feature.now.list.WidgetListViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * The Now tab. Needs the core modules, `deliveriesModule` and an `AccountAttention`. Other features may bind a `NowBanner`, and the app a [HomeScreen].
 */
val nowModule: Module = module {
    includes(nowDataModule, appStoreUiModule)
    single { NowEntry() } bind FeatureEntry::class
    single { BannerSource(get(), get(), get(), get(), get()) }
    single { WidgetRefresher(get(), get(), get(), get(), getOrNull(), get()) }
    single { NowBanners(getAll()) }
    single { HomeScreenCards(get(), get<AccountRepository>().syncMetadata, get()) }
    single { HomeScreenKeeper(get(), getOrNull(), get(ApplicationScope)) }
    // By name: a part of the same type replaces another one without it.
    single(named("homeScreenIcons")) { HomeScreenIconStep(getOrNull()) } bind PostSyncStep::class
    single(named("homeScreen")) { HomeScreenStep(getOrNull()) } bind PostSyncStep::class
    single(named("homeScreen")) { HomeScreenReset(getOrNull()) } bind ResetStep::class
    factory { NowScreenDependencies(get(), get(), get(), get()) }

    viewModel { NowViewModel(NowDependencies(get(), get(), get(), get(), get(), get()), get()) }
    viewModel { (source: String) -> EditNowViewModel(source, get(), get(), get()) }
    viewModel { (source: String) -> GalleryViewModel(source, get(), get(), get()) }
    viewModel { (subject: ListSubject) -> WidgetListViewModel(subject, get(), get(), get(), get()) }
    viewModel { HomeViewModel(get(), get(), get(), get()) }
    viewModel { CustomizeViewModel(get(), get(), get()) }
}
