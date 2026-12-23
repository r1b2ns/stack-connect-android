package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppPlatformVersion
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseKey
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.model.isInReviewBucket
import one.zerosixteen.stackconnect.core.model.key
import one.zerosixteen.stackconnect.core.model.releasesByTrack
import one.zerosixteen.stackconnect.core.model.rolloutFraction
import one.zerosixteen.stackconnect.core.model.shortName
import one.zerosixteen.stackconnect.core.model.sortedByTrack
import kotlin.time.Instant

/** The versions with a store and those on their way out. Now, its lists and the widgets of the home screen share them. */
object Releases {
    /** Waiting for a review, in it or refused by it. The App Store first, the newest change first, then Google Play. */
    fun inReview(data: NowData): List<ReleaseEntry> = appStoreInReview(data) + playApps(data).flatMap(::playInReview).unique()

    /** Approved, in a phased release or in a staged rollout. */
    fun awaitingRelease(data: NowData): List<ReleaseEntry> = appStoreAwaiting(data) + playApps(data).flatMap(::playAwaiting).unique()

    internal fun playApps(data: NowData): List<PlayAppReleases> =
        data.playApps.filter { data.canView(it.accountId, AccountRuleResource.VERSION) }

    internal fun appStoreInReview(data: NowData): List<ReleaseEntry> = data.apps
        .flatMap { app ->
            app.platformVersions
                .orEmpty()
                .ifEmpty { listOf(app.ownVersion) }
                .filter { it.appStoreState?.isInReviewBucket == true }
                .map { appStoreEntry(app, it, app.iconUrl) }
        }.uniqueVersions()

    internal fun appStoreAwaiting(data: NowData): List<ReleaseEntry> = data.apps
        .flatMap { app ->
            // A version that is still going out stays here after a newer one was prepared.
            val versions = app.awaitingVersions ?: app.platformVersions.orEmpty().ifEmpty { listOf(app.ownVersion) }
            versions.mapNotNull { version -> awaiting(app, version, data.phasedReleases[version.id ?: app.id]) }
        }.uniqueVersions()

    private fun awaiting(app: AppModel, version: AppPlatformVersion, release: PhasedReleaseModel?): ReleaseEntry? {
        val phased = release?.takeIf { it.state == PhasedReleaseStatus.ACTIVE || it.state == PhasedReleaseStatus.PAUSED }
        val isAwaiting = when (version.appStoreState) {
            AppStoreState.PENDING_DEVELOPER_RELEASE, AppStoreState.ACCEPTED -> true
            AppStoreState.READY_FOR_SALE -> phased != null
            else -> false
        }
        if (!isAwaiting) return null
        val progress = phased?.currentDayNumber?.let { ReleaseProgress.Phased(it, phased.state == PhasedReleaseStatus.PAUSED) }
        return appStoreEntry(app, version, version.iconUrl ?: app.iconUrl, progress)
    }

    private val AppModel.ownVersion get() = AppPlatformVersion(platform.orEmpty(), appStoreState, versionString)

    private fun appStoreEntry(app: AppModel, version: AppPlatformVersion, iconUrl: String?, progress: ReleaseProgress? = null) =
        ReleaseEntry(
            id = "asc.${app.accountId}.${app.id}.${version.platform.ifEmpty { "-" }}.${version.versionString ?: "-"}",
            provider = ProviderType.APPLE,
            accountId = app.accountId,
            appId = app.id,
            name = app.name,
            iconUrl = iconUrl,
            platform = NowPlatform.of(version.platform),
            status = ReleaseStatus.AppStore(version.appStoreState ?: AppStoreState.UNKNOWN),
            version = version.versionString,
            progress = progress,
            changedAt = app.lastModifiedDate,
            versionId = version.id,
        )

    /** A platform can have two rows, when an older version is still going out, but never the same version twice. */
    private fun List<ReleaseEntry>.uniqueVersions() = this
        .sortedByDescending { it.changedAt ?: Instant.DISTANT_PAST }
        .distinctBy { Triple(it.appId, it.platform, it.version) }

    /** The same package through two accounts is the same release. */
    private fun List<ReleaseEntry>.unique() = distinctBy { it.id.removePrefix("play.${it.accountId}.") }

    internal fun playInReview(source: PlayAppReleases): List<ReleaseEntry> =
        source.sortedReleases.filter { it.lifecycleState in reviewStates }.map { playEntry(source, it) }

    internal fun playAwaiting(source: PlayAppReleases): List<ReleaseEntry> = source.sortedReleases
        .filter { it.lifecycleState == GooglePlayReleaseLifecycleState.ApprovedNotPublished }
        .map { playEntry(source, it) } + rollouts(source)

    /** The release that is out on each track, unless it is in [shown]. */
    internal fun playPublished(source: PlayAppReleases, shown: Set<GooglePlayReleaseKey?>): List<ReleaseEntry> = source.summaries
        .orEmpty()
        .releasesByTrack()
        .mapNotNull { (_, releases) -> releases.firstOrNull { it.lifecycleState == GooglePlayReleaseLifecycleState.Published } }
        .filter { it.key !in shown }
        .map { playEntry(source, it, suffix = ".published") }

    private val PlayAppReleases.sortedReleases get() = summaries.orEmpty().releasesByTrack().flatMap { it.second }

    private fun playEntry(source: PlayAppReleases, summary: GooglePlayReleaseSummaryModel, suffix: String = "") =
        playEntry(source, summary.key, suffix, ReleaseStatus.Play(summary.track, summary.lifecycleState), summary.shortName)

    /**
     * From the tracks, which only the user reads. The states are fresher: a rollout they no longer have, or have as not
     * published yet, is not one any more.
     */
    private fun rollouts(source: PlayAppReleases): List<ReleaseEntry> {
        val tracks = source.tracks ?: return emptyList()
        val states = source.summaries?.reversed()?.associate { it.key to it.lifecycleState }
        return tracks.tracks.sortedByTrack().flatMap { track ->
            track.releases.mapNotNull { release ->
                val fraction = release.rolloutFraction ?: return@mapNotNull null
                val key = release.key(track.track)
                if (states != null && !states[key].isOut) return@mapNotNull null
                val isHalted = release.status == GooglePlayReleaseStatus.HALTED
                val status = ReleaseStatus.Rollout(track.track, fraction, isHalted)
                val progress = ReleaseProgress.Rollout(fraction, isHalted, tracks.fetchedAt)
                playEntry(source, key, suffix = ".rollout", status, release.shortName, progress)
            }
        }
    }

    private val GooglePlayReleaseLifecycleState?.isOut
        get() = this == GooglePlayReleaseLifecycleState.Published || this is GooglePlayReleaseLifecycleState.Unknown

    private fun playEntry(
        source: PlayAppReleases,
        key: GooglePlayReleaseKey,
        suffix: String,
        status: ReleaseStatus,
        version: String?,
        progress: ReleaseProgress? = null,
    ) = ReleaseEntry(
        id = "play.${source.accountId}.${source.app.packageName}.${key.track}.${key.versionCodes.joinToString("-")}$suffix",
        provider = ProviderType.GOOGLE_PLAY,
        accountId = source.accountId,
        appId = source.app.packageName,
        name = source.app.displayName,
        iconUrl = source.app.iconUrl,
        platform = NowPlatform.ANDROID,
        status = status,
        version = version,
        progress = progress,
        releaseKey = key,
    )

    private val reviewStates = setOf(
        GooglePlayReleaseLifecycleState.InReview,
        GooglePlayReleaseLifecycleState.NotApproved,
        GooglePlayReleaseLifecycleState.NotSentForReview,
    )
}
