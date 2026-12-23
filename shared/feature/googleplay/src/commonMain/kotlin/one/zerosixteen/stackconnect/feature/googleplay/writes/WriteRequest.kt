package one.zerosixteen.stackconnect.feature.googleplay.writes

import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.model.GooglePlayLocalizedTextModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseAction
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackKind
import one.zerosixteen.stackconnect.core.model.supportsStagedRollout

/** A change of a release the user started. It is saved with the screen, so it can only hold what can be written down. */
@Serializable
internal sealed interface WriteRequest {
    /** @param isIncrease starts on the next step above the current percentage. */
    @Serializable
    data class Rollout(val track: String, val versionCodes: List<String>, val isIncrease: Boolean = false) : WriteRequest

    /** The percentage was picked beside the board: the checklist comes at once. */
    @Serializable
    data class SetRollout(val track: String, val versionCodes: List<String>, val percent: Int) : WriteRequest

    @Serializable
    data class Halt(val track: String, val versionCodes: List<String>) : WriteRequest

    @Serializable
    data class Resume(val track: String, val versionCodes: List<String>) : WriteRequest

    @Serializable
    data class Complete(val track: String, val versionCodes: List<String>) : WriteRequest

    /** `null` leaves a value as it is. */
    @Serializable
    data class Metadata(
        val track: String,
        val versionCodes: List<String>,
        val name: String? = null,
        val notes: List<GooglePlayLocalizedTextModel>? = null,
        val priority: Int? = null,
    ) : WriteRequest

    /** @param track the one the user came from. */
    @Serializable
    data class NewRelease(val track: String? = null) : WriteRequest

    @Serializable
    data class Promote(val fromTrack: String, val versionCodes: List<String>) : WriteRequest

    /** The checklist comes after a form, and goes back to it. */
    val hasForm: Boolean get() = this is Rollout || this is NewRelease || this is Promote
}

internal fun GooglePlayReleaseAction.request(track: String, release: GooglePlayReleaseModel): WriteRequest = when (this) {
    GooglePlayReleaseAction.ROLL_OUT -> if (GooglePlayTrackKind.of(track).supportsStagedRollout) {
        WriteRequest.Rollout(track, release.versionCodes)
    } else {
        WriteRequest.Complete(track, release.versionCodes)
    }

    GooglePlayReleaseAction.INCREASE_ROLLOUT -> WriteRequest.Rollout(track, release.versionCodes, isIncrease = true)

    GooglePlayReleaseAction.HALT -> WriteRequest.Halt(track, release.versionCodes)

    GooglePlayReleaseAction.RESUME -> WriteRequest.Resume(track, release.versionCodes)

    GooglePlayReleaseAction.RELEASE_TO_ALL -> WriteRequest.Complete(track, release.versionCodes)

    GooglePlayReleaseAction.PROMOTE -> WriteRequest.Promote(track, release.versionCodes)
}
