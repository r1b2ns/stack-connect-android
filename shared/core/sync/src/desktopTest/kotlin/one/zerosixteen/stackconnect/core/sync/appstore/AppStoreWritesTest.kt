package one.zerosixteen.stackconnect.core.sync.appstore

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.AccountRules
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.sync.SyncFixture
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreMetadataRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** A change reaches App Store Connect once, whatever the taps, the retries and the answers that get lost. */
class AppStoreWritesTest {
    private val service = FakeAppStoreService()

    private fun test(block: suspend Fixture.() -> Unit) = runTest {
        SyncFixture(coroutineContext).use { fixture ->
            val account = fixture.account(ACCOUNT, ProviderType.APPLE)
            fixture.database.appStoreDao().saveApps(listOf(AppModel(APP, "Trailhead", "com.example.app", accountId = ACCOUNT).toEntity()))
            Fixture(fixture, account, service).block()
        }
    }

    private class Fixture(sync: SyncFixture, val account: AccountModel, service: FakeAppStoreService) {
        val apps = AppStoreAppRepository(sync.database.appStoreDao(), service, sync.annotations)
        val writer = AppStoreVersionWriter(service, apps)
        val submissions = AppStoreSubmissionRepository(service, apps)
        val metadata = AppStoreMetadataRepository(sync.caches, service)

        suspend fun stored(id: String) = apps.observeVersions(ACCOUNT, APP).first().firstOrNull { it.id == id }
    }

    @Test
    fun aDoubleTapSubmitsOnce() = test {
        val version = service.version("v1", AppStoreState.PREPARE_FOR_SUBMISSION)
        val answers = coroutineScope { List(2) { async { writer.submit(account, version) } }.awaitAll() }
        assertTrue(answers.all { it is Outcome.Success })
        assertEquals(listOf("submit v1"), service.writes)
        assertEquals(AppStoreState.WAITING_FOR_REVIEW, stored("v1")?.appStoreState)
    }

    @Test
    fun aLostAnswerIsLookedUpBeforeItIsAFailure() = test {
        val version = service.version("v1", AppStoreState.PENDING_DEVELOPER_RELEASE)
        service.lostAnswers = 1
        writer.release(account, version).getOrThrow()
        writer.release(account, version).getOrThrow()
        assertEquals(listOf("release v1"), service.writes)
    }

    @Test
    fun aRefusedChangeKeepsTheState() = test {
        val version = service.version("v1", AppStoreState.PENDING_DEVELOPER_RELEASE)
        service.failure = AppError.Forbidden()
        assertIs<AppError.Forbidden>(writer.release(account, version).errorOrNull())
        assertEquals(AppStoreState.PENDING_DEVELOPER_RELEASE, service.versions.single().appStoreState)
    }

    @Test
    fun aVersionThatMovedOnIsNotTouched() = test {
        val version = service.version("v1", AppStoreState.PENDING_DEVELOPER_RELEASE)
        service.set("v1", AppStoreState.REJECTED)
        val error = assertIs<AppError.Refused>(writer.release(account, version).errorOrNull())
        assertEquals(AppError.Refused.Reason.CHANGED_ELSEWHERE, error.reason)
        assertTrue(service.writes.isEmpty())
        assertEquals(AppStoreState.REJECTED, stored("v1")?.appStoreState)
    }

    @Test
    fun aDeletedVersionIsDeleted() = test {
        val version = service.version("v1", AppStoreState.PREPARE_FOR_SUBMISSION)
        apps.refreshVersions(ACCOUNT, APP).getOrThrow()
        repeat(2) { writer.delete(account, version).getOrThrow() }
        assertEquals(listOf("delete v1"), service.writes)
        assertNull(stored("v1"))
    }

    @Test
    fun onlyTheReviewOfThisVersionIsCanceled() = test {
        val ios = service.version("v1", AppStoreState.WAITING_FOR_REVIEW, AppPlatform.IOS)
        service.version("v2", AppStoreState.IN_REVIEW, AppPlatform.MAC_OS)
        service.submission("s2", "v2", "IN_REVIEW")
        service.submission("s1", "v1", "WAITING_FOR_REVIEW")
        writer.withdraw(account, ios).getOrThrow()
        assertEquals(listOf("discard s1"), service.writes)
        assertEquals(AppStoreState.DEVELOPER_REJECTED, stored("v1")?.appStoreState)
    }

    @Test
    fun anUnknownSubmissionIsNotGuessedAmongSeveral() = test {
        val version = service.version("v1", AppStoreState.WAITING_FOR_REVIEW)
        service.submission("s2", "v2", "IN_REVIEW")
        service.submission("s3", null, "WAITING_FOR_REVIEW")
        assertIs<AppError.Refused>(writer.withdraw(account, version).errorOrNull())
        assertTrue(service.writes.isEmpty())
        service.submissions.removeAt(0)
        writer.withdraw(account, version).getOrThrow()
        assertEquals(listOf("cancelReview"), service.writes)
    }

    @Test
    fun anAccountThatMayOnlyViewWritesNothing() = test {
        val version = service.version("v1", AppStoreState.PENDING_DEVELOPER_RELEASE)
        val viewer = account.copy(origin = AccountOrigin.IMPORTED, rules = AccountRules(version = listOf(AccountPermission.VIEW)))
        val editor = viewer.copy(rules = AccountRules(version = listOf(AccountPermission.EDIT)))
        val answers = listOf(
            writer.release(viewer, version),
            writer.reject(editor, version),
            writer.setPhasedRelease(viewer, "v1", PhasedReleaseStatus.ACTIVE),
            writer.create(editor, APP, AppPlatform.IOS, "2.0.0"),
            metadata.deleteScreenshot(viewer, "shot"),
            submissions.discard(editor, service.submission("s1", "v1", "IN_REVIEW")),
        )
        assertTrue(answers.all { (it.errorOrNull() as? AppError.Refused)?.reason == AppError.Refused.Reason.NOT_ALLOWED_BY_ACCOUNT })
        assertTrue(service.writes.isEmpty())
    }

    @Test
    fun aVersionWhoseAnswerGotLostIsNotCreatedTwice() = test {
        service.lostAnswers = 1
        assertEquals("2.0.0", writer.create(account, APP, AppPlatform.IOS, "2.0.0").getOrThrow().versionString)
        assertEquals(1, service.versions.size)
    }

    @Test
    fun aPhasedReleaseStartsOnce() = test {
        repeat(2) { writer.setPhasedRelease(account, "v1", PhasedReleaseStatus.ACTIVE).getOrThrow() }
        writer.setPhasedRelease(account, "v1", PhasedReleaseStatus.PAUSED).getOrThrow()
        assertEquals(listOf("phased create ACTIVE", "phased PAUSED"), service.writes)
        assertEquals(PhasedReleaseStatus.PAUSED, apps.observePhasedRelease(ACCOUNT, "v1").first()?.state)
        repeat(2) { writer.removePhasedRelease(account, "v1").getOrThrow() }
        assertEquals("phased delete", service.writes.last())
        assertEquals(3, service.writes.size)
        assertNull(apps.observePhasedRelease(ACCOUNT, "v1").first())
    }

    @Test
    fun aSubmissionIsDiscardedAndSubmittedOnce() = test {
        service.version("v1", AppStoreState.IN_REVIEW)
        val inReview = service.submission("s1", "v1", "IN_REVIEW")
        val draft = service.submission("s2", "v2", "READY_FOR_REVIEW")
        assertEquals(listOf("s2", "s1"), submissions.load(ACCOUNT, APP).getOrThrow().map { it.id })
        repeat(2) { submissions.discard(account, inReview).getOrThrow() }
        repeat(2) { submissions.submit(account, draft).getOrThrow() }
        assertEquals(listOf("discard s1", "submit s2"), service.writes)
    }

    @Test
    fun aSubmissionThatIsGoneCannotBeSubmitted() = test {
        val gone = service.submission("s1", "v1", "READY_FOR_REVIEW")
        service.submissions.clear()
        assertIs<AppError.Refused>(submissions.submit(account, gone).errorOrNull())
        submissions.discard(account, gone).getOrThrow()
        assertTrue(service.writes.isEmpty())
    }

    @Test
    fun anEmptyDraftSaysThatItCannotBeRemoved() = test {
        val draft = service.submission("s1", null, "READY_FOR_REVIEW")
        service.failure = AppError.Refused(AppError.Refused.Reason.SUBMISSION_NOT_REMOVABLE)
        val error = assertIs<AppError.Refused>(submissions.discard(account, draft).errorOrNull())
        assertEquals(AppError.Refused.Reason.SUBMISSION_NOT_REMOVABLE, error.reason)
    }

    @Test
    fun olderVersionsSurviveACutAnswer() = test {
        repeat(4) { service.version("v$it", AppStoreState.READY_FOR_SALE) }
        apps.refreshVersions(ACCOUNT, APP).getOrThrow()
        service.versions.removeAll { it.id == "v2" }
        service.limit = 2
        apps.refreshVersions(ACCOUNT, APP, limit = 2).getOrThrow()
        assertEquals(listOf("v3", "v1", "v0"), apps.observeVersions(ACCOUNT, APP).first().map { it.id })
        service.limit = null
        service.versions.removeAll { it.id == "v0" }
        apps.refreshVersions(ACCOUNT, APP).getOrThrow()
        assertEquals(listOf("v3", "v1"), apps.observeVersions(ACCOUNT, APP).first().map { it.id })
    }

    @Test
    fun theStoredTextsFollowAChange() = test {
        metadata.refreshLocalizations(ACCOUNT, "v1").getOrThrow()
        metadata.updateLocalization(account, "v1", AppStoreLocalizationModel("en", keywords = "trail")).getOrThrow()
        val texts = metadata.observeLocalizations(ACCOUNT, "v1").first().orEmpty()
        assertEquals("trail" to "Walk", texts.first { it.id == "en" }.let { it.keywords to it.description })
        assertEquals(null, texts.first { it.id == "pt" }.keywords)
        metadata.updateLocalization(account, "v1", AppStoreLocalizationModel("en", supportUrl = "")).getOrThrow()
        val after = metadata.observeLocalizations(ACCOUNT, "v1").first().orEmpty()
        val cleared = after.first { it.id == "en" }
        assertEquals(null to "trail", cleared.supportUrl to cleared.keywords)
    }

    @Test
    fun theDateOfAScheduledReleaseIsStored() = test {
        val version = service.version("v1", AppStoreState.PREPARE_FOR_SUBMISSION)
        apps.refreshVersions(ACCOUNT, APP).getOrThrow()
        val date = Instant.parse("2026-02-01T15:00:00Z")
        writer.update(account, version, releaseType = "SCHEDULED", earliestReleaseDate = date).getOrThrow()
        assertEquals("SCHEDULED" to date, stored("v1")?.let { it.releaseType to it.earliestReleaseDate })
        writer.update(account, version, copyright = "2026 Northwind").getOrThrow()
        assertEquals(date, stored("v1")?.earliestReleaseDate)
    }
}

private const val ACCOUNT = "team"
private const val APP = "app"
