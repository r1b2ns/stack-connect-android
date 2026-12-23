package one.zerosixteen.stackconnect.feature.projects.delivery

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.serializer
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.analytics.generated.SyncTrigger
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.deliveries.Delivery
import one.zerosixteen.stackconnect.core.deliveries.DeliverySource
import one.zerosixteen.stackconnect.core.deliveries.DeliveryState
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStore
import one.zerosixteen.stackconnect.core.deliveries.repositoryId
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.ServiceSnapshotKey
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.model.TestFlightSummary
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.navigation.DeliveryLookup
import one.zerosixteen.stackconnect.core.navigation.DeliveryRoute
import one.zerosixteen.stackconnect.core.now.data.NowLiveRefresher
import one.zerosixteen.stackconnect.core.now.data.NowReadStates
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnections
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.sync.SyncRequest
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.code.RunJobsListener
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.feature.projects.common.isAvailable
import kotlin.time.Clock

/** Where the button of a store leads. */
sealed interface DeliveryLink {
    /** The build, inside the app. */
    data class TestFlight(val accountId: String, val appId: String, val buildId: String) : DeliveryLink

    data class PlayConsole(val url: String) : DeliveryLink

    data class Firebase(val url: String) : DeliveryLink

    data class CodeHost(val provider: ProviderType, val url: String) : DeliveryLink
}

@Immutable
data class DeliveryUiState(
    val isLoading: Boolean = true,
    /** `null` when it is not on this device any more. */
    val delivery: Delivery? = null,
    /** The job that runs now, the one that failed, or the last one. */
    val job: String? = null,
    /** Who gets the build in TestFlight, when it is known. */
    val testers: TestFlightSummary? = null,
    val links: List<DeliveryLink> = emptyList(),
    val isRefreshing: Boolean = false,
)

internal class DeliveryDependencies(
    val source: DeliverySource,
    val live: NowLiveRefresher,
    val readStates: NowReadStates,
    val accounts: AccountRepository,
    val hosts: CodeHostConnections,
    val caches: CacheStore,
    val sync: SyncService,
    val clock: Clock,
    /** Passes the jobs on to the live notification of the run. */
    val jobs: RunJobsListener? = null,
)

/** One release from the commit to the testers. It only reads. */
internal class DeliveryViewModel(
    private val route: DeliveryRoute,
    private val dependencies: DeliveryDependencies,
    tracker: AnalyticsTracker,
) :
    FeatureViewModel(tracker, AnalyticsScreen.DELIVERY_TRACKER) {
    private val current = MutableStateFlow(DeliveryUiState())
    val state: StateFlow<DeliveryUiState> = current.asStateFlow()

    private var isCounted = false
    private var askedJobsOf: CodePipelineRun? = null

    /** Follows what is stored, and asks the hosts about what is live. Call it only while the screen is visible. */
    suspend fun follow() = coroutineScope {
        launch { dependencies.live.follow() }
        val changes = combine(
            dependencies.caches.observeAll(CacheTypes.codeHostRepository),
            dependencies.caches.observeAll(CacheTypes.deliveryTestFlight),
            dependencies.sync.state
                .map { it.lastSyncedAt }
                .distinctUntilChanged(),
        ) { _, _, _ -> }
        changes.collectLatest { load() }
    }

    private suspend fun load() {
        val id = Delivery.id(route.accountId, route.repositoryId, route.runId)
        val found = dependencies.source.deliveries(dependencies.clock.now()).firstOrNull { it.id == id }
        // A build that never came ends the delivery. What was on the screen stays there.
        val delivery = found ?: current.value.delivery
        if (delivery == null) {
            current.update { it.copy(isLoading = false) }
            return
        }
        val links = links(delivery)
        val testers = testers(delivery)
        current.update { it.copy(isLoading = false, delivery = delivery, links = links, testers = testers) }
        count(delivery)
        if (delivery.state == DeliveryState.FAILED) dependencies.readStates.markSeen(delivery.cardId)
        loadJob(delivery)
    }

    private fun count(delivery: Delivery) {
        if (isCounted) return
        isCounted = true
        val details = mapOf(
            AnalyticsParameterKey.KIND to (delivery.store?.analytics ?: "mixed").analytics,
            AnalyticsParameterKey.STATE to delivery.state.analytics.analytics,
        )
        track(AnalyticsAction.DELIVERY_OPENED, Outcome.Success(Unit), details)
    }

    /** Without an answer the stage has no job line: nothing else is missing, so no error shows. */
    private suspend fun loadJob(delivery: Delivery) {
        if (delivery.run == askedJobsOf) return
        val jobs = dependencies.hosts
            .codeHost(delivery.accountId)
            .getOrNull()
            ?.pipelines
            ?.jobs(delivery.repository, delivery.run)
            ?.getOrNull() ?: return
        askedJobsOf = delivery.run
        dependencies.jobs?.onJobsRead(delivery.accountId, delivery.repository, delivery.run, jobs)
        val job = jobs.firstOrNull { it.pipelineStatus == CodePipelineStatus.RUNNING }
            ?: jobs.firstOrNull { it.pipelineStatus == CodePipelineStatus.FAILED }
            ?: jobs.lastOrNull()
        current.update { it.copy(job = job?.name) }
    }

    private suspend fun testers(delivery: Delivery): TestFlightSummary? {
        val app = delivery.targets.firstOrNull { it.store == DeliveryStore.TEST_FLIGHT }?.app ?: return null
        val key = ServiceSnapshotKey.testFlight(app.accountId, app.appId)
        val entry = dependencies.caches.find(CacheTypes.serviceSnapshot, CacheIds.serviceSnapshot(key)) ?: return null
        return try {
            StackJson.decodeFromString(TestFlightSummary.serializer(), entry.payload)
        } catch (_: SerializationException) {
            null
        }
    }

    private suspend fun links(delivery: Delivery): List<DeliveryLink> {
        val accounts = dependencies.accounts.all().associateBy { it.id }
        val stores = delivery.targets.mapNotNull { target ->
            val app = target.app
            when (target.store) {
                DeliveryStore.TEST_FLIGHT -> {
                    DeliveryLink.TestFlight(app.accountId, app.appId, target.build.id).takeIf {
                        delivery.state == DeliveryState.READY &&
                            app.accountId in accounts
                    }
                }

                DeliveryStore.GOOGLE_PLAY -> {
                    DeliveryLink.PlayConsole(playConsoleUrl(accounts[app.accountId]?.googlePlayDeveloperId))
                }

                DeliveryStore.APP_DISTRIBUTION -> {
                    val url = target.build.consoleUrl ?: app.firebaseProjectId?.let(::appDistributionUrl)
                    url?.let(DeliveryLink::Firebase)
                }
            }
        }
        val host = (delivery.run.webUrl ?: delivery.repository.webUrl)?.let {
            DeliveryLink.CodeHost(delivery.repository.host.providerType, it)
        }
        // One of each: the page of a store lists all its apps.
        return stores.distinctBy { it::class } + listOfNotNull(host)
    }

    fun refresh() {
        if (current.value.isRefreshing) return
        current.update { it.copy(isRefreshing = true) }
        askedJobsOf = null
        viewModelScope.launch {
            dependencies.sync.sync(SyncRequest(trigger = SyncTrigger.MANUAL, screen = screen)).join()
            load()
            current.update { it.copy(isRefreshing = false) }
        }
    }
}

/** The API does not say where the app is in the console. The number of the developer leads to the list of apps, at least. */
internal fun playConsoleUrl(developerId: String?): String =
    if (developerId.isNullOrEmpty() || !developerId.all(Char::isDigit)) {
        "https://play.google.com/console"
    } else {
        "https://play.google.com/console/u/0/developers/$developerId/app-list"
    }

private fun appDistributionUrl(projectId: String) = "https://console.firebase.google.com/project/$projectId/appdistribution"

/** For links: a delivery can be shown as long as the stored data still tells of it. */
internal class StoredDeliveryLookup(private val source: DeliverySource, private val clock: Clock) : DeliveryLookup {
    override suspend fun isAvailable(accountId: String, repositoryId: String, runId: String): Boolean {
        val id = Delivery.id(accountId, repositoryId, runId)
        return source.deliveries(clock.now()).any { it.id == id }
    }
}
