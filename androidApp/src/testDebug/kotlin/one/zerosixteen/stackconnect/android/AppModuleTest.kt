package one.zerosixteen.stackconnect.android

import android.content.Intent
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.secrets.InMemorySecretStore
import one.zerosixteen.stackconnect.core.secrets.SecretStore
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
    }
}
