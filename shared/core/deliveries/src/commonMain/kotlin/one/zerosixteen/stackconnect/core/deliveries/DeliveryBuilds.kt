package one.zerosixteen.stackconnect.core.deliveries

import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.DeliveryAppDistributionReleases
import one.zerosixteen.stackconnect.core.model.DeliveryTestFlightBuild
import one.zerosixteen.stackconnect.core.model.DeliveryTestFlightBuilds
import one.zerosixteen.stackconnect.core.model.GooglePlayVersionCodesSeenCache
import one.zerosixteen.stackconnect.core.model.newSightings
import one.zerosixteen.stackconnect.core.model.versionName
import kotlin.time.Instant

/** The builds kept for each app. */
internal const val BUILD_LIMIT = 10

internal val DeliveryTestFlightBuild.isProcessing: Boolean get() = processingState == "PROCESSING"

/** The newest builds of the answer. One whose processing just ended gets the time it was seen. */
internal fun DeliveryTestFlightBuilds?.merged(
    fresh: List<BuildModel>,
    accountId: String,
    appId: String,
    now: Instant,
): DeliveryTestFlightBuilds {
    val known = this?.builds.orEmpty().associateBy { it.id }
    val builds = fresh
        .sortedWith(compareByDescending<BuildModel> { it.uploadedDate ?: Instant.DISTANT_PAST }.thenByDescending { it.id })
        .take(BUILD_LIMIT)
        .map { build ->
            val entry = DeliveryTestFlightBuild(
                id = build.id,
                buildNumber = build.version,
                version = build.marketingVersion,
                processingState = build.processingState?.uppercase(),
                uploadedDate = build.uploadedDate,
                platform = build.platform,
                iconUrl = build.iconUrl,
                isExpired = build.isExpired,
            )
            val old = known[build.id]
            entry.copy(processedAt = if (old?.isProcessing == true && !entry.isProcessing) now else old?.processedAt)
        }
    return DeliveryTestFlightBuilds(accountId, appId, builds, now)
}

/** Without a date or in a state nobody can follow, a build is left out. */
internal fun DeliveryTestFlightBuilds.storeBuilds(appKey: String): List<DeliveryStoreBuild> = builds.mapNotNull { build ->
    val uploaded = build.uploadedDate?.takeIf { !build.isExpired } ?: return@mapNotNull null
    val state = when (build.processingState) {
        "PROCESSING" -> DeliveryStoreBuild.State.PROCESSING
        "VALID" -> DeliveryStoreBuild.State.READY
        "FAILED", "INVALID" -> DeliveryStoreBuild.State.FAILED
        else -> return@mapNotNull null
    }
    DeliveryStoreBuild(build.id, appKey, build.version, build.buildNumber, uploaded, uploaded, state, build.processedAt)
}

/** What was there at the first check is not new. */
internal fun GooglePlayVersionCodesSeenCache.storeBuilds(appKey: String): List<DeliveryStoreBuild> =
    newSightings().map { (track, sighting) ->
        DeliveryStoreBuild(
            id = "$track.${sighting.versionCode}",
            appKey = appKey,
            version = sighting.versionName,
            buildNumber = sighting.versionCode,
            earliest = sighting.notSeenAt ?: sighting.firstSeenAt,
            latest = sighting.firstSeenAt,
            state = DeliveryStoreBuild.State.READY,
            track = track,
        )
    }

internal fun DeliveryAppDistributionReleases.storeBuilds(appKey: String): List<DeliveryStoreBuild> = releases.map { release ->
    DeliveryStoreBuild(
        id = release.id,
        appKey = appKey,
        version = release.displayVersion,
        buildNumber = release.buildVersion,
        earliest = release.createTime,
        latest = release.createTime,
        state = DeliveryStoreBuild.State.READY,
        consoleUrl = release.consoleUrl,
    )
}
