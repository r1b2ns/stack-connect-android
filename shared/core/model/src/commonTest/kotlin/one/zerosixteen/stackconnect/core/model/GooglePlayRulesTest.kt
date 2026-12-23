package one.zerosixteen.stackconnect.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class GooglePlayRulesTest {
    private val now = Instant.parse("2026-12-01T10:00:00Z")
    private val app = GooglePlayAppItem("com.example", "com.example", "Example")
    private val changes = GooglePlayReleaseChanges("account", app)

    private fun summary(code: String, state: GooglePlayReleaseLifecycleState, track: String = "production", name: String? = null) =
        GooglePlayReleaseSummaryModel(track, name, state, listOf(code))

    private fun release(status: GooglePlayReleaseStatus, fraction: Double? = null, code: String = "10") =
        GooglePlayReleaseModel("1.0 ($code)", status, listOf(code), fraction)

    private fun snapshot(status: GooglePlayReleaseStatus, fraction: Double? = null) = GooglePlayRolloutSnapshot(
        "account",
        "com.example",
        now,
        releases = listOf(GooglePlayTrackModel("production", listOf(release(status, fraction)))).rolloutReleases(),
    )

    @Test
    fun releaseNamesLoseTheirVersionCode() {
        assertEquals("3.6.0", googlePlayShortName("3.6.0 (2041)", listOf("2041")))
        assertEquals("3.6.0 (2041)", googlePlayShortName("3.6.0 (2041)", listOf("7")))
        assertEquals("1, 2", googlePlayShortName("  ", listOf("1", "2")))
        assertNull(googlePlayShortName(null, emptyList()))
    }

    @Test
    fun theHeadlineIsWhatNeedsAttentionThenTheNewest() {
        val published = GooglePlayReleaseLifecycleState.Published
        val summaries =
            listOf(summary("9", published), summary("12", published), summary("3", GooglePlayReleaseLifecycleState.InReview, "beta"))
        assertEquals("3", summaries.headline()?.versionCodes?.single())
        assertEquals(
            "12",
            summaries
                .take(2)
                .headline()
                ?.versionCodes
                ?.single(),
        )
        assertEquals(
            listOf("production" to listOf("12", "9"), "beta" to listOf("3")),
            summaries.releasesByTrack().map { (track, all) ->
                track to
                    all.map { it.versionCodes.single() }
            },
        )
        assertEquals(
            listOf("production", "beta", "alpha", "internal", "Partners", "qa"),
            listOf(
                "qa",
                "internal",
                "Partners",
                "alpha",
                "beta",
                "production",
            ).map { GooglePlayTrackModel(it) }.sortedByTrack().map { it.track },
        )
    }

    @Test
    fun actionsFollowTheStateOfTheRelease() {
        val production = GooglePlayTrackKind.Production
        assertEquals(
            listOf(GooglePlayReleaseAction.ROLL_OUT),
            GooglePlayReleaseAction.of(production, release(GooglePlayReleaseStatus.DRAFT), null),
        )
        assertEquals(
            listOf(GooglePlayReleaseAction.INCREASE_ROLLOUT, GooglePlayReleaseAction.HALT, GooglePlayReleaseAction.RELEASE_TO_ALL),
            GooglePlayReleaseAction.of(production, release(GooglePlayReleaseStatus.IN_PROGRESS, 0.2), null),
        )
        assertEquals(
            listOf(GooglePlayReleaseAction.HALT, GooglePlayReleaseAction.RELEASE_TO_ALL),
            GooglePlayReleaseAction.of(GooglePlayTrackKind.InternalTesting, release(GooglePlayReleaseStatus.IN_PROGRESS, 0.2), null),
        )
        assertEquals(emptyList(), GooglePlayReleaseAction.of(production, release(GooglePlayReleaseStatus.COMPLETED), null))
        assertEquals(
            listOf(GooglePlayReleaseAction.PROMOTE),
            GooglePlayReleaseAction.of(GooglePlayTrackKind.OpenTesting, release(GooglePlayReleaseStatus.COMPLETED), null),
        )
        val refused = GooglePlayReleaseLifecycleState.NotApproved
        assertEquals(emptyList(), GooglePlayReleaseAction.of(production, release(GooglePlayReleaseStatus.DRAFT), refused))
    }

    @Test
    fun alertsNeedSomethingToCompareWith() {
        val before = listOf(summary("1", GooglePlayReleaseLifecycleState.InReview))
        val after = listOf(summary("1", GooglePlayReleaseLifecycleState.Published), summary("2", GooglePlayReleaseLifecycleState.Draft))
        assertEquals(emptyList(), changes.newReleases(null, after))
        assertEquals(listOf("2"), changes.newReleases(before, after).map { it.releaseName })
        val published = GooglePlayReleaseAlert.Kind.Lifecycle(GooglePlayReleaseLifecycleState.Published)
        assertEquals(listOf<GooglePlayReleaseAlert.Kind>(published), changes.lifecycleChanges(before, after).map { it.kind })
    }

    @Test
    fun rolloutAlerts() {
        fun kinds(
            from: GooglePlayRolloutSnapshot?,
            to: GooglePlayRolloutSnapshot,
        ) = changes.rolloutChanges(from, to.releases).map { it.kind }
        val twenty = snapshot(GooglePlayReleaseStatus.IN_PROGRESS, 0.2)
        assertEquals(emptyList(), kinds(null, twenty))
        assertEquals(emptyList(), kinds(twenty, snapshot(GooglePlayReleaseStatus.IN_PROGRESS, 0.20000001)))
        assertEquals(
            listOf<GooglePlayReleaseAlert.Kind>(GooglePlayReleaseAlert.Kind.RolloutChanged(0.2, 0.5)),
            kinds(twenty, snapshot(GooglePlayReleaseStatus.IN_PROGRESS, 0.5)),
        )
        assertEquals(
            listOf<GooglePlayReleaseAlert.Kind>(GooglePlayReleaseAlert.Kind.RolloutHalted(0.2)),
            kinds(twenty, snapshot(GooglePlayReleaseStatus.HALTED)),
        )
        assertEquals(
            listOf<GooglePlayReleaseAlert.Kind>(GooglePlayReleaseAlert.Kind.RolloutCompleted),
            kinds(twenty, snapshot(GooglePlayReleaseStatus.COMPLETED)),
        )
        assertTrue(twenty.hasStagedRollout)
    }

    @Test
    fun newVersionCodesAreDatedByTheChecksAroundThem() {
        val published = GooglePlayReleaseLifecycleState.Published
        val none: GooglePlayVersionCodesSeenCache? = null
        val first = none.updated("a", "p", listOf(summary("1", published)), now)
        assertTrue(
            first.tracks
                .getValue("production")
                .single()
                .isBaseline,
        )
        assertEquals(emptyList(), first.newSightings())

        val beta = summary("2", published, "beta", "2.0 (2)")
        val second = first.updated("a", "p", listOf(summary("1", published), beta), now + 1.hours)
        val third = second.updated("a", "p", listOf(beta, summary("2", published, name = "2.0 (2)")), now + 2.hours)

        val (track, sighting) = third.newSightings().single()
        assertEquals("beta", track)
        assertEquals(now to now + 1.hours, sighting.notSeenAt to sighting.firstSeenAt)
        assertEquals("2.0", sighting.versionName)
        val many = (1..30).map { summary("$it", published) }
        assertEquals(
            20,
            none
                .updated("a", "p", many, now)
                .tracks
                .getValue("production")
                .size,
        )
    }

    @Test
    fun peopleWithoutNames() {
        val dana = GooglePlayUserModel("dana.lee+2@example.com", accessStateRaw = "ACCESS_GRANTED")
        assertEquals("Dana Lee" to "DL", dana.displayName to dana.initials)
        assertEquals("dana.lee+2@example.com", dana.copy(accessStateRaw = "INVITED").displayName)
        val robot = GooglePlayUserModel("ci-bot@x.iam.gserviceaccount.com")
        assertEquals("ci-bot" to "ci", robot.displayName to robot.initials)
    }

    @Test
    fun developerIds() {
        val url = "https://play.google.com/console/u/0/developers/1234567890/app-list"
        listOf(" 123 456\u200B7890 ", url, "See $url.", "developers/1234567890").forEach {
            assertEquals("1234567890", assertNotNull(GooglePlayDeveloperId.normalized(it), it))
        }
        listOf("", "abc", "developers/12ab", "12-34").forEach { assertNull(GooglePlayDeveloperId.normalized(it), it) }
        assertTrue(GooglePlayDeveloperId.isAcceptable(" "))
    }
}
