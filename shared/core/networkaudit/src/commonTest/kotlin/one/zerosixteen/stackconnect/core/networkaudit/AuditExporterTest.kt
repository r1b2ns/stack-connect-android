package one.zerosixteen.stackconnect.core.networkaudit

import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class AuditExporterTest {
    private val exporter = AuditExporter("1.0", ZoneOffset.UTC)
    private val event = AuditEvent(
        id = "ID",
        kind = AuditEventKind.HTTP,
        direction = AuditDirection.OUTBOUND,
        category = AuditCategory.APPLE,
        date = Instant.parse("2026-01-02T03:04:05.678Z"),
        durationMillis = 42,
        method = "POST",
        url = "https://example.com/a,b?x=1%202",
        host = "example.com",
        path = "/a,b?x=1%202",
        statusCode = 200,
        requestHeaders = listOf(AuditHeader("Authorization", "Bearer [MASKED]", isSecret = true), AuditHeader("Host", "example.com")),
        requestBody = AuditBody(AuditBodyContent.TEXT, "it's", 4, "text/plain"),
        responseBody = AuditBody(AuditBodyContent.TEXT, "{}", 2, "application/json"),
    )

    @Test
    fun csvQuotesWhatNeedsIt() = assertEquals(
        "time,direction,method,host,path,status,sent,received,category\n" +
            "2026-01-02T03:04:05.678Z,outbound,POST,example.com,\"/a,b?x=1%202\",200,0,0,apple\n",
        exporter.csv(listOf(event)),
    )

    @Test
    fun curlRepeatsTheRequest() {
        assertEquals(
            "curl -X POST 'https://example.com/a,b?x=1%202' \\\n  -H 'Authorization: Bearer [MASKED]' \\\n  --data-raw 'it'\\''s'",
            exporter.curl(event, includesBody = true),
        )
        assertTrue("Bearer real" in exporter.curl(event, includesBody = false, realAuthorization = "Bearer real"))
    }

    @Test
    fun harHasTheQueryAndLeavesBodiesOutOnRequest() {
        val har = exporter.har(listOf(event, event.copy(kind = AuditEventKind.EXPORT)), includesBodies = false)
        assertTrue("\"value\": \"1 2\"" in har)
        assertFalse("postData" in har)
        assertEquals(1, Regex("startedDateTime").findAll(har).count())
    }

    @Test
    fun jsonOfOneEventIsAnObject() {
        assertTrue(exporter.json(event, includesBody = true, isSingle = true).startsWith("{"))
        assertTrue(exporter.json(listOf(event), includesBodies = true).startsWith("["))
    }

    @Test
    fun hostsHaveACategoryAndAPurpose() {
        fun category(host: String, path: String = "") = AuditHostCatalog.entry(host, path).category
        assertEquals(AuditCategory.TELEMETRY, category("firebaseremoteconfig.googleapis.com", "/v1/projects/1/namespaces/firebase:fetch"))
        assertEquals(AuditCategory.GOOGLE, category("firebaseremoteconfig.googleapis.com", "/v1/projects/1/remoteConfig"))
        assertEquals(AuditCategory.TELEMETRY, category("region1.app-measurement.com"))
        assertEquals(AuditCategory.CODE, category("git.example.com", "/api/v4/projects"))
        assertEquals(AuditCategory.CODE, category("team.visualstudio.com"))
        assertEquals(AuditCategory.APPLE, category("is1-ssl.mzstatic.com"))
        assertEquals(AuditCategory.OTHER, category("example.com"))
    }
}
