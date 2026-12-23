package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.AnalyticsActiveUsersDay
import io.github.r1b2ns.stackcore.AnalyticsActiveUsersInfo
import io.github.r1b2ns.stackcore.AnalyticsCohortInfo
import io.github.r1b2ns.stackcore.AnalyticsDashboardInfo
import io.github.r1b2ns.stackcore.AnalyticsKeyMetricsInfo
import io.github.r1b2ns.stackcore.AnalyticsPropertyInfo
import io.github.r1b2ns.stackcore.AnalyticsRankedInfo
import io.github.r1b2ns.stackcore.AnalyticsRealtimeInfo
import io.github.r1b2ns.stackcore.AnalyticsVersionStabilityInfo
import io.github.r1b2ns.stackcore.AnalyticsVersionStabilityRow
import io.github.r1b2ns.stackcore.CloudMessageDeliveryDay
import one.zerosixteen.stackconnect.core.fakedata.FakeClock
import one.zerosixteen.stackconnect.core.fakedata.FakeFirebaseProject
import one.zerosixteen.stackconnect.core.fakedata.FirebaseCatalog
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.sin

// Google Analytics of the demo: every number comes from the daily users of the project and a seeded generator, so a
// refresh brings the same dashboard.

private const val WEEKLY = 3.4
private const val MONTHLY = 7.9
private const val MAX_RANKED = 10
private const val COHORTS = 6

internal class FakeAnalytics(private val project: FakeFirebaseProject, private val clock: FakeClock) {
    private val users = project.dailyUsers.toDouble()
    private val today = LocalDate.parse(clock.now.day)

    fun property() = AnalyticsPropertyInfo(project.analyticsPropertyId, "${project.displayName} – GA4")

    fun dashboard() = AnalyticsDashboardInfo(
        property = property(),
        activeUsers = activeUsers(31),
        keyMetrics = keyMetrics(),
        topEvents = ranked("events", events.map { it.first to it.second }, MONTHLY * 46),
        keyEvents = ranked("keyEvents", events.filter { it.first in keyEvents }.map { it.first to it.second }, MONTHLY * 46),
        countries = ranked("countries", countries, MONTHLY),
        platforms = ranked("platforms", platforms, MONTHLY),
        appVersions = ranked("versions", versions, MONTHLY),
        acquisition = ranked("acquisition", acquisition, 1.6),
        crashFreeUsersRate = crashFreeRate(),
        retention = retention(),
        realtime = realtime(),
    )

    /** More on weekends, and growing a little every day. */
    fun activeUsers(days: Int): AnalyticsActiveUsersInfo {
        val series = (0 until days).map { daysAgo ->
            val date = today.minusDays(daysAgo.toLong())
            val growth = 1 + (30 - daysAgo) * 0.004
            val noise = 0.94 + FakeRandom("${project.projectId}|$date").unit() * 0.12
            val weekend = if (date.dayOfWeek in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)) 1.18 else 1.0
            AnalyticsActiveUsersDay(
                date = date.toString(),
                daily = (users * growth * noise * weekend).toLong(),
                weekly = (users * growth * WEEKLY).toLong(),
                monthly = (users * growth * MONTHLY).toLong(),
            )
        }
        return AnalyticsActiveUsersInfo(series.reversed(), series.firstOrNull())
    }

    fun crashFreeRate(): Double = 0.985 + FakeRandom("${project.projectId}|crashes").unit() * 0.013

    private fun keyMetrics(): AnalyticsKeyMetricsInfo {
        val random = FakeRandom("${project.projectId}|totals")
        return AnalyticsKeyMetricsInfo(
            newUsers = (users * 1.6 * (0.95 + random.unit() * 0.1)).toLong(),
            averageEngagementSeconds = 170 + random.unit() * 80,
            totalRevenue = users * 0.42 * (0.95 + random.unit() * 0.1),
            currencyCode = if (project.locationId.startsWith("europe")) "EUR" else "USD",
        )
    }

    private fun ranked(name: String, shares: List<Pair<String, Double>>, perUser: Double): List<AnalyticsRankedInfo> {
        val random = FakeRandom("${project.projectId}|$name")
        return shares
            .map { (label, share) -> AnalyticsRankedInfo(label, (users * perUser * share * (0.9 + random.unit() * 0.2)).toLong()) }
            .sortedByDescending { it.value }
            .take(MAX_RANKED)
    }

    /** The last complete weeks. A week that has not started has no share. */
    private fun retention(): List<AnalyticsCohortInfo> {
        val random = FakeRandom("${project.projectId}|cohorts")
        val thisWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
        return (COHORTS downTo 1).map { weeksAgo ->
            val share = 0.37 * (0.85 + random.unit() * 0.3)
            AnalyticsCohortInfo(
                weekStart = thisWeek.minusWeeks(weeksAgo.toLong()).toString(),
                users = (users * share).toLong(),
                retention = List(COHORTS) { week ->
                    if (week > weeksAgo) null else retentionCurve[week] * if (week == 0) 1.0 else 0.85 + random.unit() * 0.3
                },
            )
        }
    }

    /** A gentle wave, so the bars are not flat. */
    fun realtime(): AnalyticsRealtimeInfo {
        val random = FakeRandom("${project.projectId}|realtime")
        val perMinute = users * 0.011
        val minutes = List(30) { minute ->
            val wave = 1 + 0.25 * sin(minute / 4.0)
            (perMinute * wave * (0.8 + random.unit() * 0.4)).toLong().coerceAtLeast(1)
        }
        return AnalyticsRealtimeInfo(totalUsers = (perMinute * 30 * 0.55).toLong(), usersPerMinute = minutes)
    }

    /** The newest version of Trailhead for iOS crashes three times more than the one before: Now has a card for it. */
    fun versionStability(): AnalyticsVersionStabilityInfo {
        if (project == FirebaseCatalog.trailhead) {
            return AnalyticsVersionStabilityInfo(
                current = listOf(
                    AnalyticsVersionStabilityRow("4.2.0", "iOS", 8_420, 0.976),
                    AnalyticsVersionStabilityRow("4.1.2", "iOS", 2_310, 0.992),
                    AnalyticsVersionStabilityRow("4.2.0", "Android", 6_940, 0.994),
                    AnalyticsVersionStabilityRow("4.1.0", "Android", 1_180, 0.993),
                ),
                previous = listOf(
                    AnalyticsVersionStabilityRow("4.1.2", "iOS", 9_860, 0.993),
                    AnalyticsVersionStabilityRow("4.2.0", "iOS", 640, 0.975),
                    AnalyticsVersionStabilityRow("4.1.0", "Android", 7_020, 0.994),
                ),
            )
        }
        return AnalyticsVersionStabilityInfo(
            current = listOf(
                AnalyticsVersionStabilityRow("5.1.0", "iOS", 12_040, 0.996),
                AnalyticsVersionStabilityRow("5.0.3", "iOS", 3_110, 0.995),
                AnalyticsVersionStabilityRow("5.1.0", "Android", 9_020, 0.994),
                AnalyticsVersionStabilityRow("5.0.3", "Android", 2_030, 0.993),
            ),
            previous = listOf(
                AnalyticsVersionStabilityRow("5.0.3", "iOS", 14_200, 0.995),
                AnalyticsVersionStabilityRow("5.0.3", "Android", 10_400, 0.994),
            ),
        )
    }

    /** Two campaigns a day over the last week. */
    fun deliveries(appId: String): List<CloudMessageDeliveryDay> {
        val random = FakeRandom(appId)
        return (1L..7L).flatMap { daysAgo ->
            listOf("weekly_digest", "trail_alerts").map { label ->
                val accepted = random.int(4_000..38_000) * if (project.dailyUsers > 30_000) 2 else 1
                val delivered = 88 + random.unit() * 8
                val pending = 1 + random.unit() * 3
                val inactive = (100 - delivered - pending - 1.2).coerceAtLeast(0.0)
                CloudMessageDeliveryDay(
                    appId = appId,
                    date = today.minusDays(daysAgo).toString(),
                    analyticsLabel = label,
                    accepted = accepted.toLong(),
                    deliveredPercent = delivered,
                    pendingPercent = pending,
                    collapsedPercent = 0.0,
                    droppedPercent = inactive + 1.2,
                    droppedTooManyPendingPercent = 0.4,
                    droppedDeviceInactivePercent = inactive,
                    droppedAppForceStoppedPercent = 0.8,
                    deliveredNoDelayPercent = 91.5 + random.unit() * 4,
                    delayedDeviceOfflinePercent = 2.3,
                    delayedDeviceDozePercent = 4.1,
                    delayedMessageThrottledPercent = 0.6,
                )
            }
        }
    }
}

private val retentionCurve = listOf(1.0, 0.24, 0.16, 0.13, 0.11, 0.1)

private val keyEvents = setOf("first_open", "tutorial_complete", "sign_up", "purchase", "in_app_purchase")

private val events = listOf(
    "screen_view" to 0.31,
    "user_engagement" to 0.24,
    "session_start" to 0.12,
    "notification_receive" to 0.08,
    "select_content" to 0.05,
    "search" to 0.04,
    "login" to 0.03,
    "notification_open" to 0.03,
    "first_open" to 0.02,
    "app_update" to 0.015,
    "tutorial_complete" to 0.012,
    "add_to_cart" to 0.01,
    "sign_up" to 0.009,
    "purchase" to 0.004,
    "app_remove" to 0.003,
    "in_app_purchase" to 0.002,
)

private val countries = listOf(
    "United States" to 0.34,
    "Brazil" to 0.11,
    "Germany" to 0.08,
    "United Kingdom" to 0.07,
    "India" to 0.06,
    "France" to 0.05,
    "Canada" to 0.045,
    "Japan" to 0.04,
    "Mexico" to 0.035,
    "Spain" to 0.03,
    "Australia" to 0.025,
    "Italy" to 0.02,
)

private val platforms = listOf("iOS" to 0.52, "Android" to 0.41, "web" to 0.07)

private val versions = listOf(
    "3.8.2" to 0.44,
    "3.8.1" to 0.19,
    "3.8.0" to 0.11,
    "3.7.4" to 0.07,
    "3.7.3" to 0.05,
    "3.6.0" to 0.04,
    "3.5.2" to 0.03,
    "3.4.1" to 0.02,
    "3.9.0" to 0.015,
    "3.2.0" to 0.012,
    "2.9.8" to 0.008,
)

private val acquisition = listOf(
    "(direct) / (none)" to 0.38,
    "google / organic" to 0.17,
    "apps.apple.com / referral" to 0.14,
    "google-play / organic" to 0.11,
    "newsletter / email" to 0.06,
    "facebook / cpc" to 0.05,
    "twitter.com / referral" to 0.03,
    "bing / organic" to 0.02,
    "producthunt.com / referral" to 0.02,
    "reddit.com / referral" to 0.015,
    "(not set) / (not set)" to 0.01,
)
