package one.zerosixteen.stackconnect.core.fakedata

import one.zerosixteen.stackconnect.core.networkaudit.AuditAnnotations
import one.zerosixteen.stackconnect.core.networkaudit.AuditExchange
import one.zerosixteen.stackconnect.core.networkaudit.AuditOperationCatalog
import one.zerosixteen.stackconnect.core.networkaudit.AuditRecorder
import one.zerosixteen.stackconnect.core.networkaudit.AuditSource
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * What the network audit of the demo shows. The demo sends nothing, so its log would be empty: these are requests as the
 * app makes them, with accounts and secrets nobody has.
 */
class FakeAudit(private val recorder: AuditRecorder, private val clock: Clock) {
    suspend fun seed() {
        recorder.deleteAll()
        samples.forEach(::record)
        recorder.recordFileImport("AuthKey_FAKE123456.p8", 257)
    }

    private fun record(sample: Sample) {
        val headers = listOf("Accept" to JSON, "Authorization" to "Bearer ${sample.token}")
        recorder.record(
            AuditExchange(
                source = AuditSource.RUST_CORE,
                startedAt = clock.now() - sample.age,
                durationMillis = sample.millis,
                method = sample.method,
                url = sample.url,
                requestHeaders = if (sample.requestBody == null) headers else headers + ("Content-Type" to JSON),
                requestBody = sample.requestBody?.encodeToByteArray(),
                statusCode = sample.status,
                responseHeaders = if (sample.status == null) emptyList() else listOf("Content-Type" to JSON),
                responseBody = sample.responseBody?.encodeToByteArray(),
                httpVersion = "HTTP/2",
                errorDescription = sample.error,
                origin = AuditOperationCatalog.title(sample.operation, sample.codeHost),
                purpose = AuditOperationCatalog.purpose(sample.operation),
                accountName = sample.account,
            ),
            AuditAnnotations(operation = sample.operation),
        )
    }

    private class Sample(
        val age: Duration,
        val operation: String,
        val url: String,
        val responseBody: String? = null,
        val method: String = "GET",
        val requestBody: String? = null,
        val status: Int? = 200,
        val error: String? = null,
        val millis: Long = 240,
        val token: String = "fake-token-of-the-demo-0123456789",
        val account: String = "Northwind Labs",
        val codeHost: String? = null,
    )

    private companion object {
        const val JSON = "application/json"
        const val APPLE = "https://api.appstoreconnect.apple.com/v1"
        const val PLAY = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/com.northwindlabs.trailhead"

        val samples = listOf(
            Sample(
                2.minutes,
                "sync.sync_apps",
                "$APPLE/apps?limit=200",
                """{"data":[{"type":"apps","id":"6400000001","attributes":{"name":"Trailhead","bundleId":"com.northwindlabs.trailhead"}}]}""",
            ),
            Sample(
                3.minutes,
                "reviews.reply_to_review",
                "$APPLE/customerReviewResponses",
                """{"data":{"type":"customerReviewResponses","id":"r-1","attributes":{"state":"PENDING_PUBLISH"}}}""",
                method = "POST",
                requestBody = """{"data":{"type":"customerReviewResponses","attributes":{"responseBody":"Thank you!"}}}""",
                status = 201,
                millis = 410,
            ),
            Sample(
                12.minutes,
                "reviews.fetch_reviews",
                "$PLAY/reviews?maxResults=50",
                """{"error":{"code":429,"message":"Quota exceeded","status":"RESOURCE_EXHAUSTED"}}""",
                status = 429,
                millis = 95,
            ),
            Sample(
                1.hours,
                "code_pull_requests.list",
                "https://api.github.com/repos/northwind-labs/trailhead/pulls?state=open",
                """[{"number":42,"title":"Offline maps","state":"open"}]""",
                codeHost = "GitHub",
            ),
            Sample(
                26.hours,
                "sync.sync_apps",
                "$APPLE/apps?limit=200",
                status = null,
                error = "The request timed out.",
                millis = 30_000,
                account = "Jordan Avery (Personal)",
            ),
        )
    }
}
