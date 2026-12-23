package one.zerosixteen.stackconnect.core.sync.appstore

import kotlinx.coroutines.yield
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.ReviewSubmissionModel
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import java.lang.reflect.Proxy
import kotlin.time.Instant

/** App Store Connect in memory, for one app. It counts what is written and can lose its answers. */
internal class FakeAppStoreService(private val connection: FakeConnection = FakeConnection()) : AccountConnections by unused() {
    val versions get() = connection.versions
    val submissions get() = connection.submissions
    val writes get() = connection.writes
    var lostAnswers by connection::lostAnswers
    var failure by connection::failure
    var limit by connection::limit

    override suspend fun appStore(accountId: String): Outcome<AppStoreConnection> = Outcome.Success(connection)

    fun version(id: String, state: AppStoreState, platform: AppPlatform = AppPlatform.IOS): AppStoreVersionModel {
        val created = Instant.fromEpochSeconds(versions.size.toLong())
        val version = AppStoreVersionModel(id, platform, state, versionString = "1.$id", createdDate = created, appId = "app")
        versions += version
        return version
    }

    fun submission(id: String, versionId: String?, state: String) =
        ReviewSubmissionModel(id, "app", state = state, versionId = versionId).also { submissions += it }

    fun set(id: String, state: AppStoreState) = connection.set(id, state)

    internal class FakeConnection : AppStoreConnection by unused() {
        val versions = mutableListOf<AppStoreVersionModel>()
        val submissions = mutableListOf<ReviewSubmissionModel>()
        val writes = mutableListOf<String>()
        var lostAnswers = 0
        var failure: AppError? = null
        var limit: Int? = null
        private var phased: PhasedReleaseModel? = null

        fun set(id: String, state: AppStoreState) = versions.replaceAll { if (it.id == id) it.copy(appStoreState = state) else it }

        private suspend fun <T> write(name: String, change: () -> T): Outcome<T> {
            yield()
            failure?.let { return Outcome.Failure(it) }
            writes += name
            val value = change()
            return if (lostAnswers-- > 0) Outcome.Failure(AppError.Network()) else Outcome.Success(value)
        }

        override suspend fun versions(appId: String, limit: Int): Outcome<List<AppStoreVersionModel>> {
            yield()
            return Outcome.Success(versions.sortedByDescending { it.createdDate }.take(this.limit ?: limit))
        }

        override suspend fun createVersion(appId: String, platform: AppPlatform, version: String) = write("create $version") {
            AppStoreVersionModel("new", platform, AppStoreState.PREPARE_FOR_SUBMISSION, versionString = version, appId = appId)
                .also { versions += it }
        }

        override suspend fun updateVersion(
            id: String,
            versionString: String?,
            copyright: String?,
            releaseType: String?,
            earliestReleaseDate: Instant?,
        ) = write("update $id") { }

        override suspend fun submitForReview(appId: String, versionId: String, platform: AppPlatform?) =
            write("submit $versionId") { set(versionId, AppStoreState.WAITING_FOR_REVIEW) }

        override suspend fun releaseVersion(versionId: String) =
            write("release $versionId") { set(versionId, AppStoreState.READY_FOR_SALE) }

        override suspend fun rejectVersion(versionId: String) =
            write("reject $versionId") { set(versionId, AppStoreState.DEVELOPER_REJECTED) }

        override suspend fun deleteVersion(id: String) = write("delete $id") {
            val _ = versions.removeAll { it.id == id }
        }

        override suspend fun cancelReview(appId: String) =
            write("cancelReview") { versions.replaceAll { it.copy(appStoreState = AppStoreState.DEVELOPER_REJECTED) } }

        override suspend fun reviewSubmissions(appId: String): Outcome<List<ReviewSubmissionModel>> = Outcome.Success(submissions.toList())

        override suspend fun submitReviewSubmission(id: String) = write("submit $id") { move(id, "WAITING_FOR_REVIEW") }

        override suspend fun discardReviewSubmission(id: String) = write("discard $id") {
            submissions.first { it.id == id }.versionId?.let { set(it, AppStoreState.DEVELOPER_REJECTED) }
            move(id, "COMPLETE")
        }

        private fun move(id: String, state: String) = submissions.replaceAll { if (it.id == id) it.copy(state = state) else it }

        override suspend fun phasedRelease(versionId: String): Outcome<PhasedReleaseModel?> = Outcome.Success(phased)

        override suspend fun createPhasedRelease(versionId: String, state: PhasedReleaseStatus) =
            write("phased create ${state.raw}") { PhasedReleaseModel("p", state).also { phased = it } }

        override suspend fun updatePhasedRelease(id: String, state: PhasedReleaseStatus) =
            write("phased ${state.raw}") { PhasedReleaseModel(id, state).also { phased = it } }

        override suspend fun deletePhasedRelease(id: String) = write("phased delete") { phased = null }

        override suspend fun localizations(versionId: String): Outcome<List<AppStoreLocalizationModel>> =
            Outcome.Success(listOf(AppStoreLocalizationModel("en", "en-US", "Walk"), AppStoreLocalizationModel("pt", "pt-BR", "Ande")))

        override suspend fun updateLocalization(localization: AppStoreLocalizationModel) = write("text ${localization.id}") { }
    }
}

/** Whatever a test does not expect to be called. */
internal inline fun <reified T> unused(): T =
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ -> error("${method.name} is not used") } as T
