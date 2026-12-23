package one.zerosixteen.stackconnect.core.networkaudit

import io.github.r1b2ns.stackcore.NetworkAuditBodyState
import io.github.r1b2ns.stackcore.NetworkAuditCredentialKind
import io.github.r1b2ns.stackcore.NetworkAuditEntry
import io.github.r1b2ns.stackcore.NetworkAuditHeader
import io.github.r1b2ns.stackcore.NetworkAuditProvider
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import one.zerosixteen.stackconnect.core.testing.FixedClock
import one.zerosixteen.stackconnect.core.testing.testDispatchers
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.GZIPOutputStream
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class AuditRecorderTest {
    private val directory = Files.createTempDirectory("audit").toFile()
    private val clock = FixedClock()
    private val secrets = FakeSecretStore()
    private val vault = AuditSecretVault(secrets)

    @AfterTest
    fun clean() {
        directory.deleteRecursively()
    }

    private fun TestScope.store() = FileAuditStore({ directory }, testDispatchers().io)

    private fun TestScope.recorder(store: AuditStore, settings: AuditSettings = AuditSettings(FakePreferenceStore(), backgroundScope)) =
        AuditRecorder(
            store = store,
            settings = settings,
            vault = vault,
            accounts = { id -> if (id == "issuer") "Trailhead" else null },
            identity = AuditAppIdentity(listOf("com.example.app"), listOf("example-project"), listOf("123.apps.googleusercontent.com")),
            relay = AuditRelayMasker("https://relay.example.com/v1"),
            clock = clock,
            scope = this,
            texts = { text -> if (text is UiText.Plain) text.value else "text" },
        )

    private fun exchange(
        url: String = "https://api.appstoreconnect.apple.com/v1/apps?limit=1",
        requestHeaders: List<Pair<String, String>> = listOf("Accept" to "json", "Authorization" to "Bearer secret-value"),
        requestBody: String? = null,
        responseBody: ByteArray? = "{}".encodeToByteArray(),
        responseHeaders: List<Pair<String, String>> = listOf("Content-Type" to "application/json"),
        status: Int? = 200,
    ) = AuditExchange(
        source = AuditSource.APP,
        startedAt = clock.now(),
        durationMillis = 120,
        method = "get",
        url = url,
        requestHeaders = requestHeaders,
        requestBody = requestBody?.encodeToByteArray(),
        statusCode = status,
        responseHeaders = responseHeaders,
        responseBody = responseBody,
    )

    private suspend fun AuditStore.only(): AuditEvent = assertNotNull(event(summaries(Instant.DISTANT_PAST).single()))

    private fun everythingOnDisk() = directory.walk().filter { it.isFile }.joinToString("\n") { it.readText() }

    @Test
    fun aSecretHeaderIsOnlyKeptSealed() = runTest {
        val store = store()
        recorder(store).save(exchange())

        val event = store.only()
        assertEquals("Bearer [MASKED]", event.requestHeaders[1].value)
        assertFalse("secret-value" in everythingOnDisk())
        assertEquals(mapOf(AuditRecorder.secretKey(true, 1) to "Bearer secret-value"), vault.open(assertNotNull(event.sealedSecrets)))
        assertEquals(AuditCategory.APPLE, event.category)
        assertEquals("GET", event.method)
        assertEquals("/v1/apps?limit=1", event.path)
    }

    @Test
    fun aLockedStoreNeverGetsASecondKey() = runTest {
        val store = store()
        val recorder = recorder(store)
        recorder.save(exchange())
        val sealed = assertNotNull(store.only().sealedSecrets)

        secrets.unreadable = SecretRead.Reason.LOCKED
        assertNull(vault.seal(mapOf("a" to "b")))
        secrets.unreadable = null

        assertNotNull(vault.open(sealed))
        recorder.deleteAll()
        assertNull(vault.open(sealed))
        assertEquals(0, store.stats().eventCount)
    }

    @Test
    fun theRelayIsNotRecorded() = runTest {
        val store = store()
        val recorder = recorder(store)
        listOf("https://relay.example.com/v1/hooks/123", "https://RELAY.example.com:443/v1/devices").forEach { url ->
            recorder.save(exchange(url = url, requestBody = """{"deviceSecret":"hidden"}"""))
        }

        assertEquals(0, store.stats().eventCount)
        assertEquals("", everythingOnDisk())
    }

    @Test
    fun aKeyThatIsLostIsMadeAgain() = runTest {
        val damaged = object : SecretStore by secrets {
            override suspend fun read(key: String) = SecretRead.Unreadable(SecretRead.Reason.LOST)
        }

        val sealed = assertNotNull(AuditSecretVault(damaged).seal(mapOf("a" to "b")))

        assertEquals(mapOf("a" to "b"), vault.open(sealed))
    }

    @Test
    fun theRelayAddressIsHiddenInOtherRequestsToo() = runTest {
        val store = store()
        recorder(store).save(exchange(requestBody = """{"hook":"https:\/\/relay.example.com\/v1\/hooks\/1"}"""))
        assertFalse("relay.example.com" in everythingOnDisk())
        assertTrue(
            AuditRelayMasker.PLACEHOLDER in store
                .only()
                .requestBody.text
                .orEmpty(),
        )
    }

    @Test
    fun valuesOfTheAppAreHiddenButNotInTheTrafficOfTheUser() = runTest {
        val store = store()
        val recorder = recorder(store)
        recorder.save(exchange(url = "https://example.org/com.example.app"))
        val own = store.only()
        assertEquals("/[APP]", own.path)
        assertTrue(own.hidesAppData)
        recorder.deleteAll()

        recorder.save(exchange(url = "https://api.appstoreconnect.apple.com/com.example.app/123.apps.googleusercontent.com"))
        assertEquals("/com.example.app/[APP]", store.only().path)
    }

    @Test
    fun telemetrySecretsAreNeverKept() = runTest {
        val store = store()
        recorder(store).save(exchange(url = "https://firebaseinstallations.googleapis.com/v1/projects"))
        val event = store.only()
        assertNull(event.sealedSecrets)
        assertEquals("Bearer ••••••••", event.requestHeaders[1].maskedPreview)
        assertEquals(AuditTokenInclusion.AppTelemetry, AuditTokenInclusion.of(event, clock.now()))
    }

    @Test
    fun compressedBodiesAreStoredReadable() = runTest {
        val store = store()
        val zipped = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write("""{"token":"x"}""".encodeToByteArray()) } }
        recorder(store).save(exchange(responseBody = zipped.toByteArray(), responseHeaders = listOf("Content-Encoding" to "gzip")))
        val body = store.only().responseBody
        assertEquals("gzip", body.encoding)
        assertEquals(AuditBodyFormat.JSON, body.format)
        assertTrue("[MASKED]" in body.text.orEmpty())
    }

    @Test
    fun protobufBecomesATree() = runTest {
        val store = store()
        val message = byteArrayOf(0x08, 0x96.toByte(), 0x01, 0x12, 0x07) + "testing".encodeToByteArray()
        recorder(store).save(exchange(responseBody = message, responseHeaders = listOf("Content-Type" to "application/x-protobuf")))
        assertEquals("1: 150\n2: \"testing\"", store.only().responseBody.text)
    }

    @Test
    fun longBodiesAreCut() = runTest {
        val store = store()
        recorder(store).save(exchange(responseBody = ByteArray(300 * 1024) { 'a'.code.toByte() }, responseHeaders = emptyList()))
        val body = store.only().responseBody
        assertTrue(body.isTruncated)
        assertEquals(256 * 1024, body.text?.length)
        assertEquals(300L * 1024, body.byteCount)
    }

    @Test
    fun bodiesAreLeftOutWhenTheUserSaysSo() = runTest {
        val store = store()
        val settings = AuditSettings(FakePreferenceStore(), backgroundScope)
        settings.setRecordsFullBodies(false)
        recorder(store, settings).save(exchange())
        assertEquals(AuditBodyContent.NOT_RECORDED, store.only().responseBody.content)
    }

    @Test
    fun googleTokensLearnTheirExpiryFromTheAnswerThatIssuedThem() = runTest {
        val store = store()
        val recorder = recorder(store)
        val token = "ya29.abcdefghijklmnop"
        recorder.save(
            exchange(
                url = "https://oauth2.googleapis.com/token",
                requestHeaders = emptyList(),
                responseBody = """{"access_token":"$token","expires_in":3600}""".encodeToByteArray(),
            ),
        )
        clock.advanceBy(1.minutes)
        recorder.save(
            exchange(url = "https://androidpublisher.googleapis.com/v3", requestHeaders = listOf("Authorization" to "Bearer $token")),
        )
        val event = assertNotNull(store.event(store.summaries(Instant.DISTANT_PAST).first()))
        assertIs<AuditTokenInclusion.Available>(AuditTokenInclusion.of(event, clock.now()))
        assertFalse(token in everythingOnDisk())
    }

    @Test
    fun oldEventsAreDeleted() = runTest {
        val store = store()
        val recorder = recorder(store)
        recorder.save(exchange())
        clock.advanceBy(14.days)
        recorder.save(exchange())
        assertEquals(0, recorder.purgeExpired())
        clock.advanceBy(2.days)
        assertEquals(1, store.count(before = clock.now() - 15.days))
        assertEquals(1, recorder.purgeExpired())
        assertEquals(1, store.summaries(Instant.DISTANT_PAST).size)
    }

    @Test
    fun partOfADayCanExpire() = runTest {
        val store = store()
        val recorder = recorder(store)
        recorder.save(exchange())
        clock.advanceBy(5.minutes)
        recorder.save(exchange())
        assertEquals(1, store.purge(before = clock.now()))
        assertEquals(clock.now(), store.stats().oldestDate)
    }

    @Test
    fun coreEntriesKeepTheirAccountAndCredential() = runTest {
        val store = store()
        val entry = NetworkAuditEntry(
            id = "1",
            startedAtMs = clock.now().toEpochMilliseconds(),
            durationMs = 5uL,
            attempt = 2u,
            operation = "apple_id.submit_code",
            parentOperation = null,
            provider = NetworkAuditProvider.APPLE_WEB_SESSION,
            accountId = "issuer",
            credentialKind = NetworkAuditCredentialKind.APPLE_SESSION_COOKIE,
            tokenExpiresAtMs = null,
            method = "POST",
            url = "https://idmsa.apple.com/appleauth/auth/verify",
            httpVersion = "HTTP/2.0",
            requestHeaders = listOf(NetworkAuditHeader("Cookie", "myacinfo=abc")),
            requestBody = """{"securityCode":{"code":"123456"}}""",
            requestBodyState = NetworkAuditBodyState.CAPTURED,
            requestSizeBytes = 34uL,
            responseStatus = 204u,
            responseHeaders = emptyList(),
            responseBody = null,
            responseBodyState = NetworkAuditBodyState.EMPTY,
            responseSizeBytes = 0uL,
            error = null,
        )
        recorder(store).save(entry.toExchange(), entry.toAnnotations())
        val event = store.only()
        assertEquals("Trailhead", event.accountName)
        assertEquals("HTTP/2", event.connection)
        assertEquals(2, event.attempt)
        assertEquals(AuditCredentialKind.APPLE_SESSION_COOKIE, event.credential?.kind)
        assertEquals(AuditTokenInclusion.NotApplicable, AuditTokenInclusion.of(event, clock.now()))
        assertFalse("123456" in everythingOnDisk())
    }

    @Test
    fun localEventsSayWhatHappenedOnTheDevice() = runTest {
        val store = store()
        recorder(store).recordExport(AuditExport("cURL", "GET x", wasCopied = true, includesRealToken = false, byteCount = 10))
        val event = store.only()
        assertEquals(AuditCategory.LOCAL, event.category)
        assertTrue(event.isSuccess)
        assertEquals("AuthKey_••••.p8", AuditRecorder.maskedFileName("AuthKey_ABC.p8"))
        assertEquals("••••.json", AuditRecorder.maskedFileName("project.json"))
    }
}
