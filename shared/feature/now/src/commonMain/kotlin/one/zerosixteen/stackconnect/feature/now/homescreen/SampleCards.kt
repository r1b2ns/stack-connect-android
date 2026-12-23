package one.zerosixteen.stackconnect.feature.now.homescreen

import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppPlatformVersion
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.FirebaseMetrics
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.now.FirebaseProjectNumbers
import one.zerosixteen.stackconnect.core.now.NowData
import one.zerosixteen.stackconnect.core.now.NowPlatform
import one.zerosixteen.stackconnect.core.now.ReviewEntry
import kotlin.math.sin
import kotlin.time.Clock
import kotlin.time.Instant

/** What the widget picker shows: invented apps, in the language of the device. */
internal suspend fun sampleCard(kind: HomeWidgetKind): HomeScreenCard {
    val now = Clock.System.now()
    return cardOf(kind, HomeScreenData(sampleData(now), now), project = null)
}

private fun sampleData(now: Instant): NowData {
    val store = AccountModel("sample", "Northwind Labs", ProviderType.APPLE, createdAt = now)
    val google = AccountModel("google", "Northwind Labs", ProviderType.FIREBASE, createdAt = now)

    fun app(id: String, name: String, state: AppStoreState, version: String) = AppModel(
        id = id,
        name = name,
        bundleId = "com.northwind.$id",
        accountId = store.id,
        platformVersions = listOf(AppPlatformVersion("IOS", state, version, id = id)),
    )
    val apps = listOf(
        app("1", "Pulse Timer", AppStoreState.WAITING_FOR_REVIEW, "3.1.0"),
        app("2", "Trailhead", AppStoreState.IN_REVIEW, "4.3.0"),
        app("3", "Ledger Pocket", AppStoreState.READY_FOR_SALE, "2.8.1"),
        app("4", "Trailhead Kids", AppStoreState.PENDING_DEVELOPER_RELEASE, "1.4.0"),
    )

    fun review(index: Int, title: String, body: String, stars: Int, reply: String? = null) = ReviewEntry(
        CustomerReviewModel("$index", stars, title = title, body = body, responseBody = reply, appId = apps[index].id),
        ProviderType.APPLE,
        store.id,
        apps[index].id,
        apps[index].name,
        iconUrl = null,
        NowPlatform.IOS,
    )
    val metrics = FirebaseMetrics(
        updatedAt = now,
        realtimeTotal = 412,
        realtimePerMinute = List(FirebaseMetrics.MINUTES) { 30 + (12 * sin(it / 4.0)).toLong() + it % 3 * 4 },
        daily = 1_436,
        weekly = 6_210,
        monthly = 15_870,
        dailySeries = List(FirebaseMetrics.DAYS) { 1_200 + (180 * sin(it / 3.0)).toLong() + it * 8 },
        crashFreeRate = 0.9962,
    )
    return NowData(
        now = now,
        accounts = listOf(store, google).associateBy { it.id },
        apps = apps,
        phasedReleases = mapOf("3" to PhasedReleaseModel("3", PhasedReleaseStatus.ACTIVE, currentDayNumber = 3)),
        reviews = listOf(
            review(1, "Exactly what I needed", "Simple, fast, and the widgets are great.", stars = 5, reply = "Thank you!"),
            review(0, "Crashes offline", "It closes when I open a map without a connection.", stars = 2),
        ),
        firebaseProjects = listOf(FirebaseProjectNumbers(google.id, "trailhead", "Trailhead", google.name, metrics)),
    )
}
