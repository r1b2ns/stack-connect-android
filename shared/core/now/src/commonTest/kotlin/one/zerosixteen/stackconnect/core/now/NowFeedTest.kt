package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.deliveries.Delivery
import one.zerosixteen.stackconnect.core.deliveries.DeliveryState
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AppStoreDownloadsResult
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppleSigningAssetsSnapshot
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.CodeActivityEvent
import one.zerosixteen.stackconnect.core.model.CodeActivityKind
import one.zerosixteen.stackconnect.core.model.CodePipelineConclusion
import one.zerosixteen.stackconnect.core.model.FirebaseVersionStability
import one.zerosixteen.stackconnect.core.model.FirebaseVersionStabilityRow
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.TestFlightSummary
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class NowFeedTest {
    private val data = NowData(now, accounts)

    private fun NowFeed.kinds(section: NowSection) = cards(section).map { it.content.analyticsKind }

    @Test
    fun theMostUrgentCardComesFirst() {
        val feed = feed(
            data.copy(
                apps = listOf(app(AppStoreState.REJECTED), app(AppStoreState.IN_REVIEW, id = "2")),
                reviews = listOf(review("low", rating = 1)),
                repositories = listOf(snapshot(run("1", CodePipelineConclusion.FAILED), run("2", workflow = "Deploy"))),
            ),
        )
        assertEquals(listOf("version_rejected", "pipeline_failed", "low_rating_review"), feed.kinds(NowSection.ATTENTION))
        assertEquals(listOf("pipeline_running", "version_in_review"), feed.kinds(NowSection.LIVE))
        assertEquals(emptyList(), feed.kinds(NowSection.REVIEWS), "The low review is already in Needs attention")
    }

    @Test
    fun onlyTheLastRunOfAWorkflowOnABranchCounts() {
        val failed = run("1", CodePipelineConclusion.FAILED, minutesAgo = 90)
        val passed = run("2", CodePipelineConclusion.SUCCEEDED, minutesAgo = 10)
        val feed = feed(data.copy(repositories = listOf(snapshot(failed, passed))))
        assertEquals(emptyList(), feed.kinds(NowSection.ATTENTION))
        assertEquals(listOf("pipeline_finished"), feed.kinds(NowSection.ACTIVITY))
    }

    @Test
    fun theSameThingThroughTwoAccountsShowsOnce() {
        val other = account("github2", ProviderType.GITHUB)
        val feed = feed(
            data.copy(
                accounts = accounts + (other.id to other),
                repositories = listOf(snapshot(run("1")), snapshot(run("1"), accountId = other.id)),
            ),
        )
        assertEquals(1, feed.cards(NowSection.LIVE).size)
    }

    @Test
    fun aDismissedCardComesBackWhenItsReleaseMovesOn() {
        val review = data.copy(apps = listOf(app(AppStoreState.IN_REVIEW)))
        val card = feed(review).cards(NowSection.LIVE).single()
        val dismissed = NowReadState(dismissedCardIds = setOf(card.id))
        assertEquals(emptyList(), feed(review, dismissed).cards(NowSection.LIVE))
        val approved = data.copy(apps = listOf(app(AppStoreState.PENDING_DEVELOPER_RELEASE)))
        assertEquals(listOf("awaiting_release"), feed(approved, dismissed).kinds(NowSection.LIVE))
    }

    @Test
    fun whatCameSinceTheLastOpeningIsNewUntilItIsSeen() {
        val runs = data.copy(repositories = listOf(snapshot(run("1", CodePipelineConclusion.FAILED, minutesAgo = 20))))
        val id = feed(runs).cards(NowSection.ATTENTION).single().id
        assertEquals(emptySet(), feed(runs).newCardIds, "Nothing is new on the first visit")
        assertEquals(setOf(id), feed(runs, NowReadState(previousOpening = now - 1.hours)).newCardIds)
        assertEquals(emptySet(), feed(runs, NowReadState(previousOpening = now - 5.minutes)).newCardIds)
        assertEquals(emptySet(), feed(runs, NowReadState(setOf(id), previousOpening = now - 1.hours)).newCardIds)
    }

    private fun delivery(
        state: DeliveryState,
        endedAgo: Int? = null,
        conclusion: CodePipelineConclusion? = CodePipelineConclusion.SUCCEEDED,
    ) = Delivery(
        id = "d",
        accountId = GITHUB,
        repository = repository(),
        run = run("1", conclusion),
        apps = emptyList(),
        targets = emptyList(),
        state = state,
        stages = emptyList(),
        endedAt = endedAgo?.let { now - it.minutes },
    )

    @Test
    fun aDeliveryStandsForItsRun() {
        val repositories = listOf(snapshot(run("1", CodePipelineConclusion.SUCCEEDED)))
        val feed = feed(data.copy(repositories = repositories, deliveries = listOf(delivery(DeliveryState.READY, endedAgo = 10))))
        assertEquals(listOf("delivery_ready"), feed.kinds(NowSection.LIVE))
        assertEquals(emptyList(), feed.kinds(NowSection.ACTIVITY))
        val later = feed(data.copy(repositories = repositories, deliveries = listOf(delivery(DeliveryState.READY, endedAgo = 90))))
        assertEquals(listOf("delivery_ready"), later.kinds(NowSection.ACTIVITY))
    }

    @Test
    fun theRunSpeaksWhileItRunsAndWhenItFails() {
        val running = data.copy(
            repositories = listOf(snapshot(run("1"))),
            deliveries = listOf(delivery(DeliveryState.RUNNING, conclusion = null)),
        )
        assertEquals(listOf("pipeline_running"), feed(running).kinds(NowSection.LIVE))
        val failed = data.copy(
            repositories = listOf(snapshot(run("1", CodePipelineConclusion.FAILED))),
            deliveries = listOf(delivery(DeliveryState.FAILED, endedAgo = 10, conclusion = CodePipelineConclusion.FAILED)),
        )
        assertEquals(listOf("pipeline_failed"), feed(failed).kinds(NowSection.ATTENTION))
    }

    @Test
    fun aFailedDeliveryMovesToTheActivityOnceItIsOpened() {
        val failed = delivery(DeliveryState.FAILED, endedAgo = 10)
        assertEquals(listOf("delivery_failed"), feed(data.copy(deliveries = listOf(failed))).kinds(NowSection.ATTENTION))
        val opened = data.copy(deliveries = listOf(failed), seenCardIds = setOf(failed.cardId))
        assertEquals(listOf("delivery_failed"), feed(opened).kinds(NowSection.ACTIVITY))
    }

    @Test
    fun aBuildLeavesTheLiveCardsAnHourAfterItsUpload() {
        fun build(state: String, age: Int) = data.copy(
            apps = listOf(app(AppStoreState.READY_FOR_SALE)),
            services = mapOf(
                (APPLE to "1") to
                    AppServices(TestFlightSummary(BuildModel("b", "7", processingState = state, uploadedDate = now - age.minutes), 1, 0)),
            ),
        )
        assertEquals(listOf("testflight_ready"), feed(build("VALID", age = 30)).kinds(NowSection.LIVE))
        assertEquals(listOf("testflight_ready"), feed(build("VALID", age = 90)).kinds(NowSection.ACTIVITY))
        assertEquals(listOf("testflight_processing"), feed(build("PROCESSING", age = 90)).kinds(NowSection.LIVE))
        assertEquals(listOf("testflight_failed"), feed(build("INVALID", age = 90)).kinds(NowSection.ATTENTION))
        assertTrue(feed(build("PROCESSING", age = 4 * 24 * 60)).isEmpty)
    }

    @Test
    fun aCertificateGetsMoreUrgentAsItEnds() {
        fun card(days: Int) = feed(
            data.copy(
                signing = listOf(
                    AppleSigningAssetsSnapshot(
                        APPLE,
                        listOf(CertificateModel("c", "Contoso", "Contoso", "DISTRIBUTION", expirationDate = now + days.days)),
                        attemptedAt = now,
                    ),
                ),
            ),
        ).cards(NowSection.ATTENTION).singleOrNull()
        assertNull(card(31))
        assertEquals(82, card(20)?.priority)
        assertEquals(88, card(7)?.priority)
        assertNull(card(-1), "Nothing depends on it any more")
    }

    @Test
    fun aCrashSpikeExplainsTheLowReviewsOfItsApp() {
        val stability = FirebaseVersionStability(
            fetchedAt = now,
            windowStart = now - 7.days,
            current = listOf(
                FirebaseVersionStabilityRow("4.2.0", "iOS", 8_000, 0.976),
                FirebaseVersionStabilityRow("4.1.0", "iOS", 2_000, 0.992),
            ),
        )
        val project = FirebaseProjectNumbers("firebase", "p", "Contoso", "Team", versionStability = stability, appStoreIds = setOf("1"))
        val cards = feed(data.copy(firebaseProjects = listOf(project), reviews = listOf(review("low", 1)))).cards(NowSection.ATTENTION)
        assertEquals(listOf("crash_spike", "low_rating_review"), cards.map { it.content.analyticsKind })
        assertEquals("4.2.0", cards.last().crashSpikeVersion)
    }

    @Test
    fun aReleaseAndItsTagAreOneEvent() {
        val events = listOf(
            CodeActivityEvent("1", CodeActivityKind.TAG, ref = "v1", date = now - 1.hours),
            CodeActivityEvent("2", CodeActivityKind.RELEASE, ref = "v1", date = now - 1.hours),
            CodeActivityEvent("3", CodeActivityKind.PUSH, actor = "ana", ref = "main", date = now - 2.hours),
            CodeActivityEvent("4", CodeActivityKind.PUSH, actor = "ana", ref = "main", date = now - 1.hours),
        )
        val cards = feed(data.copy(repositories = listOf(snapshot().copy(events = events)))).cards(NowSection.ACTIVITY)
        assertEquals(listOf("code_release", "code_push"), cards.map { it.content.analyticsKind })
        assertEquals(2, (cards.last().content as NowCardContent.Activity).count)
    }

    @Test
    fun theNumbersAddUpTheApps() {
        val services = listOf("1" to 120, "2" to 30).associate { (id, units) ->
            (APPLE to id) to AppServices(downloads = AppStoreDownloadsResult.Units(units), downloadsReadAt = now - 1.days)
        }
        val feed = feed(
            data.copy(
                apps = listOf(app(AppStoreState.READY_FOR_SALE), app(AppStoreState.READY_FOR_SALE, id = "2")),
                services = services,
                reviews = listOf(review("a", 5), review("b", 4)),
            ),
        )
        val metrics = feed.cards(NowSection.NUMBERS).map { (it.content as NowCardContent.Metric).metric }
        assertEquals(listOf(NowMetric.Kind.DOWNLOADS to 150.0, NowMetric.Kind.AVERAGE_RATING to 4.5), metrics.map { it.kind to it.value })
    }

    @Test
    fun onlyAPersonWhoSignsInIsAskedToDoItAgain() {
        val person = accounts.getValue(APPLE).copy(authMethod = AccountAuthMethod.APPLE_ID_SIGN_IN)
        val issues = mapOf(APPLE to AccountIssue.SIGN_IN_EXPIRED, GITHUB to AccountIssue.MISSING_CREDENTIALS)
        val feed = feed(data.copy(accounts = accounts + (APPLE to person), issues = issues))
        val card = feed.cards(NowSection.ATTENTION).single()
        assertEquals(APPLE, card.source.accountId)
        assertFalse(card.isDismissible)
        assertEquals(
            listOf(APPLE),
            feed.accounts.filter { it.state == NowAccount.State.SIGN_IN_REQUIRED }.map { it.account.id },
        )
    }

    @Test
    fun anAccountIsLoadingOnlyUntilItsFirstSync() {
        val sync = NowSyncState(isSyncing = true, syncedAccountIds = setOf(APPLE), failedAccountIds = setOf(APPLE))
        val states = feed(data, sync = sync).accounts.associate { it.account.id to it.state }
        assertEquals(NowAccount.State.READY, states[APPLE])
        assertEquals(NowAccount.State.FIRST_LOAD, states[GITHUB])
        val ended = feed(data, sync = sync.copy(isSyncing = false)).accounts.associate { it.account.id to it.state }
        assertEquals(NowAccount.State.FAILED, ended[APPLE])
    }

    /** The board says how many of the cards it shows are new. */
    @Test
    fun onlyWhatTheBoardShowsIsCountedAsNew() {
        val failed = (1..6).map { run("$it", CodePipelineConclusion.FAILED, workflow = "Build $it") }
        val feed = feed(data.copy(repositories = listOf(snapshot(*failed.toTypedArray()))), NowReadState(previousOpening = now - 1.days))
        assertEquals(6, feed.newCardIds.size)
        assertEquals(LIST_LIMIT, feed.newCount)
    }

    @Test
    fun anAccountThatIsSigningInAgainHasNotFailed() {
        val person = accounts.getValue(APPLE).copy(authMethod = AccountAuthMethod.APPLE_ID_SIGN_IN)
        val reconnecting = data.copy(accounts = accounts + (APPLE to person), issues = mapOf(APPLE to AccountIssue.RECONNECTING))
        val sync = NowSyncState(syncedAccountIds = setOf(APPLE), failedAccountIds = setOf(APPLE))
        assertEquals(NowAccount.State.READY, feed(reconnecting, sync = sync).accounts.first { it.account.id == APPLE }.state)
    }

    @Test
    fun theRunsOfTheLastDayAreInTheOrderTheyStarted() {
        val long = run("1", CodePipelineConclusion.SUCCEEDED, minutesAgo = 5).copy(startedAt = now - 3.hours)
        val short = run("2", CodePipelineConclusion.SUCCEEDED, minutesAgo = 60)
        val rows = NowRowReaders.recentRuns(data.copy(repositories = listOf(snapshot(long, short))))
        assertEquals(listOf("2" to short.startedAt, "1" to long.startedAt), rows.map { it.run.id to it.date })
    }
}
