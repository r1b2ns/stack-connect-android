package one.zerosixteen.stackconnect.core.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The cases of `DeepLinkTests`, `TodayDeepLinkTests`, `RevenueDeepLinkTests` and `PushBillingDeepLinkTests` on iOS. */
class DeepLinkTest {
    private val repository = "gitlab:group/sub/app"

    private val links = listOf(
        DeepLink.Home to "stackconnect://home",
        DeepLink.Today to "stackconnect://today",
        DeepLink.Reviews to "stackconnect://reviews",
        DeepLink.NewProject to "stackconnect://new-project",
        DeepLink.NetworkAudit to "stackconnect://network-audit",
        DeepLink.TestFlight to "stackconnect://testflight",
        DeepLink.RemoteConfig to "stackconnect://remote-config",
        DeepLink.Certificates to "stackconnect://certificates",
        DeepLink.App("acc-1", "com.example.app") to "stackconnect://app/acc%2D1/com%2Eexample%2Eapp",
        DeepLink.Review("a", "b", "c") to "stackconnect://review/a/b/c",
        DeepLink.Reimport("a b") to "stackconnect://reimport/a%20b",
        DeepLink.AnalyticsDashboard("a", "p") to "stackconnect://analytics/a/p",
        DeepLink.Delivery("a", repository, "7") to "stackconnect://delivery/a/gitlab%3Agroup%2Fsub%2Fapp/7",
        DeepLink.PipelineRun("a", repository, "7") to "stackconnect://run/a/gitlab%3Agroup%2Fsub%2Fapp/7",
        DeepLink.PullRequest("a", repository, 42) to "stackconnect://pull-request/a/gitlab%3Agroup%2Fsub%2Fapp/42",
        DeepLink.Repository("a", "github:owner/é") to "stackconnect://repository/a/github%3Aowner%2F%C3%A9",
        DeepLink.Revenue("a", "1") to "stackconnect://revenue/a/1",
        DeepLink.PushSubscriptionManage to "stackconnect://push-subscription/manage",
        DeepLink.PushSubscriptionSubscribe to "stackconnect://push-subscription/subscribe",
    )

    @Test
    fun everyLinkIsWrittenAndReadBack() = links.forEach { (link, url) ->
        assertEquals(url, link.url)
        assertEquals(link, DeepLink.parse(url))
    }

    @Test
    fun aQueryAndExtraSegmentsChangeNothing() {
        assertEquals(DeepLink.Home, DeepLink.parse("stackconnect://home?source=widget"))
        assertEquals(DeepLink.App("a", "b"), DeepLink.parse("stackconnect://app/a/b/c/d?source=widget#x"))
        assertEquals(DeepLink.Reviews, DeepLink.parse("stackconnect://reviews/"))
    }

    @Test
    fun incompleteOrUnknownLinksAreNothing() {
        val invalid = listOf(
            "https://example.com/app/a/b",
            "stackconnect://",
            "stackconnect://nothing",
            "stackconnect://app/a",
            "stackconnect://review/a/b",
            "stackconnect://reimport",
            "stackconnect://analytics/a",
            "stackconnect://run/a/b",
            "stackconnect://delivery/a/b",
            "stackconnect://repository/a",
            "stackconnect://revenue/a",
            "stackconnect://pull-request/a/b/0",
            "stackconnect://pull-request/a/b/-3",
            "stackconnect://pull-request/a/b/main",
            "stackconnect://push-subscription",
            "stackconnect://push-subscription/other",
            "stackconnect://push-subscription/manage/now",
            "stackconnect://reimport/" + "a".repeat(5_000),
        )
        invalid.forEach { assertNull(DeepLink.parse(it), it) }
    }

    @Test
    fun aBrokenEscapeStaysAsText() {
        assertEquals(DeepLink.Reimport("100%"), DeepLink.parse("stackconnect://reimport/100%"))
    }
}
