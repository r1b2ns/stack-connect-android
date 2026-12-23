package one.zerosixteen.stackconnect.feature.code

import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.catalog.activity
import one.zerosixteen.stackconnect.core.model.CodePushReference
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.feed.FeedTab
import one.zerosixteen.stackconnect.feature.code.feed.FeedViewModel
import one.zerosixteen.stackconnect.feature.code.feed.InboxCounts
import one.zerosixteen.stackconnect.feature.code.feed.InboxFilter
import one.zerosixteen.stackconnect.feature.code.feed.PushViewModel
import one.zerosixteen.stackconnect.feature.code.history.CommitsViewModel
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FeedTest {
    private fun Demo.feed(account: String): FeedViewModel = keep(koin.get { parametersOf(account) })

    @Test
    fun eachHostHasItsOwnTabs() = demoTest {
        val gitHub = feed(GITHUB).state.until { it.activity.value != null && it.inbox.value != null }
        assertEquals(FeedTab.entries, gitHub.tabs)
        assertTrue(gitHub.events.isNotEmpty())
        val azure = feed(AZURE).state.until { it.inbox.value != null }
        assertEquals(listOf(FeedTab.INBOX), azure.tabs)
        assertEquals(FeedTab.INBOX, azure.tab)
        assertTrue(!azure.hasReadState)
    }

    @Test
    fun everyEventOpensSomething() = demoTest {
        for (account in listOf(GITHUB, GITLAB)) {
            val feed = feed(account)
            val events = feed.state
                .until { it.activity.value != null && it.inbox.value != null }
                .activity.value
                .orEmpty()
            for (event in events) {
                feed.open(event)
                // A second tap while the first one looks for its screen does nothing.
                feed.open(event)
                feed.opening.until { true }
                feed.state.until { it.openingId == null }
            }
        }
    }

    @Test
    fun readingTheInboxCountsDown() = demoTest {
        val feed = feed(GITHUB)
        val before = feed.state.until { it.inbox.value != null && it.unread > 0 }
        val first = before.items.first()
        feed.markRead(first)
        feed.markRead(first)
        feed.state.until { it.unread == before.unread - 1 }
        feed.notices.until { true }
        assertEquals(1, tracker.count(AnalyticsAction.MARK_INBOX_READ))
        feed.markAllRead()
        assertTrue(
            feed.state
                .until { it.unread == 0 }
                .items
                .isEmpty(),
        )
        assertEquals(0, koin.get<InboxCounts>().observe(GITHUB).until { it == 0 })
    }

    @Test
    fun aRefusedMarkGoesBack() = demoTest {
        useToken(GITHUB, "fake-read-only")
        val feed = feed(GITHUB)
        val before = feed.state.until { it.inbox.value != null }
        if (before.isInboxUnavailable) return@demoTest
        feed.markAllRead()
        feed.missingPermission.until { it != null }
        assertEquals(before.unread, feed.state.value.unread)
    }

    /** The user comes back from the form of the token. */
    @Test
    fun aNewTokenReadsTheFeedAgain() = demoTest {
        useToken(GITHUB, "fake-invalid")
        val feed = feed(GITHUB)
        feed.state.until { it.activity.problem != null && it.inbox.problem != null }
        useToken(GITHUB, "fake-token")
        feed.state.until { it.activity.value != null && it.inbox.value != null }
    }

    /** What the user takes part in is only some of what waits: the bell does not count down for it. */
    @Test
    fun aFilterDoesNotChangeTheCount() = demoTest {
        val feed = feed(GITHUB)
        val before = feed.state.until { it.inbox.value != null && it.unread > 0 }.unread
        feed.show(InboxFilter.PARTICIPATING)
        val participating = feed.state.until { it.inboxFilter == InboxFilter.PARTICIPATING && it.inbox.value != null }
        assertEquals(before, participating.unread)
        val item = participating.items.first { it.isUnread }
        feed.markRead(item)
        feed.state.until { it.unread == before - 1 }
        feed.notices.until { true }
        assertEquals(before - 1, koin.get<InboxCounts>().observe(GITHUB).until { true })
    }

    @Test
    fun aPushShowsItsCommitsAndFiles() = demoTest {
        val target = repository(GITHUB, "northwind-labs/trailhead-ios")
        val commits = keep(koin.get<CommitsViewModel> { parametersOf(target, CodeRef("main", CodeRefKind.BRANCH)) })
        val rows = commits.state
            .until { it.commits.items != null }
            .commits.items
            .orEmpty()
        val reference = CodePushReference(branch = "main", beforeSha = rows[2].sha, headSha = rows[0].sha, commitCount = 2)
        val push = keep(koin.get<PushViewModel> { parametersOf(target, reference) })
        val state = push.state.until { it.detail.value != null && !it.checks.isLoading }
        assertEquals("${rows[2].sha.take(7)}…${rows[0].sha.take(7)}", state.range)
        assertTrue(state.commits.isNotEmpty())
        assertTrue(state.count >= 2)
    }
}
