package one.zerosixteen.stackconnect.core.push.hooks

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.deliveries.repositoryId
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.BackupGooglePlayRevenueDTO
import one.zerosixteen.stackconnect.core.model.BackupPendingPush
import one.zerosixteen.stackconnect.core.model.BackupPushAppDTO
import one.zerosixteen.stackconnect.core.model.BackupWatchedRepositoryDTO
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.push.relay.PushRelay
import one.zerosixteen.stackconnect.core.push.relay.RelayError

sealed interface PushReconnected {
    data object NothingPending : PushReconnected

    /** This device is not on the push service: it needs the permission to notify. */
    data object NeedsPermission : PushReconnected

    data object NeedsSubscription : PushReconnected

    data object NeedsService : PushReconnected

    /** @param remaining what could not be turned on yet */
    data class Done(val remaining: Int) : PushReconnected
}

/** Turns on again what a backup says was on. A webhook belongs to one device, so all of them are made anew. */
class PushReconnection(
    private val relay: PushRelay,
    private val sources: PushSources,
    private val keeper: HookKeeper,
    private val caches: CacheStore,
    private val database: StackDatabase,
) {
    private val log = StackLog.tag("Backup")
    private val running = Mutex()

    val isPending: Flow<Boolean> = caches.observe(CacheTypes.backupPendingPush, CacheIds.BACKUP_PENDING_PUSH).map {
        it != null &&
            !it.isEmpty
    }

    suspend fun reconnect(): PushReconnected = running.withLock {
        val pending = load()
        when {
            pending == null || pending.isEmpty -> PushReconnected.NothingPending
            relay.identity() == null -> PushReconnected.NeedsPermission
            else -> state() ?: turnOn(pending)
        }
    }

    /** `null` when alerts can be turned on. */
    private suspend fun state(): PushReconnected? = try {
        if (relay.status().canPush) null else PushReconnected.NeedsSubscription
    } catch (error: RelayError) {
        log.w { "Restored alerts wait: ${error.category}" }
        PushReconnected.NeedsService
    }

    private suspend fun turnOn(pending: BackupPendingPush): PushReconnected {
        val isSent = pending.alertCategories?.let { sendCategories(it) } ?: true
        val accounts = database
            .accountDao()
            .all()
            .map { it.toModel() }
            .associateBy { it.id }
        val left = BackupPendingPush(
            alertCategories = pending.alertCategories.takeIf { !isSent },
            // Without its account there is nothing left to follow.
            watchedRepositories = pending.watchedRepositories.filter { it.accountId in accounts && !follow(it) },
            appStoreApps = pending.appStoreApps.filter { app -> accounts.own(app.accountId)?.let { !enableAlerts(it, app) } ?: false },
            appStoreRevenueApps = pending.appStoreRevenueApps.filter { app ->
                accounts.own(app.accountId)?.let { !enableSales(it, app) } ?: false
            },
            googlePlayRevenue = pending.googlePlayRevenue.filter { play ->
                accounts.own(play.accountId)?.let { !enableSales(it, play) }
                    ?: false
            },
        )
        val remaining = left.withAdded(load(), since = pending)
        if (remaining.isEmpty) {
            caches.delete(CacheTypes.backupPendingPush, CacheIds.BACKUP_PENDING_PUSH)
        } else {
            val _ = caches.save(CacheTypes.backupPendingPush, CacheIds.BACKUP_PENDING_PUSH, remaining, accountId = null)
        }
        log.i { "Restored alerts turned on, ${remaining.size} still wait" }
        return PushReconnected.Done(remaining.size)
    }

    private fun Map<String, AccountModel>.own(id: String) = get(id)?.takeIf { it.origin == AccountOrigin.CREATED }

    private suspend fun sendCategories(raw: Map<String, Boolean>): Boolean {
        val categories = PushAlertCategory.entries.associateWith { raw[it.raw] ?: it.isOnByDefault }
        return attempt({ log.w { "Restored alert categories not sent: $it" } }) { val _ = keeper.setPreferences(categories) }
    }

    private suspend fun follow(watched: BackupWatchedRepositoryDTO): Boolean =
        attempt({ log.w { "A restored repository is not followed yet: $it" } }) {
            val known = database
                .codeRepositoryDao()
                .observe(watched.accountId)
                .first()
                .map { it.toModel() }
                .find { comparableRepositoryId(it.id) == comparableRepositoryId(watched.repositoryId) }
            val _ = sources.code.enable(watched.accountId, known ?: watched.repository(), watched.scope)
        }

    private fun BackupWatchedRepositoryDTO.repository() = CodeRepository(
        host = host,
        externalId = "",
        fullPath = repositoryName,
        name = repositoryName.substringAfterLast('/'),
        visibility = CodeRepositoryVisibility.PRIVATE,
    )

    private suspend fun enableAlerts(account: AccountModel, app: BackupPushAppDTO): Boolean {
        val hooks = sources.appStore.apps
            .first()
            .map { it.hook }
        if (hooks.any { it.accountId == app.accountId && it.apps.first().appId == app.appId }) return true
        // The first sync of the account has not brought the app yet.
        val target = target(app) ?: return false
        return attempt({ log.w { "Restored App Store alerts are not on yet: $it" } }) { val _ = sources.appStore.enable(account, target) }
    }

    private suspend fun enableSales(account: AccountModel, app: BackupPushAppDTO): Boolean {
        val hooks = sources.appStoreRevenue.hooks.first()
        if (hooks.any { it.accountId == app.accountId && it.apps.first().appId == app.appId }) return true
        val target = target(app) ?: return false
        // An app that reports to another server by now is left as it is.
        return attempt(
            { log.w { "Restored revenue alerts are not on yet: $it" } },
        ) { val _ = sources.appStoreRevenue.enable(account, target) }
    }

    private suspend fun enableSales(account: AccountModel, play: BackupGooglePlayRevenueDTO): Boolean {
        val isOn = sources.playRevenue.hooks
            .first()
            .any { it.accountId == play.accountId }
        if (isOn || play.apps.isEmpty()) return true
        val categories = PlayAlertKind.entries.associateWith { play.categories[it.raw] ?: it.isOnByDefault }
        return attempt({ log.w { "Restored Google Play revenue alerts are not on yet: $it" } }) {
            val _ = sources.playRevenue.enable(account, play.apps.map { PushHookApp(it.packageName, it.name) }, categories)
        }
    }

    private suspend fun target(app: BackupPushAppDTO): PushHookApp? = database
        .appStoreDao()
        .apps(app.accountId)
        .map { it.toModel() }
        .find { it.id == app.appId }
        ?.let { PushHookApp(it.id, it.name) }

    private suspend fun load(): BackupPendingPush? = caches.find(CacheTypes.backupPendingPush, CacheIds.BACKUP_PENDING_PUSH)
}

private val BackupPendingPush.size: Int
    get() = watchedRepositories.size + appStoreApps.size + appStoreRevenueApps.size + googlePlayRevenue.size +
        if (alertCategories == null) 0 else 1

private val BackupPendingPush.isEmpty: Boolean get() = size == 0

/** Another backup can have been restored while this ran. */
private fun BackupPendingPush.withAdded(latest: BackupPendingPush?, since: BackupPendingPush): BackupPendingPush {
    if (latest == null) return this
    return BackupPendingPush(
        alertCategories = if (latest.alertCategories != since.alertCategories) latest.alertCategories else alertCategories,
        watchedRepositories = watchedRepositories + (latest.watchedRepositories - since.watchedRepositories.toSet()),
        appStoreApps = appStoreApps + (latest.appStoreApps - since.appStoreApps.toSet()),
        appStoreRevenueApps = appStoreRevenueApps + (latest.appStoreRevenueApps - since.appStoreRevenueApps.toSet()),
        googlePlayRevenue = googlePlayRevenue + (latest.googlePlayRevenue - since.googlePlayRevenue.toSet()),
    )
}
