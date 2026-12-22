package one.zerosixteen.stackconnect.core.analytics

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsUserProperty
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsServiceTest {
    private val sender = RecordingSender()
    private val preferences = FakePreferenceStore()
    private val isActive = MutableStateFlow(true)
    private val tap = AnalyticsEvent.buttonTap(AnalyticsButton.SAVE, AnalyticsScreen.HOME)
    private val screen = AnalyticsEvent.screenView(AnalyticsScreen.HOME)

    private fun TestScope.service(): AnalyticsService {
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler)).backgroundScope
        return AnalyticsService(sender, preferences, scope, AppInfo("id", "1.2.0", 7, isDebug = true, osVersion = "16"), isActive)
    }

    @Test
    fun addsTheStandardParameters() = runTest {
        service().track(tap)

        val parameters = sender.events.single().second
        assertEquals("android".analytics, parameters["platform"])
        assertEquals("1.2.0".analytics, parameters["app_version"])
        assertEquals("save".analytics, parameters["button_name"])
        assertEquals("home".analytics, parameters["screen_name"])
    }

    @Test
    fun holdsScreenViewsUntilTheAppIsOnScreen() = runTest {
        isActive.value = false
        val service = service()

        service.track(screen)
        service.track(AnalyticsEvent.action(AnalyticsAction.SYNC, AnalyticsResult.SUCCESS, screen = null))
        assertEquals(listOf("action"), sender.names)

        isActive.value = true
        assertEquals(listOf("action", "screen_view"), sender.names)
    }

    @Test
    fun optOutDropsEverything() = runTest {
        preferences.set(PreferenceKeys.analyticsEnabled, false)
        val service = service()

        service.track(tap)
        service.setUserProperties(mapOf(AnalyticsUserProperty.ACCOUNT_COUNT to "2"))
        service.recordNonFatal(IllegalStateException(), AnalyticsErrorCategory.SERVER)

        assertEquals(listOf(false), sender.collection)
        assertTrue(sender.events.isEmpty() && sender.properties.isEmpty() && sender.errors.isEmpty())
    }

    @Test
    fun turningOffSaysSoFirstAndTurningOnRestoresTheProperties() = runTest {
        val service = service()
        service.setEnabled(false)
        assertEquals(listOf("analytics_disabled"), sender.names)
        assertFalse(preferences.get(PreferenceKeys.analyticsEnabled))
        service.setUserProperties(mapOf(AnalyticsUserProperty.HAS_APPLE to "true"))
        assertTrue(sender.properties.isEmpty())

        service.setEnabled(true)

        assertEquals(mapOf<String, String?>("has_apple" to "true"), sender.properties)
        assertEquals("analytics_enabled", sender.names.last())
        assertEquals(listOf(true, false, true), sender.collection)
    }

    @Test
    fun unchangedUserPropertiesAreNotSentAgain() = runTest {
        val service = service()
        service.setUserProperties(mapOf(AnalyticsUserProperty.HAS_APPLE to "true"))
        sender.properties.clear()

        service.setUserProperties(mapOf(AnalyticsUserProperty.HAS_APPLE to "true"))

        assertTrue(sender.properties.isEmpty())
    }

    @Test
    fun nonFatalErrorsLoseTheirMessage() = runTest {
        val service = service()

        service.recordNonFatal(IllegalStateException("dana@example.com"), AnalyticsErrorCategory.SERVER)
        service.recordNonFatal(IllegalStateException("x"), AnalyticsErrorCategory.VALIDATION)

        val (type, error) = sender.errors.single()
        assertEquals("IllegalStateException", type)
        assertEquals("IllegalStateException", error.message)
        assertEquals(null, error.cause)
    }
}

private class RecordingSender : AnalyticsSender {
    val events = mutableListOf<Pair<String, Map<String, AnalyticsValue>>>()
    val properties = mutableMapOf<String, String?>()
    val collection = mutableListOf<Boolean>()
    val errors = mutableListOf<Pair<String, Throwable>>()
    val names get() = events.map { it.first }

    override fun send(name: String, parameters: Map<String, AnalyticsValue>) {
        events += name to parameters
    }

    override fun setUserProperty(name: String, value: String?) {
        properties[name] = value
    }

    override fun setCollectionEnabled(isEnabled: Boolean) {
        collection += isEnabled
    }

    override fun recordNonFatal(errorType: String, stackTrace: Throwable, category: AnalyticsErrorCategory) {
        errors += errorType to stackTrace
    }
}
