package one.zerosixteen.stackconnect.core.fakedata

import io.github.r1b2ns.stackcore.AccessTokenProvider
import io.github.r1b2ns.stackcore.CodeHostKind
import io.github.r1b2ns.stackcore.CodeHostProvider
import io.github.r1b2ns.stackcore.CredentialStore
import io.github.r1b2ns.stackcore.FirebaseProvider
import io.github.r1b2ns.stackcore.GooglePubSub
import io.github.r1b2ns.stackcore.Provider
import io.github.r1b2ns.stackcore.ServiceKind
import io.github.r1b2ns.stackcore.SessionStore
import io.github.r1b2ns.stackcore.StackException
import one.zerosixteen.stackconnect.core.fakedata.backend.AscProvider
import one.zerosixteen.stackconnect.core.fakedata.backend.AscState
import one.zerosixteen.stackconnect.core.fakedata.backend.CodeHostState
import one.zerosixteen.stackconnect.core.fakedata.backend.FakeCodeHostProvider
import one.zerosixteen.stackconnect.core.fakedata.backend.FakeFirebaseProvider
import one.zerosixteen.stackconnect.core.fakedata.backend.FakePubSub
import one.zerosixteen.stackconnect.core.fakedata.backend.FakeStore
import one.zerosixteen.stackconnect.core.fakedata.backend.FakeTokenAccess
import one.zerosixteen.stackconnect.core.fakedata.backend.FirebaseState
import one.zerosixteen.stackconnect.core.fakedata.backend.PlayProvider
import one.zerosixteen.stackconnect.core.fakedata.backend.PlayState
import one.zerosixteen.stackconnect.core.fakedata.backend.ascState
import one.zerosixteen.stackconnect.core.fakedata.backend.codeHostState
import one.zerosixteen.stackconnect.core.fakedata.backend.emptyAscState
import one.zerosixteen.stackconnect.core.fakedata.backend.firebaseState
import one.zerosixteen.stackconnect.core.fakedata.backend.playState
import one.zerosixteen.stackconnect.core.network.AppStoreRatingSummary
import one.zerosixteen.stackconnect.core.network.AppStoreRatings
import one.zerosixteen.stackconnect.core.network.StorefrontRating
import one.zerosixteen.stackconnect.core.providers.CoreConnector
import one.zerosixteen.stackconnect.core.providers.codehosts.core.toModel
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock

/**
 * The services of the demo, in memory: put it where the app has its `CoreConnector` and no request leaves the device.
 * An account is recognised by who signs in (issuer, Apple ID, service account), so a key typed in the demo opens an
 * empty team, and changes last until the app is closed.
 */
class FakeCoreConnector(private val catalog: FakeCatalog, private val mode: FakeDataMode, private val clock: Clock = Clock.System) :
    CoreConnector {
    private val teams = ConcurrentHashMap<String, FakeStore<AscState>>()
    private val developers = ConcurrentHashMap<String, FakeStore<PlayState>>()
    private val firebase = ConcurrentHashMap<String, FakeStore<FirebaseState>>()
    private val codeHosts = ConcurrentHashMap<CodeHostKind, FakeStore<CodeHostState>>()

    override fun connect(kind: ServiceKind, accountId: String, credentials: CredentialStore): Provider = when (kind) {
        ServiceKind.APP_STORE_CONNECT -> {
            val issuer = listOf("issuerId", "keyId").firstNotNullOfOrNull { credentials.secret(accountId, it)?.ifBlank { null } }
            AscProvider(team(issuer ?: accountId))
        }

        ServiceKind.GOOGLE_PLAY -> {
            PlayProvider(developer(credentials.secret(accountId, CLIENT_EMAIL) ?: accountId))
        }
    }

    override fun connectWithAccessToken(kind: ServiceKind, accountId: String, tokens: AccessTokenProvider): Provider = when (kind) {
        ServiceKind.APP_STORE_CONNECT -> throw StackException.Unsupported("App Store Connect has no access-token auth path.")
        ServiceKind.GOOGLE_PLAY -> PlayProvider(developer(accountId))
    }

    override fun connectWithAppleSession(appleId: String, teamId: ULong, sessions: SessionStore): Provider {
        val issuer = if (appleId == FAKE_APPLE_ID) PERSONAL_ISSUER_ID else appleId
        return AscProvider(team(issuer), hasReports = false)
    }

    override fun connectFirebase(accountId: String, credentials: CredentialStore): FirebaseProvider =
        firebase(credentials.secret(accountId, CLIENT_EMAIL) ?: accountId)

    override fun connectFirebaseWithAccessToken(accountId: String, tokens: AccessTokenProvider): FirebaseProvider = firebase(accountId)

    override fun connectPubSub(accountId: String, credentials: CredentialStore): GooglePubSub = FakePubSub()

    /** Any token opens the demo repositories of its host, so that adding an account has something to choose from. */
    override fun connectCodeHost(host: CodeHostKind, accountId: String, credentials: CredentialStore): CodeHostProvider {
        val store = codeHosts.getOrPut(host) {
            val content = catalog.codeHosts[host.toModel()] ?: CodeHostCatalog(host.toModel(), accountId, catalog.clock)
            FakeStore(codeHostState(content, catalog.clock), clock)
        }
        return FakeCodeHostProvider(store, FakeTokenAccess.of(credentials.secret(accountId, "token")))
    }

    private fun team(issuer: String) = teams.getOrPut(issuer) {
        FakeStore(catalog.teams[issuer]?.let(::ascState) ?: emptyAscState(catalog.clock), clock)
    }

    private fun developer(login: String) = developers.getOrPut(login) {
        val isDemo = login == PlayCatalog.CLIENT_EMAIL || login == FAKE_GOOGLE_LOGIN_ID
        FakeStore(if (isDemo) playState(catalog.play, mode.simulatesPlayQuota) else PlayState(mode.simulatesPlayQuota), clock)
    }

    private fun firebase(login: String): FirebaseProvider {
        val account = firebase.getOrPut(login) {
            val isDemo = login == FirebaseCatalog.CLIENT_EMAIL || login == FAKE_GOOGLE_LOGIN_ID
            val denies = mode.deniesFirebaseAnalytics
            FakeStore(if (isDemo) firebaseState(catalog.clock, denies) else FirebaseState(catalog.clock, emptyList(), denies), clock)
        }
        return FakeFirebaseProvider(account, login)
    }

    private companion object {
        const val CLIENT_EMAIL = "clientEmail"
    }
}

/** The ratings of the demo apps, instead of asking the App Store of every country. */
class FakeAppStoreRatings(private val catalog: FakeCatalog) : AppStoreRatings {
    override suspend fun summary(bundleId: String): AppStoreRatingSummary {
        val app = catalog.teams.values.firstNotNullOfOrNull { team -> team.team.apps.firstOrNull { it.bundleId == bundleId } }
        val ratings = app?.storefrontRatings.orEmpty().map { (country, rating) -> StorefrontRating(country, rating.first, rating.second) }
        return AppStoreRatingSummary(ratings.sortedBy { it.country }, isComplete = true)
    }
}
