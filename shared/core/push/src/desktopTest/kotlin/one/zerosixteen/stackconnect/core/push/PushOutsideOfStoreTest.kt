package one.zerosixteen.stackconnect.core.push

import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.common.PrivateConfig
import one.zerosixteen.stackconnect.core.network.HttpClientFactory
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PushOutsideOfStoreTest {
    private object Tokens : PushTokens {
        override val isAvailable = true

        override suspend fun current() = "token"
    }

    private fun access(isFromStore: Boolean): RelayAccess {
        val application = koinApplication {
            allowOverride(true)
            modules(
                pushModule,
                module {
                    single { AppInfo("example.app", "1.0", 1, isDebug = false, osVersion = "", isFromStore) }
                    single { PrivateConfig(pushRelayUrl = "https://push.example.com") }
                    single { HttpClientFactory(audit = { null }) }
                    single<Connectivity> { FakeConnectivity() }
                    single<PushTokens> { Tokens }
                },
            )
        }
        // The module keeps what it made until it is closed.
        return application.koin.get<RelayAccess>().also { application.close() }
    }

    @Test
    fun onlyACopyFromGooglePlayReachesThePushService() {
        assertNotNull(access(isFromStore = true).transport)
        assertNull(access(isFromStore = false).transport)
    }
}
