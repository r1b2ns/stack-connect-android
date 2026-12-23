package one.zerosixteen.stackconnect.core.backup

import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.backup.transfer.TransferCredentialReader
import one.zerosixteen.stackconnect.core.backup.transfer.TransferCredentials
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.CiPushSubscriptionEntity
import one.zerosixteen.stackconnect.core.database.PushHookEntity
import one.zerosixteen.stackconnect.core.database.RecordAnnotationEntity
import one.zerosixteen.stackconnect.core.database.ReplyTemplateEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AuthenticatorAccount
import one.zerosixteen.stackconnect.core.model.BackupGooglePlayRevenueDTO
import one.zerosixteen.stackconnect.core.model.BackupPushAppDTO
import one.zerosixteen.stackconnect.core.model.BackupPushPlayApp
import one.zerosixteen.stackconnect.core.model.BackupWatchedRepositoryDTO
import one.zerosixteen.stackconnect.core.model.HomeWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetLayout
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookKind
import one.zerosixteen.stackconnect.core.model.RecordAnnotation
import one.zerosixteen.stackconnect.core.model.RecordStorageKey
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.preferences.PreferenceKey
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.secrets.Base32
import one.zerosixteen.stackconnect.core.sync.data.AppAnnotations
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome
import java.util.Base64
import kotlin.time.Clock

/**
 * @param accountIds the accounts to export, `null` for all. What belongs to an account in the other parts goes only with it.
 * @param hasAccounts whether the accounts themselves go
 */
data class BackupSelection(
    val dataItems: Set<BackupDataItem> = BackupDataItem.entries.toSet(),
    val hasAccounts: Boolean = true,
    val accountIds: Set<String>? = null,
) {
    val isEmpty: Boolean get() = !hasAccounts && dataItems.isEmpty()
}

/** What went into the file, and what could not. */
data class BackupExportSummary(
    val exportedAccountIds: List<String> = emptyList(),
    /** They go without their sign-in. */
    val personalLoginAccountIds: List<String> = emptyList(),
    /** Left out: nothing usable is stored for them. */
    val missingCredentialAccountIds: List<String> = emptyList(),
    /** Their projects go with their initials. */
    val missingPhotoCount: Int = 0,
)

class BackupSnapshot(val payload: BackupPayload, val summary: BackupExportSummary)

/** Reads what a backup carries. Nothing that belongs to this device goes: hooks, tokens, caches, markers. */
class BackupSnapshotBuilder(
    private val stores: BackupStores,
    private val credentials: TransferCredentialReader,
    private val appVersion: String,
    private val clock: Clock,
) {
    private val database get() = stores.database

    /** Fails when something stored cannot be read: a backup with holes would look complete. */
    suspend fun build(
        selection: BackupSelection,
        isProtected: Boolean,
        progress: (BackupExportEvent) -> Unit = {},
    ): Outcome<BackupSnapshot> = storageOutcome {
        val selected = stores.accounts.all().filter { selection.accountIds?.contains(it.id) ?: true }
        val accounts = if (selection.hasAccounts) {
            reading(progress, BackupExportStep.ACCOUNTS, { it.entries.size }) { accounts(selected) }
        } else {
            null
        }
        // What belongs to an account that is left out stays behind too.
        val scope = accounts?.entries?.map { it.account.id } ?: selected.map { it.id }
        val scopeAccounts = selected.filter { it.id in scope }

        suspend fun <T : Any> part(item: BackupDataItem, step: BackupExportStep, count: (T) -> Int, read: suspend () -> T): T? =
            if (item in selection.dataItems) reading(progress, step, count, read) else null

        val projects = part(BackupDataItem.PROJECTS, BackupExportStep.PROJECTS, { it.section.projects.size }, ::projects)
        val home = part(BackupDataItem.HOME, BackupExportStep.HOME, {
            (it.nowLayout?.widgets?.size ?: 0) + (it.widgetConfigurations?.size ?: 0)
        }, ::home)
        val marks = part(BackupDataItem.FAVORITES, BackupExportStep.FAVORITES, Marks::count) { marks(scopeAccounts) }
        val push = part(BackupDataItem.PUSH, BackupExportStep.PUSH, { it.watchedRepositories.size }) { push(scopeAccounts) }
        val codes = part(BackupDataItem.AUTHENTICATOR, BackupExportStep.AUTHENTICATOR, { it.size }, ::codes)
        val preferences = part(BackupDataItem.PREFERENCES, BackupExportStep.PREFERENCES, { it.replyTemplates.size }) { preferences(scope) }

        val sections = BackupSections(
            accounts?.entries,
            projects?.section,
            home,
            marks?.annotations,
            push,
            marks?.repositories,
            codes,
            preferences,
        )
        val payload = BackupPayload(
            createdAt = clock.now(),
            appVersion = appVersion,
            passwordProtected = isProtected,
            sections = sections,
            profile = stores.preferences.get(PreferenceKeys.onboardingProfile).takeIf { it in BackupPayload.profiles },
        )
        val summary = accounts?.summary ?: BackupExportSummary()
        BackupSnapshot(payload, summary.copy(missingPhotoCount = projects?.missingPhotos ?: 0))
    }

    private suspend fun <T : Any> reading(
        progress: (BackupExportEvent) -> Unit,
        step: BackupExportStep,
        count: (T) -> Int,
        read: suspend () -> T,
    ): T {
        progress(BackupExportEvent.Started(step))
        return read().also { progress(BackupExportEvent.Finished(step, count(it))) }
    }

    private class Accounts(val entries: List<BackupAccountEntry>, val summary: BackupExportSummary)

    private suspend fun accounts(accounts: List<AccountModel>): Accounts {
        val withoutSignIn = mutableListOf<String>()
        val missing = mutableListOf<String>()
        val entries = accounts.mapNotNull { account ->
            when (val read = credentials.read(account)) {
                is TransferCredentials.Available -> {
                    BackupAccountEntry(BackupAccount(account), read.values, needsSignIn = false)
                }

                TransferCredentials.PersonalLogin -> {
                    withoutSignIn += account.id
                    BackupAccountEntry(BackupAccount(account), needsSignIn = true)
                }

                TransferCredentials.Missing -> {
                    missing += account.id
                    null
                }
            }
        }
        return Accounts(entries, BackupExportSummary(entries.map { it.account.id }, withoutSignIn, missing))
    }

    private class Projects(val section: BackupProjects, val missingPhotos: Int)

    private suspend fun projects(): Projects {
        val photos = mutableMapOf<String, BackupPhoto>()
        var missing = 0
        val projects = database.projectDao().observeAll().first().map { it.toModel() }.map { project ->
            val icon = when (val icon = project.icon) {
                is StackProjectIcon.Photo -> {
                    val bytes = stores.photos.read(icon.fileName)
                    if (bytes == null) missing++ else photos[fileUuid(project.id)] = BackupPhoto.of(bytes)
                    BackupProjectIcon(if (bytes == null) BackupProjectIcon.INITIALS else BackupProjectIcon.PHOTO)
                }

                StackProjectIcon.Initials -> {
                    BackupProjectIcon(BackupProjectIcon.INITIALS)
                }

                is StackProjectIcon.Symbol -> {
                    BackupProjectIcon(BackupProjectIcon.SYMBOL, symbol = icon.name)
                }

                is StackProjectIcon.App -> {
                    BackupProjectIcon(BackupProjectIcon.APP, item = icon.item)
                }

                null -> {
                    null
                }
            }
            project.toBackup(icon)
        }
        val groups = database.projectDao().observeGroups().first().map {
            val group = it.toModel()
            BackupProjectGroup(fileUuid(group.id), group.name, group.createdAt, group.sortIndex)
        }
        return Projects(BackupProjects(groups, projects, photos), missing)
    }

    private fun StackProject.toBackup(icon: BackupProjectIcon?) = BackupProject(
        id = fileUuid(id),
        name = name,
        items = items,
        createdAt = createdAt,
        sortIndex = sortIndex,
        favoriteItems = favoriteItems,
        color = color?.raw,
        description = description,
        groupId = groupId?.let(::fileUuid),
        icon = icon,
    )

    private suspend fun home(): BackupHome {
        val layout = stores.preferences.json<NowWidgetLayout>(PreferenceKeys.nowWidgetLayout)
        return BackupHome(
            nowLayout = layout?.let { now ->
                BackupNowLayout(now.version, now.widgets.filter { it.kind != NowWidgetKind.UNKNOWN }.map(::BackupNowWidget))
            },
            widgetConfigurations = stores.preferences
                .json<List<HomeWidgetConfiguration>>(PreferenceKeys.homeWidgetConfigurations)
                ?.filter { it.kind != HomeWidgetKind.UNKNOWN }
                ?.map { it.copy(id = fileUuid(it.id)) },
            collapsedAccountGroupIds = stores.preferences.get(PreferenceKeys.collapsedAccountGroupIds).sorted(),
        )
    }

    private class Marks(val annotations: BackupAnnotations, val repositories: List<BackupCodeRepository>) {
        val count: Int get() = annotations.records.size + annotations.appFlags.size + repositories.size
    }

    private suspend fun marks(accounts: List<AccountModel>): Marks {
        val providers = accounts.associate { it.id to it.providerType }
        val own = database
            .recordAnnotationDao()
            .all()
            .map(RecordAnnotationEntity::toModel)
            .filter { it.accountId in providers }
        val (repositories, records) = own.partition { it.storageKey == RecordStorageKey.CODE_REPOSITORY }
        val apps = records.filter { it.storageKey == RecordStorageKey.STORE_APP && (it.isFavorite || it.isArchived) }
        val annotations = BackupAnnotations(
            records = records.map(RecordAnnotation::toBackup),
            appFlags = apps.mapNotNull { mark -> providers.getValue(mark.accountId).store?.let { mark.toAppFlags(it) } },
            firebaseMenuOrders = stores.caches.observeAll(CacheTypes.firebaseMenuOrder).first().map {
                BackupFirebaseMenuOrder(it.projectId, it.orderedItems)
            },
            analyticsReports = accounts.filter { it.providerType == ProviderType.APPLE }.flatMap { analyticsReports(it.id) },
        )
        return Marks(annotations, repositories.mapNotNull(RecordAnnotation::toRepository))
    }

    private suspend fun analyticsReports(accountId: String): List<BackupAnalyticsReports> =
        database.appStoreDao().apps(accountId).mapNotNull { app ->
            val favorites = stores.preferences.get(PreferenceKeys.analyticsFavorites(app.appId))
            val hidden = stores.preferences.get(PreferenceKeys.analyticsHidden(app.appId))
            BackupAnalyticsReports(app.appId, favorites.sorted(), hidden.sorted()).takeIf { favorites.isNotEmpty() || hidden.isNotEmpty() }
        }

    private suspend fun push(accounts: List<AccountModel>): BackupPush {
        val ids = accounts.map { it.id }
        val playIds = accounts.filter { it.providerType == ProviderType.GOOGLE_PLAY }.map { it.id }
        val withAlerts = stores.accounts.releaseAlertAccountIds.first()
        val hooks = database
            .pushDao()
            .observeHooks()
            .first()
            .map(PushHookEntity::toModel)
            .filter { it.accountId in ids }
        return BackupPush(
            alertCategories = stores.preferences.storedAlertCategories(),
            googlePlayReleaseAlerts = playIds.map { BackupReleaseAlerts(it, isOn = it in withAlerts) },
            watchedRepositories = database
                .pushDao()
                .observeSubscriptions()
                .first()
                .map(CiPushSubscriptionEntity::toModel)
                .filter { it.accountId in ids }
                .map { BackupWatchedRepositoryDTO(it.accountId, it.host, it.repositoryId, it.repositoryName, it.scope) },
            appStoreApps = hooks.appsOf(PushHookKind.APP_STORE),
            appStoreRevenueApps = hooks.appsOf(PushHookKind.APP_STORE_REVENUE),
            googlePlayRevenue = hooks.filter { it.kind == PushHookKind.GOOGLE_PLAY_REVENUE }.map { hook ->
                BackupGooglePlayRevenueDTO(hook.accountId, hook.apps.map { BackupPushPlayApp(it.appId, it.name) }, hook.categories)
            },
        )
    }

    private fun List<PushHook>.appsOf(kind: PushHookKind): List<BackupPushAppDTO> = filter { it.kind == kind }
        .flatMap { hook -> hook.apps.map { BackupPushAppDTO(hook.accountId, it.appId) } }
        .distinct()
        .sortedWith(compareBy({ it.accountId }, { it.appId }))

    private suspend fun codes(): List<BackupCode> = stores.authenticator
        .all()
        .getOrThrow()
        .mapNotNull(AuthenticatorAccount::toBackup)

    private suspend fun preferences(accountIds: List<String>): BackupPreferences = with(stores.preferences) {
        BackupPreferences(
            preReviewChecklistEnabled = stored(PreferenceKeys.preReviewChecklistEnabled),
            analyticsEnabled = stored(PreferenceKeys.analyticsEnabled),
            appLockEnabled = stored(PreferenceKeys.appLockEnabled),
            appLockInterval = stored(PreferenceKeys.appLockInterval),
            authenticatorHideCodes = stored(PreferenceKeys.authenticatorHideCodes),
            authenticatorGroupByLinkedAccount = stored(PreferenceKeys.authenticatorGroupByLinkedAccount),
            networkAuditRetentionDays = stored(PreferenceKeys.networkAuditRetentionDays),
            networkAuditFullBodies = stored(PreferenceKeys.networkAuditFullBodies),
            replyTemplates = database
                .replyTemplateDao()
                .all()
                .map(ReplyTemplateEntity::toModel)
                .filter { it.accountId in accountIds }
                .map(::BackupReplyTemplate),
        )
    }
}

private suspend inline fun <reified T> PreferenceStore.json(key: PreferenceKey<String>): T? =
    get(key).ifEmpty { null }?.let { text ->
        try {
            StackJson.decodeFromString<T>(text)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

private val ProviderType.store: String?
    get() = when (this) {
        ProviderType.APPLE -> BackupAppFlags.APP_STORE
        ProviderType.GOOGLE_PLAY -> BackupAppFlags.GOOGLE_PLAY
        else -> null
    }

private fun RecordAnnotation.externalId(): String? =
    recordId.removePrefix(AppAnnotations.recordId(accountId, "")).takeIf { it != recordId }

private fun RecordAnnotation.toBackup() =
    BackupRecord(storageKey, recordId, accountId, isFavorite, isArchived, sortIndex, menuOrder, updatedAt)

private fun RecordAnnotation.toAppFlags(store: String): BackupAppFlags? =
    externalId()?.let { BackupAppFlags(store, accountId, it, isFavorite, isArchived) }

private fun RecordAnnotation.toRepository(): BackupCodeRepository? =
    externalId()?.let { BackupCodeRepository(accountId, it, isFavorite, isArchived, sortIndex) }

/** `null` for a key that gives no codes here either. */
private fun AuthenticatorAccount.toBackup(): BackupCode? = Base32.decodeOrNull(secret)?.let { key ->
    BackupCode(
        id = fileUuid(id),
        issuer = issuer,
        accountName = accountName,
        secret = Base64.getEncoder().encodeToString(key),
        algorithm = algorithm.raw,
        digits = digits,
        period = period.toDouble(),
        sortOrder = sortOrder,
        linkedAccountId = linkedAccountId,
        createdAt = createdAt,
    )
}
