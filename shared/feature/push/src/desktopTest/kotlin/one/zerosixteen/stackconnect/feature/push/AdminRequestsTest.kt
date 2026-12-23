package one.zerosixteen.stackconnect.feature.push

import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.push.hooks.PushFailure
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.feature.push.common.AdminRequests
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AdminRequestsTest {
    private val requests = AdminRequests("https://example.com/app")

    private fun failure(kind: PushFailure.Kind, serviceAccount: String? = null) = PushFailure(
        kind,
        UiText.Plain(""),
        AnalyticsErrorCategory.FORBIDDEN,
        projectId = "northwind-play",
        serviceAccount = serviceAccount,
    )

    @Test
    fun theRoleIsAskedForTheServiceAccountWhenItIsKnown() = runBlocking {
        val email = "reader@northwind-play.iam.example.com"
        val known = assertNotNull(requests.ofGoogleCloud(failure(PushFailure.Kind.PUB_SUB_ROLE, email)))
        assertEquals(2, known.text().split(email).size - 1, "in the values and in the step")
        val unknown = assertNotNull(requests.ofGoogleCloud(failure(PushFailure.Kind.PUB_SUB_ROLE))).text()
        assertTrue("project=northwind-play" in unknown && "%" !in unknown, unknown)
    }

    @Test
    fun theAnalyticsLearnsTheStepAndNothingElse() {
        val kinds = listOf(PushFailure.Kind.PUB_SUB_ROLE, PushFailure.Kind.PUB_SUB_API, PushFailure.Kind.PUB_SUB_POLICY)
        val all = kinds.mapNotNull { requests.ofGoogleCloud(failure(it, "a@example.com")) } +
            requests.ofPlayConsole("topic", emptyList()) + requests.ofAppStoreKey(true) + requests.ofAppStoreKey(false)
        val expected = listOf(
            "pubsub_admin",
            "enable_pubsub_api",
            "allow_google_play_publisher",
            "play_console_notifications",
            "asc_server_notifications_key",
            "asc_webhooks_key",
        )
        assertEquals(expected.map { it.analytics }, all.map { it.details[AnalyticsParameterKey.PERMISSION] })
        assertTrue(all.all { it.details.size == 2 })
    }
}
