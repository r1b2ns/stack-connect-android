package one.zerosixteen.stackconnect.core.push.notify

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsDeploymentReviewSource
import one.zerosixteen.stackconnect.core.navigation.EXTRA_LINK_SOURCE
import one.zerosixteen.stackconnect.core.push.approval.ApprovalRequest
import one.zerosixteen.stackconnect.core.push.approval.PermissionMessage
import one.zerosixteen.stackconnect.core.push.live.LiveIcon
import one.zerosixteen.stackconnect.core.push.live.LiveNotification
import one.zerosixteen.stackconnect.core.push.live.LiveSegment
import one.zerosixteen.stackconnect.core.push.live.LiveTone
import one.zerosixteen.stackconnect.core.resources.UiText
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class SystemNotifierTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val stale = mutableMapOf<String, Instant>()
    private val notifier = SystemNotifier(app, NotificationImages(app, icons = null), stale::put)

    private val approval = ApprovalRequest(
        accountId = "a",
        repositoryId = "github:octo-org/demo",
        source = AnalyticsDeploymentReviewSource.NOTIFICATION,
        tag = "t-1",
        runId = "1",
        environment = "production",
    )

    private fun alert(tag: String = "t-1", group: String? = null) = PushNotification(
        tag = tag,
        channel = PushChannel.PULL_REQUESTS,
        title = UiText.Plain("Review requested"),
        lines = listOf(UiText.Plain("Fix the login screen")),
        subText = "octo-org/demo",
        group = group,
        link = "stackconnect://pull-request/a/r/42",
    )

    private fun live(isFinal: Boolean = false, since: Instant? = Instant.fromEpochSeconds(1_797_999_900)) = LiveNotification(
        key = "k",
        channel = PushChannel.LIVE_RUNS,
        title = UiText.Plain("Release #808"),
        subText = UiText.Plain("octo-org/demo"),
        status = UiText.Plain("Running"),
        chip = UiText.Plain("Running"),
        details = listOf(UiText.Plain("Test, step 2 of 2")),
        icon = LiveIcon.RUNNING,
        tone = LiveTone.RUNNING,
        segments = listOf(LiveSegment(LiveTone.DONE), LiveSegment(LiveTone.RUNNING)),
        progress = 0.75,
        since = since,
        isFinal = isFinal,
        link = "stackconnect://run/a/r/1",
    )

    private fun posted(tag: String): Notification? = manager.activeNotifications.find { it.tag == tag }?.notification

    @Before
    fun setUp() = shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @Test
    fun aLockedScreenShowsOnlyTheKind() = runTest {
        notifier.show(alert())
        val shown = assertNotNull(posted("t-1"))
        assertEquals("Review requested", shown.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals(Notification.VISIBILITY_PRIVATE, shown.visibility)
        val locked = shown.publicVersion.extras
        assertEquals("Pull requests", locked.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertNull(locked.getCharSequence(Notification.EXTRA_TEXT))
    }

    /** `subText` is on the line of the title when the notification is small, and cut it. */
    @Test
    fun theTitleHasItsLineAlone() = runTest {
        notifier.show(alert())
        notifier.show(live())
        val shown = listOf("t-1", "k").map { assertNotNull(posted(it)).extras }
        assertEquals(listOf(null, null), shown.map { it.getCharSequence(Notification.EXTRA_SUB_TEXT) })
        assertEquals(
            listOf("Fix the login screen · octo-org/demo", "Running · octo-org/demo"),
            shown.map { it.getCharSequence(Notification.EXTRA_TEXT).toString() },
        )
        assertEquals("octo-org/demo", shown.first().getCharSequence(Notification.EXTRA_SUMMARY_TEXT).toString())
    }

    @Test
    fun aTapOpensTheLinkInsideTheApp() = runTest {
        notifier.show(alert())
        val intent = shadowOf(posted("t-1")!!.contentIntent).savedIntent
        assertEquals("stackconnect://pull-request/a/r/42", intent.dataString)
        assertEquals(app.packageName, intent.`package`)
        assertEquals("notification", intent.getStringExtra(EXTRA_LINK_SOURCE))
    }

    @Test
    fun everyKindHasItsChannel() = runTest {
        notifier.prepareChannels()
        assertEquals(PushChannel.entries.map { it.id }.toSet(), manager.notificationChannels.map { it.id }.toSet())
        assertTrue(manager.notificationChannels.none { it.name.isNullOrBlank() || it.group == null })
        assertFalse(notifier.isBlocked(PushChannel.LIVE_RUNS))
    }

    @Test
    fun theAnswersToADeploymentAskForTheUnlock() = runTest {
        notifier.show(alert().copy(approval = approval))
        val (approve, reject) = posted("t-1")!!.actions
        assertEquals(listOf("Approve", "Reject"), listOf(approve, reject).map { it.title.toString() })
        assertTrue(approve.isAuthenticationRequired && reject.isAuthenticationRequired)
        val intents = listOf(approve, reject).map { shadowOf(it.actionIntent).savedIntent }
        assertEquals(listOf("APPROVED", "REJECTED"), intents.map { it.getStringExtra(NotificationIntents.EXTRA_DECISION) })
        assertEquals(listOf("t-1", "t-1"), intents.map { NotificationIntents.idOf(it) })
        assertEquals(NotificationReceiver::class.java.name, intents.first().component?.className)
    }

    @Test
    @Config(sdk = [30])
    fun beforeAndroid12AScreenAsksForTheUnlock() = runTest {
        notifier.show(alert().copy(approval = approval))
        val intent = shadowOf(posted("t-1")!!.actions.first().actionIntent).savedIntent
        assertEquals(UnlockActivity::class.java.name, intent.component?.className)
    }

    @Test
    fun whatNeedsAnAdminCanBeAskedFor() = runTest {
        val message = PermissionMessage(PermissionMessage.Permission.APPROVE_DEPLOYMENTS, "github:octo-org/demo", "production")
        notifier.show(alert().copy(permissionRequest = message))
        val action = posted("t-1")!!.actions.single()
        assertEquals(PermissionShareActivity::class.java.name, shadowOf(action.actionIntent).savedIntent.component?.className)
    }

    @Test
    fun moreOfOneRepositoryGetASummary() = runTest {
        notifier.show(alert("t-1", "github:octo-org/demo"))
        assertEquals(1, manager.activeNotifications.size)
        notifier.show(alert("t-2", "github:octo-org/demo"))
        val summary = manager.activeNotifications.map { it.notification }.single { it.flags and Notification.FLAG_GROUP_SUMMARY != 0 }
        assertEquals("github:octo-org/demo", summary.group)
        notifier.cancel("t-1")
        assertEquals(2, manager.activeNotifications.size)
        notifier.cancel("t-2")
        assertEquals(0, manager.activeNotifications.size, "no summary of nothing stays")
    }

    @Test
    fun runsAreNeverHiddenUnderOneLine() = runTest {
        notifier.show(live())
        notifier.show(live().copy(key = "k2"))
        assertEquals(listOf("k", "k2"), manager.activeNotifications.map { it.notification.group })
    }

    @Test
    fun aRunIsALiveUpdateFromAndroid16() = runTest {
        notifier.show(live())
        val shown = assertNotNull(posted("k"))
        assertTrue(shown.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertTrue(NotificationCompat.isRequestPromotedOngoing(shown))
        assertEquals("android.app.Notification\$ProgressStyle", shown.extras.getString(Notification.EXTRA_TEMPLATE))
        assertEquals(150, shown.extras.getInt(Notification.EXTRA_PROGRESS))
        assertTrue(shown.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertEquals(NotificationIntents.ACTION_DISMISSED, shadowOf(shown.deleteIntent).savedIntent.action)
    }

    @Test
    fun whatEndedCanBeSwipedAway() = runTest {
        notifier.show(live(isFinal = true, since = null))
        val shown = assertNotNull(posted("k"))
        assertEquals(0, shown.flags and Notification.FLAG_ONGOING_EVENT)
        assertFalse(NotificationCompat.isRequestPromotedOngoing(shown))
    }

    @Test
    @Config(sdk = [34])
    fun aRunIsAPlainOngoingNotificationBefore() = runTest {
        notifier.show(live())
        val shown = assertNotNull(posted("k"))
        assertTrue(shown.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertEquals(75, shown.extras.getInt(Notification.EXTRA_PROGRESS))
        val text = shown.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString()
        assertTrue("Test, step 2 of 2" in text)
        // A small one with a bar puts the summary on the line of the title, which has no room for both.
        assertEquals(null, shown.extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT))
        assertTrue(text.lines().last().endsWith("demo"), text)
        notifier.cancel("k")
        assertNull(posted("k"))
    }

    @Test
    fun withoutThePermissionNothingShows() = runTest {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notifier.show(alert())
        notifier.show(live())
        assertEquals(0, manager.activeNotifications.size)
    }

    @Test
    fun theSettingsOfAChannelOpen() {
        notifier.openSettings(PushChannel.LIVE_RUNS)
        val intent: Intent = shadowOf(app).nextStartedActivity
        assertEquals(PushChannel.LIVE_RUNS.id, intent.getStringExtra("android.provider.extra.CHANNEL_ID"))
    }
}
