package one.zerosixteen.stackconnect.core.catalog

import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseAction
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseAlert
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackKind
import one.zerosixteen.stackconnect.core.model.GooglePlayUserAccessState
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.access_expired
import one.zerosixteen.stackconnect.core.resources.access_granted
import one.zerosixteen.stackconnect.core.resources.approved_5586
import one.zerosixteen.stackconnect.core.resources.approved_not_published
import one.zerosixteen.stackconnect.core.resources.changed_status
import one.zerosixteen.stackconnect.core.resources.closed_testing
import one.zerosixteen.stackconnect.core.resources.complete
import one.zerosixteen.stackconnect.core.resources.completed
import one.zerosixteen.stackconnect.core.resources.draft
import one.zerosixteen.stackconnect.core.resources.halt
import one.zerosixteen.stackconnect.core.resources.halt_rollout
import one.zerosixteen.stackconnect.core.resources.halted
import one.zerosixteen.stackconnect.core.resources.in_review
import one.zerosixteen.stackconnect.core.resources.in_review_c390
import one.zerosixteen.stackconnect.core.resources.increase
import one.zerosixteen.stackconnect.core.resources.increase_rollout
import one.zerosixteen.stackconnect.core.resources.internal_testing_b791
import one.zerosixteen.stackconnect.core.resources.invitation_expired
import one.zerosixteen.stackconnect.core.resources.invited
import one.zerosixteen.stackconnect.core.resources.is_a_draft_again
import one.zerosixteen.stackconnect.core.resources.new_release_on_5724
import one.zerosixteen.stackconnect.core.resources.not_approved
import one.zerosixteen.stackconnect.core.resources.not_approved_ad28
import one.zerosixteen.stackconnect.core.resources.not_sent_for_review
import one.zerosixteen.stackconnect.core.resources.not_sent_for_review_4ceb
import one.zerosixteen.stackconnect.core.resources.open_testing
import one.zerosixteen.stackconnect.core.resources.production
import one.zerosixteen.stackconnect.core.resources.promote
import one.zerosixteen.stackconnect.core.resources.published
import one.zerosixteen.stackconnect.core.resources.published_2ef4
import one.zerosixteen.stackconnect.core.resources.release_to_all_users
import one.zerosixteen.stackconnect.core.resources.resume
import one.zerosixteen.stackconnect.core.resources.resume_rollout
import one.zerosixteen.stackconnect.core.resources.roll_out
import one.zerosixteen.stackconnect.core.resources.rolling_out_9db2
import one.zerosixteen.stackconnect.core.resources.rollout
import one.zerosixteen.stackconnect.core.resources.rollout_completed
import one.zerosixteen.stackconnect.core.resources.rollout_halted
import one.zerosixteen.stackconnect.core.resources.rollout_halted_at
import one.zerosixteen.stackconnect.core.resources.rollout_resumed
import one.zerosixteen.stackconnect.core.resources.rollout_resumed_at
import one.zerosixteen.stackconnect.core.resources.unknown
import one.zerosixteen.stackconnect.core.resources.untitled_release

/** The review of a release. It says nothing about how many people get it: that is [GooglePlayReleaseStatus]. */
val GooglePlayReleaseLifecycleState.label: StatusLabel
    get() = when (this) {
        GooglePlayReleaseLifecycleState.NotApproved -> UiText.of(Res.string.not_approved_ad28) with StatusTone.ERROR
        GooglePlayReleaseLifecycleState.InReview -> UiText.of(Res.string.in_review_c390) with StatusTone.WARNING
        GooglePlayReleaseLifecycleState.ApprovedNotPublished -> UiText.of(Res.string.approved_not_published) with StatusTone.WARNING
        GooglePlayReleaseLifecycleState.NotSentForReview -> UiText.of(Res.string.not_sent_for_review_4ceb) with StatusTone.NEUTRAL
        GooglePlayReleaseLifecycleState.Draft -> UiText.of(Res.string.draft) with StatusTone.NEUTRAL
        GooglePlayReleaseLifecycleState.Published -> UiText.of(Res.string.published_2ef4) with StatusTone.SUCCESS
        is GooglePlayReleaseLifecycleState.Unknown -> UiText.of(Res.string.unknown) with StatusTone.NEUTRAL
    }

val GooglePlayReleaseStatus.label: StatusLabel
    get() = when (this) {
        GooglePlayReleaseStatus.DRAFT -> UiText.of(Res.string.draft) with StatusTone.NEUTRAL
        GooglePlayReleaseStatus.IN_PROGRESS -> UiText.of(Res.string.rolling_out_9db2) with StatusTone.INFO
        GooglePlayReleaseStatus.HALTED -> UiText.of(Res.string.halted) with StatusTone.WARNING
        GooglePlayReleaseStatus.COMPLETED -> UiText.of(Res.string.completed) with StatusTone.SUCCESS
        GooglePlayReleaseStatus.UNKNOWN -> UiText.of(Res.string.unknown) with StatusTone.NEUTRAL
    }

val GooglePlayTrackKind.title: UiText
    get() = when (this) {
        GooglePlayTrackKind.Production -> UiText.of(Res.string.production)
        GooglePlayTrackKind.OpenTesting -> UiText.of(Res.string.open_testing)
        GooglePlayTrackKind.ClosedTesting -> UiText.of(Res.string.closed_testing)
        GooglePlayTrackKind.InternalTesting -> UiText.of(Res.string.internal_testing_b791)
        is GooglePlayTrackKind.Custom -> UiText.Plain(name)
    }

val GooglePlayReleaseAction.title: UiText
    get() = when (this) {
        GooglePlayReleaseAction.ROLL_OUT -> UiText.of(Res.string.roll_out)
        GooglePlayReleaseAction.INCREASE_ROLLOUT -> UiText.of(Res.string.increase_rollout)
        GooglePlayReleaseAction.HALT -> UiText.of(Res.string.halt_rollout)
        GooglePlayReleaseAction.RESUME -> UiText.of(Res.string.resume_rollout)
        GooglePlayReleaseAction.RELEASE_TO_ALL -> UiText.of(Res.string.release_to_all_users)
        GooglePlayReleaseAction.PROMOTE -> UiText.of(Res.string.promote)
    }

/** Where two buttons share a row. */
val GooglePlayReleaseAction.shortTitle: UiText
    get() = when (this) {
        GooglePlayReleaseAction.INCREASE_ROLLOUT -> UiText.of(Res.string.increase)
        GooglePlayReleaseAction.HALT -> UiText.of(Res.string.halt)
        GooglePlayReleaseAction.RESUME -> UiText.of(Res.string.resume)
        GooglePlayReleaseAction.RELEASE_TO_ALL -> UiText.of(Res.string.complete)
        GooglePlayReleaseAction.ROLL_OUT, GooglePlayReleaseAction.PROMOTE -> title
    }

val GooglePlayReleaseAction.tone: StatusTone
    get() = when (this) {
        GooglePlayReleaseAction.HALT -> StatusTone.WARNING
        GooglePlayReleaseAction.RELEASE_TO_ALL, GooglePlayReleaseAction.PROMOTE -> StatusTone.SUCCESS
        else -> StatusTone.INFO
    }

val GooglePlayUserAccessState.label: StatusLabel
    get() = when (this) {
        GooglePlayUserAccessState.INVITED -> UiText.of(Res.string.invited) with StatusTone.WARNING
        GooglePlayUserAccessState.INVITATION_EXPIRED -> UiText.of(Res.string.invitation_expired) with StatusTone.ERROR
        GooglePlayUserAccessState.ACCESS_GRANTED -> UiText.of(Res.string.access_granted) with StatusTone.SUCCESS
        GooglePlayUserAccessState.ACCESS_EXPIRED -> UiText.of(Res.string.access_expired) with StatusTone.ERROR
        GooglePlayUserAccessState.UNKNOWN -> UiText.of(Res.string.unknown) with StatusTone.NEUTRAL
    }

val untitledRelease: UiText get() = UiText.of(Res.string.untitled_release)

/** The body of a notification. [percent] writes a fraction for the locale: 0.2 is "20%". */
fun GooglePlayReleaseAlert.body(percent: (Double) -> String): UiText {
    val track = GooglePlayTrackKind.of(track).title
    val name = releaseName?.let(UiText::Plain) ?: untitledRelease
    return when (val kind = kind) {
        GooglePlayReleaseAlert.Kind.NewRelease -> UiText.of(Res.string.new_release_on_5724, track, name)

        is GooglePlayReleaseAlert.Kind.Lifecycle -> kind.state.alertBody(track, name)

        is GooglePlayReleaseAlert.Kind.RolloutChanged -> UiText.of(Res.string.rollout, track, percent(kind.from), percent(kind.to), name)

        is GooglePlayReleaseAlert.Kind.RolloutHalted -> kind.fraction?.let {
            UiText.of(
                Res.string.rollout_halted_at,
                track,
                percent(it),
                name,
            )
        }
            ?: UiText.of(Res.string.rollout_halted, track, name)

        is GooglePlayReleaseAlert.Kind.RolloutResumed -> kind.fraction?.let {
            UiText.of(
                Res.string.rollout_resumed_at,
                track,
                percent(it),
                name,
            )
        }
            ?: UiText.of(Res.string.rollout_resumed, track, name)

        GooglePlayReleaseAlert.Kind.RolloutCompleted -> UiText.of(Res.string.rollout_completed, track, name)
    }
}

private fun GooglePlayReleaseLifecycleState.alertBody(track: UiText, name: UiText): UiText = when (this) {
    GooglePlayReleaseLifecycleState.InReview -> UiText.of(Res.string.in_review, track, name)
    GooglePlayReleaseLifecycleState.ApprovedNotPublished -> UiText.of(Res.string.approved_5586, track, name)
    GooglePlayReleaseLifecycleState.NotApproved -> UiText.of(Res.string.not_approved, track, name)
    GooglePlayReleaseLifecycleState.Published -> UiText.of(Res.string.published, track, name)
    GooglePlayReleaseLifecycleState.Draft -> UiText.of(Res.string.is_a_draft_again, track, name)
    GooglePlayReleaseLifecycleState.NotSentForReview -> UiText.of(Res.string.not_sent_for_review, track, name)
    is GooglePlayReleaseLifecycleState.Unknown -> UiText.of(Res.string.changed_status, track, name)
}
