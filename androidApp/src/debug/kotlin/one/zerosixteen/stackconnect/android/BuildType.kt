package one.zerosixteen.stackconnect.android

import android.content.ComponentName
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.android.inspector.inspectorModule
import one.zerosixteen.stackconnect.core.analytics.AnalyticsSender
import one.zerosixteen.stackconnect.core.analytics.LogAnalyticsSender
import one.zerosixteen.stackconnect.core.appstoreui.HttpRemoteFiles
import one.zerosixteen.stackconnect.core.appstoreui.RemoteFiles
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.fakedata.FAKE_APPLE_ID
import one.zerosixteen.stackconnect.core.fakedata.FAKE_GOOGLE_LOGIN_ID
import one.zerosixteen.stackconnect.core.fakedata.FakeAppStoreRatings
import one.zerosixteen.stackconnect.core.fakedata.FakeAppleSignIn
import one.zerosixteen.stackconnect.core.fakedata.FakeAudit
import one.zerosixteen.stackconnect.core.fakedata.FakeCatalog
import one.zerosixteen.stackconnect.core.fakedata.FakeClock
import one.zerosixteen.stackconnect.core.fakedata.FakeCoreConnector
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.fakedata.FakeDataSeeder
import one.zerosixteen.stackconnect.core.fakedata.FakeGoogleAuthorizer
import one.zerosixteen.stackconnect.core.fakedata.FakeMedia
import one.zerosixteen.stackconnect.core.fakedata.billing.FakeStoreMode
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushPlan
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushService
import one.zerosixteen.stackconnect.core.flags.DebugFlagOverrides
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FlagOverrides
import one.zerosixteen.stackconnect.core.flags.StoredFlagOverrides
import one.zerosixteen.stackconnect.core.network.AppStoreRatings
import one.zerosixteen.stackconnect.core.network.HttpClientFactory
import one.zerosixteen.stackconnect.core.network.LookupAppStoreRatings
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.CoreConnector
import one.zerosixteen.stackconnect.core.providers.RustCoreConnector
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSignInFactory
import one.zerosixteen.stackconnect.core.providers.appstore.CoreAppleSignInFactory
import one.zerosixteen.stackconnect.core.providers.google.GoogleAuthorizer
import one.zerosixteen.stackconnect.core.providers.google.PlayServicesAuthorizer
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.security.AndroidOwnerAuthenticator
import one.zerosixteen.stackconnect.core.security.AppLockOptions
import one.zerosixteen.stackconnect.core.security.OwnerAuthenticator
import one.zerosixteen.stackconnect.core.security.OwnerCheck
import one.zerosixteen.stackconnect.core.security.allowCapturesOfProtectedWindows
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.feature.now.homescreen.HomeScreenOptions
import one.zerosixteen.stackconnect.feature.onboarding.notices.NoticeOptions
import one.zerosixteen.stackconnect.feature.onboarding.support.SupportKind
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** What the launch intent asked for. Only the first launch of a process counts: use `am start -S`. */
class LaunchOptions {
    var fakeData = FakeDataMode()

    /** `YES`: the lock is on. `available`: it is off. Both with a check that always passes, in the fake data mode only. */
    var fakeAppLock: String? = null

    /** Shows this support sheet at once, in the demo only. Without it the demo asks for nothing. */
    var supportSheet: SupportKind? = null

    /** The apps of the demo in the launcher, for a look at them. */
    var showsShortcuts = false

    /** `expired` or `soon`: the first account of the demo came from a file with an end. */
    var accountExpiry: String? = null
}

/** The owner is always there, so that the lock can be shown and tried without a screen lock on the emulator. */
private object FakeOwner : OwnerAuthenticator {
    override val isAvailable = true

    override suspend fun authenticate(reason: UiText) = OwnerCheck.SUCCESS

    override fun openScreenLockSettings() = Unit
}

val buildTypeModules: List<Module> = listOf(
    fakePushModule,
    fakeBillingModule,
    module {
        single { LaunchOptions() }
        single {
            if (get<LaunchOptions>().fakeData.isEnabled) {
                AppSession(
                    databaseName = "fakedata.db",
                    preferencesName = "fakedata.preferences_pb",
                    filesFolder = "fakedata/",
                    keepsSecrets = false,
                    usesFirebase = false,
                    flagDefaults = mapOf(FeatureFlag.GOOGLE_PLAY_RELEASE_WRITES to true),
                )
            } else {
                AppSession()
            }
        }
        single {
            val options = get<LaunchOptions>()
            HomeScreenOptions(
                offersApps = !options.fakeData.isEnabled || options.showsShortcuts,
                // The gallery of components has an icon too.
                icon = ComponentName(androidContext(), MainActivity::class.java),
            )
        }
        single { StoredFlagOverrides(get(), get(ApplicationScope)) }
        single { DebugFlagOverrides(get<StoredFlagOverrides>().values, get(ApplicationScope)) } bind FlagOverrides::class
        single<AnalyticsSender> { LogAnalyticsSender() }
        single {
            val options = get<LaunchOptions>()
            NoticeOptions(isDemo = options.fakeData.isEnabled, forcedSupportSheet = options.supportSheet)
        }
        single { FakeCatalog(get<LaunchOptions>().fakeData, FakeClock(get<Clock>().now())) }
        single<CoreConnector> {
            val mode = get<LaunchOptions>().fakeData
            if (mode.isEnabled) FakeCoreConnector(get(), mode, get()) else get<RustCoreConnector>()
        }
        single<AppleSignInFactory> {
            if (get<LaunchOptions>().fakeData.isEnabled) FakeAppleSignIn.factory else get<CoreAppleSignInFactory>()
        }
        single<GoogleAuthorizer> {
            val mode = get<LaunchOptions>().fakeData
            if (mode.isEnabled) FakeGoogleAuthorizer(mode.googleAnswer) else get<PlayServicesAuthorizer>()
        }
        single<AppStoreRatings> {
            if (get<LaunchOptions>().fakeData.isEnabled) {
                FakeAppStoreRatings(get())
            } else {
                LookupAppStoreRatings(get<HttpClientFactory>().create())
            }
        }
        single<RemoteFiles> {
            val network = HttpRemoteFiles(get<HttpClientFactory>().create())
            if (get<LaunchOptions>().fakeData.isEnabled) {
                RemoteFiles { url -> FakeMedia.png(url)?.let { Outcome.Success(it) } ?: network.read(url) }
            } else {
                network
            }
        }
        single<StartupTask> {
            StartupTask {
                val mode = get<LaunchOptions>().fakeData
                if (mode.isEnabled) {
                    FakeDataSeeder(get(), get(), mode, get()).seed()
                    get<FakePushService>().signIn(get())
                    if (!mode.startsEmpty) FakeAudit(get(), get()).seed()
                    setAccountExpiry(get(), get<LaunchOptions>().accountExpiry, get<Clock>().now())
                }
            }
        }
        // With the fake check the lock screen stays until "Unlock" is tapped, or it would never be seen.
        single { AppLockOptions(promptsAutomatically = get<LaunchOptions>().fakeAppLock == null) }
        single<OwnerAuthenticator> {
            if (get<LaunchOptions>().fakeAppLock != null) FakeOwner else get<AndroidOwnerAuthenticator>()
        }
    },
    // Last: it puts itself around the flags and the analytics of the module above.
    inspectorModule,
)

/**
 * `--es StackFakeData YES`, with it `--es StackFakeShowOnboarding YES`, `--es StackFakeSupportSheet tipJar`,
 * `--es StackFakeShortcuts YES`, `--es StackFakeAppLock YES`, `--es StackAllowCaptures YES`, and always `--ez featureFlag.codeFeed false`.
 */
fun readLaunchOptions(intent: Intent, koin: Koin) {
    val switches = FakeDataMode.switches.mapNotNull { name -> intent.getStringExtra(name)?.let { name to it } }
    val options = koin.get<LaunchOptions>()
    options.fakeData = FakeDataMode.parse(switches.toMap())
    if (options.fakeData.isEnabled) {
        showFakeImages()
        // The onboarding covers the demo only when it is asked for, or when there is nothing else to see.
        val showsOnboarding = intent.getStringExtra("StackFakeShowOnboarding")?.isYes() ?: options.fakeData.startsEmpty
        runBlocking { koin.get<PreferenceStore>().set(PreferenceKeys.hasSeenWelcome, !showsOnboarding) }
        koin.get<FakePushOptions>().plan = FakePushPlan.of(intent.getStringExtra("StackFakePushSubscription"))
        with(koin.get<FakeBillingOptions>()) {
            store = FakeStoreMode.of(intent.getStringExtra("StackFakeStore"))
            showsTipCard = intent.getStringExtra("StackFakeTipCard")?.isYes() == true
        }
        options.accountExpiry = intent.getStringExtra("StackFakeAccountExpiry")
        options.showsShortcuts = intent.getStringExtra("StackFakeShortcuts")?.isYes() == true
        options.supportSheet = intent.getStringExtra("StackFakeSupportSheet")?.let { name -> SupportKind.entries.find { it.raw == name } }
        if (intent.getStringExtra("StackAllowCaptures") != null) allowCapturesOfProtectedWindows()
        options.fakeAppLock = intent.getStringExtra("StackFakeAppLock")
        // Before the lock reads it: the app has to start locked.
        val isLocked = options.fakeAppLock?.isYes() == true
        if (options.fakeAppLock != null) runBlocking { koin.get<PreferenceStore>().set(PreferenceKeys.appLockEnabled, isLocked) }
    }
    if (options.fakeData.isEnabled) {
        val appleIds = setOfNotNull(FAKE_APPLE_ID.takeIf { intent.getStringExtra("StackFakeAppleIdExpired") != null })
        val googleLogins = setOfNotNull(FAKE_GOOGLE_LOGIN_ID.takeIf { intent.getStringExtra("StackFakeGoogleExpired") != null })
        runBlocking { koin.get<PreferenceStore>().set(PreferenceKeys.expiredGoogleLoginIds, googleLogins) }
        if (appleIds.isNotEmpty()) {
            // After the first sync: the demo answers it, and an answer means that the session works.
            koin.get<CoroutineScope>(ApplicationScope).launch {
                koin.get<SyncService>().state.first { !it.isSyncing && it.lastRun != null }
                koin.get<PreferenceStore>().update(PreferenceKeys.expiredAppleIds) { it + appleIds }
            }
        }
    }
    val flags = FeatureFlag.entries
        .map { it to "featureFlag.${it.key}" }
        .filter { (_, name) -> intent.hasExtra(name) }
        .associate { (flag, name) -> flag to intent.getBooleanExtra(name, false) }
    if (flags.isNotEmpty()) koin.get<DebugFlagOverrides>().setForThisLaunch(flags)
}

/** On every start, so that a start without the switch is without it. */
private suspend fun setAccountExpiry(accounts: AccountRepository, expiry: String?, now: Instant) {
    val account = accounts.all().firstOrNull() ?: return
    val date = when (expiry) {
        "expired" -> now - 1.days
        "soon" -> now + 12.hours
        else -> null
    }
    if (account.expirationDate != date) accounts.update(account.copy(expirationDate = date))
}

private fun String.isYes() = lowercase() in setOf("yes", "true", "1")
