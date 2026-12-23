package one.zerosixteen.stackconnect.core.sync.appstore

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.database.AppEntity
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.database.unlessAccountIsGone
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppPlatformVersion
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.canView
import one.zerosixteen.stackconnect.core.model.isAwaitingReleaseEligible
import one.zerosixteen.stackconnect.core.model.isReviewPending
import one.zerosixteen.stackconnect.core.model.platformIcons
import one.zerosixteen.stackconnect.core.model.withMissingRules
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.sync.AccountRecords
import one.zerosixteen.stackconnect.core.sync.AccountSync
import one.zerosixteen.stackconnect.core.sync.SyncChange
import one.zerosixteen.stackconnect.core.sync.SyncMode
import one.zerosixteen.stackconnect.core.sync.data.AppAnnotations
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.annotated
import one.zerosixteen.stackconnect.core.sync.data.saveRead
import one.zerosixteen.stackconnect.core.sync.mapAtMost
import kotlin.time.Clock
import kotlin.time.Instant

/** The apps of an App Store Connect account, with their latest versions, reviews, phased releases and certificates. */
class AppStoreAccountSync(
    private val sources: AppStoreSources,
    private val database: StackDatabase,
    private val records: AccountRecords,
    private val annotations: AppAnnotations,
    private val signingAssets: SigningAssetsSync,
    private val clock: Clock,
) : AccountSync {
    override fun supports(provider: ProviderType) = provider == ProviderType.APPLE

    override suspend fun sync(account: AccountModel, mode: SyncMode): SyncChange = try {
        val source = sources.of(account.id).getOrThrow()
        source.validate().getOrThrow()
        syncApps(account, source, mode)
    } catch (error: AppError) {
        log.w { "An App Store Connect account failed: ${error::class.simpleName}" }
        if (AppStoreErrors.isPendingAgreement(error)) {
            database.accountDao().markPendingAgreements(account.id, clock.now().toEpochMilliseconds())
        }
        records.failed(account, error)
    }

    private suspend fun syncApps(account: AccountModel, source: AppStoreSource, mode: SyncMode): SyncChange {
        val remote = source.apps(account.id).getOrThrow().filter { account.allowsApp(it.bundleId) }
        val cached = database
            .appStoreDao()
            .apps(account.id)
            .map(AppEntity::toModel)
            .associateBy { it.id }
        val own = annotations.all()
        val apps = remote
            .map { app -> app.copy(accountId = account.id).withCached(cached[app.id]).annotated(own) }
            .mapAtMost(APPS_AT_ONCE) { app -> if (app.isArchived) app else AppDetails(source, mode).read(app) }
        if (!save(account, apps, cached.keys)) return SyncChange()

        val active = apps.filterNot { it.isArchived }
        savePhasedReleases(account, source, active)
        val newReviews = active
            .mapAtMost(AccountRecords.REVIEW_CALLS_AT_ONCE) { app ->
                val page = source.newestReviews(app.id, AccountRecords.REVIEWS_PER_APP).getOrNull().orEmpty()
                records.saveReviews(account.id, app.id, app.name, page)
            }.flatten()
        records.succeeded(account, apps.size)
        // Only a sync that went well says the agreements are accepted: another failure may hide them.
        database.accountDao().clearPendingAgreements(account.id)
        if (account.withMissingRules().canView(AccountRuleResource.PROVISIONING)) signingAssets.run(account.id, source)
        return SyncChange(
            statusChanges = active.mapNotNull { it.statusChange(cached[it.id]) },
            newReviews = newReviews,
            loadedApps = listOf(SyncChange.LoadedApps(ProviderType.APPLE, apps.size)),
        )
    }

    /** Also removes the apps that are gone or that the account may not see. `false` when the account itself is gone. */
    private suspend fun save(account: AccountModel, apps: List<AppModel>, cachedIds: Set<String>): Boolean {
        val dao = database.appStoreDao()
        val ids = apps.map { it.id }
        val isSaved = unlessAccountIsGone { dao.saveApps(apps.map(AppModel::toEntity)) }
        dao.deleteAppsExcept(account.id, ids)
        (cachedIds - ids.toSet()).forEach { appId ->
            dao.deleteVersions(account.id, appId)
            database.customerReviewDao().delete(account.id, appId)
        }
        return isSaved
    }

    private suspend fun savePhasedReleases(account: AccountModel, source: AppStoreSource, apps: List<AppModel>) {
        val dao = database.appStoreDao()
        val versionIds = apps
            .flatMap { app -> app.awaitingVersions.orEmpty() }
            .filter { it.appStoreState?.isAwaitingReleaseEligible == true }
            .mapNotNull { it.id }
            .distinct()
        versionIds.mapAtMost(APPS_AT_ONCE) { versionId ->
            source
                .phasedRelease(versionId)
                .onSuccess { release ->
                    if (release == null) {
                        dao.deletePhasedRelease(account.id, versionId)
                    } else {
                        unlessAccountIsGone { dao.savePhasedReleases(listOf(release.toEntity(account.id, versionId))) }
                    }
                }.onFailure { log.w { "A phased release was not read: ${it::class.simpleName}" } }
        }
    }

    /** What is not in the list of apps comes from their versions; until those are read, it stays as it was. */
    private fun AppModel.withCached(cached: AppModel?) = copy(
        platform = cached?.platform ?: platform,
        iconUrl = cached?.iconUrl,
        appStoreState = cached?.appStoreState,
        versionString = cached?.versionString,
        lastModifiedDate = cached?.lastModifiedDate,
        hasReviewPending = cached?.hasReviewPending ?: false,
        platformVersions = cached?.platformVersions,
        awaitingVersions = cached?.awaitingVersions,
    )

    private fun AppModel.statusChange(before: AppModel?): SyncChange.StatusChange? {
        val old = before?.appStoreState ?: return null
        val new = appStoreState ?: return null
        return if (old == new) null else SyncChange.StatusChange(accountId, id, name, new)
    }

    private inner class AppDetails(private val source: AppStoreSource, private val mode: SyncMode) {
        suspend fun read(app: AppModel): AppModel = coroutineScope {
            val icon = async { app.iconUrl ?: source.iconUrl(app.id).getOrNull() }
            val versions = source
                .versions(app.id)
                .onSuccess { save(app, it) }
                .getOrNull()
                .orEmpty()
                .sortedByDescending { it.createdDate ?: Instant.DISTANT_PAST }
            app.withVersions(versions, iconsPerPlatform(app, versions)).copy(iconUrl = icon.await())
        }

        private suspend fun save(app: AppModel, versions: List<AppStoreVersionModel>) = unlessAccountIsGone {
            database.appStoreDao().saveRead(app.accountId, app.id, versions, AppStoreAppRepository.NEWEST_VERSIONS)
        }

        /** An app with one platform has one icon, already read. The background sync asks only for icons it does not have. */
        private suspend fun iconsPerPlatform(app: AppModel, versions: List<AppStoreVersionModel>): Map<AppPlatform, String> {
            val platforms = versions.mapNotNullTo(mutableSetOf()) { it.platform }
            if (platforms.size < 2) return emptyMap()
            val known = app.platformIcons
            return if (mode == SyncMode.LIGHTWEIGHT && known.keys.containsAll(platforms)) {
                known
            } else {
                source
                    .builds(app.id)
                    .getOrNull()
                    .orEmpty()
                    .platformIcons()
            }
        }
    }

    private companion object {
        /** iOS has no limit. */
        const val APPS_AT_ONCE = 8
        val log = StackLog.tag("Sync")
    }
}

/** What an app shows of its versions, newest first. */
internal fun AppModel.withVersions(versions: List<AppStoreVersionModel>, icons: Map<AppPlatform, String>): AppModel {
    val latest = versions.firstOrNull() ?: return this
    val summaries = versions.mapNotNull { version ->
        version.platform?.let { AppPlatformVersion(it.raw, version.appStoreState, version.versionString, version.id, icons[it]) }
    }
    val state = latest.appStoreState ?: appStoreState
    return copy(
        appStoreState = state,
        versionString = latest.versionString ?: versionString,
        lastModifiedDate = latest.createdDate ?: lastModifiedDate,
        platform = latest.platform?.raw ?: platform,
        platformVersions = summaries.distinctBy { it.platform },
        awaitingVersions = summaries.filter { it.appStoreState?.isAwaitingReleaseEligible == true },
        hasReviewPending = state?.isReviewPending ?: false,
    )
}
