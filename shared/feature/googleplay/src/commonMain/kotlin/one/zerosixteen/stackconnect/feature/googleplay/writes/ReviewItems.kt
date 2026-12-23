package one.zerosixteen.stackconnect.feature.googleplay.writes

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsReleaseWriteKind
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsTrackKind
import one.zerosixteen.stackconnect.core.appstoreui.languageName
import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.catalog.untitledRelease
import one.zerosixteen.stackconnect.core.model.GooglePlayLocalizedTextModel
import one.zerosixteen.stackconnect.core.model.GooglePlayNewReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChange
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackKind
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.model.addsRelease
import one.zerosixteen.stackconnect.core.model.googlePlayShortName
import one.zerosixteen.stackconnect.core.model.supportsStagedRollout
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.all_users_60b8
import one.zerosixteen.stackconnect.core.resources.app_bundle_selected
import one.zerosixteen.stackconnect.core.resources.create_release
import one.zerosixteen.stackconnect.core.resources.draft
import one.zerosixteen.stackconnect.core.resources.halt_rollout_5f5e
import one.zerosixteen.stackconnect.core.resources.is_added_to
import one.zerosixteen.stackconnect.core.resources.is_copied_from_to
import one.zerosixteen.stackconnect.core.resources.longer_than_characters_in_some_languages
import one.zerosixteen.stackconnect.core.resources.missing_in
import one.zerosixteen.stackconnect.core.resources.new_users_on_stop_getting_users_who
import one.zerosixteen.stackconnect.core.resources.none
import one.zerosixteen.stackconnect.core.resources.not_set
import one.zerosixteen.stackconnect.core.resources.nothing_live
import one.zerosixteen.stackconnect.core.resources.of_users
import one.zerosixteen.stackconnect.core.resources.promote_release_cd5c
import one.zerosixteen.stackconnect.core.resources.release_created
import one.zerosixteen.stackconnect.core.resources.release_details_saved
import one.zerosixteen.stackconnect.core.resources.release_name
import one.zerosixteen.stackconnect.core.resources.release_notes
import one.zerosixteen.stackconnect.core.resources.release_promoted
import one.zerosixteen.stackconnect.core.resources.release_to_all_users_db08
import one.zerosixteen.stackconnect.core.resources.released_to_all_users
import one.zerosixteen.stackconnect.core.resources.resume_rollout_a9f4
import one.zerosixteen.stackconnect.core.resources.rollout_b143
import one.zerosixteen.stackconnect.core.resources.rollout_halted_caa6
import one.zerosixteen.stackconnect.core.resources.rollout_resumed_c314
import one.zerosixteen.stackconnect.core.resources.rollout_set_to
import one.zerosixteen.stackconnect.core.resources.save_release_details
import one.zerosixteen.stackconnect.core.resources.staged_rollout
import one.zerosixteen.stackconnect.core.resources.starts_serving_to_new_users_again
import one.zerosixteen.stackconnect.core.resources.the_name_release_notes_and_update
import one.zerosixteen.stackconnect.core.resources.update_staged_rollout
import one.zerosixteen.stackconnect.core.resources.version_code_is_higher_than_live
import one.zerosixteen.stackconnect.core.resources.will_serve_to_every_user
import one.zerosixteen.stackconnect.core.resources.will_serve_to_of_users
import one.zerosixteen.stackconnect.feature.googleplay.common.percentText
import one.zerosixteen.stackconnect.feature.googleplay.common.releaseTitle
import one.zerosixteen.stackconnect.feature.googleplay.common.versionCodes

/** One line of what is about to be sent. A warning never stops it. */
@Immutable
internal data class ReviewItem(val title: UiText, val value: UiText, val detail: UiText? = null, val isWarning: Boolean = false)

/** What the lines are made of. @param release the one that changes, or the one a promotion copies. */
internal class ReviewSubject(
    val track: String,
    val release: GooglePlayReleaseModel?,
    val tracks: List<GooglePlayTrackModel>,
    /** The languages of the store page: release notes are expected in each. */
    val languages: List<String>,
)

internal fun reviewItems(change: GooglePlayReleaseChange, subject: ReviewSubject): List<ReviewItem> {
    val release = subject.release
    val name: String?
    val notes: List<GooglePlayLocalizedTextModel>
    val rollout: ReviewItem?
    when (change) {
        is GooglePlayReleaseChange.Create -> {
            name = change.release.name
            notes = change.release.releaseNotes
            rollout = rolloutItem(change.release.status, subject.track)
        }

        is GooglePlayReleaseChange.Promote -> {
            name = change.name ?: release?.name
            notes = change.releaseNotes ?: release?.releaseNotes.orEmpty()
            rollout = rolloutItem(change.status, subject.track)
        }

        is GooglePlayReleaseChange.UpdateMetadata -> {
            name = change.update.name ?: release?.name
            notes = change.update.releaseNotes ?: release?.releaseNotes.orEmpty()
            rollout = null
        }

        is GooglePlayReleaseChange.SetRollout -> {
            name = release?.name
            notes = release?.releaseNotes.orEmpty()
            rollout = rolloutItem(GooglePlayNewReleaseStatus.InProgress(change.userFraction), subject.track)
        }

        else -> {
            name = release?.name
            notes = release?.releaseNotes.orEmpty()
            rollout = rolloutItem(GooglePlayNewReleaseStatus.Completed, subject.track)
        }
    }
    return listOfNotNull(
        bundleItem(change.versionCodes),
        nameItem(name, change.versionCodes),
        notesItem(notes, subject.languages),
        rollout,
        versionItem(change, subject).takeIf { change.addsRelease },
    )
}

private fun bundleItem(codes: List<String>) = ReviewItem(
    UiText.of(Res.string.app_bundle_selected),
    if (codes.isEmpty()) UiText.of(Res.string.none) else UiText.Plain(codes.joinToString(", ")),
    isWarning = codes.isEmpty(),
)

private fun nameItem(name: String?, codes: List<String>): ReviewItem {
    val short = name?.ifBlank { null }?.let { googlePlayShortName(it, codes) }
    return ReviewItem(
        UiText.of(Res.string.release_name),
        short?.let(UiText::Plain) ?: UiText.of(Res.string.not_set),
        isWarning = short == null,
    )
}

private fun notesItem(notes: List<GooglePlayLocalizedTextModel>, languages: List<String>): ReviewItem {
    val written = notes.filter { it.text.isNotBlank() }.map { it.language }
    val expected = languages.ifEmpty { notes.map { it.language } }
    val missing = expected.filter { it !in written }
    val isTooLong = notes.any { it.text.length > MAX_NOTES }
    return ReviewItem(
        UiText.of(Res.string.release_notes),
        if (written.isEmpty()) {
            UiText.of(Res.string.none)
        } else {
            UiText.Plain("${written.size} / ${(expected + written).distinct().size}")
        },
        detail = when {
            isTooLong -> UiText.of(Res.string.longer_than_characters_in_some_languages, MAX_NOTES)
            missing.isNotEmpty() -> UiText.of(Res.string.missing_in, missing.joinToString(", ", transform = ::languageName))
            else -> null
        },
        isWarning = isTooLong || missing.isNotEmpty() || expected.isEmpty(),
    )
}

private fun rolloutItem(status: GooglePlayNewReleaseStatus, track: String) = ReviewItem(
    UiText.of(if (GooglePlayTrackKind.of(track).supportsStagedRollout) Res.string.staged_rollout else Res.string.rollout_b143),
    status.text(),
)

private fun versionItem(change: GooglePlayReleaseChange, subject: ReviewSubject): ReviewItem {
    val live = highestLive(subject.tracks.firstOrNull { it.track == subject.track }, except = change.versionCodes)
    val new = change.versionCodes.mapNotNull(String::toLongOrNull).maxOrNull() ?: 0
    return ReviewItem(
        UiText.of(Res.string.version_code_is_higher_than_live),
        when {
            live == null -> UiText.of(Res.string.nothing_live)
            new > live -> UiText.Plain("$new > $live")
            else -> UiText.Plain("$new ≤ $live")
        },
        isWarning = live != null && new <= live,
    )
}

/** What a change does, in a sentence. */
internal fun changeSummary(change: GooglePlayReleaseChange, subject: ReviewSubject): UiText {
    val track = GooglePlayTrackKind.of(subject.track).title
    val name = when (change) {
        is GooglePlayReleaseChange.Create -> googlePlayShortName(change.release.name, change.versionCodes)?.let(UiText::Plain)
            ?: untitledRelease

        else -> subject.release?.releaseTitle ?: UiText.Plain(change.versionCodes.joinToString(", "))
    }
    return when (change) {
        is GooglePlayReleaseChange.SetRollout -> {
            UiText.of(Res.string.will_serve_to_of_users, track, name, percentText(change.userFraction))
        }

        is GooglePlayReleaseChange.Halt -> {
            UiText.of(Res.string.new_users_on_stop_getting_users_who, track, name)
        }

        is GooglePlayReleaseChange.Resume -> {
            UiText.of(Res.string.starts_serving_to_new_users_again, track, name)
        }

        is GooglePlayReleaseChange.Complete -> {
            UiText.of(Res.string.will_serve_to_every_user, track, name)
        }

        is GooglePlayReleaseChange.UpdateMetadata -> {
            UiText.of(Res.string.the_name_release_notes_and_update, name, track)
        }

        is GooglePlayReleaseChange.Create -> {
            UiText.of(Res.string.is_added_to, name, track, change.release.status.how())
        }

        is GooglePlayReleaseChange.Promote -> {
            UiText.of(Res.string.is_copied_from_to, name, GooglePlayTrackKind.of(change.fromTrack).title, track, change.status.how())
        }
    }
}

private fun GooglePlayNewReleaseStatus.how(): UiText = when (this) {
    is GooglePlayNewReleaseStatus.InProgress -> UiText.of(Res.string.of_users, percentText(userFraction))
    GooglePlayNewReleaseStatus.Completed -> UiText.of(Res.string.all_users_60b8)
    GooglePlayNewReleaseStatus.Draft -> UiText.of(Res.string.draft)
}

/** The question over a change that is asked in a dialog. */
internal val GooglePlayReleaseChange.question: UiText
    get() = when (this) {
        is GooglePlayReleaseChange.SetRollout -> UiText.of(Res.string.update_staged_rollout)
        is GooglePlayReleaseChange.Halt -> UiText.of(Res.string.halt_rollout_5f5e)
        is GooglePlayReleaseChange.Resume -> UiText.of(Res.string.resume_rollout_a9f4)
        is GooglePlayReleaseChange.Complete -> UiText.of(Res.string.release_to_all_users_db08)
        is GooglePlayReleaseChange.UpdateMetadata -> UiText.of(Res.string.save_release_details)
        is GooglePlayReleaseChange.Create -> UiText.of(Res.string.create_release)
        is GooglePlayReleaseChange.Promote -> UiText.of(Res.string.promote_release_cd5c)
    }

/** What the snackbar says once it is made. */
internal val GooglePlayReleaseChange.doneText: UiText
    get() = when (this) {
        is GooglePlayReleaseChange.SetRollout -> UiText.of(Res.string.rollout_set_to, percentText(userFraction))
        is GooglePlayReleaseChange.Halt -> UiText.of(Res.string.rollout_halted_caa6)
        is GooglePlayReleaseChange.Resume -> UiText.of(Res.string.rollout_resumed_c314)
        is GooglePlayReleaseChange.Complete -> UiText.of(Res.string.released_to_all_users)
        is GooglePlayReleaseChange.UpdateMetadata -> UiText.of(Res.string.release_details_saved)
        is GooglePlayReleaseChange.Create -> UiText.of(Res.string.release_created)
        is GooglePlayReleaseChange.Promote -> UiText.of(Res.string.release_promoted)
    }

/** The kind of change and of track: never the name of either. */
internal fun changeAnalytics(change: GooglePlayReleaseChange, track: String, sendForReview: Boolean): Map<String, AnalyticsValue> {
    val kind = when (change) {
        is GooglePlayReleaseChange.SetRollout -> AnalyticsReleaseWriteKind.SET_ROLLOUT
        is GooglePlayReleaseChange.Halt -> AnalyticsReleaseWriteKind.HALT
        is GooglePlayReleaseChange.Resume -> AnalyticsReleaseWriteKind.RESUME
        is GooglePlayReleaseChange.Complete -> AnalyticsReleaseWriteKind.COMPLETE
        is GooglePlayReleaseChange.UpdateMetadata -> AnalyticsReleaseWriteKind.UPDATE_METADATA
        is GooglePlayReleaseChange.Create -> AnalyticsReleaseWriteKind.CREATE
        is GooglePlayReleaseChange.Promote -> AnalyticsReleaseWriteKind.PROMOTE
    }
    val trackKind = when (GooglePlayTrackKind.of(track)) {
        GooglePlayTrackKind.Production -> AnalyticsTrackKind.PRODUCTION
        GooglePlayTrackKind.OpenTesting -> AnalyticsTrackKind.OPEN_TESTING
        GooglePlayTrackKind.ClosedTesting -> AnalyticsTrackKind.CLOSED_TESTING
        GooglePlayTrackKind.InternalTesting -> AnalyticsTrackKind.INTERNAL_TESTING
        is GooglePlayTrackKind.Custom -> AnalyticsTrackKind.CUSTOM
    }
    return mapOf(
        AnalyticsParameterKey.KIND to kind.value.analytics,
        AnalyticsParameterKey.TRACK to trackKind.value.analytics,
        AnalyticsParameterKey.SEND_FOR_REVIEW to sendForReview.analytics,
    )
}
