package one.zerosixteen.stackconnect.feature.onboarding

import androidx.compose.runtime.Composable
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.navigation.SupportOffer
import one.zerosixteen.stackconnect.core.navigation.SupportOfferKind
import one.zerosixteen.stackconnect.core.navigation.SupportOfferOutcome
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FixedClock
import one.zerosixteen.stackconnect.feature.onboarding.notices.Launch
import one.zerosixteen.stackconnect.feature.onboarding.notices.LaunchHistory
import one.zerosixteen.stackconnect.feature.onboarding.notices.NoticeOptions
import one.zerosixteen.stackconnect.feature.onboarding.support.SupportHistory
import one.zerosixteen.stackconnect.feature.onboarding.support.SupportKind
import one.zerosixteen.stackconnect.feature.onboarding.support.SupportSchedule
import one.zerosixteen.stackconnect.feature.onboarding.support.SupportSheets
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class SupportSheetsTest {
    private val clock = FixedClock()
    private val preferences = FakePreferenceStore()
    private val flags = SwitchedFlags()
    private val analytics = RecordingAnalytics()
    private val start = clock.now()

    /** One launch of the app: a new process with the same preferences. */
    private fun launch(options: NoticeOptions = NoticeOptions(), vararg offers: SupportOffer) =
        SupportSheets(preferences, flags, LaunchHistory(preferences, clock), offers.toList(), options, clock, analytics)

    private suspend fun launchNumber(count: Int) = preferences.set(PreferenceKeys.reviewPromptLaunchCount, count - 1)

    private class Offer(override val kind: SupportOfferKind, private val isOffered: Boolean) : SupportOffer {
        override suspend fun isEligible() = isOffered

        override suspend fun prices(): List<String?> = listOf("4.99", null)

        @Composable
        override fun Content(onEnd: (SupportOfferOutcome) -> Unit) = Unit
    }

    @Test
    fun theFirstSheetWaitsForLaunchesAndForDays() = runTest {
        repeat(5) { launch().onLaunch() }
        assertNull(launch().next())
        clock.advanceBy(3.days)
        assertEquals(SupportKind.OPEN_SOURCE, launch().next())
    }

    @Test
    fun fewLaunchesAreNotEnough() = runTest {
        launch().onLaunch()
        clock.advanceBy(30.days)
        assertNull(launch().next())
    }

    @Test
    fun thePausesGrow() {
        val pauses = listOf(3 to 3, 4 to 7, 6 to 14, 10 to 30, 16 to 60, 16 to 60)
        pauses.forEachIndexed { index, (launches, days) ->
            val history = SupportHistory(shownCount = index + 1, lastShownLaunch = 100, lastShownAt = start)

            fun isOpen(launch: Int, day: Int) = SupportSchedule.isOpen(
                history,
                Launch(100 + launch, Instant.DISTANT_PAST),
                start + day.days,
            )
            assertTrue(isOpen(launches, days), "after ${index + 1}")
            assertFalse(isOpen(launches - 1, days), "launches after ${index + 1}")
            assertFalse(isOpen(launches, days - 1), "days after ${index + 1}")
        }
    }

    @Test
    fun anUnansweredSheetGoesToTheEndAndIsToldOnce() = runTest {
        launch().onLaunch()
        launchNumber(20)
        clock.advanceBy(4.days)
        val first = launch()
        val request = first.markShown(checkNotNull(first.next()))
        assertEquals(1 to 20, request.timesShown to request.launchCount)
        assertNull(first.next(), "one in each launch")

        launch().onLaunch()
        assertEquals(1, analytics.events.count { "support_sheet_abandoned" in it.toString() })
        launch().onLaunch()
        assertEquals(1, analytics.events.count { "support_sheet_abandoned" in it.toString() })

        launchNumber(30)
        clock.advanceBy(4.days)
        assertEquals(SupportKind.GITHUB_STAR, launch().next())
    }

    @Test
    fun whatTheUserDidIsNeverAskedAgain() = runTest {
        launch().onLaunch()
        for (kind in listOf(SupportKind.OPEN_SOURCE, SupportKind.GITHUB_STAR, SupportKind.STORE_RATING)) {
            launchNumber(preferences.get(PreferenceKeys.reviewPromptLaunchCount) + 30)
            clock.advanceBy(100.days)
            val sheets = launch()
            assertEquals(kind, sheets.next())
            sheets.markShown(kind)
            sheets.onAnswer(kind, isDone = true)
        }
        launchNumber(500)
        clock.advanceBy(100.days)
        assertNull(launch().next())
    }

    @Test
    fun whatIsForSaleIsAskedOnlyWhenItCanBeBought() = runTest {
        preferences.set(PreferenceKeys.supportSheetsRetired, setOf("openSource", "gitHubStar", "appStoreRating"))
        launch().onLaunch()
        launchNumber(20)
        clock.advanceBy(4.days)
        assertNull(launch().next())
        val subscribed = Offer(SupportOfferKind.PUSH_PLAN, isOffered = false)
        val tips = Offer(SupportOfferKind.TIP_JAR, isOffered = true)
        assertEquals(SupportKind.TIP_JAR, launch(offers = arrayOf(subscribed, tips)).next())
    }

    @Test
    fun theDemoAndTheFlagKeepThemAway() = runTest {
        launch().onLaunch()
        launchNumber(20)
        clock.advanceBy(4.days)
        assertNull(launch(NoticeOptions(isDemo = true)).next())
        flags.set(FeatureFlag.SUPPORT_SHEETS, false)
        assertNull(launch().next())
    }

    @Test
    fun aForcedSheetRemembersNothing() = runTest {
        val sheets = launch(NoticeOptions(isDemo = true, forcedSupportSheet = SupportKind.TIP_JAR))
        assertEquals(SupportKind.TIP_JAR, sheets.next())
        assertTrue(sheets.markShown(SupportKind.TIP_JAR).isForced)
        sheets.onAnswer(SupportKind.TIP_JAR, isDone = true)
        assertEquals(emptySet(), preferences.get(PreferenceKeys.supportSheetsRetired))
        assertEquals(0, preferences.get(PreferenceKeys.supportSheetsShownCount))
    }

    @Test
    fun aKindOfALaterVersionGoesLast() {
        val history =
            SupportHistory(queue = listOf(SupportKind.STORE_RATING, SupportKind.OPEN_SOURCE), retired = setOf(SupportKind.TIP_JAR))
        val expected = listOf(SupportKind.STORE_RATING, SupportKind.OPEN_SOURCE, SupportKind.GITHUB_STAR, SupportKind.PUSH_PLAN)
        assertEquals(expected, history.waiting)
    }
}
