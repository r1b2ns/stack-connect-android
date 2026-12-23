package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.BundleInfo
import io.github.r1b2ns.stackcore.LocalizedTextInfo
import io.github.r1b2ns.stackcore.NewRelease
import io.github.r1b2ns.stackcore.NewReleaseStatus
import io.github.r1b2ns.stackcore.ReleaseChange
import io.github.r1b2ns.stackcore.ReleaseMetadataUpdate
import io.github.r1b2ns.stackcore.StackException
import io.github.r1b2ns.stackcore.TrackInfo
import io.github.r1b2ns.stackcore.TrackReleaseInfo

private const val MAX_NOTES = 500
private const val DRAFT = "draft"
private const val IN_PROGRESS = "inProgress"
private const val HALTED = "halted"
private const val COMPLETED = "completed"

/** What Google does with a change of a release, and what it refuses. */
internal class PlayReleaseRules(private val tracks: List<TrackInfo>, private val track: String, private val bundles: List<BundleInfo>) {
    private val releases = tracks.firstOrNull { it.track == track }?.releases.orEmpty()

    /** The releases of the track afterwards, and the one that changed. */
    fun apply(change: ReleaseChange): Pair<List<TrackReleaseInfo>, TrackReleaseInfo> = when (change) {
        is ReleaseChange.SetRollout -> edit(change.versionCodes) {
            requireFraction(change.userFraction)
            it.copy(status = IN_PROGRESS, userFraction = change.userFraction)
        }

        is ReleaseChange.Halt -> edit(change.versionCodes) { it.copy(status = HALTED) }

        is ReleaseChange.Resume -> edit(change.versionCodes) {
            it.copy(status = if (it.userFraction == null) COMPLETED else IN_PROGRESS)
        }

        is ReleaseChange.Complete -> complete(find(track, change.versionCodes))

        is ReleaseChange.UpdateMetadata -> edit(change.versionCodes) { it.updated(change.update) }

        is ReleaseChange.CreateRelease -> insert(created(change.release))

        is ReleaseChange.Promote -> insert(created(promoted(change)))
    }

    private fun edit(
        versionCodes: List<String>,
        change: (TrackReleaseInfo) -> TrackReleaseInfo,
    ): Pair<List<TrackReleaseInfo>, TrackReleaseInfo> {
        val release = find(track, versionCodes)
        val changed = change(release)
        return releases.map { if (it === release) changed else it } to changed
    }

    /** Takes the place of the release everyone had. */
    private fun complete(release: TrackReleaseInfo): Pair<List<TrackReleaseInfo>, TrackReleaseInfo> {
        val completed = release.copy(status = COMPLETED, userFraction = null)
        return (listOf(completed) + releases.filter { it !== release && it.status != COMPLETED }) to completed
    }

    /** A draft replaces the draft, a rollout also replaces the one under way, and a full release replaces everything. */
    private fun insert(release: TrackReleaseInfo): Pair<List<TrackReleaseInfo>, TrackReleaseInfo> {
        val replaced = when (release.status) {
            DRAFT -> setOf(DRAFT)
            IN_PROGRESS -> setOf(DRAFT, IN_PROGRESS, HALTED)
            else -> setOf(DRAFT, IN_PROGRESS, HALTED, COMPLETED)
        }
        return (listOf(release) + releases.filter { it.status !in replaced }) to release
    }

    private fun find(track: String, versionCodes: List<String>): TrackReleaseInfo {
        requireVersionCodes(versionCodes)
        val wanted = versionCodes.sorted()
        return tracks.firstOrNull { it.track == track }?.releases?.firstOrNull { it.versionCodes.sorted() == wanted }
            ?: throw StackException.ReleaseNotFound("No release with version codes ${wanted.joinToString()} on $track (fake data).")
    }

    private fun TrackReleaseInfo.updated(update: ReleaseMetadataUpdate): TrackReleaseInfo {
        update.inAppUpdatePriority?.let(::requirePriority)
        update.releaseNotes?.let(::requireNotes)
        return copy(
            name = update.name ?: name,
            releaseNotes = update.releaseNotes ?: releaseNotes,
            inAppUpdatePriority = update.inAppUpdatePriority ?: inAppUpdatePriority,
            countryTargeting = update.countryTargeting ?: countryTargeting,
        )
    }

    private fun promoted(change: ReleaseChange.Promote): NewRelease {
        val source = find(change.fromTrack, change.versionCodes)
        return NewRelease(
            versionCodes = source.versionCodes,
            name = change.name ?: source.name,
            releaseNotes = change.releaseNotes ?: source.releaseNotes,
            status = change.status,
            inAppUpdatePriority = change.inAppUpdatePriority ?: source.inAppUpdatePriority,
            countryTargeting = change.countryTargeting,
        )
    }

    private fun created(release: NewRelease): TrackReleaseInfo {
        requireVersionCodes(release.versionCodes)
        requireNotes(release.releaseNotes)
        release.inAppUpdatePriority?.let(::requirePriority)
        val missing = release.versionCodes.firstOrNull { code -> bundles.none { it.versionCode == code } }
        if (missing != null) throw badRequest("APK or bundle with version code $missing has not been uploaded")
        val fraction = (release.status as? NewReleaseStatus.InProgress)?.userFraction?.also(::requireFraction)
        return TrackReleaseInfo(
            name = release.name ?: release.versionCodes.joinToString(),
            status = when (release.status) {
                NewReleaseStatus.Draft -> DRAFT
                NewReleaseStatus.Completed -> COMPLETED
                is NewReleaseStatus.InProgress -> IN_PROGRESS
            },
            versionCodes = release.versionCodes,
            userFraction = fraction,
            releaseNotes = release.releaseNotes,
            inAppUpdatePriority = release.inAppUpdatePriority,
            countryTargeting = release.countryTargeting,
        )
    }

    private fun requireFraction(fraction: Double) {
        if (fraction <= 0 || fraction >= 1) throw badRequest("userFraction must be between 0 and 1, exclusive")
    }

    private fun requirePriority(priority: Int) {
        if (priority !in 0..5) throw badRequest("inAppUpdatePriority must be between 0 and 5")
    }

    private fun requireVersionCodes(codes: List<String>) {
        if (codes.isEmpty() || codes.any { (it.toLongOrNull() ?: 0) <= 0 }) throw badRequest("Version codes must be positive integers")
    }

    private fun requireNotes(notes: List<LocalizedTextInfo>) {
        val long = notes.firstOrNull { it.text.length > MAX_NOTES } ?: return
        throw badRequest(
            "Release notes for language ${long.language} are too long. The maximum length is $MAX_NOTES characters",
        )
    }
}

internal fun badRequest(detail: String) = StackException.Http(400u, "$detail (fake data).")
