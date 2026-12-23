package one.zerosixteen.stackconnect.core.fakedata

import kotlinx.coroutines.Dispatchers
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.CoreConnectionDependencies
import one.zerosixteen.stackconnect.core.providers.CoreConnectionFactory
import one.zerosixteen.stackconnect.core.providers.StoredAccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.providers.firebase.FirebaseConnection
import one.zerosixteen.stackconnect.core.providers.google.GoogleAccessTokens
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayConnection
import one.zerosixteen.stackconnect.core.rustcore.AppleSessionStore
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import kotlin.test.assertIs
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/** The connections of the app over the services of the demo: only the core is replaced, as in a debug build. */
internal class FakeConnections(mode: FakeDataMode = FakeDataMode(isEnabled = true)) {
    val clock = FakeClock(Instant.parse("2026-12-22T09:00:00Z"))
    val catalog = FakeCatalog(mode, clock)

    /** Time since the start, for what the services finish on their own. */
    var elapsed: Duration = Duration.ZERO
    private val secrets = FakeSecretStore()
    private val core = CoreConnectionDependencies(
        connector = FakeCoreConnector(
            catalog,
            mode,
            object : Clock {
                override fun now() = clock.now + elapsed
            },
        ),
        connectivity = FakeConnectivity(),
        sessions = AppleSessionStore(secrets),
        sessionStatus = AppleSessionStatus(FakePreferenceStore()),
        googleTokens = object : GoogleAccessTokens {
            override suspend fun accessToken(loginId: String) = "token"

            override suspend fun invalidate(loginId: String) = Unit
        },
        io = Dispatchers.Unconfined,
    )

    val factory = CoreConnectionFactory(core)

    /** A new one every time, like another screen after the app dropped the first. */
    suspend fun accounts(): AccountConnections {
        writeFakeCredentials(secrets, catalog.accounts)
        return StoredAccountConnections(secrets, factory)
    }

    suspend fun appStore(accountId: String = FakeAccountIds.APP_STORE): AppStoreConnection = accounts().appStore(accountId).value

    suspend fun play(): PlayConnection = accounts().play(FakeAccountIds.GOOGLE_PLAY).value

    suspend fun firebase(): FirebaseConnection = accounts().firebase(FakeAccountIds.FIREBASE).value
}

internal val <T> Outcome<T>.value: T get() = assertIs<Outcome.Success<T>>(this, "$this").value

internal val Outcome<*>.status: Int? get() = when (val error = errorOrNull()) {
    is AppError.Server -> error.status
    is AppError.NotFound -> 404
    else -> null
}
