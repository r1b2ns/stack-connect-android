package one.zerosixteen.stackconnect.core.sync

import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseAlert
import one.zerosixteen.stackconnect.core.model.ProviderType

/** What a sync found that is worth telling the user about, and how each account went. */
data class SyncChange(
    val statusChanges: List<StatusChange> = emptyList(),
    val newReviews: List<NewReview> = emptyList(),
    /** Only of accounts with "Release and rollout alerts" on. */
    val releaseAlerts: List<GooglePlayReleaseAlert> = emptyList(),
    val loadedApps: List<LoadedApps> = emptyList(),
    val failures: Map<String, AnalyticsErrorCategory> = emptyMap(),
) {
    val hasNews: Boolean get() = statusChanges.isNotEmpty() || newReviews.isNotEmpty() || releaseAlerts.isNotEmpty()

    /** The most frequent one; among equals, the first by name. */
    val dominantFailure: AnalyticsErrorCategory?
        get() = failures.values
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<AnalyticsErrorCategory, Int>> { it.value }.thenBy { it.key.value })
            .firstOrNull()
            ?.key

    operator fun plus(other: SyncChange) = SyncChange(
        statusChanges + other.statusChanges,
        newReviews + other.newReviews,
        releaseAlerts + other.releaseAlerts,
        loadedApps + other.loadedApps,
        failures + other.failures,
    )

    /** An App Store app whose state is not the one of the last sync. */
    data class StatusChange(val accountId: String, val appId: String, val appName: String, val state: AppStoreState)

    data class NewReview(val accountId: String, val appId: String, val appName: String, val reviewId: String)

    data class LoadedApps(val provider: ProviderType, val count: Int)

    companion object {
        fun failed(accountId: String, category: AnalyticsErrorCategory = AnalyticsErrorCategory.UNKNOWN) =
            SyncChange(failures = mapOf(accountId to category))
    }
}
