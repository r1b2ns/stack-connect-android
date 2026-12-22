package one.zerosixteen.stackconnect.android

import android.content.Intent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsSender
import one.zerosixteen.stackconnect.core.analytics.LogAnalyticsSender
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.fakedata.FakeDataSeeder
import one.zerosixteen.stackconnect.core.flags.DebugFlagOverrides
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FlagOverrides
import one.zerosixteen.stackconnect.core.flags.StoredFlagOverrides
import org.koin.core.Koin
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module

/** What the launch intent asked for. Only the first launch of a process counts: use `am start -S`. */
class LaunchOptions {
    var fakeData = FakeDataMode()
}

val buildTypeModules: List<Module> = listOf(
    module {
        single { LaunchOptions() }
        single {
            if (get<LaunchOptions>().fakeData.isEnabled) {
                AppSession(
                    databaseName = "fakedata.db",
                    preferencesName = "fakedata.preferences_pb",
                    keepsSecrets = false,
                    usesFirebase = false,
                    flagDefaults = mapOf(FeatureFlag.GOOGLE_PLAY_RELEASE_WRITES to true),
                )
            } else {
                AppSession()
            }
        }
        single { StoredFlagOverrides(get(), get(ApplicationScope)) }
        single { DebugFlagOverrides(get<StoredFlagOverrides>().values, get(ApplicationScope)) } bind FlagOverrides::class
        single<AnalyticsSender> { LogAnalyticsSender() }
        single<StartupTask> {
            StartupTask {
                val mode = get<LaunchOptions>().fakeData
                if (mode.isEnabled) FakeDataSeeder(get(), get(), mode, get()).seed()
            }
        }
    },
)

/** `--es StackFakeData YES`, `--ez featureFlag.codeFeed false`. */
fun readLaunchOptions(intent: Intent, koin: Koin) {
    val switches = FakeDataMode.switches.mapNotNull { name -> intent.getStringExtra(name)?.let { name to it } }
    koin.get<LaunchOptions>().fakeData = FakeDataMode.parse(switches.toMap())
    val flags = FeatureFlag.entries
        .map { it to "featureFlag.${it.key}" }
        .filter { (_, name) -> intent.hasExtra(name) }
        .associate { (flag, name) -> flag to intent.getBooleanExtra(name, false) }
    if (flags.isNotEmpty()) koin.get<DebugFlagOverrides>().setForThisLaunch(flags)
}
