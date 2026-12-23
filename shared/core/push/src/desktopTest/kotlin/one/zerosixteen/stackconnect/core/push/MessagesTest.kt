package one.zerosixteen.stackconnect.core.push

import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import one.zerosixteen.stackconnect.core.push.hooks.AppStorePush
import one.zerosixteen.stackconnect.core.push.messages.AlertWording
import one.zerosixteen.stackconnect.core.push.messages.PushInbox
import one.zerosixteen.stackconnect.core.push.messages.PushMessage
import one.zerosixteen.stackconnect.core.push.messages.PushText
import one.zerosixteen.stackconnect.core.push.notify.NotificationImage
import one.zerosixteen.stackconnect.core.push.notify.PushChannel
import one.zerosixteen.stackconnect.core.resources.resolve
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The example of "Android messages" in the README of the push service. */
private const val README_ALERT = """{
  "title": {"key": "review_requested_title", "args": {}},
  "body": {"key": "review_requested_body", "args": {"person": "avery", "number": "42", "title": "Fix the login screen"}},
  "subtitle": "octo-org/demo",
  "tag": "3f0c",
  "group": "github:octo-org/demo",
  "silent": true,
  "sc": {"v": 1, "kind": "review_requested", "host": "github", "accountId": "a", "repositoryId": "github:octo-org/demo",
         "deepLink": "stackconnect://pull-request/a/github%3Aocto-org%2Fdemo/42"}
}"""

/** Every key of "Text keys" in the README. */
private val readmeKeys = """
    review_requested_title pr_approved_title changes_requested_title pr_merged_title deployment_approval_title star_title
    app_store_connect_title google_play_title pr_comment_title pr_check_failed_title ci_failed_title
    deployment_succeeded_title deployment_failed_title deployment_canceled_title release_title security_alert_title stars_title
    review_requested_body pr_approved_body changes_requested_body pr_merged_body pr_comment_body pr_check_failed_body
    ci_failed_body by_person_body deployment_approval_body security_alert_body star_body stars_body app_version_status_body
    testflight_review_body build_processed_body build_failed_body testflight_feedback_body testflight_crash_body
    app_store_connect_test_body revenue_test_body revenue_subscription_body revenue_purchase_body revenue_renewal_body
    revenue_refund_body revenue_cancellation_body revenue_billing_problem_body push_renewal_failed_title
    push_renewal_failed_body push_on_hold_title push_on_hold_body
""".trim().split(Regex("\\s+"))

class MessagesTest {
    private fun data(payload: String?, type: String = "alert", category: String = "review_requested", id: String = "m-1") = buildMap {
        put("v", "1")
        put("id", id)
        put("type", type)
        put("category", category)
        put("sentAt", "1798000000")
        payload?.let { put("payload", it) }
    }

    @Test
    fun theExampleOfThePushServiceIsShown() = pushTest {
        koin.get<PushInbox>().receive(data(README_ALERT))
        val shown = notifier.shown.single()
        assertEquals("Review requested", shown.title.resolve())
        val line = shown.lines.single().resolve()
        assertTrue(listOf("avery", "42", "Fix the login screen").all { it in line }, line)
        assertEquals("octo-org/demo", shown.subText)
        assertEquals("3f0c", shown.tag)
        assertEquals("github:octo-org/demo", shown.group)
        assertEquals("stackconnect://pull-request/a/github%3Aocto-org%2Fdemo/42", shown.link)
        assertEquals(PushChannel.PULL_REQUESTS, shown.channel)
        assertTrue(shown.isSilent)
        assertNull(shown.approval)
    }

    @Test
    fun aRepeatedMessageShowsOnce() = pushTest {
        val inbox = koin.get<PushInbox>()
        repeat(2) { inbox.receive(data(README_ALERT)) }
        inbox.receive(data(README_ALERT, id = "m-2"))
        assertEquals(2, notifier.shown.size)
    }

    @Test
    fun aSyncMessageAndLostMessagesAskForASync() = pushTest {
        val inbox = koin.get<PushInbox>()
        inbox.receive(data(payload = null, type = "sync", category = "background_sync"))
        inbox.onMessagesLost()
        assertEquals(2, syncRequests)
        assertTrue(notifier.shown.isEmpty())
    }

    @Test
    fun whatThisVersionCannotReadIsLeftAlone() = pushTest {
        val inbox = koin.get<PushInbox>()
        listOf(
            emptyMap(),
            data(README_ALERT, id = ""),
            data(README_ALERT, type = "video"),
            data("not json"),
            data(payload = null),
            data("""{"event":"update"}""", type = "live", category = "ci_run"),
        ).forEach { inbox.receive(it) }
        assertTrue(notifier.shown.isEmpty() && notifier.live.isEmpty())
    }

    @Test
    fun everyTextOfThePushServiceHasWords() = pushTest {
        assertEquals(readmeKeys.toSet(), AlertWording.keys - "text")
        val values = listOf(
            "person",
            "number",
            "title",
            "what",
            "where",
            "total",
            "count",
            "branch",
            "environment",
            "tag",
            "severity",
            "workflow",
            "runNumber",
            "comment",
            "summary",
        ).associateWith { "<$it>" } + ("state" to "IN_REVIEW")
        readmeKeys.forEach { key ->
            val words = assertNotNull(AlertWording.text(PushText(key, values)), key).resolve()
            assertTrue(words.isNotBlank() && "%" !in words, "$key: $words")
        }
        assertEquals("Plain", AlertWording.text(PushText("text", mapOf("text" to "Plain")))?.resolve())
        assertNull(AlertWording.text(PushText("something_new", emptyMap())))
    }

    @Test
    fun anUnknownTextKeepsTheNameOfItsCategory() = pushTest {
        val payload = """{"title":{"key":"new_title"},"body":{"key":"new_body"},"sc":{"deepLink":"https://example.com/phish"}}"""
        koin.get<PushInbox>().receive(data(payload, category = "release"))
        val shown = notifier.shown.single()
        assertEquals("Releases & security", shown.title.resolve())
        assertNull(shown.link, "only links of the app")
        assertEquals("m-1", shown.tag)
    }

    @Test
    fun anAlertThatLostItsLinkGetsItFromTheIds() = pushTest {
        val inbox = koin.get<PushInbox>()
        messages.of("review_requested").forEach { inbox.receive(it) }
        messages.of("approval").forEach { inbox.receive(it) }
        val (review, approval) = notifier.shown
        assertEquals(DeepLink.PullRequest(GITHUB, "github:northwind-labs/trailhead-ios", 41).url, review.link)
        assertEquals(NotificationImage.Host("github"), review.image)
        assertEquals("810001-run-live", approval.approval?.runId)
        assertEquals("production", approval.approval?.environment)
        assertEquals(PushChannel.DEPLOYMENT_APPROVAL, approval.channel)
    }

    @Test
    fun anAppStoreAlertNamesTheAppThatOnlyThisDeviceKnows() = pushTest {
        val app = PushHookApp("6479201102", "Ledger")
        koin.get<AppStorePush>().enable(account(APP_STORE), app)
        messages.of("version_status").forEach { koin.get<PushInbox>().receive(it) }
        val shown = notifier.shown.single()
        assertEquals("Ledger", shown.title.resolve())
        assertTrue("Rejected" in shown.lines.single().resolve())
        assertEquals(DeepLink.App(APP_STORE, app.appId).url, shown.link)
    }

    @Test
    fun aSaleIsKeptAndNamesItsPrice() = pushTest {
        val dao = koin.get<StackDatabase>().revenueEventDao()
        val before = dao.observeSince(0).first().size
        messages.of("revenue").forEach { koin.get<PushInbox>().receive(it) }
        val shown = notifier.shown.single()
        assertEquals("Trailhead", shown.title.resolve())
        assertTrue("trailhead.pro.yearly" in shown.lines.single().resolve() && "29" in shown.lines.single().resolve())
        assertEquals(before + 1, dao.observeSince(0).first().size)
        messages.of("play_revenue").forEach { koin.get<PushInbox>().receive(it) }
        assertEquals(
            "Google Play",
            notifier.shown
                .last()
                .title
                .resolve(),
        )
        assertEquals(before + 2, dao.observeSince(0).first().size)
    }

    @Test
    fun anAlertOfAHookNobodyKnowsKeepsTheGeneralText() = pushTest {
        val payload = """{"title":{"key":"app_store_connect_title"},"body":{"key":"build_processed_body"},
            "sc":{"kind":"build_processing","host":"appStoreConnect","hookId":"gone"}}"""
        koin.get<PushInbox>().receive(data(payload, category = "build_processing"))
        assertEquals(
            "App Store Connect",
            notifier.shown
                .single()
                .title
                .resolve(),
        )
        assertEquals(
            "A build finished processing",
            notifier.shown
                .single()
                .lines
                .single()
                .resolve(),
        )
    }

    @Test
    fun messagesNeverPrintWhatTheyCarry() {
        val message = assertNotNull(PushMessage.of(data(README_ALERT)))
        assertIs<PushMessage.Content.Alert>(message.content)
        assertFalse("avery" in message.toString() || "octo" in message.toString())
    }

    @Test
    fun theOtherAlertsOfTheDemoHaveWordsToo() = pushTest {
        listOf("pr_approved", "pr_comment", "ci_failed", "release", "star", "on_hold").forEach { name ->
            messages.of(name).forEach { koin.get<PushInbox>().receive(it) }
        }
        assertEquals(6, notifier.shown.size)
        notifier.shown.forEach { shown -> assertTrue("%" !in (shown.title.resolve() + shown.lines.first().resolve())) }
        assertEquals("stackconnect://push-subscription/manage", notifier.shown.last().link)
        assertEquals(PushChannel.SUBSCRIPTION, notifier.shown.last().channel)
    }
}
