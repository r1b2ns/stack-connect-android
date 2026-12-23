package one.zerosixteen.stackconnect.feature.appstore.submit

import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.cancel_review
import one.zerosixteen.stackconnect.core.resources.cancel_submission
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.pause
import one.zerosixteen.stackconnect.core.resources.reject
import one.zerosixteen.stackconnect.core.resources.release
import one.zerosixteen.stackconnect.core.resources.release_to_all_users
import one.zerosixteen.stackconnect.core.resources.resume
import one.zerosixteen.stackconnect.core.resources.submit
import one.zerosixteen.stackconnect.core.resources.submit_for_review
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

/** On the button of the version itself. */
internal val VersionAction.title: StringResource
    get() = when (this) {
        VersionAction.SUBMIT -> Res.string.submit_for_review
        VersionAction.CANCEL_REVIEW -> Res.string.cancel_review
        VersionAction.CANCEL_SUBMISSION -> Res.string.cancel_submission
        VersionAction.RELEASE -> Res.string.release
        VersionAction.REJECT -> Res.string.reject
        VersionAction.DELETE -> Res.string.delete
        VersionAction.RELEASE_TO_ALL -> Res.string.release_to_all_users
        VersionAction.PAUSE -> Res.string.pause
        VersionAction.RESUME -> Res.string.resume
    }

/** In the menu of a version, where the row already says what it is about. "Cancel" alone would close the menu for some. */
internal val VersionAction.shortTitle: StringResource
    get() = if (this == VersionAction.SUBMIT) Res.string.submit else title

internal val VersionAction.icon: DrawableResource
    get() = when (this) {
        VersionAction.SUBMIT -> StackIcons.Send
        VersionAction.CANCEL_REVIEW, VersionAction.CANCEL_SUBMISSION -> StackIcons.Cancel
        VersionAction.RELEASE, VersionAction.RELEASE_TO_ALL -> StackIcons.CheckCircle
        VersionAction.REJECT -> StackIcons.Block
        VersionAction.DELETE -> StackIcons.Delete
        VersionAction.PAUSE -> StackIcons.PauseCircle
        VersionAction.RESUME -> StackIcons.PlayCircle
    }
