package one.zerosixteen.stackconnect.core.backup

import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.model.AuthenticatorAccount
import one.zerosixteen.stackconnect.core.model.BackupPendingPush
import one.zerosixteen.stackconnect.core.model.BackupPushAppDTO
import one.zerosixteen.stackconnect.core.model.HomeWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.model.OtpAlgorithm
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.model.ReplyTemplateModel
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.preferences.PreferenceKey
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.secrets.Base32
import java.util.Base64

/** What belongs to the app that runs the import. */
interface BackupHost {
    /** Whether the device has a screen lock for the app lock to ask for. */
    suspend fun canLockApp(): Boolean

    /** Through the analytics service, which also applies it. */
    suspend fun setAnalyticsEnabled(isEnabled: Boolean)

    suspend fun onProfileRestored(profile: String)
}

/** Home, push, two-factor codes and settings. */
internal class SettingsRestorer(private val stores: BackupStores, private val host: BackupHost) {
    private val preferences = stores.preferences

    suspend fun restoreProfile(profile: String, run: RestoreRun) {
        preferences.set(PreferenceKeys.onboardingProfile, profile)
        host.onProfileRestored(profile)
        run.report = run.report.copy(restoredProfile = profile)
    }

    /** The layout of the backup takes the place of the one here. */
    suspend fun restoreHome(home: BackupHome, run: RestoreRun): Boolean {
        val projectIds = stores.database
            .projectDao()
            .projectIds()
            .associateBy(::fileUuid)
        val now = home.nowLayout?.toModel()?.let { layout -> layout to layout.widgets.mapNotNull { it.local(run, projectIds) } }
        val widgets = home.widgetConfigurations?.filter { it.kind != HomeWidgetKind.UNKNOWN }
        val localWidgets = widgets?.mapNotNull { it.local(run) }
        val dropped = (now?.let { (layout, kept) -> layout.widgets.size - kept.size } ?: 0) +
            (widgets.orEmpty().size - localWidgets.orEmpty().size)
        run.report = run.report.copy(droppedWidgets = dropped)
        return run.write {
            replace(PreferenceKeys.nowWidgetLayout, now?.let { (layout, kept) -> StackJson.encodeToString(layout.copy(widgets = kept)) })
            replace(PreferenceKeys.homeWidgetConfigurations, localWidgets?.let { StackJson.encodeToString(it) })
            preferences.set(PreferenceKeys.collapsedAccountGroupIds, home.collapsedAccountGroupIds.toSet())
        }
    }

    // The default is what the other device had.
    private suspend fun replace(key: PreferenceKey<String>, value: String?) =
        if (value == null) preferences.remove(key) else preferences.set(key, value)

    private fun NowWidgetConfiguration.local(run: RestoreRun, projectIds: Map<String, String>): NowWidgetConfiguration? =
        when (val pinned = target) {
            is NowWidgetTarget.FirebaseProject -> run.accountId(pinned.accountId)?.let { copy(target = pinned.copy(accountId = it)) }
            is NowWidgetTarget.Project -> copy(target = pinned.copy(id = projectIds[fileUuid(pinned.id)] ?: pinned.id))
            null -> this
        }

    private fun HomeWidgetConfiguration.local(run: RestoreRun): HomeWidgetConfiguration? {
        val pinned = firebaseProject ?: return this
        return run.accountId(pinned.accountId)?.let { copy(firebaseProject = pinned.copy(accountId = it)) }
    }

    /** The hooks are of the device that made them: the push feature makes them again from what is left waiting. */
    suspend fun restorePush(push: BackupPush, run: RestoreRun): Boolean {
        val repositories = push.knownRepositories
        val pending = BackupPendingPush(
            alertCategories = push.alertCategories,
            watchedRepositories = repositories.mapNotNull { watched ->
                run.accountId(watched.accountId)?.let { watched.copy(accountId = it) }
            },
            appStoreApps = push.appStoreApps.local(run),
            appStoreRevenueApps = push.appStoreRevenueApps.local(run),
            googlePlayRevenue = push.googlePlayRevenue.mapNotNull { play ->
                run.accountId(play.accountId)?.let { play.copy(accountId = it) }
            },
        )
        val hasPending = pending != BackupPendingPush()
        run.report = run.report.copy(
            droppedWatchedRepositories = repositories.size - pending.watchedRepositories.size,
            hasPendingPush = hasPending,
        )
        return run.write {
            PushAlertCategory.entries.forEach { category ->
                val isOn = push.alertCategories?.get(category.raw) ?: return@forEach
                preferences.set(PreferenceKeys.pushAlertCategory(category.raw, category.isOnByDefault), isOn)
            }
            push.googlePlayReleaseAlerts.forEach { alerts ->
                run.accountId(alerts.accountId)?.let { stores.database.accountDao().setPlayReleaseAlerts(it, alerts.isOn) }
            }
            if (hasPending) stores.caches.save(CacheTypes.backupPendingPush, CacheIds.BACKUP_PENDING_PUSH, pending, accountId = null)
        }
    }

    private fun List<BackupPushAppDTO>.local(run: RestoreRun) =
        mapNotNull { app -> run.accountId(app.accountId)?.let { app.copy(accountId = it) } }

    /** A code of the same id is replaced, the others stay. */
    suspend fun restoreCodes(codes: List<BackupCode>, run: RestoreRun): Boolean {
        val stored = when (val read = stores.authenticator.all()) {
            is Outcome.Failure -> return run.count(read)
            is Outcome.Success -> read.value.map { it.id }.associateBy(::fileUuid)
        }
        val accounts = codes.mapNotNull { code -> code.toModel(stored[fileUuid(code.id)] ?: code.id, run) }
        return accounts.isEmpty() || run.count(stores.authenticator.save(accounts))
    }

    private fun BackupCode.toModel(id: String, run: RestoreRun): AuthenticatorAccount? {
        val key = try {
            Base64.getDecoder().decode(secret)
        } catch (_: IllegalArgumentException) {
            return null
        }
        return AuthenticatorAccount(
            id = id,
            issuer = issuer,
            accountName = accountName,
            secret = Base32.encode(key),
            algorithm = OtpAlgorithm.entries.first { it.raw == algorithm },
            digits = digits,
            period = period.toInt(),
            sortOrder = sortOrder,
            linkedAccountId = linkedAccountId?.let(run::accountId),
            createdAt = createdAt,
        )
    }

    suspend fun restorePreferences(section: BackupPreferences, run: RestoreRun): Boolean {
        val templates = section.replyTemplates.mapNotNull { template ->
            run.accountId(template.accountId)?.let {
                ReplyTemplateModel(template.id, it, template.title, template.body, template.createdAt, template.updatedAt)
            }
        }
        val areSettingsSaved = run.write {
            restoreAppLock(section, run)
            section.analyticsEnabled?.let { host.setAnalyticsEnabled(it) }
            setIfPresent(PreferenceKeys.preReviewChecklistEnabled, section.preReviewChecklistEnabled)
            setIfPresent(PreferenceKeys.authenticatorHideCodes, section.authenticatorHideCodes)
            setIfPresent(PreferenceKeys.authenticatorGroupByLinkedAccount, section.authenticatorGroupByLinkedAccount)
            setIfPresent(PreferenceKeys.networkAuditRetentionDays, section.networkAuditRetentionDays)
            setIfPresent(PreferenceKeys.networkAuditFullBodies, section.networkAuditFullBodies)
        }
        val areTemplatesSaved = templates.isEmpty() || run.write {
            templates.forEach { stores.database.replyTemplateDao().save(it.toEntity()) }
        }
        return areSettingsSaved && areTemplatesSaved
    }

    private suspend fun restoreAppLock(section: BackupPreferences, run: RestoreRun) {
        setIfPresent(PreferenceKeys.appLockInterval, section.appLockInterval)
        val isOn = section.appLockEnabled ?: return
        // Without a screen lock nobody could open the app again.
        val canApply = !isOn || host.canLockApp()
        if (canApply) preferences.set(PreferenceKeys.appLockEnabled, isOn)
        run.report = run.report.copy(appLockNotApplied = !canApply, turnedOnAppLock = isOn && canApply)
    }

    private suspend fun <T : Any> setIfPresent(key: PreferenceKey<T>, value: T?) {
        if (value != null) preferences.set(key, value)
    }
}
