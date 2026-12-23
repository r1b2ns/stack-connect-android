package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.FirebaseProjectModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.codeRepositoryIdsMatch

/**
 * Something of the user that a project can hold.
 *
 * @param detail its identifier: bundle id, package name, project id or path
 * @param isPinned in the list of its own account
 * @param isMissing the app does not have it, or the account may not see it: only what the link says is known
 */
data class ProjectCandidate(
    val item: StackProjectItem,
    val account: AccountModel,
    val title: String,
    val detail: String? = null,
    val iconUrl: String? = null,
    val isPrivate: Boolean = false,
    val isArchived: Boolean = false,
    val isPinned: Boolean = false,
    val isMissing: Boolean = false,
)

/** What one account offers. [items] is `null` while nothing was ever read from it. */
data class ProjectItemSection(val account: AccountModel, val items: List<ProjectCandidate>?)

/** Everything the accounts hold, as the app has it stored. */
class ProjectItems(val accounts: List<AccountModel>, all: List<ProjectCandidate>, private val unread: Set<String>) {
    private val all = all.sortedWith(ProjectRules.accountOrder)
    private val byItem = this.all.associateBy { it.item }

    /** By service, then account, then name, without what the user archived. */
    val candidates: List<ProjectCandidate> get() = all.filterNot { it.isArchived }

    /** Every account, in the same order. */
    val sections: List<ProjectItemSection> by lazy {
        val byAccount = candidates.groupBy { it.account.id }
        accounts
            .sortedWith(compareBy<AccountModel> { it.providerType.sectionOrder }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            .map { account -> ProjectItemSection(account, byAccount[account.id].orEmpty().takeIf { account.id !in unread }) }
    }

    /** `null` when its account is not on this device, or when this version cannot read the link. */
    fun resolve(item: StackProjectItem): ProjectCandidate? {
        val account = accounts.firstOrNull { it.id == item.accountId && it.providerType == item.provider } ?: return null
        return stored(item) ?: ProjectCandidate(item, account, item.nameInLink, item.identifier, isMissing = true)
    }

    /** With the link as the project has it: it can be written another way than the repository is now. */
    private fun stored(item: StackProjectItem): ProjectCandidate? = byItem[item]
        ?: (item as? StackProjectItem.Repository)?.let { link ->
            val found = all.firstOrNull { (it.item as? StackProjectItem.Repository)?.isSame(link) == true }
            found?.copy(item = item)
        }

    companion object {
        val Empty = ProjectItems(emptyList(), emptyList(), emptySet())
    }
}

private val StackProjectItem.nameInLink: String
    get() = when (this) {
        is StackProjectItem.Repository -> path.trimEnd('/').substringAfterLast('/')
        else -> externalRef.orEmpty()
    }

/** The number of an app says nothing, and its bundle id is not in the link. */
private val StackProjectItem.identifier: String? get() = externalRef.takeIf { this !is StackProjectItem.AppStoreApp }

private fun StackProjectItem.Repository.isSame(other: StackProjectItem.Repository) =
    accountId == other.accountId && codeRepositoryIdsMatch("${host.raw}:$path", "${other.host.raw}:${other.path}")

/** What the accounts hold that a project can link, as last read from the services. */
class ProjectInventory(
    private val accounts: AccountRepository,
    private val appStore: AppStoreAppRepository,
    private val play: PlayAppRepository,
    private val repositories: CodeRepositoryRepository,
    private val firebase: FirebaseProjectRepository,
    private val connections: AccountConnections,
) {
    /** Stored data only: it never waits for the network. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(): Flow<ProjectItems> = accounts.accounts.distinctUntilChanged().flatMapLatest { all ->
        val byId = all.associateBy { it.id }
        combine(appStoreApps(byId), playApps(byId), repositories(byId), firebaseProjects(all)) { apps, playApps, repositories, projects ->
            val read = projects.flatMap { (account, own) -> own.orEmpty().map { it.candidate(account) } }
            ProjectItems(
                accounts = all,
                all = apps + playApps + repositories + read,
                unread = projects.filterValues { it == null }.keys.mapTo(mutableSetOf()) { it.id },
            )
        }
    }

    /** With the Firebase projects as they are at Google now. Those of an account that cannot be asked are as last read. */
    suspend fun candidates(): List<ProjectCandidate> = coroutineScope {
        accounts
            .all()
            .filter { it.providerType == ProviderType.FIREBASE }
            .map { async { refreshFirebaseProjects(it.id) } }
            .awaitAll()
        observe().first().candidates
    }

    suspend fun refreshFirebaseProjects(accountId: String): Outcome<Unit> = firebase.refreshProjects(accountId)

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

    /** Takes the pin off an item in the list of its account. Firebase projects have none there. */
    suspend fun unpinInItsList(item: StackProjectItem): Outcome<Unit> = storageOutcome {
        when (item) {
            is StackProjectItem.AppStoreApp -> {
                appStore
                    .observeApps()
                    .first()
                    .firstOrNull { it.accountId == item.accountId && it.id == item.appId }
                    ?.let { appStore.setFavorite(it, isFavorite = false) }
            }

            is StackProjectItem.GooglePlayApp -> {
                play.setFavorite(item.accountId, item.packageName, isFavorite = false)
            }

            is StackProjectItem.Repository -> {
                repositories
                    .observeAll()
                    .first()
                    .firstOrNull {
                        it.accountId == item.accountId &&
                            codeRepositoryIdsMatch(it.repository.id, "${item.host.raw}:${item.path}")
                    }?.let { repositories.setFavorite(item.accountId, it.repository.id, isFavorite = false).getOrThrow() }
            }

            is StackProjectItem.FirebaseProject, is StackProjectItem.Unknown -> {
                Unit
            }
        }
    }.map { }

    private fun appStoreApps(accounts: Map<String, AccountModel>) = appStore.observeApps().map { apps ->
        apps.mapNotNull { app ->
            val account = accounts[app.accountId]?.takeIf { it.allowsApp(app.bundleId) } ?: return@mapNotNull null
            ProjectCandidate(
                item = StackProjectItem.AppStoreApp(account.id, app.id),
                account = account,
                title = app.name,
                detail = app.bundleId,
                iconUrl = app.iconUrl,
                isArchived = app.isArchived,
                isPinned = app.isFavorite,
            )
        }
    }

    private fun playApps(accounts: Map<String, AccountModel>) = play.observeApps().map { apps ->
        apps.mapNotNull { (accountId, app) ->
            val account = accounts[accountId]?.takeIf { it.allowsApp(app.packageName) } ?: return@mapNotNull null
            ProjectCandidate(
                item = StackProjectItem.GooglePlayApp(account.id, app.packageName),
                account = account,
                title = app.displayName,
                detail = app.packageName,
                iconUrl = app.iconUrl,
                isArchived = app.isArchived,
                isPinned = app.isFavorite,
            )
        }
    }

    private fun repositories(accounts: Map<String, AccountModel>) = repositories.observeAll().map { all ->
        all.mapNotNull { entry ->
            val account = accounts[entry.accountId] ?: return@mapNotNull null
            val repository = entry.repository
            ProjectCandidate(
                item = StackProjectItem.Repository(account.id, repository.host, repository.fullPath),
                account = account,
                title = repository.name,
                detail = repository.fullPath,
                isPrivate = repository.visibility == CodeRepositoryVisibility.PRIVATE,
                isArchived = entry.isArchived,
                isPinned = entry.isFavorite,
            )
        }
    }

    private fun firebaseProjects(accounts: List<AccountModel>): Flow<Map<AccountModel, List<FirebaseProjectModel>?>> {
        val own = accounts.filter { it.providerType == ProviderType.FIREBASE }
        if (own.isEmpty()) return flowOf(emptyMap())
        return combine(own.map { account -> firebase.observeProjects(account.id).map { account to it } }) { it.toMap() }
    }

    private fun FirebaseProjectModel.candidate(account: AccountModel) =
        ProjectCandidate(StackProjectItem.FirebaseProject(account.id, projectId), account, displayName, projectId)

    private companion object {
        const val MAX_FIREBASE_PROJECTS = 12
    }
}
