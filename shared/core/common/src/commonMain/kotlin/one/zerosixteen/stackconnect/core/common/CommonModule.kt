package one.zerosixteen.stackconnect.core.common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module
import kotlin.time.Clock

/** Work that must outlive the screen that started it. */
val ApplicationScope = named("applicationScope")

/** A `Flow<Boolean>` of the app: whether any of its screens is visible. */
val AppActive = named("appActive")

val commonModule: Module = module {
    single { platformDispatchers() }
    single<Clock> { Clock.System }
    single(ApplicationScope) { CoroutineScope(SupervisorJob() + get<AppDispatchers>().default) }
}
