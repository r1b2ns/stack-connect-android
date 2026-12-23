package one.zerosixteen.stackconnect.feature.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.UserPropertySetter
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsNavigationOrigin
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsSidebarDestination
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsUILayout
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsUserProperty
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.feature.shell.link.LinkInbox

data class ShellUiState(val usesDynamicColor: Boolean = false, val isOffline: Boolean = false)

sealed interface ShellEvent {
    /** The user went to another tab. A link that moves there is not navigation. */
    data class TabChanged(val tab: TopLevelDestination, val isCommand: Boolean) : ShellEvent

    data object FindUsed : ShellEvent

    data object RefreshAsked : ShellEvent

    data class LayoutChanged(val isCompact: Boolean) : ShellEvent
}

/** @param syncAll syncs every account and says whether all of them worked. */
class ShellViewModel(
    preferences: PreferenceStore,
    connectivity: Connectivity,
    private val links: LinkInbox,
    private val analytics: AnalyticsTracker,
    private val userProperties: UserPropertySetter,
    private val syncAll: suspend () -> Boolean,
) : ViewModel() {
    val state: StateFlow<ShellUiState> = combine(
        preferences.observe(PreferenceKeys.usesDynamicColor),
        connectivity.isOnline,
    ) { dynamicColor, online -> ShellUiState(dynamicColor, isOffline = !online) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), ShellUiState())

    private var layout: AnalyticsUILayout? = null
    private var refresh: Job? = null

    suspend fun nextLink(): LinkTarget = links.next()

    fun onEvent(event: ShellEvent) = when (event) {
        is ShellEvent.TabChanged -> track(AnalyticsAction.NAVIGATE, event.isCommand, event.tab)
        ShellEvent.FindUsed -> track(AnalyticsAction.FIND, isCommand = true)
        ShellEvent.RefreshAsked -> refresh()
        is ShellEvent.LayoutChanged -> setLayout(if (event.isCompact) AnalyticsUILayout.COMPACT else AnalyticsUILayout.REGULAR)
    }

    /** A key that is held down asks many times. */
    private fun refresh() {
        if (refresh?.isActive == true) return
        refresh = viewModelScope.launch {
            val result = if (syncAll()) AnalyticsResult.SUCCESS else AnalyticsResult.FAILURE
            val details = mapOf(AnalyticsParameterKey.SOURCE to AnalyticsNavigationOrigin.MENU_COMMAND.value.analytics)
            analytics.track(AnalyticsEvent.action(AnalyticsAction.REFRESH, result, screen = null, details = details))
        }
    }

    private fun setLayout(value: AnalyticsUILayout) {
        if (value == layout) return
        layout = value
        userProperties.setUserProperties(mapOf(AnalyticsUserProperty.UI_LAYOUT to value.value))
    }

    private fun track(action: AnalyticsAction, isCommand: Boolean, tab: TopLevelDestination? = null) {
        val origin = if (isCommand) AnalyticsNavigationOrigin.MENU_COMMAND else AnalyticsNavigationOrigin.TAB_BAR
        val details = buildMap {
            put(AnalyticsParameterKey.SOURCE, origin.value.analytics)
            if (tab != null) put(AnalyticsParameterKey.DESTINATION, tab.analyticsValue.value.analytics)
        }
        analytics.track(AnalyticsEvent.action(action, result = null, screen = null, details = details))
    }

    private val TopLevelDestination.analyticsValue: AnalyticsSidebarDestination
        get() = when (this) {
            TopLevelDestination.NOW -> AnalyticsSidebarDestination.DASHBOARD
            TopLevelDestination.PROJECTS -> AnalyticsSidebarDestination.PROJECTS
            TopLevelDestination.AUTHENTICATOR -> AnalyticsSidebarDestination.AUTHENTICATOR
            TopLevelDestination.SETTINGS -> AnalyticsSidebarDestination.SETTINGS
        }

    private companion object {
        const val KEEP_MILLIS = 5_000L
    }
}
