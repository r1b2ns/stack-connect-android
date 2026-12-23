package one.zerosixteen.stackconnect.core.sync.play

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.model.GooglePlayNewReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChange
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.sync.appstore.isAmbiguous
import kotlin.math.abs

/** Google may have done it: the request left, and no answer the app understands came back. */
internal val AppError.mayHaveBeenMade: Boolean get() = isAmbiguous || this is AppError.InvalidResponse

/** Whether [track] is as this change leaves it. */
internal fun GooglePlayReleaseChange.isMadeIn(track: GooglePlayTrackModel): Boolean {
    val release = track.releases.firstOrNull { it.versionCodes.sorted() == versionCodes.sorted() } ?: return false
    return when (this) {
        is GooglePlayReleaseChange.SetRollout -> release.isRollingOutTo(userFraction)
        is GooglePlayReleaseChange.Halt -> release.status == GooglePlayReleaseStatus.HALTED
        is GooglePlayReleaseChange.Resume -> release.isRunning
        is GooglePlayReleaseChange.Complete -> release.status == GooglePlayReleaseStatus.COMPLETED
        is GooglePlayReleaseChange.UpdateMetadata -> isShownBy(release)
        is GooglePlayReleaseChange.Create -> release.has(this.release.status)
        is GooglePlayReleaseChange.Promote -> release.has(status)
    }
}

private val GooglePlayReleaseModel.isRunning: Boolean
    get() = status == GooglePlayReleaseStatus.IN_PROGRESS || status == GooglePlayReleaseStatus.COMPLETED

private fun GooglePlayReleaseChange.UpdateMetadata.isShownBy(release: GooglePlayReleaseModel): Boolean =
    (update.name == null || update.name == release.name) &&
        (update.releaseNotes == null || update.releaseNotes.orEmpty().toSet() == release.releaseNotes.toSet()) &&
        (update.inAppUpdatePriority == null || update.inAppUpdatePriority == release.inAppUpdatePriority)

private fun GooglePlayReleaseModel.has(wanted: GooglePlayNewReleaseStatus): Boolean = when (wanted) {
    GooglePlayNewReleaseStatus.Draft -> status == GooglePlayReleaseStatus.DRAFT
    GooglePlayNewReleaseStatus.Completed -> status == GooglePlayReleaseStatus.COMPLETED
    is GooglePlayNewReleaseStatus.InProgress -> isRollingOutTo(wanted.userFraction)
}

private fun GooglePlayReleaseModel.isRollingOutTo(fraction: Double): Boolean =
    status == GooglePlayReleaseStatus.IN_PROGRESS && abs((userFraction ?: 0.0) - fraction) < SAME_FRACTION

private const val SAME_FRACTION = 0.0001
