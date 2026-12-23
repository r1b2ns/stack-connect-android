package one.zerosixteen.stackconnect.core.deliveries

import one.zerosixteen.stackconnect.core.sync.PostSyncStep
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module

/** Runs followed until their build is in a store. Needs `syncModule`. */
val deliveriesModule: Module = module {
    single { DeliveryLoader(DeliveryLoaderDependencies(get(), get(), get(), get(), get())) } bind DeliverySource::class
    single { DeliveryRecorder(get(), get(), getAll(), get()) }
    single<DeliveryBuildSource> { ConnectedDeliveryBuildSource(get()) }
    single { DeliveryTargetsSync(get(), get(), get(), get(), get()) } binds arrayOf(PostSyncStep::class, DeliveryBuildPolling::class)
}
