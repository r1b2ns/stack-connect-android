package one.zerosixteen.stackconnect.core.providers

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.analytics.AnalyticsSender
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.networkaudit.AuditAppIdentity
import one.zerosixteen.stackconnect.core.networkaudit.AuditCategory
import one.zerosixteen.stackconnect.core.networkaudit.AuditEvent
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventKind
import one.zerosixteen.stackconnect.core.networkaudit.AuditRecorder
import one.zerosixteen.stackconnect.core.networkaudit.AuditRelayMasker
import one.zerosixteen.stackconnect.core.networkaudit.AuditSecretVault
import one.zerosixteen.stackconnect.core.networkaudit.AuditSettings
import one.zerosixteen.stackconnect.core.networkaudit.FileAuditStore
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import one.zerosixteen.stackconnect.core.testing.FixedClock
import one.zerosixteen.stackconnect.core.testing.testDispatchers
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class AuditedAnalyticsSenderTest {
    private val directory = Files.createTempDirectory("audit").toFile()
    private val sent = mutableListOf<String>()
    private var isAuditOn = true

    private val google = object : AnalyticsSender {
        override fun send(name: String, parameters: Map<String, AnalyticsValue>) {
            sent += name
        }

        override fun setUserProperty(name: String, value: String?) {
            sent += name
        }

        override fun setCollectionEnabled(isEnabled: Boolean) {
            sent += "collection $isEnabled"
        }

        override fun recordNonFatal(errorType: String, stackTrace: Throwable, category: AnalyticsErrorCategory) {
            sent += errorType
        }
    }

    @AfterTest
    fun clean() {
        directory.deleteRecursively()
    }

    private fun TestScope.audited(): Pair<AuditedAnalyticsSender, suspend () -> List<AuditEvent>> {
        val store = FileAuditStore({ directory }, testDispatchers().io)
        val recorder = AuditRecorder(
            store,
            AuditSettings(FakePreferenceStore(), backgroundScope),
            AuditSecretVault(FakeSecretStore()),
            accounts = { null },
            AuditAppIdentity(applicationIds = emptyList()),
            AuditRelayMasker(null),
            FixedClock(),
            this,
            texts = { "text" },
        )
        return AuditedAnalyticsSender(google, recorder) { isAuditOn } to {
            runCurrent()
            store.summaries(Instant.DISTANT_PAST).mapNotNull { store.event(it) }
        }
    }

    @Test
    fun theAuditHasExactlyWhatGoogleGets() = runTest {
        val (sender, events) = audited()
        sender.setCollectionEnabled(true)
        sender.send("screen_viewed", mapOf("screen_name" to AnalyticsValue.Text("settings"), "count" to AnalyticsValue.Integer(3)))
        val event = events().single()
        assertEquals(AuditEventKind.TELEMETRY, event.kind)
        assertEquals(AuditCategory.TELEMETRY, event.category)
        assertEquals("screen_viewed", event.path)
        assertEquals("""{"screen_name":"settings","count":"3"}""", event.requestBody.text)
        assertEquals(listOf("collection true", "screen_viewed"), sent)
    }

    @Test
    fun aProblemIsThereWithItsTrace() = runTest {
        val (sender, events) = audited()
        sender.setCollectionEnabled(true)
        sender.recordNonFatal("ExampleError", IllegalStateException("example"), AnalyticsErrorCategory.VALIDATION)
        val body = events()
            .single()
            .requestBody.text
            .orEmpty()
        assertTrue("validation" in body && "IllegalStateException" in body)
    }

    @Test
    fun nothingIsWrittenOfWhatGoogleDoesNotGet() = runTest {
        val (sender, events) = audited()
        sender.send("before", emptyMap())
        sender.setCollectionEnabled(true)
        isAuditOn = false
        sender.send("audit_off", emptyMap())
        isAuditOn = true
        sender.setCollectionEnabled(false)
        sender.setUserProperty("accounts", "2")
        assertEquals(emptyList(), events())
    }
}
