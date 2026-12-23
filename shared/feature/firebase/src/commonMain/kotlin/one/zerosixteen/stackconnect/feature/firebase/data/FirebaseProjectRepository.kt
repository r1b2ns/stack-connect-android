package one.zerosixteen.stackconnect.feature.firebase.data

import io.github.r1b2ns.stackcore.FirebaseAppConfigFile
import io.github.r1b2ns.stackcore.FirebaseAppKind
import io.github.r1b2ns.stackcore.FirebasePlatformApp
import io.github.r1b2ns.stackcore.FirebaseProjectInfo
import io.github.r1b2ns.stackcore.FirebaseProjectState
import io.github.r1b2ns.stackcore.NewFirebaseApp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.toAppError
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.FirebaseAppModel
import one.zerosixteen.stackconnect.core.model.FirebaseAppPlatform
import one.zerosixteen.stackconnect.core.model.FirebaseAppsCache
import one.zerosixteen.stackconnect.core.model.FirebaseProjectModel
import one.zerosixteen.stackconnect.core.model.FirebaseProjectStatus
import one.zerosixteen.stackconnect.core.model.FirebaseProjectsCache
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome
import one.zerosixteen.stackconnect.feature.firebase.common.isUncertain

/** One platform whose apps could not be read. Those of the others are there. */
class PlatformFailure(val platform: FirebaseAppPlatform, val error: AppError)

/**
 * The projects of a Firebase account and the apps registered in each, kept as last read so that they show at once. Every
 * change goes to Google first.
 */
class FirebaseProjectRepository(
    private val caches: CacheStore,
    private val accounts: AccountRepository,
    private val connections: AccountConnections,
) {
    /** By name, only those the account may see; `null` until they are read once. */
    fun observeProjects(accountId: String): Flow<List<FirebaseProjectModel>?> =
        combine(
            accounts.observe(accountId),
            caches.observe(CacheTypes.firebaseProjects, CacheIds.firebaseProjects(accountId)),
        ) { account, cache ->
            cache?.projects?.filter { account?.allowsApp(it.projectId) != false }
        }

    fun observeProject(accountId: String, projectId: String): Flow<FirebaseProjectModel?> =
        observeProjects(accountId).map { projects -> projects?.firstOrNull { it.projectId == projectId } }.distinctUntilChanged()

    suspend fun refreshProjects(accountId: String): Outcome<Unit> = storageOutcome {
        val projects = connections
            .firebase(accountId)
            .getOrThrow()
            .projects()
            .getOrThrow()
        val _ = caches.save(
            CacheTypes.firebaseProjects,
            CacheIds.firebaseProjects(accountId),
            FirebaseProjectsCache(projects.map { it.toModel() }),
            accountId,
        )
    }

    /** By platform, then name; `null` until they are read once. */
    fun observeApps(accountId: String, projectId: String): Flow<List<FirebaseAppModel>?> =
        caches.observe(CacheTypes.firebaseApps, CacheIds.firebaseApps(accountId, projectId)).map { it?.apps }

    fun observeApp(accountId: String, projectId: String, appId: String): Flow<FirebaseAppModel?> =
        observeApps(accountId, projectId).map { apps -> apps?.firstOrNull { it.appId == appId } }.distinctUntilChanged()

    /** Answers the platforms that failed. Their apps stay as they were read before. */
    suspend fun refreshApps(accountId: String, projectId: String): Outcome<List<PlatformFailure>> = storageOutcome {
        val result = connections
            .firebase(accountId)
            .getOrThrow()
            .apps(projectId)
            .getOrThrow()
        val failures = result.failures.map { PlatformFailure(it.kind.platform, it.error.toAppError()) }
        val failed = failures.map { it.platform }
        val stored = observeApps(accountId, projectId).first().orEmpty().filter { it.platform in failed }
        saveApps(accountId, projectId, stored + result.apps.map { it.toModel() })
        failures
    }

    /**
     * Registers an app. When the answer gets lost the apps are read again: a new one that fits is the one that was asked
     * for. Without it the result stays unknown, because Google creates apps in the background.
     */
    suspend fun createApp(accountId: String, projectId: String, app: NewFirebaseApp): Outcome<Unit> = storageOutcome {
        val connection = connections.firebase(accountId).getOrThrow()
        val before = observeApps(accountId, projectId).first()?.mapTo(mutableSetOf()) { it.appId }
        settled(connection.createApp(projectId, app)) {
            val apps = readApps(accountId, projectId)
            apps != null && before != null && apps.any { it.appId !in before && it.fits(app) }
        }
    }

    suspend fun renameApp(accountId: String, projectId: String, app: FirebaseAppModel, name: String): Outcome<Unit> = storageOutcome {
        val connection = connections.firebase(accountId).getOrThrow()
        settled(connection.renameApp(projectId, app.platform.kind, app.appId, name)) {
            readApps(accountId, projectId)?.any { it.appId == app.appId && it.displayName == name } == true
        }
        changeApps(accountId, projectId) { apps -> apps.map { if (it.appId == app.appId) it.copy(displayName = name) else it } }
    }

    suspend fun removeApp(accountId: String, projectId: String, app: FirebaseAppModel): Outcome<Unit> = storageOutcome {
        val connection = connections.firebase(accountId).getOrThrow()
        settled(connection.removeApp(projectId, app.platform.kind, app.appId)) {
            readApps(accountId, projectId)?.none { it.appId == app.appId } == true
        }
        changeApps(accountId, projectId) { apps -> apps.filterNot { it.appId == app.appId } }
    }

    suspend fun configFile(accountId: String, projectId: String, app: FirebaseAppModel): Outcome<FirebaseAppConfigFile> = storageOutcome {
        connections
            .firebase(accountId)
            .getOrThrow()
            .configFile(projectId, app.platform.kind, app.appId)
            .getOrThrow()
    }

    /** `null` when they cannot all be read: what is missing from a part of them proves nothing. */
    private suspend fun readApps(accountId: String, projectId: String): List<FirebaseAppModel>? {
        val failures = refreshApps(accountId, projectId).getOrNull() ?: return null
        return if (failures.isEmpty()) observeApps(accountId, projectId).first() else null
    }

    private suspend fun changeApps(accountId: String, projectId: String, change: (List<FirebaseAppModel>) -> List<FirebaseAppModel>) {
        observeApps(accountId, projectId).first()?.let { saveApps(accountId, projectId, change(it)) }
    }

    private suspend fun saveApps(accountId: String, projectId: String, apps: List<FirebaseAppModel>) {
        val sorted = apps.sortedWith(compareBy<FirebaseAppModel> { it.platform }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayName })
        val _ = caches.save(CacheTypes.firebaseApps, CacheIds.firebaseApps(accountId, projectId), FirebaseAppsCache(sorted), accountId)
    }
}

/** Throws the failure of a change, unless [isDone] finds it made after its answer got lost. */
internal suspend fun <T> settled(outcome: Outcome<T>, isDone: suspend () -> Boolean) {
    val error = outcome.errorOrNull() ?: return
    if (!error.isUncertain) throw error
    if (!isDone()) throw AppError.Refused(Reason.RESULT_UNKNOWN)
}

private fun FirebaseAppModel.fits(app: NewFirebaseApp): Boolean = when (app) {
    is NewFirebaseApp.Ios -> platform == FirebaseAppPlatform.IOS && identifier == app.bundleId
    is NewFirebaseApp.Android -> platform == FirebaseAppPlatform.ANDROID && identifier == app.packageName
    is NewFirebaseApp.Web -> platform == FirebaseAppPlatform.WEB && (app.displayName == null || displayName == app.displayName)
}

private fun FirebaseProjectInfo.toModel() = FirebaseProjectModel(
    projectId = projectId,
    displayName = displayName,
    state = when (state) {
        FirebaseProjectState.ACTIVE -> FirebaseProjectStatus.ACTIVE
        FirebaseProjectState.DELETED -> FirebaseProjectStatus.DELETED
        FirebaseProjectState.UNKNOWN -> FirebaseProjectStatus.UNKNOWN
    },
    projectNumber = projectNumber,
    locationId = locationId,
    storageBucket = storageBucket,
)

private fun FirebasePlatformApp.toModel() = FirebaseAppModel(appId, kind.platform, displayName, identifier)

private val FirebaseAppKind.platform: FirebaseAppPlatform
    get() = when (this) {
        FirebaseAppKind.IOS -> FirebaseAppPlatform.IOS
        FirebaseAppKind.ANDROID -> FirebaseAppPlatform.ANDROID
        FirebaseAppKind.WEB -> FirebaseAppPlatform.WEB
    }

internal val FirebaseAppPlatform.kind: FirebaseAppKind
    get() = when (this) {
        FirebaseAppPlatform.IOS -> FirebaseAppKind.IOS
        FirebaseAppPlatform.ANDROID -> FirebaseAppKind.ANDROID
        FirebaseAppPlatform.WEB -> FirebaseAppKind.WEB
        FirebaseAppPlatform.UNKNOWN -> throw AppError.Unsupported()
    }
