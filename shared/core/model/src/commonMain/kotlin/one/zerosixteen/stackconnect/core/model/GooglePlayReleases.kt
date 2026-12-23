package one.zerosixteen.stackconnect.core.model

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

// Rules over the Google Play releases, the same as on iOS. No texts: those come from core/providers.

/** A release has no id of its own: its track and version codes tell which one it is. */
@ConsistentCopyVisibility
data class GooglePlayReleaseKey private constructor(val track: String, val versionCodes: List<String>) {
    override fun toString(): String = "$track|${versionCodes.joinToString(",")}"

    companion object {
        fun of(track: String, versionCodes: List<String>) = GooglePlayReleaseKey(track, versionCodes.sorted())
    }
}

/** `null` for a release with neither a name nor version codes. */
fun googlePlayShortName(name: String?, versionCodes: List<String>): String? {
    val trimmed = name?.trim().orEmpty()
    if (trimmed.isEmpty()) return versionCodes.joinToString(", ").ifEmpty { null }
    val suffix = versionCodes.map { " ($it)" }.firstOrNull { trimmed.endsWith(it) && trimmed.length > it.length }
    return if (suffix == null) trimmed else trimmed.removeSuffix(suffix)
}

val GooglePlayTrackKind.sortRank: Int
    get() = when (this) {
        GooglePlayTrackKind.Production -> 0
        GooglePlayTrackKind.OpenTesting -> 1
        GooglePlayTrackKind.ClosedTesting -> 2
        GooglePlayTrackKind.InternalTesting -> 3
        is GooglePlayTrackKind.Custom -> 4
    }

private val byTrack: Comparator<String> =
    compareBy<String> { GooglePlayTrackKind.of(it).sortRank }.thenBy(String.CASE_INSENSITIVE_ORDER) { it }

val GooglePlayTrackModel.kind: GooglePlayTrackKind get() = GooglePlayTrackKind.of(track)

fun List<GooglePlayTrackModel>.sortedByTrack(): List<GooglePlayTrackModel> = sortedWith(compareBy(byTrack) { it.track })

fun GooglePlayReleaseModel.key(track: String) = GooglePlayReleaseKey.of(track, versionCodes)

val GooglePlayReleaseModel.shortName: String? get() = googlePlayShortName(name, versionCodes)

/** The name as it is in Play Console, `null` without a name and version codes. */
val GooglePlayReleaseModel.fullName: String?
    get() = name?.takeIf { it.isNotBlank() } ?: versionCodes.joinToString(", ").ifEmpty { null }

/** How far a staged rollout went, while there is one. */
val GooglePlayReleaseModel.rolloutFraction: Double?
    get() = userFraction.takeIf { status == GooglePlayReleaseStatus.IN_PROGRESS || status == GooglePlayReleaseStatus.HALTED }

val GooglePlayReleaseSummaryModel.key: GooglePlayReleaseKey get() = GooglePlayReleaseKey.of(track, versionCodes)

val GooglePlayReleaseSummaryModel.shortName: String? get() = googlePlayShortName(name, versionCodes)

val GooglePlayReleaseSummaryModel.highestVersionCode: Long get() = versionCodes.mapNotNull(String::toLongOrNull).maxOrNull() ?: 0

/** Lower asks for more attention. */
val GooglePlayReleaseLifecycleState.attentionRank: Int
    get() = when (this) {
        GooglePlayReleaseLifecycleState.NotApproved -> 0
        GooglePlayReleaseLifecycleState.InReview -> 1
        GooglePlayReleaseLifecycleState.ApprovedNotPublished -> 2
        GooglePlayReleaseLifecycleState.NotSentForReview -> 3
        GooglePlayReleaseLifecycleState.Draft -> 4
        GooglePlayReleaseLifecycleState.Published -> 5
        is GooglePlayReleaseLifecycleState.Unknown -> 6
    }

/** The release that stands for the app in a list. */
fun List<GooglePlayReleaseSummaryModel>.headline(): GooglePlayReleaseSummaryModel? =
    minWithOrNull(compareBy<GooglePlayReleaseSummaryModel> { it.lifecycleState.attentionRank }.thenByDescending { it.highestVersionCode })

/** The tracks in Play Console's order, each with its newest release first. */
fun List<GooglePlayReleaseSummaryModel>.releasesByTrack(): List<Pair<String, List<GooglePlayReleaseSummaryModel>>> = groupBy { it.track }
    .toSortedMap(byTrack)
    .map { (track, releases) -> track to releases.sortedByDescending { it.highestVersionCode } }

data class GooglePlayBundleModel(val versionCode: String, val sha256: String? = null) {
    val versionCodeValue: Long get() = versionCode.toLongOrNull() ?: 0
}

sealed interface GooglePlayNewReleaseStatus {
    data object Draft : GooglePlayNewReleaseStatus

    /** [userFraction] is between 0 and 1, both excluded. */
    data class InProgress(val userFraction: Double) : GooglePlayNewReleaseStatus

    data object Completed : GooglePlayNewReleaseStatus
}

data class GooglePlayNewRelease(
    val versionCodes: List<String>,
    val name: String?,
    val releaseNotes: List<GooglePlayLocalizedTextModel>,
    val status: GooglePlayNewReleaseStatus,
    val inAppUpdatePriority: Int? = null,
)

/** `null` leaves a value as it is. */
data class GooglePlayReleaseMetadataUpdate(
    val name: String? = null,
    val releaseNotes: List<GooglePlayLocalizedTextModel>? = null,
    val inAppUpdatePriority: Int? = null,
)

sealed interface GooglePlayReleaseChange {
    val versionCodes: List<String>

    data class SetRollout(override val versionCodes: List<String>, val userFraction: Double) : GooglePlayReleaseChange

    data class Halt(override val versionCodes: List<String>) : GooglePlayReleaseChange

    data class Resume(override val versionCodes: List<String>) : GooglePlayReleaseChange

    data class Complete(override val versionCodes: List<String>) : GooglePlayReleaseChange

    data class UpdateMetadata(override val versionCodes: List<String>, val update: GooglePlayReleaseMetadataUpdate) :
        GooglePlayReleaseChange

    data class Create(val release: GooglePlayNewRelease) : GooglePlayReleaseChange {
        override val versionCodes: List<String> get() = release.versionCodes
    }

    /** The texts and the priority of the source release stay unless given. */
    data class Promote(
        val fromTrack: String,
        override val versionCodes: List<String>,
        val status: GooglePlayNewReleaseStatus,
        val name: String? = null,
        val releaseNotes: List<GooglePlayLocalizedTextModel>? = null,
        val inAppUpdatePriority: Int? = null,
    ) : GooglePlayReleaseChange
}

val GooglePlayReleaseChange.addsRelease: Boolean
    get() = this is GooglePlayReleaseChange.Create || this is GooglePlayReleaseChange.Promote

data class GooglePlayCommitOptions(
    val sendForReview: Boolean = true,
    val reviewInProgress: ReviewInProgress = ReviewInProgress.STOP_AND_REPORT,
) {
    /** What happens when changes of the app are already in review. */
    enum class ReviewInProgress { STOP_AND_REPORT, CANCEL_AND_RESUBMIT }
}

enum class GooglePlayReleaseAction {
    ROLL_OUT,
    INCREASE_ROLLOUT,
    HALT,
    RESUME,
    RELEASE_TO_ALL,
    PROMOTE,
    ;

    companion object {
        /** What Play Console allows on a release, in the order of the menu. */
        fun of(
            track: GooglePlayTrackKind,
            release: GooglePlayReleaseModel,
            lifecycle: GooglePlayReleaseLifecycleState?,
        ): List<GooglePlayReleaseAction> = when {
            lifecycle == GooglePlayReleaseLifecycleState.NotApproved -> {
                emptyList()
            }

            release.status == GooglePlayReleaseStatus.DRAFT -> {
                listOf(ROLL_OUT)
            }

            release.status == GooglePlayReleaseStatus.IN_PROGRESS -> {
                val canIncrease = track.supportsStagedRollout && release.userFraction != null && release.userFraction < 1
                listOfNotNull(INCREASE_ROLLOUT.takeIf { canIncrease }, HALT, RELEASE_TO_ALL)
            }

            release.status == GooglePlayReleaseStatus.HALTED -> {
                listOf(RESUME, RELEASE_TO_ALL)
            }

            release.status == GooglePlayReleaseStatus.COMPLETED && track != GooglePlayTrackKind.Production -> {
                listOf(PROMOTE)
            }

            else -> {
                emptyList()
            }
        }
    }
}

val GooglePlayTrackKind.supportsStagedRollout: Boolean
    get() = this == GooglePlayTrackKind.Production || this == GooglePlayTrackKind.OpenTesting

/** Something that happened to a release between two syncs. */
data class GooglePlayReleaseAlert(
    val accountId: String,
    val packageName: String,
    val appName: String,
    val track: String,
    /** `null` for a release without a name and version codes. */
    val releaseName: String?,
    val kind: Kind,
) {
    sealed interface Kind {
        data object NewRelease : Kind

        data class Lifecycle(val state: GooglePlayReleaseLifecycleState) : Kind

        data class RolloutChanged(val from: Double, val to: Double) : Kind

        data class RolloutHalted(val fraction: Double?) : Kind

        data class RolloutResumed(val fraction: Double?) : Kind

        data object RolloutCompleted : Kind
    }
}

val GooglePlayAppItem.displayName: String get() = title ?: packageName

/** What changed between two reads of an app's releases. Nothing to compare with means no alert. */
class GooglePlayReleaseChanges(private val accountId: String, private val app: GooglePlayAppItem) {
    fun newReleases(
        previous: List<GooglePlayReleaseSummaryModel>?,
        current: List<GooglePlayReleaseSummaryModel>,
    ): List<GooglePlayReleaseAlert> {
        val known = previous?.map { it.key }?.toSet() ?: return emptyList()
        return current.distinctBy { it.key }.filter { it.key !in known }.map { it.alert(GooglePlayReleaseAlert.Kind.NewRelease) }
    }

    fun lifecycleChanges(
        previous: List<GooglePlayReleaseSummaryModel>?,
        current: List<GooglePlayReleaseSummaryModel>,
    ): List<GooglePlayReleaseAlert> {
        val before = previous?.reversed()?.associate { it.key to it.lifecycleState } ?: return emptyList()
        return current
            .filter { before[it.key] != null && before[it.key] != it.lifecycleState }
            .map { it.alert(GooglePlayReleaseAlert.Kind.Lifecycle(it.lifecycleState)) }
    }

    fun rolloutChanges(previous: GooglePlayRolloutSnapshot?, current: List<GooglePlayRolloutRelease>): List<GooglePlayReleaseAlert> {
        val before = previous?.releases?.reversed()?.associateBy { it.key } ?: return emptyList()
        return current.mapNotNull { release ->
            val kind = before[release.key]?.let { rolloutChange(it, release) } ?: return@mapNotNull null
            alert(release.track, googlePlayShortName(release.name, release.versionCodes), kind)
        }
    }

    private fun GooglePlayReleaseSummaryModel.alert(kind: GooglePlayReleaseAlert.Kind) = alert(track, shortName, kind)

    private fun alert(track: String, releaseName: String?, kind: GooglePlayReleaseAlert.Kind) =
        GooglePlayReleaseAlert(accountId, app.packageName, app.displayName, track, releaseName, kind)

    private fun rolloutChange(old: GooglePlayRolloutRelease, new: GooglePlayRolloutRelease): GooglePlayReleaseAlert.Kind? {
        val from = old.userFraction
        val to = new.userFraction
        return when (old.status to new.status) {
            GooglePlayReleaseStatus.IN_PROGRESS to GooglePlayReleaseStatus.IN_PROGRESS -> {
                if (from == null || to == null || kotlin.math.abs(from - to) < SAME_FRACTION) {
                    null
                } else {
                    GooglePlayReleaseAlert.Kind.RolloutChanged(from, to)
                }
            }

            GooglePlayReleaseStatus.IN_PROGRESS to GooglePlayReleaseStatus.HALTED -> {
                GooglePlayReleaseAlert.Kind.RolloutHalted(to ?: from)
            }

            GooglePlayReleaseStatus.HALTED to GooglePlayReleaseStatus.IN_PROGRESS -> {
                GooglePlayReleaseAlert.Kind.RolloutResumed(to ?: from)
            }

            GooglePlayReleaseStatus.IN_PROGRESS to GooglePlayReleaseStatus.COMPLETED,
            GooglePlayReleaseStatus.HALTED to GooglePlayReleaseStatus.COMPLETED,
            -> {
                GooglePlayReleaseAlert.Kind.RolloutCompleted
            }

            else -> {
                null
            }
        }
    }

    private companion object {
        const val SAME_FRACTION = 0.000_1
    }
}

val GooglePlayRolloutRelease.key: GooglePlayReleaseKey get() = GooglePlayReleaseKey.of(track, versionCodes)

/** What a rollout snapshot keeps of the tracks. */
fun List<GooglePlayTrackModel>.rolloutReleases(): List<GooglePlayRolloutRelease> = flatMap { track ->
    track.releases.map { GooglePlayRolloutRelease(track.track, it.versionCodes.sorted(), it.name, it.status, it.userFraction) }
}

/** The published releases: another set means a rollout may have started. */
fun List<GooglePlayReleaseSummaryModel>.publishedReleaseIds(): List<String> =
    filter { it.lifecycleState == GooglePlayReleaseLifecycleState.Published }.map { it.key.toString() }.distinct().sorted()

val GooglePlayRolloutSnapshot.hasStagedRollout: Boolean
    get() = releases.any { it.status == GooglePlayReleaseStatus.IN_PROGRESS || it.status == GooglePlayReleaseStatus.HALTED }

/** Dates the version codes an app's tracks show for the first time: Google gives no dates. */
fun GooglePlayVersionCodesSeenCache?.updated(
    accountId: String,
    packageName: String,
    summaries: List<GooglePlayReleaseSummaryModel>,
    checkedAt: Instant,
): GooglePlayVersionCodesSeenCache {
    val fresh = summaries.groupBy { it.track }.mapValues { (track, releases) ->
        val known = this?.tracks?.get(track).orEmpty()
        val codes = known.mapTo(mutableSetOf()) { it.versionCode }
        val new = releases.sortedByDescending { it.highestVersionCode }.flatMap { release ->
            release.versionCodes.filter(codes::add).map { code ->
                GooglePlayVersionCodeSighting(
                    versionCode = code,
                    releaseName = release.name,
                    firstSeenAt = checkedAt,
                    notSeenAt = this?.lastCheckedAt,
                    isBaseline = this == null,
                )
            }
        }
        (known + new)
            .sortedWith(compareByDescending<GooglePlayVersionCodeSighting> { it.firstSeenAt }.thenByDescending { it.codeValue })
            .take(MAX_SIGHTINGS_PER_TRACK)
    }
    return GooglePlayVersionCodesSeenCache(
        accountId = accountId,
        packageName = packageName,
        lastCheckedAt = maxOf(checkedAt, this?.lastCheckedAt ?: checkedAt),
        tracks = this?.tracks.orEmpty() + fresh,
    )
}

/** Each new version code on the track that had it first, newest first. */
fun GooglePlayVersionCodesSeenCache.newSightings(): List<Pair<String, GooglePlayVersionCodeSighting>> = tracks
    .toSortedMap()
    .flatMap { (track, sightings) -> sightings.filterNot { it.isBaseline }.map { track to it } }
    .groupBy { (_, sighting) -> sighting.versionCode }
    .map { (_, seen) -> seen.minBy { (_, sighting) -> sighting.firstSeenAt } }
    .sortedByDescending { (_, sighting) -> sighting.firstSeenAt }

/** `null` when the release had no name of its own. */
val GooglePlayVersionCodeSighting.versionName: String?
    get() = releaseName?.ifEmpty { null }?.let { googlePlayShortName(it, listOf(versionCode)) }?.takeIf { it != versionCode }

private val GooglePlayVersionCodeSighting.codeValue: Long get() = versionCode.toLongOrNull() ?: 0

private const val MAX_SIGHTINGS_PER_TRACK = 20

/**
 * Whether to read the rollouts of an app now. The read opens an edit, which cancels one the same credentials have open
 * elsewhere (a CI upload), so it is kept to apps with a rollout to follow, at most every 30 minutes.
 */
fun shouldReadRollouts(
    snapshot: GooglePlayRolloutSnapshot?,
    summaries: List<GooglePlayReleaseSummaryModel>,
    now: Instant,
): Boolean {
    val published = summaries.publishedReleaseIds()
    return when {
        published.isEmpty() -> false
        snapshot == null -> true
        now - snapshot.checkedAt in Duration.ZERO..<minimumRolloutInterval -> false
        else -> snapshot.hasStagedRollout || snapshot.publishedReleaseIds != published
    }
}

private val minimumRolloutInterval = 30.minutes

/**
 * The apps whose reviews the next background sync reads, starting at [cursor], and the cursor of the one after. Google
 * limits these reads per day, so a large account is read in turns.
 */
fun reviewRotation(packageNames: List<String>, cursor: Int, limit: Int): Pair<List<String>, Int> {
    if (packageNames.size <= limit) return packageNames to 0
    val start = cursor.mod(packageNames.size)
    return List(limit) { packageNames[(start + it) % packageNames.size] } to (start + limit) % packageNames.size
}
