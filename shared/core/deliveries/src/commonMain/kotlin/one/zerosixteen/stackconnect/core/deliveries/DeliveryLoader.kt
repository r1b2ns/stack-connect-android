package one.zerosixteen.stackconnect.core.deliveries

import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.DeliveryMemory
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.canView
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import kotlin.time.Instant

class DeliveryLoaderDependencies(
    val accounts: AccountRepository,
    val appStore: AppStoreAppRepository,
    val play: PlayAppRepository,
    val repositories: CodeRepositoryRepository,
    val caches: CacheStore,
)

/** Everything a delivery is made of but the builds. */
internal class DeliveryContext(
    val repositories: List<DeliveryRepositoryRuns> = emptyList(),
    val catalog: List<DeliveryCatalogApp> = emptyList(),
    val memory: DeliveryMemory = DeliveryMemory(),
) {
    /** By repository id. */
    val links: Map<String, List<DeliveryApp>> = repositories
        .distinctBy { it.repository.id }
        .associate { it.repository.id to DeliveryLinks.appsOf(it.repository, catalog) }
        .filterValues { it.isNotEmpty() }

    val linkedApps: List<DeliveryApp> = links.entries
        .sortedBy { it.key }
        .flatMap { it.value }
        .distinctBy { it.key }
}

/** Reads what deliveries are worked out from. It never asks a service. */
class DeliveryLoader(private val dependencies: DeliveryLoaderDependencies) : DeliverySource {
    private val caches = dependencies.caches

    override suspend fun deliveries(now: Instant): List<Delivery> = deliveries(context(), now)

    internal suspend fun deliveries(context: DeliveryContext, now: Instant): List<Delivery> {
        if (context.links.isEmpty()) return emptyList()
        val builds = context.linkedApps.associate { it.key to builds(it) }
        return DeliveryCorrelator.deliveries(DeliveryInput(context.repositories, context.links, builds, context.memory, now))
    }

    internal suspend fun context(): DeliveryContext {
        val memory = caches.find(CacheTypes.deliveryMemory, CacheIds.DELIVERY_MEMORY) ?: DeliveryMemory()
        val snapshots = dependencies.repositories
            .observeSnapshots()
            .first()
            .sortedWith(compareBy({ it.accountId }, { it.repository.id }))
        if (snapshots.isEmpty()) return DeliveryContext(memory = memory)
        val repositories = snapshots.map { DeliveryRepositoryRuns(it.accountId, it.repository, it.runs, it.events.orEmpty()) }
        return DeliveryContext(repositories, catalog(dependencies.accounts.all()), memory)
    }

    /** Without what the user archived. */
    private suspend fun catalog(accounts: List<AccountModel>): List<DeliveryCatalogApp> {
        val byId = accounts.associateBy { it.id }
        val apple = dependencies.appStore
            .observeApps()
            .first()
            .filter { !it.isArchived && byId[it.accountId]?.canView(AccountRuleResource.TEST_FLIGHT) == true }
            .sortedWith(compareBy({ it.accountId }, { it.id }))
            .map {
                val app = DeliveryApp(DeliveryStore.TEST_FLIGHT, it.accountId, it.id, it.name, it.iconUrl, it.platform)
                DeliveryCatalogApp(app, it.bundleId)
            }
        val play = dependencies.play
            .observeApps()
            .first()
            .filter { !it.item.isArchived && it.accountId in byId }
            .sortedBy { it.accountId }
            .map { (accountId, app) ->
                val target = DeliveryApp(DeliveryStore.GOOGLE_PLAY, accountId, app.packageName, app.displayName, app.iconUrl, "ANDROID")
                DeliveryCatalogApp(target, app.packageName)
            }
        return apple + play + firebaseApps(accounts)
    }

    /** Only of projects the user opened, and of service accounts: a Google sign-in would have to ask for another permission. */
    private suspend fun firebaseApps(accounts: List<AccountModel>): List<DeliveryCatalogApp> = accounts
        .filter { it.providerType == ProviderType.FIREBASE && it.authMethod != AccountAuthMethod.GOOGLE_SIGN_IN }
        .flatMap { account ->
            val projects = caches
                .find(CacheTypes.firebaseProjects, CacheIds.firebaseProjects(account.id))
                ?.projects
                .orEmpty()
                .filter { account.allowsApp(it.projectId) }
            projects.flatMap { project ->
                val apps = caches.find(CacheTypes.firebaseApps, CacheIds.firebaseApps(account.id, project.projectId))?.apps
                apps.orEmpty().mapNotNull { app ->
                    val identifier = app.identifier ?: return@mapNotNull null
                    val target = DeliveryApp(
                        store = DeliveryStore.APP_DISTRIBUTION,
                        accountId = account.id,
                        appId = app.appId,
                        name = app.displayName,
                        platform = app.platform.raw,
                        firebaseProjectId = project.projectId,
                    )
                    DeliveryCatalogApp(target, identifier)
                }
            }
        }

    private suspend fun builds(app: DeliveryApp): List<DeliveryStoreBuild> = when (app.store) {
        DeliveryStore.TEST_FLIGHT -> {
            caches
                .find(CacheTypes.deliveryTestFlight, CacheIds.deliveryTestFlight(app.accountId, app.appId))
                ?.storeBuilds(app.key)
        }

        DeliveryStore.GOOGLE_PLAY -> {
            caches
                .find(CacheTypes.playVersionCodesSeen, CacheIds.playVersionCodesSeen(app.accountId, app.appId))
                ?.storeBuilds(app.key)
        }

        DeliveryStore.APP_DISTRIBUTION -> {
            caches
                .find(CacheTypes.deliveryAppDistribution, CacheIds.deliveryAppDistribution(app.accountId, app.appId))
                ?.storeBuilds(app.key)
        }
    }.orEmpty()
}
