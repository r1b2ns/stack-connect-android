package one.zerosixteen.stackconnect.feature.shell.link

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsDeepLinkDestination
import one.zerosixteen.stackconnect.core.analytics.generated.DeepLinkSource
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.flags.FlagSnapshot
import one.zerosixteen.stackconnect.core.navigation.AllReviewsRoute
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination
import one.zerosixteen.stackconnect.core.testing.FixedClock
import one.zerosixteen.stackconnect.feature.shell.RecordingAnalytics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LinkInboxTest {
    private val analytics = RecordingAnalytics()
    private val isLocked = MutableStateFlow(false)
    private val noFlags = object : FeatureFlags {
        override val changes = MutableStateFlow(FlagSnapshot(emptyMap()))
    }
    private val inbox = LinkInbox(LinkResolver(FakeLinkLookup(), noFlags, FixedClock()), analytics, isLocked)
    private val home = LinkTarget(TopLevelDestination.NOW)
    private val reviews = LinkTarget(TopLevelDestination.NOW, listOf(AllReviewsRoute))

    private fun TestScope.nextLater() = async { inbox.next() }.also { runCurrent() }

    @Test
    fun aLinkWaitsForTheUnlockAndTheNewestWins() = runTest {
        isLocked.value = true
        inbox.receive("stackconnect://home")
        inbox.receive("stackconnect://reviews")
        val next = nextLater()
        assertFalse(next.isCompleted)
        isLocked.value = false
        assertEquals(reviews, next.await())
    }

    @Test
    fun aLinkOpensOnceAndCanComeAgain() = runTest {
        inbox.receive("stackconnect://reviews")
        assertEquals(reviews, inbox.next())
        val next = nextLater()
        assertFalse(next.isCompleted, "not again")
        inbox.receive("stackconnect://reviews")
        assertEquals(reviews, next.await())
    }

    @Test
    fun linksThatLeadNowhereAreSkipped() = runTest {
        val next = nextLater()
        inbox.receive("stackconnect://app/gone/1")
        runCurrent()
        inbox.receive("stackconnect://nothing")
        runCurrent()
        assertFalse(next.isCompleted)
        inbox.receive("stackconnect://home")
        assertEquals(home, next.await())
    }

    @Test
    fun onlyTheKindOfALinkIsCounted() {
        inbox.receive("stackconnect://app/secret/1?source=widget")
        inbox.receive("stackconnect://home?source=widget_connect_account")
        inbox.receive("stackconnect://nothing")
        inbox.receive("stackconnect://reviews?source=widget", DeepLinkSource.NOTIFICATION)
        val expected = listOf(
            AnalyticsEvent.openedFrom(DeepLinkSource.WIDGET, AnalyticsDeepLinkDestination.APP),
            AnalyticsEvent.openedFrom(DeepLinkSource.WIDGET_CONNECT_ACCOUNT, AnalyticsDeepLinkDestination.HOME),
            AnalyticsEvent.openedFrom(DeepLinkSource.URL, AnalyticsDeepLinkDestination.UNKNOWN),
            AnalyticsEvent.openedFrom(DeepLinkSource.NOTIFICATION, AnalyticsDeepLinkDestination.REVIEWS),
        )
        assertEquals(expected, analytics.events)
        assertTrue(analytics.events.none { "secret" in it.toString() })
    }
}
