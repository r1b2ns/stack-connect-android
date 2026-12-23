package one.zerosixteen.stackconnect.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class AppStoreRulesTest {
    private val now = Instant.parse("2026-01-15T12:00:00Z")

    @Test
    fun bucketsOfStates() {
        assertTrue(AppStoreState.PENDING_DEVELOPER_RELEASE.isReviewPending)
        assertFalse(AppStoreState.PENDING_DEVELOPER_RELEASE.isInReviewBucket)
        assertTrue(AppStoreState.PROCESSING_FOR_APP_STORE.isInReviewBucket)
        assertEquals(
            setOf(AppStoreState.PENDING_DEVELOPER_RELEASE, AppStoreState.ACCEPTED, AppStoreState.READY_FOR_SALE),
            AppStoreState.entries.filter { it.isAwaitingReleaseEligible }.toSet(),
        )
    }

    @Test
    fun theNewestBuildWithAnIconWinsPerPlatform() {
        val builds = listOf(
            BuildModel("undated", platform = "IOS", iconUrl = "undated"),
            BuildModel("old", platform = "IOS", iconUrl = "old", uploadedDate = now - 2.days),
            BuildModel("new", platform = "IOS", iconUrl = "new", uploadedDate = now),
            BuildModel("mac", platform = "MAC_OS", iconUrl = "", uploadedDate = now),
            BuildModel("other", platform = "WATCH", iconUrl = "watch", uploadedDate = now),
        )
        assertEquals(mapOf(AppPlatform.IOS to "new"), builds.platformIcons())
    }

    @Test
    fun aProfileBelongsToTheCertificateThatEndsWithItOrToTheOnlyOne() {
        fun certificate(id: String, end: Instant, type: String = "DISTRIBUTION") =
            CertificateModel(id, id, id, type, expirationDate = end)

        fun profile(id: String, type: String, end: Instant, state: String = "ACTIVE") =
            ProvisioningProfileModel(id, id, type, state, expirationDate = end)
        val first = certificate("first", now + 10.days)
        val second = certificate("second", now + 90.days)
        val development = certificate("development", now - 1.days, "DEVELOPMENT")
        val snapshot = AppleSigningAssetsSnapshot(
            accountId = "a",
            certificates = listOf(first, second, development),
            profiles = listOf(
                profile("same day", "IOS_APP_STORE", now + 10.days + 35.hours),
                profile("unknown", "MAC_APP_STORE", now + 50.days),
                profile("only one", "IOS_APP_DEVELOPMENT", now + 50.days, "INVALID"),
                profile("invalid", "IOS_APP_STORE", now + 90.days, "INVALID"),
            ),
            attemptedAt = now,
        )
        assertEquals(listOf("same day"), snapshot.profilesSignedBy(first, now).map { it.id })
        assertEquals(emptyList(), snapshot.profilesSignedBy(second, now).map { it.id })
        assertEquals(listOf("only one"), snapshot.profilesSignedBy(development, now).map { it.id })
    }

    @Test
    fun rolloutsAreReadOnlyWhenThereIsOneToFollow() {
        val published = listOf(GooglePlayReleaseSummaryModel("production", "1.0", GooglePlayReleaseLifecycleState.Published, listOf("10")))
        val draft = listOf(GooglePlayReleaseSummaryModel("production", "1.0", GooglePlayReleaseLifecycleState.Draft, listOf("10")))
        assertFalse(shouldReadRollouts(null, draft, now))
        assertTrue(shouldReadRollouts(null, published, now))
        val staged = GooglePlayRolloutRelease("production", listOf("10"), status = GooglePlayReleaseStatus.IN_PROGRESS)
        val snapshot = GooglePlayRolloutSnapshot("a", "p", now - 31.minutes, published.publishedReleaseIds(), listOf(staged))
        assertTrue(shouldReadRollouts(snapshot, published, now))
        assertFalse(shouldReadRollouts(snapshot.copy(checkedAt = now - 29.minutes), published, now))
        val done = snapshot.copy(releases = listOf(staged.copy(status = GooglePlayReleaseStatus.COMPLETED)))
        assertFalse(shouldReadRollouts(done, published, now))
        assertTrue(shouldReadRollouts(done.copy(publishedReleaseIds = emptyList()), published, now))
    }

    @Test
    fun reviewsRotateThroughLargeAccounts() {
        val packages = listOf("a", "b", "c", "d", "e")
        assertEquals(listOf("a", "b", "c") to 3, reviewRotation(packages, 0, 3))
        assertEquals(listOf("d", "e", "a") to 1, reviewRotation(packages, 3, 3))
        assertEquals(packages to 0, reviewRotation(packages, 9, 10))
        assertEquals(emptyList<String>() to 0, reviewRotation(emptyList(), 2, 3))
    }
}
