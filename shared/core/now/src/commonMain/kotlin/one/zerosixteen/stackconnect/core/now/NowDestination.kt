package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseKey
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.ProviderType

/** Where a card, a row or a header leads. [analytics] is the `destination` parameter. */
sealed class NowDestination(val analytics: String) {
    /** The account it needs, to notice when it is gone. */
    open val accountId: String? get() = null

    data class App(val provider: ProviderType, override val accountId: String, val appId: String) :
        NowDestination(if (provider == ProviderType.APPLE) "app_detail" else "google_play_app_detail")

    data class AppStoreVersion(override val accountId: String, val appId: String, val versionId: String) :
        NowDestination("version_detail")

    data class Submissions(override val accountId: String, val appId: String) : NowDestination("submissions")

    data class PlayRelease(override val accountId: String, val packageName: String, val key: GooglePlayReleaseKey) :
        NowDestination("google_play_release_detail")

    data class PlayTracks(override val accountId: String, val packageName: String) : NowDestination("google_play_tracks")

    data class TestFlight(override val accountId: String, val appId: String) : NowDestination("test_flight")

    data class BetaFeedback(override val accountId: String, val appId: String, val isCrash: Boolean, val feedbackId: String) :
        NowDestination("test_flight_feedback_detail")

    data class Review(override val accountId: String, val appId: String, val reviewId: String, val crashSpikeVersion: String? = null) :
        NowDestination("review_detail")

    data class AppReviews(override val accountId: String, val appId: String) : NowDestination("ratings_reviews")

    data object AllReviews : NowDestination("all_reviews")

    data class Analytics(override val accountId: String, val projectId: String) : NowDestination("analytics_dashboard")

    data class RemoteConfig(override val accountId: String, val projectId: String) : NowDestination("remote_config")

    data class PipelineRun(override val accountId: String, val repositoryId: String, val runId: String) :
        NowDestination("pipeline_run_detail")

    data class PipelineRuns(override val accountId: String, val repositoryId: String) : NowDestination("code_runs")

    data class Repository(override val accountId: String, val repositoryId: String) : NowDestination("code_repository_detail")

    data class PullRequest(override val accountId: String, val repositoryId: String, val number: Int) : NowDestination("pull_request")

    data class Delivery(override val accountId: String, val repositoryId: String, val runId: String) : NowDestination("delivery_tracker")

    data class Certificate(override val accountId: String, val certificateId: String) : NowDestination("certificate_detail")

    data class Profile(override val accountId: String, val profileId: String) : NowDestination("profile_detail")

    data class Project(val projectId: String) : NowDestination("stack_project")

    data class Reconnect(override val accountId: String) : NowDestination("account_reconnect")

    data class WidgetList(val kind: NowWidgetKind) : NowDestination("now_widget_list")

    /** The runs the number of the pipelines counts. */
    data object RecentRuns : NowDestination("now_pipeline_runs")

    /** "All apps and accounts". */
    data object AllApps : NowDestination("all_apps_and_accounts")
}
