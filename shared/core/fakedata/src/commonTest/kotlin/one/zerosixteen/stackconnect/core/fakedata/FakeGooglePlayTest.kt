package one.zerosixteen.stackconnect.core.fakedata

import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.model.GooglePlayCommitOptions
import one.zerosixteen.stackconnect.core.model.GooglePlayGrantModel
import one.zerosixteen.stackconnect.core.model.GooglePlayLocalizedTextModel
import one.zerosixteen.stackconnect.core.model.GooglePlayNewRelease
import one.zerosixteen.stackconnect.core.model.GooglePlayNewReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChange
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseMetadataUpdate
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayUserInvite
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FakeGooglePlayTest {
    private val demo = FakeConnections()
    private val trailhead = "com.northwind.trailhead"
    private val developer = "1234567890"
    private val options = GooglePlayCommitOptions()

    @Test
    fun everythingAgreesWithTheSeeds() = runTest {
        val connection = demo.play()
        val seeded = demo.catalog.playApps(FakeAccountIds.GOOGLE_PLAY)

        assertEquals(seeded.map { it.app.packageName }, connection.apps().value.map { it.packageName })
        seeded.forEach { app ->
            val name = app.app.packageName
            assertEquals(app.details.details, connection.details(name).value)
            assertEquals(app.listings.listings, connection.listings(name).value)
            assertEquals(app.tracks.tracks, connection.tracks(name).value)
            assertEquals(app.app.iconUrl, connection.iconUrl(name).value)
            assertEquals(
                app.reviews.map { it.id }.toSet(),
                connection
                    .reviews(name, limit = 100)
                    .value.items
                    .map { it.id }
                    .toSet(),
            )
        }
        assertEquals(404, connection.details("com.example.unknown").status)
    }

    @Test
    fun releasesCoverEveryStateOfReview() = runTest {
        val connection = demo.play()
        val states = connection.apps().value.flatMap { app ->
            listOf("production", "beta", "alpha", "internal").flatMap { connection.releaseSummaries(app.packageName, it).value }
        }
        val expected = setOf<GooglePlayReleaseLifecycleState>(
            GooglePlayReleaseLifecycleState.Draft,
            GooglePlayReleaseLifecycleState.NotSentForReview,
            GooglePlayReleaseLifecycleState.InReview,
            GooglePlayReleaseLifecycleState.ApprovedNotPublished,
            GooglePlayReleaseLifecycleState.NotApproved,
            GooglePlayReleaseLifecycleState.Published,
        )
        assertEquals(expected, states.map { it.lifecycleState }.toSet())
        assertTrue(connection.releaseSummaries(trailhead, "alpha").value.isEmpty())
        assertTrue(connection.releaseSummaries(trailhead, "no-such-track").value.isEmpty())
    }

    @Test
    fun theQuotaCanBeUsedUp() = runTest {
        val connection = FakeConnections(FakeDataMode(isEnabled = true, simulatesPlayQuota = true)).play()
        assertIs<AppError.RateLimited>(connection.releaseSummaries(trailhead, "production").errorOrNull())
        assertTrue(connection.tracks(trailhead).value.isNotEmpty())
    }

    @Test
    fun aRolloutChangeIsThereOnTheNextRead() = runTest {
        val change = GooglePlayReleaseChange.SetRollout(listOf("4210"), 0.5)
        assertEquals(
            0.5,
            demo
                .play()
                .applyReleaseChange(trailhead, "production", change, options)
                .value.releases
                .first()
                .userFraction,
        )

        val production = demo
            .play()
            .tracks(trailhead)
            .value
            .first { it.track == "production" }
        assertEquals(0.5, production.releases.first().userFraction)
        val summary = demo
            .play()
            .releaseSummaries(trailhead, "production")
            .value
            .first { it.versionCodes == listOf("4210") }
        assertEquals(GooglePlayReleaseLifecycleState.InReview, summary.lifecycleState)

        demo.play().applyReleaseChange(trailhead, "production", GooglePlayReleaseChange.Halt(listOf("4210")), options).value
        demo.play().applyReleaseChange(trailhead, "production", GooglePlayReleaseChange.Resume(listOf("4210")), options).value
        val complete = GooglePlayReleaseChange.Complete(listOf("4210"))
        val track = demo.play().applyReleaseChange(trailhead, "production", complete, options).value
        assertEquals(listOf(GooglePlayReleaseStatus.COMPLETED), track.releases.map { it.status })
    }

    @Test
    fun googleRefusesWhatItRefuses() = runTest {
        val connection = demo.play()

        suspend fun status(change: GooglePlayReleaseChange) = connection.applyReleaseChange(trailhead, "production", change, options).status

        assertEquals(400, status(GooglePlayReleaseChange.SetRollout(listOf("4210"), 1.0)))
        val long = listOf(GooglePlayLocalizedTextModel("en-US", "a".repeat(501)))
        assertEquals(400, status(GooglePlayReleaseChange.UpdateMetadata(listOf("4210"), GooglePlayReleaseMetadataUpdate(releaseNotes = long))))
        val notUploaded = GooglePlayNewRelease(listOf("9999"), null, emptyList(), status = GooglePlayNewReleaseStatus.Completed)
        assertEquals(400, status(GooglePlayReleaseChange.Create(notUploaded)))
        val missing = connection.applyReleaseChange(trailhead, "production", GooglePlayReleaseChange.Halt(listOf("9999")), options)
        assertNotNull(missing.errorOrNull())
    }

    @Test
    fun aNewDraftReplacesTheDraftAndCanBePromoted() = runTest {
        val connection = demo.play()
        val release = GooglePlayNewRelease(listOf("4306"), "4.3.0 (4306)", emptyList(), status = GooglePlayNewReleaseStatus.Draft)
        val internal = connection.applyReleaseChange(trailhead, "internal", GooglePlayReleaseChange.Create(release), options).value
        assertEquals(listOf(listOf("4306"), listOf("4303")), internal.releases.map { it.versionCodes })

        val promote = GooglePlayReleaseChange.Promote("internal", listOf("4306"), GooglePlayNewReleaseStatus.InProgress(0.1))
        val alpha = connection.applyReleaseChange(trailhead, "alpha", promote, options).value
        assertEquals("4.3.0 (4306)" to 0.1, alpha.releases.single().name to alpha.releases.single().userFraction)
        assertEquals(
            "4306",
            connection
                .bundles(trailhead)
                .value
                .first()
                .versionCode,
        )
    }

    @Test
    fun aReplyIsThereOnTheNextRead() = runTest {
        val review = demo
            .play()
            .reviews("com.northwind.ledger")
            .value.items
            .first()
        demo.play().replyToReview(review.id, "Thank you!").value
        val answered = demo
            .play()
            .reviews("com.northwind.ledger")
            .value.items
            .first { it.id == review.id }
        assertEquals("Thank you!", answered.responseBody)
        assertEquals(400, demo.play().replyToReview(review.id, "a".repeat(351)).status)
    }

    @Test
    fun peopleAreInvitedChangedAndRemoved() = runTest {
        val connection = demo.play()
        val before = connection.users(developer).value
        val invite = PlayUserInvite("new@northwind.example", emptyList(), emptyList())
        connection.inviteUser(developer, invite).value
        assertEquals(409, connection.inviteUser(developer, invite.copy(email = "NEW@northwind.example")).status)
        connection.setGrant(developer, invite.email, GooglePlayGrantModel("com.northwind.mosaic", listOf("CAN_REPLY_TO_REVIEWS"))).value
        connection.updateUser(developer, invite.email, listOf("CAN_VIEW_FINANCIAL_DATA_GLOBAL"), null).value

        val invited = connection.users(developer).value.first { it.email == invite.email }
        assertEquals("INVITED", invited.accessStateRaw)
        assertEquals(listOf("com.northwind.mosaic"), invited.grants.map { it.packageName })
        connection.deleteGrant(developer, invite.email, "com.northwind.mosaic").value
        connection.deleteUser(developer, invite.email).value
        assertEquals(before, connection.users(developer).value)
    }

    @Test
    fun aWrongDeveloperIdNeverReachesGoogle() = runTest {
        val error = assertNotNull(demo.play().users("not-a-number").errorOrNull())
        assertContains("$error ${error.message}", "request not sent to Google")
    }
}
