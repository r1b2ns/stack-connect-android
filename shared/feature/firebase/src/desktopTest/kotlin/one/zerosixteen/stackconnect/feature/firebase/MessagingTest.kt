package one.zerosixteen.stackconnect.feature.firebase

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import io.github.r1b2ns.stackcore.CloudMessage
import io.github.r1b2ns.stackcore.CloudMessageDeliveryPage
import io.github.r1b2ns.stackcore.CloudMessageTarget
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.CampaignRecord
import one.zerosixteen.stackconnect.core.model.CampaignStatus
import one.zerosixteen.stackconnect.core.model.CampaignTarget
import one.zerosixteen.stackconnect.core.model.FirebaseAppModel
import one.zerosixteen.stackconnect.core.model.FirebaseAppPlatform
import one.zerosixteen.stackconnect.core.model.FirebaseAppsCache
import one.zerosixteen.stackconnect.core.providers.firebase.FirebaseConnection
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_fcm_unknown_message
import one.zerosixteen.stackconnect.core.resources.partially_sent
import one.zerosixteen.stackconnect.feature.firebase.messaging.Audience
import one.zerosixteen.stackconnect.feature.firebase.messaging.Campaigns
import one.zerosixteen.stackconnect.feature.firebase.messaging.MessagingViewModel
import one.zerosixteen.stackconnect.feature.firebase.messaging.NewCampaignViewModel
import one.zerosixteen.stackconnect.feature.firebase.messaging.targets
import one.zerosixteen.stackconnect.feature.firebase.messaging.topic
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MessagingTest {
    private fun Demo.messaging() = keep(koin.get<MessagingViewModel> { parametersOf(NORTHWIND, TRAILHEAD) })

    private fun Demo.campaign() = keep(koin.get<NewCampaignViewModel> { parametersOf(NORTHWIND, TRAILHEAD) })

    /** What each topic gets for an answer, and what was asked of Google. */
    private class Topics(
        private val real: FirebaseConnection,
        private val asked: MutableList<String>,
        private val answers: Map<String, AppError>,
    ) :
        FirebaseConnection by real {
        override suspend fun send(projectId: String, message: CloudMessage): Outcome<String> {
            val topic = (message.target as CloudMessageTarget.Topic).topic
            asked += topic
            return answers[topic]?.let { Outcome.Failure(it) } ?: real.send(projectId, message)
        }
    }

    private class NoReportsOf(private val real: FirebaseConnection, private val appIds: Set<String>) : FirebaseConnection by real {
        override suspend fun deliveryData(projectId: String, androidAppId: String, pageToken: String?): Outcome<CloudMessageDeliveryPage> =
            if (androidAppId in appIds) offline() else real.deliveryData(projectId, androidAppId, pageToken)
    }

    private suspend fun Demo.storeApps(vararg apps: FirebaseAppModel) =
        koin.get<CacheStore>().save(
            CacheTypes.firebaseApps,
            CacheIds.firebaseApps(NORTHWIND, TRAILHEAD),
            FirebaseAppsCache(apps.toList()),
            NORTHWIND,
        )

    private fun NewCampaignViewModel.write(topic: String? = null) {
        form.title.setTextAndPlaceCursorAtEnd("New trails")
        form.body.setTextAndPlaceCursorAtEnd("Three loops near you")
        topic?.let { form.topic.setTextAndPlaceCursorAtEnd(it) }
    }

    private suspend fun NewCampaignViewModel.pickAllApps() {
        val apps = checkNotNull(state.until { it.apps != null }.apps)
        form.target = CampaignTarget.USER_SEGMENT
        apps.forEach(::toggle)
    }

    private suspend fun Demo.history(): List<CampaignRecord> = koin.get<Campaigns>().observe(TRAILHEAD).first()

    @Test
    fun aPushIsAskedAboutAndSentOnce() = demoTest {
        val asked = mutableListOf<String>()
        answer { Topics(it, asked, emptyMap()) }
        val model = campaign()
        model.write("news")
        model.ask()
        assertEquals(Audience.Topic("news"), model.state.value.confirming)
        assertTrue(asked.isEmpty())
        model.send()
        model.send()
        model.state.until { it.isDone }
        assertEquals(listOf("news"), asked)
        val record = history().single()
        assertEquals(CampaignStatus.SENT, record.status)
        assertEquals(1, record.messageIds.size)
        assertEquals(1, tracker.count(AnalyticsAction.SEND_CAMPAIGN))
    }

    @Test
    fun whatIsMissingIsMarkedAndNothingIsAsked() = demoTest {
        val model = campaign()
        model.ask()
        assertNull(model.state.value.confirming)
        assertNotNull(model.form.errors.title)
        assertNotNull(model.form.errors.body)
        assertNotNull(model.form.errors.target)
        model.write()
        model.form.target = CampaignTarget.USER_SEGMENT
        model.ask()
        assertNull(model.form.errors.title)
        assertNotNull(model.form.errors.target)
    }

    @Test
    fun onlyTheAppsThatFailedGetItAgain() = demoTest {
        storeApps(app("1", "com.northwind.a"), app("2", "com.northwind.b"))
        val asked = mutableListOf<String>()
        answer { Topics(it, asked, mapOf("com.northwind.b" to AppError.RateLimited())) }
        val model = campaign()
        model.write()
        model.pickAllApps()
        model.ask()
        model.send()
        val state = model.state.until { it.result.failures.isNotEmpty() && !it.isSending }
        assertFalse(state.isDone)
        assertEquals(
            "New trails",
            model.form.title.text
                .toString(),
        )
        assertEquals(UiText.of(Res.string.partially_sent, 1, 2), model.problem.until { it != null }?.title)
        assertEquals(CampaignStatus.PARTIALLY_FAILED, history().single().status)
        answer { Topics(it, asked, emptyMap()) }
        model.ask()
        model.send()
        model.state.until { it.isDone }
        assertEquals(listOf("com.northwind.a", "com.northwind.b", "com.northwind.b"), asked)
        val record = history().single()
        assertEquals(CampaignStatus.SENT to 2, record.status to record.sentCount)
    }

    @Test
    fun aLostAnswerIsNeitherAFailureNorTriedAgain() = demoTest {
        val asked = mutableListOf<String>()
        answer { Topics(it, asked, mapOf("news" to AppError.InvalidResponse())) }
        val model = campaign()
        model.write("news")
        model.ask()
        model.send()
        val state = model.state.until { it.isDone }
        assertEquals(setOf("news"), state.result.unknown)
        assertNull(model.problem.value)
        assertEquals(CampaignStatus.UNKNOWN, history().single().status)
        assertEquals(1, asked.size)
        val messaging = messaging()
        messaging.tellSent(state.result)
        assertEquals(UiText.of(Res.string.android_fcm_unknown_message), messaging.notices.first().text)
    }

    @Test
    fun aTopicIsNamedAfterTheApp() {
        assertEquals("com.northwind.trail_head", app("1", "com.northwind.trail head").topic)
        assertEquals(1, Audience.Apps(listOf(app("1", "com.a"), app("2", "com.a"))).targets.size)
    }

    @Test
    fun aDeletedCampaignComesBack() = demoTest {
        val sender = campaign()
        sender.write("news")
        sender.ask()
        sender.send()
        sender.state.until { it.isDone }
        val model = messaging()
        val campaign = checkNotNull(model.state.until { !it.campaigns.isNullOrEmpty() }.campaigns).single()
        model.delete(campaign)
        model.state.until { it.campaigns?.isEmpty() == true }
        checkNotNull(model.notices.first().onAction)()
        assertEquals(
            campaign,
            model.state
                .until { !it.campaigns.isNullOrEmpty() }
                .campaigns
                ?.single(),
        )
    }

    @Test
    fun theReportsWaitUntilTheyAreLookedAt() = demoTest {
        val model = messaging()
        assertNull(
            model.state
                .until { it.campaigns != null }
                .reports.reports,
        )
        model.openReports()
        val reports = checkNotNull(
            model.state
                .until { it.reports.reports != null }
                .reports.reports,
        )
        assertTrue(reports.isNotEmpty())
        assertEquals(reports.sortedByDescending { it.date }, reports)
    }

    @Test
    fun theAppWithoutAReportIsNamedBesideTheOthers() = demoTest {
        storeApps(app(ANDROID_APP, "com.northwind.a"), app("2", "com.northwind.b"))
        answer { NoReportsOf(it, setOf("2")) }
        val model = messaging()
        model.openReports()
        val state = model.state.until { it.reports.reports != null }.reports
        assertEquals("App 2", state.failed.single().appName)
        assertTrue(state.reports.orEmpty().isNotEmpty())
        answer { NoReportsOf(it, setOf("2", ANDROID_APP)) }
        model.refresh()
        val stale = model.state.until { it.reports.load.failure != null }.reports
        assertEquals(state.reports, stale.reports)
    }

    @Test
    fun aProjectWithoutAndroidAppsSaysWhy() = demoTest {
        storeApps(app("1", "com.northwind.a").copy(platform = FirebaseAppPlatform.IOS))
        val model = messaging()
        model.openReports()
        val state = model.state.until { it.reports.reports != null }.reports
        assertFalse(state.hasAndroidApps)
        assertEquals(emptyList(), state.reports)
    }

    private fun app(id: String, identifier: String) = FirebaseAppModel(id, FirebaseAppPlatform.ANDROID, "App $id", identifier)

    private companion object {
        const val ANDROID_APP = "1:483920175624:android:3e9d7c1b5a2f4e60"
    }
}
