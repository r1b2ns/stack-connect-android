package one.zerosixteen.stackconnect.feature.firebase.config

import androidx.compose.runtime.Composable
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackErrorShown
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_firebase_uncertain
import one.zerosixteen.stackconnect.core.resources.android_rc_changed_message
import one.zerosixteen.stackconnect.core.resources.android_rc_changed_title
import one.zerosixteen.stackconnect.core.resources.android_rc_load_latest
import one.zerosixteen.stackconnect.core.resources.android_rc_unknown_message
import one.zerosixteen.stackconnect.core.resources.android_rc_unverified_message
import one.zerosixteen.stackconnect.core.resources.android_rc_unverified_title
import one.zerosixteen.stackconnect.core.resources.discard
import one.zerosixteen.stackconnect.core.resources.discard_changes
import one.zerosixteen.stackconnect.core.resources.keep_editing
import one.zerosixteen.stackconnect.core.resources.not_now
import one.zerosixteen.stackconnect.core.resources.what_wasnt_published_will_be_lost_this
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Why a publish did not end well, when reading the latest version is the way out. The draft is kept in every case. */
enum class PublishIssue { CHANGED, UNKNOWN, UNVERIFIED }

@Composable
internal fun PublishIssueDialog(issue: PublishIssue, onLoadLatest: () -> Unit, onDismiss: () -> Unit) {
    val (title, text) = when (issue) {
        PublishIssue.CHANGED -> Res.string.android_rc_changed_title to Res.string.android_rc_changed_message
        PublishIssue.UNKNOWN -> Res.string.android_firebase_uncertain to Res.string.android_rc_unknown_message
        PublishIssue.UNVERIFIED -> Res.string.android_rc_unverified_title to Res.string.android_rc_unverified_message
    }
    val category = if (issue == PublishIssue.CHANGED) AnalyticsErrorCategory.SERVER else AnalyticsErrorCategory.UNKNOWN
    TrackErrorShown(stringResource(title), AnalyticsErrorPresentation.INLINE, category)
    StackConfirmDialog(
        stringResource(title),
        stringResource(text),
        stringResource(Res.string.android_rc_load_latest),
        onLoadLatest,
        onDismiss,
        dismissText = stringResource(Res.string.not_now),
    )
}

/** Leaving or reloading with changes that were not published. */
@Composable
internal fun DiscardDraftDialog(count: Int, onDiscard: () -> Unit, onKeep: () -> Unit) = StackConfirmDialog(
    pluralStringResource(Res.plurals.discard_changes, count, count),
    stringResource(Res.string.what_wasnt_published_will_be_lost_this),
    stringResource(Res.string.discard),
    onDiscard,
    onKeep,
    isDestructive = true,
    dismissText = stringResource(Res.string.keep_editing),
)
