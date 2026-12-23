package one.zerosixteen.stackconnect.android.inspector

import android.app.Application
import io.github.r1b2ns.stackaudit.ui.StackAuditUi
import one.zerosixteen.stackconnect.android.AppSession
import one.zerosixteen.stackconnect.android.LaunchOptions
import one.zerosixteen.stackconnect.core.analytics.AnalyticsSender
import one.zerosixteen.stackconnect.core.analytics.LogAnalyticsSender
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.DebugInspector
import one.zerosixteen.stackconnect.core.common.PrivateConfig
import one.zerosixteen.stackconnect.core.flags.DebugFlagOverrides
import one.zerosixteen.stackconnect.core.flags.FlagOverrides
import one.zerosixteen.stackconnect.core.network.HttpClientExtension
import one.zerosixteen.stackconnect.core.networkaudit.CoreExchangeObserver
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module

/** Debug builds only. Everything here passes on what it gets and records nothing while StackAudit does not run. */
val inspectorModule: Module = module {
    single { InspectorCleaner(get<PrivateConfig>().pushRelayUrl, get(), get()) }
    single { CleanRecorder(get(), get(ApplicationScope)) }
    single<HttpClientExtension> { InspectorKtorExtension(get(), "app") }
    single<CoreExchangeObserver> { InspectorCoreObserver(get()) }
    single<AnalyticsSender> { InspectorAnalyticsSender(LogAnalyticsSender()) }
    single {
        InspectorFlags(get<DebugFlagOverrides>(), get(), get(ApplicationScope), get<AppSession>().flagDefaults)
    } bind FlagOverrides::class
    single { InspectorPreferences(get(), get(), get(ApplicationScope), get()) }
    // Created with the application, before the first screen. What it needs is not: see InspectorSources.
    single(createdAtStart = true) {
        // Its content provider listens from the first screen on.
        StackAuditUi.shakeToOpen = false
        val application = get<Application>()
        val mayStart = {
            InspectorStartPolicy.shouldStart(get<AppInfo>().isDebug, get<LaunchOptions>().fakeData.isEnabled, isTestProcess())
        }
        StackAuditInspector(application, mayStart) { InspectorSources(get(), get(), get(), get(), get()) }
            .also { application.registerActivityLifecycleCallbacks(it.guard) }
    } bind DebugInspector::class
}
