package one.zerosixteen.stackconnect.feature.now.homescreen

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.appstoreui.asTime
import one.zerosixteen.stackconnect.core.appstoreui.compact
import one.zerosixteen.stackconnect.core.model.CrashFreeLevel
import one.zerosixteen.stackconnect.core.model.FirebaseMetrics
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.SyncMetadata
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import one.zerosixteen.stackconnect.core.now.FirebaseProjectNumbers
import one.zerosixteen.stackconnect.core.now.HomeWidgets
import one.zerosixteen.stackconnect.core.now.NowData
import one.zerosixteen.stackconnect.core.now.ReleaseEntry
import one.zerosixteen.stackconnect.core.now.ReleaseProgress
import one.zerosixteen.stackconnect.core.now.Releases
import one.zerosixteen.stackconnect.core.now.ReviewEntry
import one.zerosixteen.stackconnect.core.now.data.NowDataReader
import one.zerosixteen.stackconnect.core.now.pinsFirebaseProject
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_widget_tap_to_choose
import one.zerosixteen.stackconnect.core.resources.apps_402a
import one.zerosixteen.stackconnect.core.resources.crash_free_users_last_30_days
import one.zerosixteen.stackconnect.core.resources.daily
import one.zerosixteen.stackconnect.core.resources.monthly
import one.zerosixteen.stackconnect.core.resources.more
import one.zerosixteen.stackconnect.core.resources.no_apps_in_review
import one.zerosixteen.stackconnect.core.resources.no_data_available
import one.zerosixteen.stackconnect.core.resources.nothing_awaiting_release
import one.zerosixteen.stackconnect.core.resources.now_summary_updated
import one.zerosixteen.stackconnect.core.resources.replied
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.resources.reviews_will_appear_after_the_next_sync
import one.zerosixteen.stackconnect.core.resources.users_in_last_30_minutes
import one.zerosixteen.stackconnect.core.resources.weekly
import one.zerosixteen.stackconnect.core.resources.widget_connect_a_firebase_account_in
import one.zerosixteen.stackconnect.core.resources.widget_daily_active_users
import one.zerosixteen.stackconnect.core.resources.widget_no_data_yet_open_the_app
import one.zerosixteen.stackconnect.core.resources.widget_open_stackconnect_to_connect_your
import one.zerosixteen.stackconnect.core.resources.widget_open_stackconnect_to_grant_access
import one.zerosixteen.stackconnect.core.resources.widget_open_the_app_to_refresh
import one.zerosixteen.stackconnect.core.resources.widget_out_of_5_stars
import one.zerosixteen.stackconnect.core.resources.widget_project_not_available
import one.zerosixteen.stackconnect.core.resources.widget_text_7d_28d
import one.zerosixteen.stackconnect.feature.now.common.glyph
import one.zerosixteen.stackconnect.feature.now.common.label
import one.zerosixteen.stackconnect.feature.now.common.look
import one.zerosixteen.stackconnect.feature.now.common.text
import one.zerosixteen.stackconnect.feature.now.common.tone
import one.zerosixteen.stackconnect.feature.now.home.title
import org.jetbrains.compose.resources.StringResource
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.ZoneId
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** What is stored, for all the widgets of the home screen. @param syncedAt when an account last synced */
internal class HomeScreenData(val now: NowData, val syncedAt: Instant?)

/** Builds the widgets of the home screen from what is stored. It never asks a service, and never reads a secret. */
internal class HomeScreenCards(
    private val reader: NowDataReader,
    private val syncMetadata: Flow<Map<String, SyncMetadata>>,
    private val clock: Clock,
) {
    /** Again when something changed, but not more often than every [PAUSE]. */
    val changes: Flow<HomeScreenData> = combine(reader.sources, syncMetadata) { sources, metadata -> sources to metadata }
        .conflate()
        .transform { (sources, metadata) ->
            emit(HomeScreenData(reader.read(sources, clock.now()), metadata.values.mapNotNull { it.lastSyncedAt }.maxOrNull()))
            delay(PAUSE)
        }

    fun card(kind: HomeWidgetKind, project: ChosenProject?): Flow<HomeScreenCard> =
        changes.map { cardOf(kind, it, project) }.distinctUntilChanged()

    private companion object {
        val PAUSE = 1.seconds
    }
}

internal suspend fun cardOf(kind: HomeWidgetKind, data: HomeScreenData, project: ChosenProject?): HomeScreenCard {
    val card = HomeScreenCard(kind, kind.title.resolve(), HomeScreenBody.Reviews(emptyList()))
    return when {
        kind.pinsFirebaseProject -> card.ofFirebase(data.now, project)
        data.now.accounts.isEmpty() -> card.connecting(Res.string.widget_open_stackconnect_to_connect_your)
        kind == HomeWidgetKind.RECENT_REVIEWS -> card.ofReviews(data)
        kind == HomeWidgetKind.IN_REVIEW -> card.ofReleases(data, Releases.inReview(data.now), Res.string.no_apps_in_review)
        else -> card.ofReleases(data, Releases.awaitingRelease(data.now), Res.string.nothing_awaiting_release)
    }
}

/** Nothing could be read. That is not the same as having no account. */
internal suspend fun unreadableCard(kind: HomeWidgetKind) = HomeScreenCard(kind, kind.title.resolve(), HomeScreenBody.Reviews(emptyList()))
    .message(HomeScreenBody.Message.Icon.OPEN_APP, Res.string.widget_open_the_app_to_refresh)

private suspend fun HomeScreenCard.message(icon: HomeScreenBody.Message.Icon, text: StringResource) =
    copy(body = HomeScreenBody.Message(icon, UiText.of(text).resolve()))

private suspend fun HomeScreenCard.connecting(text: StringResource) =
    message(HomeScreenBody.Message.Icon.CONNECT, text).copy(tap = HomeScreenTap.Open(DeepLink.Home, connects = true))

private suspend fun HomeScreenCard.ofReleases(data: HomeScreenData, entries: List<ReleaseEntry>, empty: StringResource): HomeScreenCard {
    val card = copy(updated = data.syncedAt?.let { updatedText(it, data.now.now) })
    if (entries.isEmpty()) return card.message(HomeScreenBody.Message.Icon.NOTHING, empty)
    val apps = entries.distinctBy { it.accountId to it.appId }.size
    val rest = entries.size - MAX_ROWS
    return card.copy(
        count = UiText.of(Res.plurals.apps_402a, apps).resolve(),
        body = HomeScreenBody.Releases(
            entries.take(MAX_ROWS).map { it.item() },
            more = if (rest > 0) UiText.of(Res.string.more, rest).resolve() else null,
        ),
    )
}

private suspend fun ReleaseEntry.item() = ReleaseItem(
    app = HomeScreenApp(accountId, appId, iconUrl),
    name = name,
    platform = platform?.glyph,
    status = label.text.resolve(),
    tone = label.tone,
    version = version,
    progress = progress?.item(),
    open = HomeScreenTap.Open(DeepLink.App(accountId, appId)),
)

private suspend fun ReleaseProgress.item(): ProgressItem {
    val look = look()
    return when (this) {
        is ReleaseProgress.Phased -> {
            ProgressItem(look.share, if (isPaused) ProgressItem.Kind.STOPPED else ProgressItem.Kind.PHASED, look.text.resolve())
        }

        is ReleaseProgress.Rollout -> {
            ProgressItem(look.share, if (isHalted) ProgressItem.Kind.STOPPED else ProgressItem.Kind.ROLLOUT, day = null)
        }
    }
}

private suspend fun HomeScreenCard.ofReviews(data: HomeScreenData): HomeScreenCard {
    val newest = data.now.reviews.take(HomeWidgets.REVIEWS)
    val card = copy(updated = data.syncedAt?.let { updatedText(it, data.now.now) }, tap = HomeScreenTap.Open(DeepLink.Reviews))
    if (newest.isEmpty()) return card.message(HomeScreenBody.Message.Icon.NOTHING, Res.string.reviews_will_appear_after_the_next_sync)
    return card.copy(body = HomeScreenBody.Reviews(newest.map { it.item() }))
}

private suspend fun ReviewEntry.item() = ReviewItem(
    app = HomeScreenApp(accountId, appId, iconUrl),
    name = appName,
    platform = platform?.glyph,
    stars = review.rating,
    rating = UiText.of(Res.string.widget_out_of_5_stars, review.rating).resolve(),
    text = review.title?.ifBlank { null } ?: review.body?.ifBlank { null },
    reply = if (hasReply) UiText.of(Res.string.replied).resolve() else null,
    open = HomeScreenTap.Open(DeepLink.Review(accountId, appId, review.id)),
)

private suspend fun HomeScreenCard.ofFirebase(data: NowData, chosen: ChosenProject?): HomeScreenCard {
    if (data.accounts.values.none { it.providerType == ProviderType.FIREBASE }) {
        return connecting(Res.string.widget_connect_a_firebase_account_in)
    }
    val project = if (chosen == null) {
        data.firebaseProjects.firstOrNull()
            ?: return message(
                HomeScreenBody.Message.Icon.CHOOSE,
                Res.string.android_widget_tap_to_choose,
            ).copy(tap = HomeScreenTap.ChooseProject)
    } else {
        data.firebaseProjects.find { it.accountId == chosen.accountId && it.projectId == chosen.projectId }
            ?: return message(HomeScreenBody.Message.Icon.MISSING, Res.string.widget_project_not_available).copy(subject = chosen.name)
    }
    val card = copy(subject = project.name, tap = HomeScreenTap.Open(DeepLink.AnalyticsDashboard(project.accountId, project.projectId)))
    return card.with(project, data.now)
}

private suspend fun HomeScreenCard.with(project: FirebaseProjectNumbers, now: Instant): HomeScreenCard {
    val metrics = project.metrics ?: return if (project.needsAccess) {
        message(HomeScreenBody.Message.Icon.LOCKED, Res.string.widget_open_stackconnect_to_grant_access)
    } else {
        message(HomeScreenBody.Message.Icon.OPEN_APP, Res.string.widget_no_data_yet_open_the_app)
    }
    val dated = copy(updated = updatedText(metrics.updatedAt, now))
    val body = numbers(kind, metrics) ?: return dated.message(HomeScreenBody.Message.Icon.NO_DATA, Res.string.no_data_available)
    return dated.copy(body = body)
}

/** `null` when the report the widget shows had nothing. */
internal suspend fun numbers(kind: HomeWidgetKind, metrics: FirebaseMetrics): HomeScreenBody? = when (kind) {
    HomeWidgetKind.FIREBASE_REALTIME -> {
        metrics.realtimeTotal?.let {
            HomeScreenBody.Realtime(it.whole(), UiText.of(Res.string.users_in_last_30_minutes).resolve(), metrics.realtimePerMinute)
        }
    }

    HomeWidgetKind.FIREBASE_ACTIVE_USERS -> {
        val counts = listOf(metrics.daily, metrics.weekly, metrics.monthly)
        if (counts.all { it == null }) null else activeUsers(metrics, counts.map { it?.compact() ?: MISSING })
    }

    else -> {
        metrics.crashFreeRate?.let { rate ->
            val level = CrashFreeLevel.of(rate)
            HomeScreenBody.Stability(
                rate = crashFreeText(rate),
                caption = UiText.of(Res.string.crash_free_users_last_30_days).resolve(),
                level = level.text.resolve(),
                tone = level.tone,
            )
        }
    }
}

private suspend fun activeUsers(metrics: FirebaseMetrics, short: List<String>) = HomeScreenBody.ActiveUsers(
    daily = metrics.daily?.whole() ?: MISSING,
    caption = UiText.of(Res.string.widget_daily_active_users).resolve(),
    others = UiText.of(Res.string.widget_text_7d_28d, short[1], short[2]).resolve(),
    columns = listOf(Res.string.daily, Res.string.weekly, Res.string.monthly).map { UiText.of(it).resolve() }.zip(short),
    series = metrics.dailySeries.takeIf { it.size > 1 }.orEmpty(),
)

private fun Long.whole(): String = NumberFormat.getIntegerInstance().format(this)

/** Two decimals: here the third nine is what matters. A rate just under 1 never reads 100%. */
private fun crashFreeText(rate: Double): String = NumberFormat
    .getPercentInstance()
    .apply {
        maximumFractionDigits = 2
        roundingMode = if (rate < 1) RoundingMode.FLOOR else RoundingMode.HALF_EVEN
    }.format(BigDecimal.valueOf(rate))

/** The time of today, or the date: a time alone would make old numbers look fresh. */
internal suspend fun updatedText(at: Instant, now: Instant, zone: ZoneId = ZoneId.systemDefault()): String {
    fun Instant.day() = toJavaInstant().atZone(zone).toLocalDate()
    return UiText.of(Res.string.now_summary_updated, if (at.day() == now.day()) at.asTime() else at.asDate()).resolve()
}

/** Of one widget. It scrolls, and "+3 more" says what is left. */
private const val MAX_ROWS = 12
