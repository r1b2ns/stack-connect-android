package one.zerosixteen.stackconnect.android

import android.content.Intent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.backup.BackupExporter
import one.zerosixteen.stackconnect.core.backup.BackupReader
import one.zerosixteen.stackconnect.core.backup.BackupRestorer
import one.zerosixteen.stackconnect.core.backup.transfer.AccountExporter
import one.zerosixteen.stackconnect.core.backup.transfer.AccountImporter
import one.zerosixteen.stackconnect.core.billing.BillingStartup
import one.zerosixteen.stackconnect.core.billing.PushShop
import one.zerosixteen.stackconnect.core.billing.Store
import one.zerosixteen.stackconnect.core.billing.StoreOfThisDevice
import one.zerosixteen.stackconnect.core.billing.StorePushStore
import one.zerosixteen.stackconnect.core.billing.TipJar
import one.zerosixteen.stackconnect.core.fakedata.FakeAppStoreRatings
import one.zerosixteen.stackconnect.core.fakedata.FakeCoreConnector
import one.zerosixteen.stackconnect.core.fakedata.billing.FakeStore
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.navigation.SupportOffer
import one.zerosixteen.stackconnect.core.navigation.SupportOfferKind
import one.zerosixteen.stackconnect.core.network.AppStoreRatings
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.CoreConnector
import one.zerosixteen.stackconnect.core.providers.RustCoreConnector
import one.zerosixteen.stackconnect.core.push.entitlement.PushStore
import one.zerosixteen.stackconnect.core.secrets.AuthenticatorRepository
import one.zerosixteen.stackconnect.core.secrets.InMemorySecretStore
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.security.AndroidOwnerAuthenticator
import one.zerosixteen.stackconnect.core.security.AppLockOptions
import one.zerosixteen.stackconnect.core.security.OwnerAuthenticator
import one.zerosixteen.stackconnect.core.sync.deletion.FactoryReset
import one.zerosixteen.stackconnect.core.sync.play.PlayReleaseWriter
import one.zerosixteen.stackconnect.feature.shell.link.LinkInbox
import org.junit.After
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppModuleTest {
    private val koin get() = GlobalContext.get()

    @After
    fun stop() = stopKoin()

    @Test
    fun aNormalLaunchUsesTheStoresOfTheUser() {
        readLaunchOptions(Intent(), koin)

        assertEquals(AppSession(), koin.get<AppSession>())
        assertFalse(koin.get<SecretStore>() is InMemorySecretStore)
        koin.get<AppStartup>()
        koin.get<LinkInbox>()
        koin.get<AuthenticatorRepository>()
        assertTrue(koin.get<AppLockOptions>().promptsAutomatically)
        assertSame(koin.get<AndroidOwnerAuthenticator>(), koin.get<OwnerAuthenticator>())
    }

    @Test
    fun theFakeCheckOfTheOwnerNeedsTheFakeDataMode() {
        readLaunchOptions(Intent().putExtra("StackFakeAppLock", "YES"), koin)

        assertSame(koin.get<AndroidOwnerAuthenticator>(), koin.get<OwnerAuthenticator>())
        assertFalse(runBlocking { koin.get<PreferenceStore>().observe(PreferenceKeys.appLockEnabled).first() })
    }

    @Test
    fun theFakeDataModeCanStartLocked() {
        readLaunchOptions(Intent().putExtra("StackFakeData", "YES").putExtra("StackFakeAppLock", "YES"), koin)

        assertTrue(koin.get<OwnerAuthenticator>().isAvailable)
        assertFalse(koin.get<AppLockOptions>().promptsAutomatically)
        assertTrue(runBlocking { koin.get<PreferenceStore>().observe(PreferenceKeys.appLockEnabled).first() })
    }

    @Test
    fun theFakeDataModeNeverTouchesTheStoresOfTheUser() {
        readLaunchOptions(Intent().putExtra("StackFakeData", "YES"), koin)

        val session = koin.get<AppSession>()
        assertTrue(session.databaseName != AppSession().databaseName)
        assertTrue(session.preferencesName != AppSession().preferencesName)
        assertFalse(session.usesFirebase)
        assertIs<InMemorySecretStore>(koin.get<SecretStore>())
        assertTrue(koin.get<FeatureFlags>().isEnabled(FeatureFlag.GOOGLE_PLAY_RELEASE_WRITES))
        assertIs<FakeCoreConnector>(koin.get<CoreConnector>())
        assertIs<FakeAppStoreRatings>(koin.get<AppStoreRatings>())
    }

    @Test
    fun theDemoBuysNothingInGooglePlay() {
        readLaunchOptions(Intent().putExtra("StackFakeData", "YES").putExtra("StackFakeStore", "pending"), koin)

        assertIs<FakeStore>(koin.get<Store>())
        assertSame<Any>(koin.get<StorePushStore>(), koin.get<PushStore>())
        koin.get<PushShop>()
        koin.get<TipJar>()
        koin.get<BillingStartup>()
        assertEquals(SupportOfferKind.entries.toSet(), koin.getAll<SupportOffer>().map { it.kind }.toSet())
    }

    @Test
    fun aNormalLaunchSellsThroughTheStoreOfTheDevice() {
        readLaunchOptions(Intent().putExtra("StackFakeStore", "pending"), koin)

        assertSame(koin.get<Store>(StoreOfThisDevice), koin.get<Store>())
        assertSame<Any>(koin.get<StorePushStore>(), koin.get<PushStore>())
    }

    @Test
    fun theDataLayerHasEverythingItNeeds() {
        assertSame<Any>(koin.get<RustCoreConnector>(), koin.get<CoreConnector>())
        koin.get<DataStartup>()
        koin.get<FactoryReset>()
        koin.get<BackupExporter>()
        koin.get<BackupReader>()
        koin.get<BackupRestorer>()
        koin.get<AccountImporter>()
        koin.get<AccountExporter>()
        koin.get<PlayReleaseWriter>()
    }
}
