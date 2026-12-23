package one.zerosixteen.stackconnect.android.inspector

import io.github.r1b2ns.stackaudit.Header
import io.github.r1b2ns.stackaudit.HttpExchange
import one.zerosixteen.stackconnect.core.networkaudit.AuditAppIdentity
import one.zerosixteen.stackconnect.core.networkaudit.AuditRelayMasker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What StackAudit is given, before it masks anything itself. */
class InspectorCleanerTest {
    private val cleaner = InspectorCleaner(MadeUpSecrets.RELAY_URL, AuditRelayMasker(MadeUpSecrets.RELAY_URL), AuditAppIdentity())

    private fun exchange(
        url: String = "https://api.example.com/v1/apps",
        body: ByteArray? = null,
        type: String? = "application/json",
        error: String? = null,
    ) = HttpExchange(
        source = "test",
        method = "POST",
        url = url,
        requestHeaders = MadeUpSecrets.headers.map { (name, value) -> Header(name, value) },
        requestBody = body,
        requestContentType = type,
        status = 200,
        responseHeaders = listOf(Header("Set-Cookie", "session=${MadeUpSecrets.COOKIE}; Path=/")),
        responseBody = body,
        responseContentType = type,
        startedAt = 0,
        durationMs = 1,
        error = error,
    )

    private fun HttpExchange.everything() = listOfNotNull(
        url,
        requestHeaders.joinToString { it.value },
        responseHeaders.joinToString { it.value },
        requestBody?.decodeToString(),
        responseBody?.decodeToString(),
        error,
    ).joinToString("\n")

    private fun cleaned(exchange: HttpExchange) = assertNotNull(cleaner.clean(exchange, MAX))

    @Test
    fun noSecretIsHandedOver() {
        listOf(
            exchange(body = MadeUpSecrets.json.encodeToByteArray()),
            exchange(body = MadeUpSecrets.json.encodeToByteArray(), type = null),
            exchange(body = MadeUpSecrets.FORM.encodeToByteArray(), type = "application/x-www-form-urlencoded"),
            exchange(url = "https://user:${MadeUpSecrets.PASSWORD}@api.example.com/v1?access_token=${MadeUpSecrets.QUERY_TOKEN}&page=2"),
            exchange(error = "no answer from https://api.example.com/?key=${MadeUpSecrets.API_KEY} with ${MadeUpSecrets.GOOGLE_TOKEN}"),
        ).forEach { assertEquals(emptyList(), MadeUpSecrets.foundIn(cleaned(it).everything())) }
    }

    @Test
    fun theRestStaysReadable() {
        val json = cleaned(exchange(body = MadeUpSecrets.json.encodeToByteArray()))
        assertTrue("stays readable" in assertNotNull(json.responseBody).decodeToString())
        assertEquals("Bearer [MASKED]", json.requestHeaders.first { it.name == "Authorization" }.value)
        assertTrue("page=2" in cleaned(exchange(url = "https://api.example.com/v1?token=x&page=2")).url)
    }

    @Test
    fun thePushServiceIsNotRecordedAndItsAddressIsHiddenElsewhere() {
        assertNull(cleaner.clean(exchange(url = "${MadeUpSecrets.RELAY_URL}/v1/devices"), MAX))
        assertNull(cleaner.clean(exchange(url = "https://RELAY.example.com/v1/devices"), MAX))
        val encoded = "https%3A%2F%2F${MadeUpSecrets.RELAY_HOST}%2Fv1%2Fhooks%2Fmade-up"
        val url = cleaned(exchange(url = "https://api.example.com/hooks?callback=$encoded")).url
        assertEquals("https://api.example.com/hooks?callback=[StackConnect push service]", url)
        assertEquals("cannot find ${AuditRelayMasker.PLACEHOLDER}", cleaner.text("cannot find ${MadeUpSecrets.RELAY_HOST}"))
    }

    @Test
    fun theFieldsThatTheCoreNamesAreHiddenToo() {
        val exchange = exchange(body = """{"m1":"${MadeUpSecrets.PASSWORD}"}""".encodeToByteArray())
        val body = assertNotNull(cleaner.clean(exchange, MAX, setOf("m1"))?.requestBody).decodeToString()
        assertEquals(emptyList(), MadeUpSecrets.foundIn(body))
    }

    @Test
    fun whatCannotBeReadIsLeftOutWithItsSize() {
        val picture = cleaned(exchange(body = byteArrayOf(-119, 80, 78, 71, 0), type = "image/png"))
        assertNull(picture.responseBody)
        assertEquals(5, picture.responseBodySize)
        assertNull(cleaned(exchange(body = ByteArray(MAX.toInt() + 1) { 'a'.code.toByte() }, type = "text/plain")).responseBody)
    }

    private companion object {
        const val MAX = 10_000L
    }
}
