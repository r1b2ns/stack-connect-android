package one.zerosixteen.stackconnect.android.inspector

import android.app.Application
import android.content.Intent
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import io.github.r1b2ns.stackaudit.AnalyticsPayload
import io.github.r1b2ns.stackaudit.Category
import io.github.r1b2ns.stackaudit.FlagValue
import io.github.r1b2ns.stackaudit.StackAudit
import io.github.r1b2ns.stackaudit.StackAuditAndroid
import io.github.r1b2ns.stackaudit.StoragePayload
import io.github.r1b2ns.stackaudit.ui.StackAuditActivity
import io.github.r1b2ns.stackcore.NetworkAuditBodyState
import io.github.r1b2ns.stackcore.NetworkAuditCredentialKind
import io.github.r1b2ns.stackcore.NetworkAuditEntry
import io.github.r1b2ns.stackcore.NetworkAuditHeader
import io.github.r1b2ns.stackcore.NetworkAuditProvider
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.headersOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import one.zerosixteen.stackconnect.android.LaunchOptions
import one.zerosixteen.stackconnect.android.readLaunchOptions
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsService
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.DebugInspector
import one.zerosixteen.stackconnect.core.common.PrivateConfig
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.network.HttpClientExtension
import one.zerosixteen.stackconnect.core.network.HttpClientFactory
import one.zerosixteen.stackconnect.core.networkaudit.AuditRecorder
import one.zerosixteen.stackconnect.core.networkaudit.AuditStore
import one.zerosixteen.stackconnect.core.networkaudit.CoreExchangeObserver
import one.zerosixteen.stackconnect.core.networkaudit.ObservedCoreSink
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.security.AppLock
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** StackAudit itself, started in the app with its real parts: what is in its log is what a developer would see. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StackAuditInspectorTest {
    private val koin get() = GlobalContext.get()
    private val inspector get() = koin.get<DebugInspector>() as StackAuditInspector
    private val application get() = RuntimeEnvironment.getApplication()

    @Before
    fun prepare() {
        FakeAndroidKeyStore.install()
        koin.loadModules(listOf(module { single { PrivateConfig(pushRelayUrl = MadeUpSecrets.RELAY_URL) } }))
        readLaunchOptions(Intent(), koin)
    }

    @After
    fun stop() {
        runBlocking { StackAudit.stop() }
        stopKoin()
        FakeAndroidKeyStore.remove()
    }

    private fun startCapture() {
        StackAuditAndroid.attach(application)
        inspector.startCapture()
    }

    /** The answer of [read] once it has one: the log is written in the background. */
    private fun <T : Any> eventually(read: suspend () -> T?): T = runBlocking {
        withTimeout(TIMEOUT) {
            var answer = read()
            while (answer == null) {
                ShadowLooper.idleMainLooper()
                delay(POLL)
                answer = read()
            }
            answer
        }
    }

    private suspend fun events(category: Category) = StackAudit.events(category).first()

    /** Everything that is stored, with the bodies. */
    private suspend fun wholeLog(): String {
        StackAudit.flush()
        return StackAudit.exportHar(includeSecrets = true) + StackAudit.exportJsonl(includeSecrets = true)
    }

    private fun client() = HttpClientFactory(
        audit = { koin.get<AuditRecorder>() },
        engine = MockEngine { respond(MadeUpSecrets.json, headers = headersOf("Content-Type", "application/json")) },
        extension = koin.get<HttpClientExtension>(),
    ).create()

    @Test
    fun itRunsNeitherInTestsNorInTheDemo() {
        inspector.start()
        assertFalse(inspector.isRunning || StackAudit.isStarted || inspector.open())
        koin.get<LaunchOptions>().fakeData = koin.get<LaunchOptions>().fakeData.copy(isEnabled = true)
        inspector.start()
        assertFalse(inspector.isRunning)
        assertFalse(koin.get<CoreExchangeObserver>().isObserving)
    }

    @Test
    fun aRequestIsInBothLogsOnceAndWithoutItsSecrets() {
        startCapture()
        val answer = runBlocking {
            client()
                .post("https://api.example.com/v1/apps?access_token=${MadeUpSecrets.QUERY_TOKEN}") {
                    MadeUpSecrets.headers.forEach { (name, value) -> header(name, value) }
                    contentType(ContentType.Application.Json)
                    setBody(MadeUpSecrets.json)
                }.bodyAsText()
        }
        assertEquals(MadeUpSecrets.json, answer)

        val event = eventually { events(Category.Http).takeIf { it.isNotEmpty() } }.single()
        assertEquals("app", event.source)
        assertEquals("api.example.com", event.host)
        val log = runBlocking { wholeLog() }
        assertTrue("stays readable" in log)
        assertEquals(emptyList(), MadeUpSecrets.foundIn(log))
        assertEquals(
            1,
            eventually {
                koin
                    .get<AuditStore>()
                    .stats()
                    .eventCount
                    .takeIf { it > 0 }
            },
        )
    }

    @Test
    fun aPictureOfAScreenIsThere() {
        startCapture()
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            thread {
                server.accept().use {
                    it.getOutputStream().write(
                        "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\n\r\n".encodeToByteArray(),
                    )
                }
            }
            val address = "http://127.0.0.1:${server.localPort}/icon.png"
            SingletonImageLoader.get(application).enqueue(ImageRequest.Builder(application).data(address).build())
            val event = eventually { events(Category.Http).firstOrNull() }
            assertEquals("images", event.source)
            assertEquals(404, event.status)
        }
    }

    @Test
    fun whatTheCoreSendsIsThereWithoutItsSecrets() {
        startCapture()
        ObservedCoreSink(audit = null, koin.get<CoreExchangeObserver>()).record(coreEntry("https://api.github.com/user"))

        val event = eventually { events(Category.Http).takeIf { it.isNotEmpty() } }.single()
        assertEquals("core", event.source)
        assertEquals(401, event.status)
        val log = runBlocking { wholeLog() }
        assertTrue("stays readable" in log)
        assertEquals(emptyList(), MadeUpSecrets.foundIn(log))
    }

    @Test
    fun thePushServiceIsNotThere() {
        startCapture()
        val sink = ObservedCoreSink(audit = null, koin.get<CoreExchangeObserver>())
        sink.record(coreEntry("${MadeUpSecrets.RELAY_URL}/v1/devices"))
        sink.record(coreEntry("https://api.example.com/after"))
        val events = eventually { events(Category.Http).takeIf { it.isNotEmpty() } }
        assertEquals(listOf("api.example.com"), events.map { it.host })
        assertFalse(MadeUpSecrets.RELAY_HOST in runBlocking { wholeLog() })
    }

    @Test
    fun anEventIsThereAsFirebaseGetsItAndOnlyWhileTheUserSharesThem() {
        startCapture()
        val analytics = koin.get<AnalyticsService>()
        analytics.track(AnalyticsEvent.buttonTap(AnalyticsButton.LICENSE, AnalyticsScreen.SETTINGS))
        val id = eventually { events(Category.Analytics).firstOrNull() }.id
        val payload = assertIs<AnalyticsPayload>(runBlocking { StackAudit.event(id) }?.payload)
        assertEquals("firebase", payload.provider)
        assertEquals("license", payload.params["button_name"])
        assertEquals("android", payload.params["platform"])

        runBlocking { analytics.setEnabled(false) }
        analytics.track(AnalyticsEvent.buttonTap(AnalyticsButton.GITHUB, AnalyticsScreen.SETTINGS))
        runBlocking {
            // Goes through the same queue as the event: afterwards it is known that nothing came.
            analytics.setEnabled(false)
            assertFalse("github" in wholeLog())
        }
    }

    @Test
    fun aFlagChangedInTheViewerIsAppliedAtOnce() {
        startCapture()
        val flags = koin.get<FeatureFlags>()
        val flag = FeatureFlag.CODE_FEED
        val shown = eventually { StackAudit.flags.states.value[flag.key] }
        assertEquals(FlagValue.Bool(true), shown.effective)
        assertEquals(FeatureFlag.entries.map { it.key }.toSet(), StackAudit.flags.states.value.keys)

        StackAudit.flags.override(flag.key, FlagValue.Bool(false))
        eventually { true.takeIf { !flags.isEnabled(flag) } }
        StackAudit.flags.clearOverride(flag.key)
        eventually { true.takeIf { flags.isEnabled(flag) } }
    }

    @Test
    fun aPreferenceIsThereUnlessItNamesAPerson() {
        startCapture()
        val preferences = koin.get<PreferenceStore>()
        eventually { StackAudit.storageSnapshots().firstOrNull() }
        runBlocking {
            preferences.set(PreferenceKeys.expiredAppleIds, setOf("nobody@example.com"))
            preferences.set(PreferenceKeys.usesDynamicColor, true)
        }
        val event = eventually { events(Category.Storage).firstOrNull { "dynamicColor" in it.title } }
        val payload = assertIs<StoragePayload>(runBlocking { StackAudit.event(event.id) }?.payload)
        assertNull(payload.oldValue)
        assertEquals("true", payload.newValue)
        val stored = StackAudit.storageSnapshots().single().entries
        assertTrue(stored.any { it.key == PreferenceKeys.usesDynamicColor.name })
        assertFalse(
            StackAudit.canEditStorage(InspectorPreferences.SOURCE, InspectorPreferences.STORE, PreferenceKeys.usesDynamicColor.name),
        )
        assertFalse("nobody@example.com" in runBlocking { wholeLog() } + stored.joinToString { it.value })
    }

    @Test
    fun theViewerStaysBehindTheLockOfTheApp() {
        runBlocking { koin.get<PreferenceStore>().set(PreferenceKeys.appLockEnabled, true) }
        startCapture()
        val lock = koin.get<AppLock>()
        eventually { lock.status.value.takeIf { it.isLoaded } }
        assertTrue(lock.status.value.isLocked)
        assertFalse(inspector.open())
        // As a shake does it.
        StackAudit.show()
        assertNull(nextViewer())
        assertTrue(
            Robolectric
                .buildActivity(StackAuditActivity::class.java)
                .create()
                .get()
                .isFinishing,
        )

        runBlocking { koin.get<PreferenceStore>().set(PreferenceKeys.appLockEnabled, false) }
        eventually { true.takeIf { !lock.status.value.isLocked } }
        assertTrue(inspector.open())
        assertNotNull(nextViewer())
    }

    private fun nextViewer(): Intent? = shadowOf(application as Application).nextStartedActivity?.also {
        assertEquals(StackAuditActivity::class.java.name, it.component?.className)
    }

    private fun coreEntry(url: String) = NetworkAuditEntry(
        id = "1",
        startedAtMs = 0,
        durationMs = 5uL,
        attempt = 1u,
        operation = "code_host.current_user",
        parentOperation = null,
        provider = NetworkAuditProvider.OTHER,
        accountId = "account",
        credentialKind = NetworkAuditCredentialKind.GOOGLE_ACCESS_TOKEN,
        tokenExpiresAtMs = null,
        method = "GET",
        url = url,
        httpVersion = "HTTP/2.0",
        requestHeaders = MadeUpSecrets.headers.map { (name, value) -> NetworkAuditHeader(name, value) },
        requestBody = MadeUpSecrets.FORM,
        requestBodyState = NetworkAuditBodyState.CAPTURED,
        requestSizeBytes = 10uL,
        responseStatus = 401u,
        responseHeaders = listOf(NetworkAuditHeader("Content-Type", "application/json")),
        responseBody = MadeUpSecrets.json,
        responseBodyState = NetworkAuditBodyState.CAPTURED,
        responseSizeBytes = 10uL,
        error = null,
    )

    private companion object {
        const val TIMEOUT = 20_000L
        const val POLL = 20L
    }
}
