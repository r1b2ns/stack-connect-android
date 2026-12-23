package one.zerosixteen.stackconnect.core.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.networkaudit.AuditAppIdentity
import one.zerosixteen.stackconnect.core.networkaudit.AuditBodyContent
import one.zerosixteen.stackconnect.core.networkaudit.AuditEvent
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventSummary
import one.zerosixteen.stackconnect.core.networkaudit.AuditRecorder
import one.zerosixteen.stackconnect.core.networkaudit.AuditRelayMasker
import one.zerosixteen.stackconnect.core.networkaudit.AuditSecretVault
import one.zerosixteen.stackconnect.core.networkaudit.AuditSettings
import one.zerosixteen.stackconnect.core.networkaudit.AuditStorageStats
import one.zerosixteen.stackconnect.core.networkaudit.AuditStore
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import one.zerosixteen.stackconnect.core.testing.FixedClock
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

private class MemoryAuditStore : AuditStore {
    val events = CopyOnWriteArrayList<AuditEvent>()
    override val revision = MutableStateFlow(0L)

    override suspend fun append(event: AuditEvent) {
        events += event
    }

    override suspend fun summaries(since: Instant): List<AuditEventSummary> = events.map { it.summary }

    override suspend fun event(summary: AuditEventSummary) = events.find { it.id == summary.id }

    override suspend fun count(before: Instant) = 0

    override suspend fun purge(before: Instant) = 0

    override suspend fun deleteAll() = events.clear()

    override suspend fun stats() = AuditStorageStats(events.size)
}

class NetworkTest {
    private val store = MemoryAuditStore()
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val recorder = AuditRecorder(
        store = store,
        settings = AuditSettings(FakePreferenceStore(), scope),
        vault = AuditSecretVault(FakeSecretStore()),
        accounts = { null },
        identity = AuditAppIdentity(),
        relay = AuditRelayMasker(null),
        clock = FixedClock(),
        scope = scope,
        texts = { (it as? UiText.Plain)?.value ?: "text" },
    )

    private fun factory(
        audit: AuditRecorder? = recorder,
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ) = HttpClientFactory({ audit }, MockEngine(handler))

    @Test
    fun aRequestIsRecordedOnceAndStaysReadable() = runTest {
        val client = factory { respond("""{"token":"abc","ok":true}""", headers = headersOf("Content-Type", "application/json")) }.create()
        val response = client.post("https://api.example.com/v1/devices") {
            header("Authorization", "Bearer secret-value")
            setBody("hello")
            auditTag(AuditTag(UiText.Plain("Settings"), accountName = "Trailhead"))
        }
        assertEquals("""{"token":"abc","ok":true}""", response.bodyAsText())

        val event = store.events.single()
        assertEquals("POST", event.method)
        assertEquals("Settings", event.origin)
        assertEquals("Trailhead", event.accountName)
        assertEquals("hello", event.requestBody.text)
        assertEquals(200, event.statusCode)
        assertTrue("[MASKED]" in event.responseBody.text.orEmpty())
        assertFalse(event.requestHeaders.any { "secret-value" in it.value })
    }

    @Test
    fun redirectsAreNotFollowed() = runTest {
        var calls = 0
        val client = factory {
            calls++
            respond("", HttpStatusCode.Found, headersOf("Location", "https://other.example.com"))
        }.create()
        assertEquals(302, client.get("https://api.example.com") { header("Authorization", "x") }.status.value)
        assertEquals(1, calls)
    }

    @Test
    fun aPictureIsRecordedWithoutItsContent() = runTest {
        val picture = byteArrayOf(-119, 80, 78, 71)
        val client = factory { request ->
            if (request.url.host == "icons.example.com") {
                respond(picture, headers = headersOf("Content-Type" to listOf("image/png"), "Content-Length" to listOf("4")))
            } else {
                respond("", HttpStatusCode.Found, headersOf("Location", "https://icons.example.com/1.png?token=hidden"))
            }
        }.createForImages()

        assertContentEquals(picture, client.get("https://avatars.example.com/u/1").bodyAsBytes())

        val event = store.events.single { it.host == "icons.example.com" }
        assertEquals("/1.png?token=[MASKED]", event.path)
        assertEquals(AuditBodyContent.NOT_RECORDED, event.responseBody.content)
        assertEquals(4, event.bytesReceived)
        assertEquals("text", event.origin)
    }

    @Test
    fun aFailureIsRecordedAndBecomesANetworkError() = runTest {
        val client = factory { throw IOException("https://api.example.com broke") }.create()
        assertIs<AppError.Network>(httpOutcomeOf { client.get("https://api.example.com") }.errorOrNull())
        assertEquals("IOException", store.events.single().errorDescription)
    }

    @Test
    fun nothingIsRecordedWhileTheAuditIsOff() = runTest {
        factory(audit = null) { respond("") }.create().get("https://api.example.com")
        assertTrue(store.events.isEmpty())
    }

    private fun lookup(average: Double?, count: Int?) =
        if (average == null) """{"results":[]}""" else """{"results":[{"averageUserRating":$average,"userRatingCount":$count}]}"""

    @Test
    fun ratingsAreWeightedByStorefront() = runTest {
        val client = factory { request ->
            assertEquals("com.example.ios", request.url.parameters["bundleId"])
            respond(
                when (request.url.parameters["country"]) {
                    "us" -> lookup(4.0, 300)
                    "br" -> lookup(5.0, 100)
                    "de" -> lookup(null, null)
                    else -> lookup(0.0, 0)
                },
            )
        }.create()
        val summary = LookupAppStoreRatings(client, listOf("us", "br", "de", "jp")).summary("com.example.ios")
        assertTrue(summary.isComplete)
        assertEquals(listOf("br", "us"), summary.storefronts.map { it.country })
        assertEquals(400, summary.ratingCount)
        assertEquals(4.25, summary.averageRating)
    }

    @Test
    fun aStorefrontThatFailsMakesTheSummaryIncomplete() = runTest {
        val client = factory { request ->
            when (request.url.parameters["country"]) {
                "us" -> respond(lookup(4.0, 10))
                "br" -> throw IOException()
                else -> respond("not json")
            }
        }.create()
        val summary = LookupAppStoreRatings(client, listOf("us", "br", "jp")).summary("com.example.ios")
        assertFalse(summary.isComplete)
        assertEquals(10, summary.ratingCount)
    }

    @Test
    fun noRatingsHaveNoAverage() = runTest {
        val client = factory { respond(lookup(null, null)) }.create()
        assertNull(LookupAppStoreRatings(client, listOf("us")).summary("com.example.ios").averageRating)
        assertEquals(LookupAppStoreRatings.appStoreStorefronts.size, LookupAppStoreRatings.appStoreStorefronts.toSet().size)
    }
}
