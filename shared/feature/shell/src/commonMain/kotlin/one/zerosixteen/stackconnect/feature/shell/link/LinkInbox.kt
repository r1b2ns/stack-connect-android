package one.zerosixteen.stackconnect.feature.shell.link

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsDeepLinkDestination
import one.zerosixteen.stackconnect.core.analytics.generated.DeepLinkSource
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import one.zerosixteen.stackconnect.core.navigation.LinkTarget

/**
 * Takes the links from outside the app. One waits while the app is locked, and a newer one replaces it: nothing opens
 * behind the lock screen.
 */
class LinkInbox(private val resolver: LinkResolver, private val analytics: AnalyticsTracker, private val isLocked: StateFlow<Boolean>) {
    private val waiting = MutableStateFlow<Waiting?>(null)

    // Not a data class: the same link twice is two requests.
    private class Waiting(val link: DeepLink)

    /** @param source who sent it, `null` to read it from the link. Only its kind is counted, never an id. */
    fun receive(url: String, source: DeepLinkSource? = null) {
        val link = DeepLink.parse(url)
        analytics.track(AnalyticsEvent.openedFrom(source ?: sourceOf(url), link.analyticsValue))
        if (link != null) waiting.value = Waiting(link)
    }

    /** Waits for the next link that leads somewhere. */
    suspend fun next(): LinkTarget {
        while (true) {
            val next = combine(waiting, isLocked) { item, locked -> item.takeUnless { locked } }.filterNotNull().first()
            waiting.compareAndSet(next, null)
            resolver.resolve(next.link)?.let { return it }
        }
    }

    private fun sourceOf(url: String): DeepLinkSource {
        val query = url.substringBefore('#').substringAfter('?', missingDelimiterValue = "")
        return when (query.split('&').firstOrNull { it.startsWith("source=") }?.removePrefix("source=")) {
            DeepLinkSource.WIDGET.value -> DeepLinkSource.WIDGET
            DeepLinkSource.WIDGET_CONNECT_ACCOUNT.value -> DeepLinkSource.WIDGET_CONNECT_ACCOUNT
            else -> DeepLinkSource.URL
        }
    }
}

internal val DeepLink?.analyticsValue: AnalyticsDeepLinkDestination
    get() = when (this) {
        null -> AnalyticsDeepLinkDestination.UNKNOWN
        DeepLink.Home -> AnalyticsDeepLinkDestination.HOME
        DeepLink.Today -> AnalyticsDeepLinkDestination.TODAY
        DeepLink.Reviews -> AnalyticsDeepLinkDestination.REVIEWS
        DeepLink.NetworkAudit -> AnalyticsDeepLinkDestination.NETWORK_AUDIT
        DeepLink.TestFlight -> AnalyticsDeepLinkDestination.TEST_FLIGHT
        DeepLink.RemoteConfig -> AnalyticsDeepLinkDestination.REMOTE_CONFIG
        DeepLink.Certificates -> AnalyticsDeepLinkDestination.CERTIFICATES
        DeepLink.NewProject -> AnalyticsDeepLinkDestination.NEW_PROJECT
        is DeepLink.App -> AnalyticsDeepLinkDestination.APP
        is DeepLink.Review -> AnalyticsDeepLinkDestination.REVIEW
        is DeepLink.Reimport -> AnalyticsDeepLinkDestination.REIMPORT
        is DeepLink.AnalyticsDashboard -> AnalyticsDeepLinkDestination.ANALYTICS_DASHBOARD
        is DeepLink.Delivery -> AnalyticsDeepLinkDestination.DELIVERY
        is DeepLink.PipelineRun -> AnalyticsDeepLinkDestination.PIPELINE_RUN
        is DeepLink.PullRequest -> AnalyticsDeepLinkDestination.PULL_REQUEST
        is DeepLink.Repository -> AnalyticsDeepLinkDestination.REPOSITORY
        is DeepLink.Revenue -> AnalyticsDeepLinkDestination.REVENUE
        DeepLink.PushSubscriptionManage -> AnalyticsDeepLinkDestination.PUSH_SUBSCRIPTION_MANAGE
        DeepLink.PushSubscriptionSubscribe -> AnalyticsDeepLinkDestination.PUSH_SUBSCRIPTION_SUBSCRIBE
    }
