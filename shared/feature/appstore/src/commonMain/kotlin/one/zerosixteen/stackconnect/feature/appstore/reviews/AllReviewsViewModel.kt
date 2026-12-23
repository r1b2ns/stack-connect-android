package one.zerosixteen.stackconnect.feature.appstore.reviews

import androidx.compose.runtime.Immutable
import androidx.compose.ui.semantics.error
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.sync.SyncRequest
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.AccountReview
import one.zerosixteen.stackconnect.core.sync.data.CustomerReviewRepository
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureViewModel

enum class ReviewFilter(val value: String) { ALL("all"), APP_STORE("app_store"), GOOGLE_PLAY("google_play"), UNREPLIED("unreplied") }

@Immutable
data class AppReviewGroup(val app: ReviewApp, val reviews: List<CustomerReviewModel>)

@Immutable
data class AllReviewsState(
    val isLoading: Boolean = true,
    val filter: ReviewFilter = ReviewFilter.ALL,
    val filters: List<ReviewFilter> = emptyList(),
    val unreplied: Int = 0,
    /** The app with the newest review first. */
    val groups: List<AppReviewGroup> = emptyList(),
    /** Something is stored, only not for this filter. */
    val hasReviews: Boolean = false,
    val isRefreshing: Boolean = false,
)

/** The newest reviews of every app. It only shows what the sync stored. */
class AllReviewsViewModel(
    reviews: CustomerReviewRepository,
    apps: ReviewApps,
    accounts: AccountRepository,
    flags: FeatureFlags,
    private val sync: SyncService,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.ALL_REVIEWS) {
    private val filter = MutableStateFlow(ReviewFilter.ALL)
    private val hasPlay = combine(accounts.accounts, flags.changes) { all, flags ->
        flags.isEnabled(FeatureFlag.GOOGLE_PLAY_ACCOUNTS) || all.any { it.providerType == ProviderType.GOOGLE_PLAY }
    }

    val state: StateFlow<AllReviewsState> = combine(
        combine(reviews.observeNewest(LIMIT), apps.observeShown(), ::group),
        filter,
        hasPlay,
        sync.state,
    ) { groups, filter, hasPlay, sync ->
        val shown = groups.mapNotNull { group ->
            val kept = group.reviews.filter { filter.keeps(group.app, it) }
            group.copy(reviews = kept).takeIf { kept.isNotEmpty() }
        }
        AllReviewsState(
            isLoading = false,
            filter = filter,
            filters = ReviewFilter.entries.filter { it != ReviewFilter.GOOGLE_PLAY || hasPlay },
            unreplied = groups.sumOf { group -> group.reviews.count { it.responseBody == null } },
            groups = shown,
            hasReviews = groups.isNotEmpty(),
            isRefreshing = sync.isSyncing,
        )
    }.stateIn(viewModelScope, whileShown, AllReviewsState())

    fun filter(filter: ReviewFilter) {
        this.filter.value = filter
        tracker.track(
            AnalyticsEvent.action(
                AnalyticsAction.FILTER_REVIEWS,
                AnalyticsResult.SUCCESS,
                screen,
                mapOf(AnalyticsParameterKey.KIND to filter.value.analytics),
            ),
        )
    }

    fun refresh() {
        viewModelScope.launch {
            sync.sync(SyncRequest(screen = screen)).join()
            val run = sync.state.value.lastRun
            val outcome = if (run == null || run.hasSucceeded) Outcome.Success(Unit) else Outcome.Failure(run.error ?: AppError.Network())
            track(AnalyticsAction.REFRESH, outcome)
        }
    }

    private companion object {
        /** The sync keeps the ten newest of each app: this is more than anybody has. */
        const val LIMIT = 2_000
    }
}

internal fun ReviewFilter.keeps(app: ReviewApp, review: CustomerReviewModel): Boolean = when (this) {
    ReviewFilter.ALL -> true
    ReviewFilter.APP_STORE -> !app.isPlay
    ReviewFilter.GOOGLE_PLAY -> app.isPlay
    ReviewFilter.UNREPLIED -> review.responseBody == null
}

/** Reviews of an app that is hidden or gone are left out. */
internal fun group(reviews: List<AccountReview>, apps: List<ReviewApp>): List<AppReviewGroup> {
    val byApp = reviews.groupBy({ it.accountId to it.review.appId }) { it.review }
    return apps
        .mapNotNull { app ->
            byApp[app.accountId to app.ref]?.let { found -> AppReviewGroup(app, found.sortedByDescending { it.createdDate }) }
        }.sortedWith(compareByDescending<AppReviewGroup> { it.reviews.first().createdDate }.thenBy { it.app.name.lowercase() })
}
