package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppStoreDownloadsResult
import one.zerosixteen.stackconnect.core.model.AppleSigningAssetsSnapshot
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.profilesSignedBy
import one.zerosixteen.stackconnect.core.now.NowCardContent.Release.Stage
import one.zerosixteen.stackconnect.core.now.NowCardContent.TestFlightBuild
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

internal val EXPIRY_WINDOW = 30.days

/** The cards of both stores: releases, TestFlight, reviews, certificates and their numbers. */
internal object StoreCards {
    private val freshBuild = 1.hours
    private val buildAge = 3.days
    private val downloadsAge = 14.days
    private val lowReviewAge = 30.days
    private val newReviewAge = 7.days

    fun of(data: NowData, zone: ZoneId): List<NowCard> = releases(data) + testFlight(data) + reviews(data) +
        data.signing.flatMap { assets -> assets.certificates.mapNotNull { certificateCard(it, assets, data.now, zone) } } +
        listOfNotNull(downloads(data), rating(data))

    private fun releases(data: NowData): List<NowCard> = Releases.inReview(data).map { entry ->
        if (entry.isRejected) releaseCard(entry, Stage.REJECTED, priority = 100) else releaseCard(entry, Stage.IN_REVIEW, priority = 60)
    } + Releases.awaitingRelease(data).map { entry ->
        when (val progress = entry.progress) {
            is ReleaseProgress.Rollout -> releaseCard(entry, Stage.ROLLOUT, priority = if (progress.isHalted) 65 else 50)
            is ReleaseProgress.Phased -> releaseCard(entry, Stage.AWAITING_RELEASE, priority = 55)
            null -> releaseCard(entry, Stage.AWAITING_RELEASE, priority = 70)
        }
    }

    private fun releaseCard(entry: ReleaseEntry, stage: Stage, priority: Int) = NowCard(
        id = "today.${entry.id}.${state(entry, stage)}",
        section = if (stage == Stage.REJECTED) NowSection.ATTENTION else NowSection.LIVE,
        priority = priority,
        // Google Play gives no dates: a rollout has that of its reading, the others go last.
        date = entry.changedAt ?: (entry.progress as? ReleaseProgress.Rollout)?.asOf ?: Instant.DISTANT_PAST,
        source = NowSource(entry.provider, entry.accountId),
        content = NowCardContent.Release(stage, entry),
        destination = NowDestination.App(entry.provider, entry.accountId, entry.appId),
        dedupeKey = "release." + entry.id.replace(".${entry.accountId}.", "."),
    )

    /** Part of the id: a dismissed card comes back when the release moves on. The day of a phased release is not in it. */
    private fun state(entry: ReleaseEntry, stage: Stage): String = when (stage) {
        Stage.IN_REVIEW -> "inReview"

        Stage.REJECTED -> "rejected"

        Stage.AWAITING_RELEASE, Stage.ROLLOUT -> when (val progress = entry.progress) {
            is ReleaseProgress.Rollout -> "rollout.${(progress.fraction * 100).roundToInt()}" + if (progress.isHalted) ".halted" else ""
            is ReleaseProgress.Phased -> if (progress.isPaused) "phased.paused" else "phased"
            null -> "awaitingRelease"
        }
    }

    private fun testFlight(data: NowData): List<NowCard> = data.apps
        .filter { data.canView(it.accountId, AccountRuleResource.TEST_FLIGHT) }
        .mapNotNull { testFlightCard(it, data) }

    private fun testFlightCard(app: AppModel, data: NowData): NowCard? {
        val build = data.services[app.accountId to app.id]
            ?.testFlight
            ?.latestBuild
            ?.takeIf { !it.isExpired } ?: return null
        val uploaded = build.uploadedDate?.takeIf { data.now - it < buildAge } ?: return null
        val isFresh = data.now - uploaded < freshBuild
        val state = when (build.processingState?.uppercase()) {
            "PROCESSING" -> TestFlightBuild.State.PROCESSING
            "VALID" -> TestFlightBuild.State.READY
            "FAILED", "INVALID" -> TestFlightBuild.State.FAILED
            else -> return null
        }
        val (section, priority) = when (state) {
            TestFlightBuild.State.PROCESSING -> NowSection.LIVE to 40
            TestFlightBuild.State.READY -> if (isFresh) NowSection.LIVE to 45 else NowSection.ACTIVITY to 10
            TestFlightBuild.State.FAILED -> NowSection.ATTENTION to 90
        }
        return NowCard(
            id = "today.testflight.${app.accountId}.${app.id}.${build.id}",
            section = section,
            priority = priority,
            date = uploaded,
            source = NowSource(ProviderType.APPLE, app.accountId),
            content = TestFlightBuild(
                appName = app.name,
                iconUrl = build.iconUrl ?: app.iconUrl,
                platform = NowPlatform.of(build.platform ?: app.platform),
                version = build.marketingVersion,
                buildNumber = build.version,
                state = state,
            ),
            destination = NowDestination.TestFlight(app.accountId, app.id),
            dedupeKey = testFlightKey(app.id, build.id),
        )
    }

    fun testFlightKey(appId: String, buildId: String) = "testflight.$appId.$buildId"

    private fun reviews(data: NowData): List<NowCard> = data.reviews.filter { !it.hasReply }.flatMap { entry ->
        val created = entry.review.createdDate ?: return@flatMap emptyList()
        val age = data.now - created
        listOfNotNull(
            if (entry.isLow && age < lowReviewAge) reviewCard(entry, NowSection.ATTENTION, created) else null,
            if (age < newReviewAge) reviewCard(entry, NowSection.REVIEWS, created) else null,
        )
    }

    private fun reviewCard(entry: ReviewEntry, section: NowSection, created: Instant): NowCard {
        val isLow = section == NowSection.ATTENTION
        return NowCard(
            id = (if (isLow) "today.review.low." else "today.review.") + entry.id,
            section = section,
            priority = if (isLow) 80 else 0,
            date = created,
            source = NowSource(entry.provider, entry.accountId),
            content = NowCardContent.Review(entry),
            destination = NowDestination.Review(entry.accountId, entry.appId, entry.review.id),
            dedupeKey = "review.${entry.appId}.${entry.review.id}",
        )
    }

    private fun certificateCard(certificate: CertificateModel, assets: AppleSigningAssetsSnapshot, now: Instant, zone: ZoneId): NowCard? {
        val expiresAt = certificate.expirationDate ?: return null
        val isExpired = expiresAt <= now
        val profiles = assets.profilesSignedBy(certificate, now)
        // Once it has expired it only matters when something depends on it.
        val isShown = if (isExpired) profiles.isNotEmpty() else expiresAt - now <= EXPIRY_WINDOW
        if (!isShown) return null
        val days = daysBetween(now, expiresAt, zone).let { if (isExpired) it.coerceAtMost(0) else it.coerceAtLeast(0) }
        val (bucket, priority) = when {
            isExpired -> "expired" to 92
            days <= URGENT_DAYS -> "7d" to 88
            else -> "30d" to 81 + (30 - days).coerceAtLeast(0) / 8
        }
        val names = profiles.map { it.name }.sortedWith(String.CASE_INSENSITIVE_ORDER)
        return NowCard(
            id = "today.certificate.${assets.accountId}.${certificate.id}.$bucket",
            section = NowSection.ATTENTION,
            priority = priority,
            // When it became news.
            date = if (isExpired) expiresAt else expiresAt - EXPIRY_WINDOW,
            source = NowSource(ProviderType.APPLE, assets.accountId),
            content = NowCardContent.CertificateExpiry(certificate, expiresAt, isExpired, days, names),
            destination = NowDestination.Certificate(assets.accountId, certificate.id),
            dedupeKey = "certificate.${certificate.id}",
        )
    }

    private class DownloadsReport(val appId: String, val accountId: String, val units: Int, val readAt: Instant)

    /** The last weekly report of every app, added up. */
    private fun downloads(data: NowData): NowCard? {
        val reports = data.apps
            .mapNotNull { app ->
                val services = data.services[app.accountId to app.id]
                val units = services?.downloads as? AppStoreDownloadsResult.Units ?: return@mapNotNull null
                val readAt = services.downloadsReadAt?.takeIf { data.now - it < downloadsAge } ?: return@mapNotNull null
                DownloadsReport(app.id, app.accountId, units.units, readAt)
            }.distinctBy { it.appId }
        val latest = reports.maxByOrNull { it.readAt } ?: return null
        return metric(
            id = "today.metric.downloads",
            priority = 90,
            date = latest.readAt,
            source = NowSource(ProviderType.APPLE, latest.accountId),
            metric = NowMetric(NowMetric.Kind.DOWNLOADS, reports.sumOf { it.units }.toDouble()),
            destination = NowDestination.AllApps,
        )
    }

    private fun rating(data: NowData): NowCard? {
        val average = RatingsSummary.of(data.reviews).average ?: return null
        val (source, _) = data.reviews.groupBy { NowSource(it.provider, it.accountId) }.maxBy { it.value.size }
        return metric(
            id = "today.metric.averageRating",
            priority = 80,
            date = data.now,
            source = source,
            metric = NowMetric(NowMetric.Kind.AVERAGE_RATING, average),
            destination = NowDestination.AllReviews,
        )
    }
}

internal fun metric(id: String, priority: Int, date: Instant, source: NowSource, metric: NowMetric, destination: NowDestination) =
    NowCard(id, NowSection.NUMBERS, priority, date, source, NowCardContent.Metric(metric), destination)
