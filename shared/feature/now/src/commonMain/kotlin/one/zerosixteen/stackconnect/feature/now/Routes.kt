package one.zerosixteen.stackconnect.feature.now

import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.deliveries.repositoryId
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.AllReviewsRoute
import one.zerosixteen.stackconnect.core.navigation.AppReviewsRoute
import one.zerosixteen.stackconnect.core.navigation.AppStoreAppRoute
import one.zerosixteen.stackconnect.core.navigation.AppStoreVersionRoute
import one.zerosixteen.stackconnect.core.navigation.CertificateRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.DeliveryRoute
import one.zerosixteen.stackconnect.core.navigation.FeedbackDetailRoute
import one.zerosixteen.stackconnect.core.navigation.FirebaseAnalyticsRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayAppRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayReleaseRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayTracksRoute
import one.zerosixteen.stackconnect.core.navigation.PipelineRunRoute
import one.zerosixteen.stackconnect.core.navigation.PipelineRunsRoute
import one.zerosixteen.stackconnect.core.navigation.ProfileRoute
import one.zerosixteen.stackconnect.core.navigation.ProjectRoute
import one.zerosixteen.stackconnect.core.navigation.PullRequestRoute
import one.zerosixteen.stackconnect.core.navigation.RemoteConfigRoute
import one.zerosixteen.stackconnect.core.navigation.RepositoryRoute
import one.zerosixteen.stackconnect.core.navigation.ReviewRoute
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.navigation.SubmissionsRoute
import one.zerosixteen.stackconnect.core.navigation.TestFlightRoute
import one.zerosixteen.stackconnect.core.now.NowDestination

/** The screens only Now opens. */
@Serializable
internal data class NowWidgetListRoute(private val kindName: String) : Route {
    val kind: NowWidgetKind get() = NowWidgetKind.entries.firstOrNull { it.raw == kindName } ?: NowWidgetKind.UNKNOWN

    companion object {
        fun of(kind: NowWidgetKind) = NowWidgetListRoute(kind.raw)
    }
}

/** The runs the number of the pipelines counts. */
@Serializable
internal data object RecentRunsRoute : Route

/** @param source for analytics: how the user got here */
@Serializable
internal data class EditNowRoute(val source: String) : Route

@Serializable
internal data class NowGalleryRoute(val source: String) : Route

/** "All apps and accounts". */
@Serializable
internal data object AllAppsRoute : Route

@Serializable
internal data object CustomizeWidgetsRoute : Route

/** `null` when the app knows no way there. */
internal fun NowDestination.route(): Route? = when (this) {
    is NowDestination.App -> when (provider) {
        ProviderType.APPLE -> AppStoreAppRoute(accountId, appId)
        ProviderType.GOOGLE_PLAY -> GooglePlayAppRoute(accountId, appId)
        else -> null
    }

    is NowDestination.AppStoreVersion -> AppStoreVersionRoute(accountId, appId, versionId)

    is NowDestination.Submissions -> SubmissionsRoute(accountId, appId)

    is NowDestination.PlayRelease -> GooglePlayReleaseRoute.of(accountId, packageName, key.track, key.versionCodes)

    is NowDestination.PlayTracks -> GooglePlayTracksRoute(accountId, packageName)

    is NowDestination.TestFlight -> TestFlightRoute(accountId, appId)

    is NowDestination.BetaFeedback -> FeedbackDetailRoute(accountId, appId, isCrash, feedbackId)

    is NowDestination.Review -> ReviewRoute(accountId, appId, reviewId, crashSpikeVersion)

    is NowDestination.AppReviews -> AppReviewsRoute(accountId, appId)

    NowDestination.AllReviews -> AllReviewsRoute

    is NowDestination.Analytics -> FirebaseAnalyticsRoute(accountId, projectId)

    is NowDestination.RemoteConfig -> RemoteConfigRoute(accountId, projectId)

    is NowDestination.PipelineRun -> PipelineRunRoute(accountId, repositoryId, runId)

    is NowDestination.PipelineRuns -> PipelineRunsRoute(accountId, repositoryId)

    is NowDestination.Repository -> RepositoryRoute(accountId, repositoryId)

    is NowDestination.PullRequest -> PullRequestRoute(accountId, repositoryId, number)

    is NowDestination.Delivery -> DeliveryRoute(accountId, repositoryId, runId)

    is NowDestination.Certificate -> CertificateRoute(accountId, certificateId)

    is NowDestination.Profile -> ProfileRoute(accountId, profileId)

    is NowDestination.Project -> ProjectRoute(projectId)

    is NowDestination.Reconnect -> ConnectAccountRoute.reconnect(accountId, ConnectSource.NOW)

    is NowDestination.WidgetList -> NowWidgetListRoute.of(kind)

    NowDestination.RecentRuns -> RecentRunsRoute

    NowDestination.AllApps -> AllAppsRoute
}
