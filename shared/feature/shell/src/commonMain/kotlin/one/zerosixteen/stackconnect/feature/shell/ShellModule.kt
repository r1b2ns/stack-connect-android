package one.zerosixteen.stackconnect.feature.shell

import kotlinx.coroutines.flow.StateFlow
import one.zerosixteen.stackconnect.core.analytics.generated.SyncTrigger
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.designsystem.component.OpenWindows
import one.zerosixteen.stackconnect.core.navigation.AccountFileInbox
import one.zerosixteen.stackconnect.core.navigation.AppRestart
import one.zerosixteen.stackconnect.core.security.AppLock
import one.zerosixteen.stackconnect.core.security.securityModule
import one.zerosixteen.stackconnect.core.sync.SyncRequest
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.feature.shell.link.DatabaseLinkLookup
import one.zerosixteen.stackconnect.feature.shell.link.LinkInbox
import one.zerosixteen.stackconnect.feature.shell.link.LinkLookup
import one.zerosixteen.stackconnect.feature.shell.link.LinkResolver
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Whether the lock screen covers the app. Nothing opens or shows behind it. */
val AppLockState = named("appLockState")

val shellModule: Module = module {
    includes(securityModule)
    single<StateFlow<Boolean>>(AppLockState) { get<AppLock>().isLocked }
    single<LinkLookup> { DatabaseLinkLookup(get(), get()) }
    single { LinkResolver(get(), get(), get(), getOrNull(), getOrNull(), hasPush = get<AppInfo>().hasPaidExtras) }
    single { LinkInbox(get(), get(), get(AppLockState)) }
    single { AppRestart() }
    single { AccountFileInbox() }
    single { OpenWindows() }
    viewModel {
        val sync = get<SyncService>()
        ShellViewModel(get(), get(), get(), get(), get()) {
            sync.sync(SyncRequest(trigger = SyncTrigger.MANUAL, screen = null)).join()
            sync.state.value.lastRun
                ?.hasSucceeded == true
        }
    }
}
