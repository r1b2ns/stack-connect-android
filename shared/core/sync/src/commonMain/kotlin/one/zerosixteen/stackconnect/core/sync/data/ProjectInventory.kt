package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.firebase.visibleTo

/**
 * Something of the user that a project can hold.
 *
 * @param detail its identifier: bundle id, package name, project id or path
 */
data class ProjectCandidate(
    val item: StackProjectItem,
    val account: AccountModel,
    val title: String,
    val detail: String? = null,
    val iconUrl: String? = null,
    val isPrivate: Boolean = false,
)

/**
 * Everything the accounts hold that a project can link, without what the user archived: the stores and the repositories as
 * last synced, the Firebase projects from the service, since the app does not keep them.
 */
class ProjectInventory(
    private val accounts: AccountRepository,
    private val appStore: AppStoreAppRepository,
    private val play: PlayAppRepository,
    private val repositories: CodeRepositoryRepository,
    private val connections: AccountConnections,
) {
    /** By service, then account, then name. An account whose Firebase projects cannot be read has none. */
    suspend fun candidates(): List<ProjectCandidate> {
        val all = accounts.all()
        val byId = all.associateBy { it.id }
        val stored = appStoreApps(byId) + playApps(byId) + repositories(byId)
        return (stored + firebaseProjects(all.filter { it.providerType == ProviderType.FIREBASE })).sortedWith(order)
    }

    /**
     * The bundle ids and package names of the apps registered in Firebase projects. Only of the first ones: it asks the
     * service about each, for no more than a hint.
     */
    suspend fun registeredApps(candidates: List<ProjectCandidate>): Map<StackProjectItem, List<String>> = coroutineScope {
        candidates
            .mapNotNull { it.item as? StackProjectItem.FirebaseProject }
            .take(MAX_FIREBASE_PROJECTS)
            .map { item ->
                async {
                    val apps = connections
                        .firebase(item.accountId)
                        .getOrNull()
                        ?.apps(item.projectId)
                        ?.getOrNull()
                        ?.apps
                    item to apps.orEmpty().mapNotNull { it.identifier }
                }
            }.awaitAll()
            .filter { it.second.isNotEmpty() }
            .toMap()
    }

    private suspend fun appStoreApps(accounts: Map<String, AccountModel>) = appStore.observeApps().first().mapNotNull { app ->
        val account = accounts[app.accountId]?.takeIf { !app.isArchived && it.allowsApp(app.bundleId) } ?: return@mapNotNull null
        ProjectCandidate(StackProjectItem.AppStoreApp(account.id, app.id), account, app.name, app.bundleId, app.iconUrl)
    }

    private suspend fun playApps(accounts: Map<String, AccountModel>) = play.observeApps().first().mapNotNull { (accountId, app) ->
        val account = accounts[accountId]?.takeIf { !app.isArchived && it.allowsApp(app.packageName) } ?: return@mapNotNull null
        ProjectCandidate(
            StackProjectItem.GooglePlayApp(account.id, app.packageName),
            account,
            app.displayName,
            app.packageName,
            app.iconUrl,
        )
    }

    private suspend fun repositories(accounts: Map<String, AccountModel>) = repositories.observeAll().first().mapNotNull { entry ->
        val account = accounts[entry.accountId]?.takeIf { !entry.isArchived } ?: return@mapNotNull null
        val repository = entry.repository
        ProjectCandidate(
            StackProjectItem.Repository(account.id, repository.host, repository.fullPath),
            account,
            repository.name,
            repository.fullPath,
            isPrivate = repository.visibility == CodeRepositoryVisibility.PRIVATE,
        )
    }

    private suspend fun firebaseProjects(accounts: List<AccountModel>): List<ProjectCandidate> = coroutineScope {
        accounts
            .map { account ->
                async {
                    val projects = connections
                        .firebase(account.id)
                        .getOrNull()
                        ?.projects()
                        ?.getOrNull()
                        .orEmpty()
                    projects.visibleTo(account).map { project ->
                        ProjectCandidate(
                            StackProjectItem.FirebaseProject(account.id, project.projectId),
                            account,
                            project.displayName,
                            project.projectId,
                        )
                    }
                }
            }.awaitAll()
            .flatten()
    }

    private companion object {
        const val MAX_FIREBASE_PROJECTS = 12

        val order = compareBy<ProjectCandidate> { it.item.provider.sectionOrder }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.account.name }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
    }
}

/** Stores first, then Firebase, then the code hosts. */
internal val ProviderType?.sectionOrder: Int
    get() = when (this) {
        ProviderType.APPLE -> 0
        ProviderType.GOOGLE_PLAY -> 1
        ProviderType.FIREBASE -> 2
        ProviderType.GITHUB -> 3
        ProviderType.GITLAB -> 4
        ProviderType.AZURE_DEV_OPS -> 5
        ProviderType.UNKNOWN, null -> 6
    }
