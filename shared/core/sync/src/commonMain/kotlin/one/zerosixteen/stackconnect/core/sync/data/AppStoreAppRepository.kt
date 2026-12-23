package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.AppEntity
import one.zerosixteen.stackconnect.core.database.AppStoreDao
import one.zerosixteen.stackconnect.core.database.AppStoreVersionEntity
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.database.unlessAccountIsGone
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.platformIcons
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.sync.appstore.withVersions
import kotlin.time.Instant

/**
 * The App Store Connect apps, as last read. Observe first, then refresh: the flows answer at once with what is stored
 * and again with what a refresh or a sync brings. A failed refresh leaves the stored data alone.
 */
class AppStoreAppRepository(
    private val dao: AppStoreDao,
    private val connections: AccountConnections,
    private val annotations: AppAnnotations,
) {
    /** Every account, archived apps included. */
    fun observeApps(): Flow<List<AppModel>> = dao.observeApps().annotated()

    fun observeApps(accountId: String): Flow<List<AppModel>> = dao.observeApps(accountId).annotated()

    fun observeApp(accountId: String, appId: String): Flow<AppModel?> =
        combine(dao.observeApp(accountId, appId), annotations.observe()) { app, own -> app?.toModel()?.annotated(own) }

    fun observeVersions(accountId: String, appId: String): Flow<List<AppStoreVersionModel>> =
        dao.observeVersions(accountId, appId).map { rows -> rows.map(AppStoreVersionEntity::toModel) }

    fun observeBuild(accountId: String, versionId: String): Flow<BuildModel?> =
        dao.observeBuild(accountId, versionId).map { it?.toModel() }

    fun observePhasedRelease(accountId: String, versionId: String): Flow<PhasedReleaseModel?> =
        dao.observePhasedRelease(accountId, versionId).map { it?.toModel() }

    /** By version id. */
    fun observePhasedReleases(): Flow<Map<String, PhasedReleaseModel>> =
        dao.observePhasedReleases().map { rows -> rows.associate { it.versionId to it.toModel() } }

    /** Also updates what the lists show of the app. Asks for one icon per platform only if some is missing. */
    suspend fun refreshVersions(accountId: String, appId: String): Outcome<Unit> = storageOutcome {
        val connection = connections.appStore(accountId).getOrThrow()
        val versions = connection.versions(appId).getOrThrow().sortedByDescending { it.createdDate ?: Instant.DISTANT_PAST }
        saveUnlessGone { dao.replaceVersions(accountId, appId, versions.map { it.toEntity(accountId) }) }
        val app = dao.apps(accountId).firstOrNull { it.appId == appId }?.toModel()
        if (app != null) saveUnlessGone { dao.saveApps(listOf(app.withVersions(versions, app.platformIcons).toEntity())) }
    }

    suspend fun refreshBuild(accountId: String, versionId: String): Outcome<BuildModel?> = storageOutcome {
        val build = connections
            .appStore(accountId)
            .getOrThrow()
            .currentBuild(versionId)
            .getOrThrow()
        if (build != null) saveUnlessGone { dao.saveBuilds(listOf(build.toEntity(accountId, versionId))) }
        build
    }

    suspend fun refreshPhasedRelease(accountId: String, versionId: String): Outcome<PhasedReleaseModel?> = storageOutcome {
        val release = connections
            .appStore(accountId)
            .getOrThrow()
            .phasedRelease(versionId)
            .getOrThrow()
        savePhasedRelease(accountId, versionId, release)
        release
    }

    /** After a change the user made; `null` when the version has none any more. */
    suspend fun savePhasedRelease(accountId: String, versionId: String, release: PhasedReleaseModel?) = if (release == null) {
        dao.deletePhasedRelease(accountId, versionId)
    } else {
        saveUnlessGone { dao.savePhasedReleases(listOf(release.toEntity(accountId, versionId))) }
    }

    suspend fun setFavorite(app: AppModel, isFavorite: Boolean): Boolean = annotations.setFavorite(app.accountId, app.id, isFavorite)

    suspend fun setArchived(app: AppModel, isArchived: Boolean): Boolean = annotations.setArchived(app.accountId, app.id, isArchived)

    private fun Flow<List<AppEntity>>.annotated(): Flow<List<AppModel>> =
        combine(this, annotations.observe()) { rows, own -> rows.map { it.toModel().annotated(own) } }
}

/** The account may be deleted while its data arrives: then there is nothing to save. */
internal suspend fun saveUnlessGone(write: suspend () -> Unit) {
    val _ = unlessAccountIsGone(write)
}
