package one.zerosixteen.stackconnect.feature.push.project

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.feature.push.common.ItemKey
import one.zerosixteen.stackconnect.feature.push.common.PushServices
import one.zerosixteen.stackconnect.feature.push.common.hostProviders
import one.zerosixteen.stackconnect.feature.push.common.pushItems
import one.zerosixteen.stackconnect.feature.push.common.storeProviders
import one.zerosixteen.stackconnect.feature.push.hub.HubReader
import one.zerosixteen.stackconnect.feature.push.hub.HubSources

@Immutable
data class ProjectProvider(val provider: ProviderType, val onCount: Int, val total: Int)

@Immutable
data class ProjectPushState(
    val name: String = "",
    /** `null` until read. */
    val providers: List<ProjectProvider>? = null,
    /** Firebase has no alerts: the screen says so when the project has one of its projects. */
    val hasFirebase: Boolean = false,
    val areNotificationsAllowed: Boolean = true,
)

class ProjectPushViewModel(projectId: String, projects: ProjectRepository, reader: HubReader, private val services: PushServices) :
    FeatureViewModel(services.tracker, AnalyticsScreen.PROJECT_PUSH_SETTINGS) {
    val state: StateFlow<ProjectPushState> =
        combine(projects.observe(projectId), reader.sources, services.permission.isAllowed) { project, sources, isAllowed ->
            ProjectPushState(
                name = project?.name.orEmpty(),
                providers = project?.let { count(it, sources) }.orEmpty(),
                hasFirebase = project?.items.orEmpty().any { it is StackProjectItem.FirebaseProject },
                areNotificationsAllowed = isAllowed,
            )
        }.stateIn(viewModelScope, whileShown, ProjectPushState())

    fun onResume() = services.permission.refresh()

    fun onOpenNotificationSettings() {
        tap(AnalyticsButton.OPEN_SYSTEM_SETTINGS)
        services.permission.openSettings()
    }
}

internal fun count(project: StackProject, sources: HubSources): List<ProjectProvider> {
    val items = project.pushItems()
    val on = sources.itemsOn()
    return (storeProviders + hostProviders).mapNotNull { provider ->
        val own = items.filter { it.provider == provider }
        ProjectProvider(provider, own.count { it in on }, own.size).takeIf { own.isNotEmpty() }
    }
}

private fun HubSources.itemsOn(): Set<ItemKey> = buildSet {
    fun addAll(provider: ProviderType, hooks: List<PushHook>) =
        hooks.forEach { hook -> hook.apps.forEach { add(ItemKey.of(provider, hook.accountId, it.appId)) } }
    addAll(ProviderType.APPLE, appStoreHooks.map { it.hook } + appStoreRevenueHooks)
    addAll(ProviderType.GOOGLE_PLAY, playRevenueHooks)
    playApps.filter { it.accountId in releaseAlertAccountIds }.forEach {
        add(ItemKey.of(ProviderType.GOOGLE_PLAY, it.accountId, it.item.packageName))
    }
    repositories.forEach { subscription ->
        val provider = hostProviders.find { it.codeHost == subscription.host } ?: return@forEach
        add(ItemKey.of(provider, subscription.accountId, subscription.repositoryName))
    }
}
