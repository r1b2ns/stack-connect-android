package one.zerosixteen.stackconnect.core.sync.appstore

import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import one.zerosixteen.stackconnect.core.resources.copy
import one.zerosixteen.stackconnect.core.resources.platform
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome
import kotlin.time.Instant

/**
 * Every change of an App Store version. Nothing runs twice: each change reads the state first, a version that is already
 * there is a success without a request, and one that moved on is `Refused(CHANGED_ELSEWHERE)`. The stored version follows.
 */
class AppStoreVersionWriter(private val connections: AccountConnections, private val apps: AppStoreAppRepository) {
    private val locks = WriteLocks()

    /** When the answer got lost, the version that was made meanwhile is the answer. */
    suspend fun create(account: AccountModel, appId: String, platform: AppPlatform, version: String): Outcome<AppStoreVersionModel> =
        storageOutcome {
            account.require(AccountModel::canAdd, VERSION)
            locks.withLock(account.id, appId, platform.raw, version) {
                val connection = connections.appStore(account.id).getOrThrow()
                when (val answer = connection.createVersion(appId, platform, version)) {
                    is Outcome.Success -> {
                        answer.value
                    }

                    is Outcome.Failure -> {
                        answer.error
                            .takeIf { it.isAmbiguous }
                            ?.let { connection.versions(appId).getOrNull() }
                            ?.firstOrNull { it.platform == platform && it.versionString == version }
                            ?: throw answer.error
                    }
                }
            }
        }

    suspend fun submit(account: AccountModel, version: AppStoreVersionModel): Outcome<Unit> =
        move(account, version, Move.SUBMIT) { submitForReview(version.appId, version.id, version.platform) }

    suspend fun release(account: AccountModel, version: AppStoreVersionModel): Outcome<Unit> =
        move(account, version, Move.RELEASE) { releaseVersion(version.id) }

    suspend fun reject(account: AccountModel, version: AppStoreVersionModel): Outcome<Unit> =
        move(account, version, Move.REJECT) { rejectVersion(version.id) }

    suspend fun delete(account: AccountModel, version: AppStoreVersionModel): Outcome<Unit> =
        move(account, version, Move.DELETE) { deleteVersion(version.id) }

    /**
     * Takes the version back from App Review. The service cancels "the review of the app", which can be the one of another
     * platform: so it is the submission of this version that goes, and the app-wide call only runs when it is the only one.
     */
    suspend fun withdraw(account: AccountModel, version: AppStoreVersionModel): Outcome<Unit> =
        move(account, version, Move.WITHDRAW) { withdraw(version) }

    private suspend fun AppStoreConnection.withdraw(version: AppStoreVersionModel): Outcome<Unit> {
        val open = when (val answer = reviewSubmissions(version.appId)) {
            is Outcome.Success -> answer.value.filter { it.state in withdrawable }
            is Outcome.Failure -> return answer
        }
        val own = open.firstOrNull { it.versionId == version.id }
        return when {
            own != null -> discardReviewSubmission(own.id)
            open.size > 1 -> Outcome.Failure(AppError.Refused(AppError.Refused.Reason.CHANGED_ELSEWHERE))
            version.appStoreState == AppStoreState.READY_FOR_REVIEW -> cancelSubmission(version.appId)
            else -> cancelReview(version.appId)
        }
    }

    /** `null` leaves a value as it is. */
    suspend fun update(
        account: AccountModel,
        version: AppStoreVersionModel,
        versionString: String? = null,
        copyright: String? = null,
        releaseType: String? = null,
        earliestReleaseDate: Instant? = null,
    ): Outcome<Unit> = storageOutcome {
        account.require(AccountModel::canEdit, VERSION)
        locks.withLock(account.id, version.id) {
            connections
                .appStore(account.id)
                .getOrThrow()
                .updateVersion(version.id, versionString, copyright, releaseType, earliestReleaseDate)
                .getOrThrow()
            apps.changeVersion(account.id, version) {
                it.copy(
                    versionString = versionString ?: it.versionString,
                    copyright = copyright ?: it.copyright,
                    releaseType = releaseType ?: it.releaseType,
                    earliestReleaseDate = earliestReleaseDate ?: it.earliestReleaseDate,
                )
            }
        }
    }

    suspend fun attachBuild(account: AccountModel, version: AppStoreVersionModel, build: BuildModel): Outcome<Unit> = storageOutcome {
        account.require(AccountModel::canEdit, VERSION)
        locks.withLock(account.id, version.id) {
            connections
                .appStore(account.id)
                .getOrThrow()
                .attachBuild(version.id, build.id)
                .getOrThrow()
            apps.saveBuild(account.id, version.id, build)
        }
    }

    /** Starts the phased release, pauses it, resumes it or ends it for everyone. */
    suspend fun setPhasedRelease(account: AccountModel, versionId: String, state: PhasedReleaseStatus): Outcome<PhasedReleaseModel> =
        storageOutcome {
            account.require(AccountModel::canEdit, VERSION)
            locks.withLock(account.id, versionId) {
                val connection = connections.appStore(account.id).getOrThrow()
                val current = connection.phasedRelease(versionId).getOrThrow()
                val answer = when {
                    current == null -> connection.createPhasedRelease(versionId, state)
                    current.state == state -> Outcome.Success(current)
                    else -> connection.updatePhasedRelease(current.id, state)
                }
                val release = when (answer) {
                    is Outcome.Success -> {
                        answer.value
                    }

                    is Outcome.Failure -> {
                        answer.error
                            .takeIf { it.isAmbiguous }
                            ?.let { connection.phasedRelease(versionId).getOrNull() }
                            ?.takeIf { it.state == state }
                            ?: throw answer.error
                    }
                }
                apps.savePhasedRelease(account.id, versionId, release)
                release
            }
        }

    /** Only before the version is released; afterwards the service refuses it. */
    suspend fun removePhasedRelease(account: AccountModel, versionId: String): Outcome<Unit> = storageOutcome {
        account.require(AccountModel::canEdit, VERSION)
        locks.withLock(account.id, versionId) {
            val connection = connections.appStore(account.id).getOrThrow()
            connection.phasedRelease(versionId).getOrThrow()?.let { release ->
                val error = connection.deletePhasedRelease(release.id).errorOrNull()
                if (error != null && error !is AppError.NotFound) throw error
            }
            apps.savePhasedRelease(account.id, versionId, null)
        }
    }

    private suspend fun move(
        account: AccountModel,
        version: AppStoreVersionModel,
        move: Move,
        write: suspend AppStoreConnection.() -> Outcome<Unit>,
    ): Outcome<Unit> = storageOutcome {
        account.require(if (move.deletes) AccountModel::canDelete else AccountModel::canEdit, VERSION)
        locks.withLock(account.id, version.id) {
            val connection = connections.appStore(account.id).getOrThrow()
            val before = connection.versions(version.appId, AppStoreAppRepository.ALL_VERSIONS).getOrThrow()
            val current = before.firstOrNull { it.id == version.id }
            if (move.isDone(current)) {
                apps.saveVersions(account.id, version.appId, before, AppStoreAppRepository.ALL_VERSIONS)
                return@withLock
            }
            if (current?.appStoreState !in move.from) {
                apps.saveVersions(account.id, version.appId, before, AppStoreAppRepository.ALL_VERSIONS)
                throw AppError.Refused(AppError.Refused.Reason.CHANGED_ELSEWHERE)
            }
            val error = connection.write().errorOrNull()
            val after = connection.versions(version.appId, AppStoreAppRepository.ALL_VERSIONS).getOrNull()
            val isDoneAnyway = error?.isAmbiguous == true && after != null && move.isDone(after.firstOrNull { it.id == version.id })
            if (error != null && !isDoneAnyway) throw error
            apps.saveVersions(
                account.id,
                version.appId,
                (after ?: before).settled(version.id, current?.appStoreState, move),
                AppStoreAppRepository.ALL_VERSIONS,
            )
        }
    }

    /** App Store Connect can answer with the old state for a moment after a change. */
    private fun List<AppStoreVersionModel>.settled(id: String, old: AppStoreState?, move: Move) = mapNotNull {
        when {
            it.id != id || it.appStoreState != old -> it
            move.to == null -> null
            else -> it.copy(appStoreState = if (old == AppStoreState.READY_FOR_REVIEW) AppStoreState.PREPARE_FOR_SUBMISSION else move.to)
        }
    }

    private enum class Move(
        val from: Set<AppStoreState>,
        val done: Set<AppStoreState>,
        /** `null` when the version is gone. */
        val to: AppStoreState?,
        val deletes: Boolean = false,
    ) {
        SUBMIT(
            from = setOf(AppStoreState.PREPARE_FOR_SUBMISSION, AppStoreState.DEVELOPER_REJECTED),
            done = setOf(AppStoreState.WAITING_FOR_REVIEW, AppStoreState.IN_REVIEW),
            to = AppStoreState.WAITING_FOR_REVIEW,
        ),
        WITHDRAW(
            from = setOf(AppStoreState.WAITING_FOR_REVIEW, AppStoreState.IN_REVIEW, AppStoreState.READY_FOR_REVIEW),
            done = setOf(AppStoreState.DEVELOPER_REJECTED, AppStoreState.PREPARE_FOR_SUBMISSION),
            to = AppStoreState.DEVELOPER_REJECTED,
        ),
        RELEASE(
            from = setOf(AppStoreState.PENDING_DEVELOPER_RELEASE),
            done = setOf(AppStoreState.PENDING_APPLE_RELEASE, AppStoreState.PROCESSING_FOR_APP_STORE, AppStoreState.READY_FOR_SALE),
            to = AppStoreState.PROCESSING_FOR_APP_STORE,
        ),
        REJECT(
            from = setOf(AppStoreState.PENDING_DEVELOPER_RELEASE),
            done = setOf(AppStoreState.DEVELOPER_REJECTED),
            to = AppStoreState.DEVELOPER_REJECTED,
            deletes = true,
        ),
        DELETE(from = setOf(AppStoreState.PREPARE_FOR_SUBMISSION), done = emptySet(), to = null, deletes = true),
        ;

        fun isDone(version: AppStoreVersionModel?): Boolean = if (to == null) version == null else version?.appStoreState in done
    }

    private companion object {
        val VERSION = AccountRuleResource.VERSION
        val withdrawable = setOf("READY_FOR_REVIEW", "WAITING_FOR_REVIEW", "IN_REVIEW", "UNRESOLVED_ISSUES")
    }
}
