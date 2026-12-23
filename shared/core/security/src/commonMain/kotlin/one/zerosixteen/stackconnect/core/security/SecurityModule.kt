package one.zerosixteen.stackconnect.core.security

import one.zerosixteen.stackconnect.core.common.ApplicationScope
import org.koin.core.module.Module
import org.koin.dsl.module

/** Whether a lock asks by itself. A debug launch with a check that always passes turns it off, to show the screen. */
data class AppLockOptions(val promptsAutomatically: Boolean = true)

val securityModule: Module = module {
    includes(platformSecurityModule)
    single { AppLockOptions() }
    single { AppLock(get(), get(), get(), get(ApplicationScope), get<AppLockOptions>().promptsAutomatically) }
}

internal expect val platformSecurityModule: Module
