package one.zerosixteen.stackconnect.feature.shell

import app.cash.turbine.test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.UserPropertySetter
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsUserProperty
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.flags.FlagSnapshot
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FixedClock
import one.zerosixteen.stackconnect.feature.shell.link.FakeLinkLookup
import one.zerosixteen.stackconnect.feature.shell.link.LinkInbox
import one.zerosixteen.stackconnect.feature.shell.link.LinkResolver
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ShellViewModelTest {
    private val preferences = FakePreferenceStore()
    private val connectivity = FakeConnectivity()
    private val analytics = RecordingAnalytics()
    private val syncs = List(2) { CompletableDeferred<Boolean>() }.toCollection(ArrayDeque())

    private fun viewModel(): ShellViewModel {
        val flags = object : FeatureFlags {
            override val changes = MutableStateFlow(FlagSnapshot(emptyMap()))
        }
        val links = LinkInbox(LinkResolver(FakeLinkLookup(), flags, FixedClock()), analytics, MutableStateFlow(false))
        return ShellViewModel(preferences, connectivity, links, analytics, analytics) { syncs.removeFirst().await() }
    }

    @BeforeTest
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun resetMain() = Dispatchers.resetMain()

    @Test
    fun theStateFollowsTheConnectionAndTheChoiceOfColors() = runTest {
        viewModel().state.test {
            assertEquals(ShellUiState(), expectMostRecentItem())
            connectivity.isOnline.value = false
            assertEquals(ShellUiState(isOffline = true), awaitItem())
            preferences.set(PreferenceKeys.usesDynamicColor, true)
            assertEquals(ShellUiState(usesDynamicColor = true, isOffline = true), awaitItem())
        }
    }

    @Test
    fun aTabChangeSaysWhereAndHow() {
        val viewModel = viewModel()
        viewModel.onEvent(ShellEvent.TabChanged(TopLevelDestination.NOW, isCommand = false))
        viewModel.onEvent(ShellEvent.TabChanged(TopLevelDestination.SETTINGS, isCommand = true))
        viewModel.onEvent(ShellEvent.FindUsed)

        fun event(action: AnalyticsAction, vararg details: Pair<String, String>) =
            AnalyticsEvent.action(action, null, null, details.associate { (key, value) -> key to value.analytics })
        val expected = listOf(
            event(AnalyticsAction.NAVIGATE, "source" to "tab_bar", "destination" to "dashboard"),
            event(AnalyticsAction.NAVIGATE, "source" to "menu_command", "destination" to "settings"),
            event(AnalyticsAction.FIND, "source" to "menu_command"),
        )
        assertEquals(expected, analytics.events)
    }

    @Test
    fun aRefreshRunsOnceAtATimeAndSaysHowItEnded() {
        val viewModel = viewModel()
        val (first, second) = syncs.toList()
        repeat(3) { viewModel.onEvent(ShellEvent.RefreshAsked) }
        first.complete(true)
        viewModel.onEvent(ShellEvent.RefreshAsked)
        second.complete(false)

        fun event(result: AnalyticsResult) =
            AnalyticsEvent.action(AnalyticsAction.REFRESH, result, null, mapOf("source" to "menu_command".analytics))
        assertEquals(listOf(event(AnalyticsResult.SUCCESS), event(AnalyticsResult.FAILURE)), analytics.events)
    }

    @Test
    fun theLayoutIsSentWhenItChanges() {
        val viewModel = viewModel()
        listOf(true, true, false).forEach { viewModel.onEvent(ShellEvent.LayoutChanged(it)) }
        assertEquals(listOf("compact", "regular"), analytics.properties.map { it[AnalyticsUserProperty.UI_LAYOUT] })
    }
}

internal class RecordingAnalytics : AnalyticsTracker, UserPropertySetter {
    val events = mutableListOf<AnalyticsEvent>()
    val properties = mutableListOf<Map<AnalyticsUserProperty, String>>()

    override fun track(event: AnalyticsEvent) {
        events += event
    }

    override fun setUserProperties(properties: Map<AnalyticsUserProperty, String>) {
        this.properties += properties
    }
}
