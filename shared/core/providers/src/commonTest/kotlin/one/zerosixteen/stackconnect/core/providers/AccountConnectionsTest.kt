package one.zerosixteen.stackconnect.core.providers

import io.github.r1b2ns.stackcore.ServiceKind
import io.github.r1b2ns.stackcore.StackException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.AppleWebSessionReference
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.model.GooglePlayCommitOptions
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChange
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.providers.google.GoogleAccessTokens
import one.zerosixteen.stackconnect.core.rustcore.AppleSessionStore
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.writeObject
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Instant

class AccountConnectionsTest {
    private val connectivity = FakeConnectivity()
    private val secrets = FakeSecretStore()
    private val status = AppleSessionStatus(FakePreferenceStore())
    private val google = FakeGoogleTokens()
    private val key = AppleCredentials("issuer", "KEY1234567", "-----BEGIN PRIVATE KEY-----\nMIGH\n-----END PRIVATE KEY-----")
    private val session = AppleCredentials("", "", "", AppleWebSessionReference("dana@example.com", 7, "Team"))
    private val playKey =
        """{"type":"service_account","client_email":"sa@x.iam.gserviceaccount.com","private_key_id":"1","private_key":"k"}"""

    private fun TestScope.factory(connector: ScriptedConnector) = CoreConnectionFactory(
        CoreConnectionDependencies(
            connector,
            connectivity,
            AppleSessionStore(secrets),
            status,
            google,
            StandardTestDispatcher(testScheduler),
        ),
    )

    private fun connector(kind: ServiceKind = ServiceKind.APP_STORE_CONNECT) = ScriptedConnector(ScriptedProvider(kind))

    @Test
    fun anApiKeyConnectsOnceAndIsHandedOver() = runTest {
        val connector = connector()
        val connection = factory(connector).appStore(key)

        assertIs<Outcome.Success<Unit>>(connection.validate())
        val app = assertNotNull(connection.apps("account").getOrNull()).single()

        assertEquals("account" to "com.example.skylight", app.accountId to app.bundleId)
        assertEquals(listOf("APP_STORE_CONNECT issuer"), connector.connections)
        val credentials = assertNotNull(connector.credentials)
        assertEquals("issuer", credentials.secret("issuer", "issuerId"))
        assertEquals("KEY1234567", credentials.secret("issuer", "keyId"))
        assertNull(credentials.secret("issuer", "anything"))
    }

    @Test
    fun anIndividualKeyHasNoIssuer() = runTest {
        val connector = connector()
        factory(connector).appStore(key.copy(issuerId = "")).validate()
        assertEquals(listOf("APP_STORE_CONNECT KEY1234567"), connector.connections)
        assertNull(connector.credentials?.secret("", "issuerId"))
    }

    @Test
    fun changesAreRefusedOfflineAndReadsAreTried() = runTest {
        connectivity.isOnline.value = false
        val connector = connector()
        val connection = factory(connector).appStore(key)

        assertIs<AppError.Offline>(connection.validate().errorOrNull())
        assertIs<AppError.Offline>(connection.replyToReview("1", "Hi").errorOrNull())
        assertEquals(emptyList(), connector.connections)
        assertIs<Outcome.Success<*>>(connection.apps("a"))
    }

    @Test
    fun reviewsAreMappedWithTheirReply() = runTest {
        val connector = connector()
        val page = assertNotNull(factory(connector).appStore(key).customerReviews("app", rating = 5).getOrNull())
        assertEquals("next", page.nextPageToken)
        val review = page.items.single()
        assertEquals("Thanks" to Instant.parse("2026-01-02T10:04:05Z"), review.responseBody to review.responseDate)
        assertEquals("app", review.appId)
        assertEquals(listOf("reviews -createdDate [5] 50 null"), connector.provider.calls)
    }

    @Test
    fun aMissingCapabilityIsUnsupported() = runTest {
        val connection = factory(connector()).appStore(key)
        assertIs<AppError.Unsupported>(connection.feedback(BetaFeedbackKind.CRASH, "app", 10).errorOrNull())
    }

    @Test
    fun anExpiredSessionIsMarkedUntilACallWorks() = runTest {
        val connector = connector()
        val connection = factory(connector).appStore(session)
        connector.provider.failure = StackException.SessionExpired("expired")

        assertEquals(Reason.APPLE_SESSION_EXPIRED, assertIs<AppError.Refused>(connection.apps("a").errorOrNull()).reason)
        assertTrue(status.isExpired("DANA@example.com "))

        connector.provider.failure = StackException.Network("no")
        connection.apps("a")
        assertTrue(status.isExpired("dana@example.com"))

        connector.provider.failure = null
        connection.apps("a")
        assertEquals(emptySet(), status.currentlyExpired())
        assertEquals(listOf("session dana@example.com 7"), connector.connections)
    }

    @Test
    fun googlePlayMapsReleases() = runTest {
        val connector = connector(ServiceKind.GOOGLE_PLAY)
        val play = factory(connector).play(GooglePlayCredentials(playKey))

        val summary = assertNotNull(play.releaseSummaries("app", "beta").getOrNull()).single()
        assertEquals(GooglePlayReleaseLifecycleState.InReview, summary.lifecycleState)
        val track = play.applyReleaseChange("app", "beta", GooglePlayReleaseChange.Halt(listOf("10")), GooglePlayCommitOptions())
        assertEquals(
            GooglePlayReleaseStatus.IN_PROGRESS,
            track
                .getOrNull()
                ?.releases
                ?.single()
                ?.status,
        )
        assertEquals(listOf("GOOGLE_PLAY sa@x.iam.gserviceaccount.com"), connector.connections)
    }

    @Test
    fun aTrackWithoutReleasesIsEmptyNotAnError() = runTest {
        val connector = connector(ServiceKind.GOOGLE_PLAY)
        val play = factory(connector).play(GooglePlayCredentials(playKey))
        connector.provider.failure =
            StackException.Decode("tracks.releases.list response: EOF while parsing a value at line 1 column 0")
        assertEquals(emptyList(), play.releaseSummaries("app", "beta").getOrNull())
        connector.provider.failure = StackException.Decode("tracks.releases.list response: missing field")
        assertIs<AppError.InvalidResponse>(play.releaseSummaries("app", "beta").errorOrNull())
    }

    @Test
    fun theReasonOfAGoogleLoginReachesTheCaller() = runTest {
        val connector = connector(ServiceKind.GOOGLE_PLAY)
        val play = factory(connector).play(GooglePlayCredentials("", googleLoginId = "login"))
        assertIs<Outcome.Success<*>>(play.apps())

        google.failure = AppError.Refused(Reason.GOOGLE_SESSION_EXPIRED, "revoked")
        assertSame(google.failure, play.apps().errorOrNull())
        google.failure = AppError.Offline()
        assertIs<AppError.Network>(play.apps().errorOrNull())
        assertEquals(0, google.invalidated)

        google.failure = null
        connector.provider.failure = StackException.Auth("401")
        assertIs<AppError.Unauthorized>(play.apps().errorOrNull())
        assertEquals(1, google.invalidated)
    }

    @Test
    fun aRefusedTokenOfAGoogleLoginIsReplacedOnce() = runTest {
        val connector = connector(ServiceKind.GOOGLE_PLAY)
        val play = factory(connector).play(GooglePlayCredentials("", googleLoginId = "login"))
        connector.provider.failure = StackException.Auth("401")
        google.onInvalidated = { connector.provider.failure = null }
        assertIs<Outcome.Success<*>>(play.apps())
        assertEquals(1, google.invalidated)
    }

    @Test
    fun aDamagedKeyFileIsUnusable() = runTest {
        val connection = factory(connector(ServiceKind.GOOGLE_PLAY)).play(GooglePlayCredentials("{}"))
        assertTrue(assertIs<AppError.Unauthorized>(connection.validate().errorOrNull()).isUnusable)
    }

    @Test
    fun savedAccountsShareAConnectionUntilTheirKeyChanges() = runTest {
        val connections = StoredAccountConnections(secrets, factory(connector()))
        assertEquals(Reason.MISSING_CREDENTIALS, assertIs<AppError.Refused>(connections.appStore("a").errorOrNull()).reason)

        secrets.writeObject(SecretKeys.credentials("a"), key)
        val first = connections.appStore("a").getOrNull()
        assertSame(first, connections.appStore("a").getOrNull())
        secrets.writeObject(SecretKeys.credentials("a"), key.copy(privateKeyId = "OTHER12345"))
        assertNotSame(first, connections.appStore("a").getOrNull())
    }

    private class FakeGoogleTokens : GoogleAccessTokens {
        var failure: AppError? = null
        var invalidated = 0
        var onInvalidated: () -> Unit = {}

        override suspend fun accessToken(loginId: String): String = failure?.let { throw it } ?: "token"

        override suspend fun invalidate(loginId: String) {
            invalidated++
            onInvalidated()
        }
    }
}
