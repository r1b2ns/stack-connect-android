package one.zerosixteen.stackconnect.core.now

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.common.AppActive
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.now.data.ConnectedLiveRunSource
import one.zerosixteen.stackconnect.core.now.data.ConnectedServiceSnapshotSource
import one.zerosixteen.stackconnect.core.now.data.FirebaseNumbersDependencies
import one.zerosixteen.stackconnect.core.now.data.FirebaseNumbersRepository
import one.zerosixteen.stackconnect.core.now.data.HomeWidgetStore
import one.zerosixteen.stackconnect.core.now.data.LiveRunSource
import one.zerosixteen.stackconnect.core.now.data.NowDataDependencies
import one.zerosixteen.stackconnect.core.now.data.NowDataReader
import one.zerosixteen.stackconnect.core.now.data.NowLayoutStore
import one.zerosixteen.stackconnect.core.now.data.NowLiveRefresher
import one.zerosixteen.stackconnect.core.now.data.NowReadStates
import one.zerosixteen.stackconnect.core.now.data.NowRepository
import one.zerosixteen.stackconnect.core.now.data.NowRepositoryDependencies
import one.zerosixteen.stackconnect.core.now.data.ServiceSnapshotRefresher
import one.zerosixteen.stackconnect.core.now.data.ServiceSnapshotSource
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import org.koin.core.module.Module
import org.koin.dsl.module

/** What Now and the widgets of the home screen show. Needs `syncModule`, `deliveriesModule` and an `AccountAttention`. */
val nowDataModule: Module = module {
    single { NowLayoutStore(get()) }
    single { HomeWidgetStore(get()) }
    single { NowReadStates(get<StackDatabase>().nowCardDao(), get(), get()) }
    single { NowDataReader(NowDataDependencies(get(), get(), get(), get(), get(), get(), get(), get(), get(), get())) }
    single {
        val dependencies = NowRepositoryDependencies(
            reader = get(),
            readStates = get(),
            syncMetadata = get<AccountRepository>().syncMetadata,
            syncState = get<SyncService>().state,
            clock = get(),
        )
        NowRepository(dependencies, get(ApplicationScope))
    }
    single<ServiceSnapshotSource> { ConnectedServiceSnapshotSource(get()) }
    single { ServiceSnapshotRefresher(get(), get(), get(), get(), get()) }
    single { FirebaseNumbersRepository(FirebaseNumbersDependencies(get(), get(), get(), get(), get(), get())) }
    single<LiveRunSource> { ConnectedLiveRunSource(get()) }
    single {
        val syncEnds = get<SyncService>().state.map { it.lastSyncedAt }.distinctUntilChanged()
        NowLiveRefresher(get(), get(), get(), NowLiveRefresher.Conditions(get(AppActive), get(), syncEnds), get())
    }
}
