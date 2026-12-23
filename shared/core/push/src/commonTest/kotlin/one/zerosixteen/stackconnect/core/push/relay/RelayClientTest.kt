package one.zerosixteen.stackconnect.core.push.relay

import app.cash.turbine.test
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import one.zerosixteen.stackconnect.core.model.CIPushScope
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RelayClientTest {
    @Test
    fun `the nonce is the one of the README`() {
        // SHA-256 of "stackconnect-integrity-v1\nPOST\n/v1/devices\nproduction\nc\nkey\ntoken", base64url without padding.
        val nonce = DeviceProof.nonce("/v1/devices", RelayEnvironment.PRODUCTION, "c", "key", "token")
        assertTrue(Regex("[A-Za-z0-9_-]{43}").matches(nonce))
        assertEquals(README_NONCE, nonce)
    }

    @Test
    fun `without an address nothing is called`() = runTest {
        val fixture = RelayFixture()
        val parts = RelayParts(null, fixture.store, RelayEnvironment.SANDBOX, fixture.keys, { it }, fixture.clock)
        val client = RelayClient(parts)

        assertFalse(client.isConfigured)
        val _ = assertFailsWith<RelayError.NotConfigured> { client.ensureRegistered() }
        val _ = assertFailsWith<RelayError.NotConfigured> { client.hooks() }
    }

    @Test
    fun `a debug build registers without a proof`() = runTest {
        val fixture = RelayFixture()

        val identity = fixture.client.ensureRegistered("fcm-1")

        assertEquals(listOf("POST /v1/devices"), fixture.server.paths)
        val body = fixture.server.json(0)
        assertEquals("android", body.getValue("platform").jsonPrimitive.content)
        assertEquals("sandbox", body.getValue("environment").jsonPrimitive.content)
        assertEquals("fcm-1", body.getValue("alertToken").jsonPrimitive.content)
        assertEquals("owner-1", identity.ownerId)
        assertNull(identity.keyAlias)
        assertEquals(identity, fixture.client.identity())
        assertEquals("fcm-1", fixture.store.lastToken())
    }

    @Test
    fun `a release build proves itself, and signs every change once`() = runTest {
        val fixture = RelayFixture(RelayEnvironment.PRODUCTION)
        fixture.server.route = { RelayResponse(200, """{"categories":{"star":true}}""") }

        val identity = fixture.client.ensureRegistered("fcm-1")
        assertNotNull(identity.keyAlias)
        val changed = fixture.client.updateAlertPreferences(mapOf(PushAlertCategory.STAR to true))
        val _ = fixture.client.updateAlertPreferences(mapOf(PushAlertCategory.STAR to true))

        assertEquals(true, changed[PushAlertCategory.STAR])
        // The server refuses a wrong nonce, a wrong signature and one used twice.
        val expected = listOf("POST /v1/attest/challenge", "POST /v1/devices", "PUT /v1/alert-prefs", "PUT /v1/alert-prefs")
        assertEquals(expected, fixture.server.paths)
    }

    @Test
    fun `reading is not signed`() = runTest {
        val fixture = RelayFixture(RelayEnvironment.PRODUCTION)
        fixture.server.route = { RelayResponse(200, "[]") }
        val _ = fixture.client.ensureRegistered()

        val _ = fixture.client.hooks()

        assertFalse(
            DeviceProof.ASSERTION_HEADER in fixture.server.requests
                .last()
                .headers,
        )
        assertEquals(
            "Bearer secret-1",
            fixture.server.requests
                .last()
                .headers["Authorization"],
        )
    }

    @Test
    fun `a key that is gone is replaced`() = runTest {
        val fixture = RelayFixture(RelayEnvironment.PRODUCTION)
        fixture.server.route = { RelayResponse(200, """{"categories":{}}""") }
        val before = fixture.client.ensureRegistered()
        fixture.keys.pairs.clear()

        val _ = fixture.client.updateAlertPreferences(mapOf(PushAlertCategory.RELEASE to false))

        val after = assertNotNull(fixture.client.identity())
        assertEquals(before.deviceSecret, after.deviceSecret)
        assertTrue(before.keyAlias != after.keyAlias)
        assertEquals("PUT /v1/alert-prefs", fixture.server.paths.last())
        assertTrue("POST /v1/devices/me/attest" in fixture.server.paths)
    }

    @Test
    fun `an old challenge is asked for again`() = runTest {
        val fixture = RelayFixture(RelayEnvironment.PRODUCTION)
        fixture.server.next += RelayResponse(200, """{"challenge":"old"}""")
        fixture.server.next += RelayResponse(401, """{"error":"attest_challenge"}""")

        val _ = fixture.client.ensureRegistered()

        val twice = listOf("POST /v1/attest/challenge", "POST /v1/devices")
        assertEquals(twice + twice, fixture.server.paths)
        assertEquals(1, fixture.keys.pairs.size)
    }

    @Test
    fun `without Play Integrity a release build does not register`() = runTest {
        val fixture = RelayFixture(RelayEnvironment.PRODUCTION)
        var calls = 0
        fixture.integrity = {
            calls++
            throw IntegrityUnavailable(isTransient = calls < 2)
        }

        val _ = assertFailsWith<RelayError.AttestationFailed> { fixture.client.ensureRegistered() }

        assertEquals(2, calls)
        assertNull(fixture.client.identity())
        assertTrue(fixture.keys.pairs.isEmpty())
    }

    @Test
    fun `Google not answering the push service can be tried again`() = runTest {
        val fixture = RelayFixture(RelayEnvironment.PRODUCTION)
        fixture.server.next += RelayResponse(200, """{"challenge":"c"}""")
        fixture.server.next += RelayResponse(503, """{"error":"integrity_unavailable"}""")

        val error = assertFailsWith<RelayError.AttestationFailed> { fixture.client.ensureRegistered() }

        assertTrue(error.isRetryable)
    }

    @Test
    fun `two registrations at once make one device`() = runTest {
        val fixture = RelayFixture()

        val identities = List(5) { async { fixture.client.ensureRegistered() } }.awaitAll()

        assertEquals(1, identities.toSet().size)
        assertEquals(1, fixture.server.devices.size)
    }

    @Test
    fun `a device the push service forgot registers again and goes on`() = runTest {
        val fixture = RelayFixture()
        fixture.server.route = { RelayResponse(200, "[]") }
        val _ = fixture.client.ensureRegistered("fcm-1")
        fixture.server.devices.clear()

        fixture.client.events.test {
            assertEquals(emptyList(), fixture.client.hooks())
            assertEquals(RelayEvent.REGISTERED, awaitItem())
            assertEquals(RelayEvent.HOOKS_LOST, awaitItem())
        }

        assertTrue(fixture.store.areHooksLost())
        assertEquals(
            "fcm-1",
            fixture.server
                .json(2)
                .getValue("alertToken")
                .jsonPrimitive.content,
        )
    }

    @Test
    fun `a device that was removed is not registered again`() = runTest {
        val fixture = RelayFixture()
        val _ = fixture.client.ensureRegistered()

        fixture.client.deleteDevice()

        assertNull(fixture.client.identity())
        val _ = assertFailsWith<RelayError.NotRegistered> { fixture.client.hooks() }
        assertEquals("DELETE /v1/devices/me", fixture.server.paths.last())
    }

    @Test
    fun `the token is sent when it changed, and cleared with a null`() = runTest {
        val fixture = RelayFixture()
        val _ = fixture.client.ensureRegistered("fcm-1")

        fixture.client.updateAlertToken("fcm-1")
        assertEquals(1, fixture.server.requests.size)
        fixture.client.updateAlertToken("fcm-2")
        assertEquals(
            "fcm-2",
            fixture.server
                .json(1)
                .getValue("alertToken")
                .jsonPrimitive.content,
        )
        fixture.client.updateAlertToken(null)

        assertEquals(JsonNull, fixture.server.json(2)["alertToken"])
        assertNull(fixture.store.lastToken())
    }

    @Test
    fun `a push service without the token gets it with the next update`() = runTest {
        val fixture = RelayFixture()
        val _ = fixture.client.ensureRegistered("fcm-1")
        fixture.server.route = {
            RelayResponse(200, """{"ownerId":"owner-1","deviceId":"d","environment":"sandbox","canPush":false,"hasAlertToken":false}""")
        }

        val status = fixture.client.status()

        assertFalse(status.canPush)
        assertNull(fixture.store.lastToken())
    }

    @Test
    fun `a purchase can move the device to another owner`() = runTest {
        val fixture = RelayFixture()
        val _ = fixture.client.ensureRegistered()
        fixture.server.route = {
            RelayResponse(
                200,
                """{"ownerId":"owner-9","canPush":true,"acknowledged":true,"entitlement":{"status":"active","store":"googlePlay"}}""",
            )
        }

        fixture.client.events.test {
            val report = fixture.client.reportPurchases(List(12) { RelayPurchase("product", "purchase-$it") })
            assertTrue(report.canPush)
            assertEquals(RelayEvent.HOOKS_LOST, awaitItem())
        }

        val body = fixture.server.json(1)
        assertEquals("googlePlay", body.getValue("store").jsonPrimitive.content)
        assertEquals(10, body.getValue("purchases").jsonArray.size)
        val first = body
            .getValue("purchases")
            .jsonArray
            .first()
            .jsonObject
        assertEquals(setOf("productId", "purchaseToken"), first.keys)
        assertEquals("owner-9", fixture.client.identity()?.ownerId)
    }

    @Test
    fun `a hook says whether it is new`() = runTest {
        val fixture = RelayFixture()
        val _ = fixture.client.ensureRegistered()
        val answer = """{"hookId":"00000000-0000-4000-8000-000000000001","url":"https://relay.invalid/h","secret":"s"}"""
        fixture.server.next += RelayResponse(201, answer)
        fixture.server.next += RelayResponse(200, answer)
        val request = RelayHookRequest("github", "a", "github:octo-org/demo", "octo-org/demo", CIPushScope.MINE, listOf("octo"))

        assertTrue(fixture.client.createHook(request).isNew)
        assertFalse(fixture.client.createHook(request).isNew)

        val body = fixture.server.json(1)
        assertEquals("mine", body.getValue("scope").jsonPrimitive.content)
        // What the host does not need is left out.
        assertFalse("actorIds" in body)
    }

    @Test
    fun `a job that did not start has no start`() = runTest {
        val fixture = RelayFixture()
        val _ = fixture.client.ensureRegistered()

        fixture.client.reportRunJobs(RelayRunJobs("a|github:octo-org/demo|1", 1, listOf(RelayRunJobs.Job("1", "build", "queued"))))

        val job = fixture.server
            .json(1)
            .getValue("jobs")
            .jsonArray
            .single()
            .jsonObject
        assertEquals("queued", job.getValue("state").jsonPrimitive.content)
        assertEquals("POST /v1/run-jobs", fixture.server.paths.last())
    }

    @Test
    fun `an id cannot change the path`() = runTest {
        val fixture = RelayFixture()
        val _ = fixture.client.ensureRegistered()

        for (id in listOf("", "../devices/me", "a/b", "a?b")) {
            val _ = assertFailsWith<RelayError.NotFound> { fixture.client.deleteHook(id) }
        }
        assertEquals(1, fixture.server.requests.size)
    }

    @Test
    fun `failures say whether another try can help`() = runTest {
        val fixture = RelayFixture()
        val _ = fixture.client.ensureRegistered()
        fixture.server.next += RelayResponse(500, "")
        assertTrue(assertFailsWith<RelayError.Server> { fixture.client.hooks() }.isRetryable)
        fixture.server.next += RelayResponse(429, "")
        assertTrue(assertFailsWith<RelayError.RateLimited> { fixture.client.hooks() }.isRetryable)
        fixture.server.next += RelayResponse(409, "")
        assertFalse(assertFailsWith<RelayError.Rejected> { fixture.client.hooks() }.isRetryable)
        fixture.server.next += RelayResponse(501, """{"error":"android_disabled"}""")
        val _ = assertFailsWith<RelayError.NotSupported> { fixture.client.hooks() }
        fixture.server.next += RelayResponse(200, "not json")
        val _ = assertFailsWith<RelayError.InvalidResponse> { fixture.client.hooks() }
        fixture.server.isOffline = true
        assertTrue(assertFailsWith<RelayError.Offline> { fixture.client.hooks() }.isRetryable)
    }

    @Test
    fun `secrets do not show in a text`() {
        val texts = listOf(
            RelayIdentity("owner", "device", "hidden", RelayEnvironment.SANDBOX).toString(),
            RelayHook("hook", "https://relay.invalid/hidden", "hidden").toString(),
            RelayPurchase("product", "hidden").toString(),
            RelayPlayHook("hook", "https://relay.invalid/?token=hidden").toString(),
            RelayRequest("GET", "/v1/hooks/hidden", mapOf("Authorization" to "hidden"), null).toString(),
        )
        assertTrue(texts.none { "hidden" in it || "relay.invalid" in it }, texts.toString())
    }

    private companion object {
        const val README_NONCE = "MJH76JA64rHnf8bC8UDx98hrNEMTN9QmQCNDapR1Zf8"
    }
}
