package one.zerosixteen.stackconnect.feature.googleplay.writes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.appstoreui.rememberReport
import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackErrorShown
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.CheckMark
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackChecklistRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackDropdownField
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChange
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackKind
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_play_unknown_result
import one.zerosixteen.stackconnect.core.resources.another_change_to_this_app_is_in_review
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.cancel_review_and_resubmit
import one.zerosixteen.stackconnect.core.resources.close
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.google_play_review
import one.zerosixteen.stackconnect.core.resources.google_validates_the_edit_before
import one.zerosixteen.stackconnect.core.resources.google_validates_the_edit_before_c770
import one.zerosixteen.stackconnect.core.resources.if_a_review_is_in_progress
import one.zerosixteen.stackconnect.core.resources.needs_attention
import one.zerosixteen.stackconnect.core.resources.off_keeps_them_in_play_console_until_you
import one.zerosixteen.stackconnect.core.resources.production
import one.zerosixteen.stackconnect.core.resources.publish
import one.zerosixteen.stackconnect.core.resources.release_8772
import one.zerosixteen.stackconnect.core.resources.review_checklist
import one.zerosixteen.stackconnect.core.resources.review_the_changes_below_before_sending
import one.zerosixteen.stackconnect.core.resources.send_changes_for_review
import one.zerosixteen.stackconnect.core.resources.share_error
import one.zerosixteen.stackconnect.core.resources.stop_and_report
import one.zerosixteen.stackconnect.core.resources.validation_failed
import one.zerosixteen.stackconnect.core.resources.will_serve_to_of_users
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayFailure
import one.zerosixteen.stackconnect.feature.googleplay.common.words
import org.jetbrains.compose.resources.stringResource

/** What is about to be sent. It is the confirmation of every change that publishes something. */
@Composable
internal fun ReviewChecklist(
    state: ReleaseWriteState,
    isNested: Boolean,
    onOptions: (SendOptions) -> Unit,
    onPublish: () -> Unit,
    onTap: (AnalyticsButton) -> Unit,
    onClose: () -> Unit,
) {
    val isUncertain = state.failure?.isUncertain == true
    StackFormDialog(
        stringResource(Res.string.review_checklist),
        onClose,
        confirmText = null,
        onConfirm = {},
        hasChanges = false,
        isNested = isNested && !isUncertain,
        bottomBar = {
            StackActionBar {
                // After an answer that got lost, sending it again could make it twice.
                StackButton(
                    stringResource(if (isUncertain) Res.string.close else Res.string.publish),
                    if (isUncertain) onClose else onPublish,
                    Modifier.weight(1f),
                    size = ButtonSize.MEDIUM,
                )
            }
        },
    ) { padding ->
        val scroll = rememberScrollState()
        LaunchedEffect(state.failure) { if (state.failure != null) scroll.animateScrollTo(0) }
        CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
            StackFormColumn(padding, scroll = scroll) {
                state.failure?.let { WriteFailure(it, onTap) }
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    state.summary?.let { Text(it.asString(), style = MaterialTheme.typography.titleMedium) }
                    Text(
                        stringResource(Res.string.review_the_changes_below_before_sending),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Items(state)
                if (!isUncertain) SendOptionFields(state, onOptions)
            }
        }
    }
}

@Composable
private fun Items(state: ReleaseWriteState) = Column {
    StackSectionHeader(stringResource(Res.string.release_8772, GooglePlayTrackKind.of(state.track).title.asString()))
    state.items.forEachIndexed { index, item ->
        StackChecklistRow(
            item.title.asString(),
            if (item.isWarning) CheckMark.ATTENTION else CheckMark.DONE,
            stringResource(if (item.isWarning) Res.string.needs_attention else Res.string.done),
            detail = item.detail?.asString(),
            value = item.value.asString(),
            position = RowPosition(index, state.items.size),
        )
    }
}

@Composable
private fun SendOptionFields(state: ReleaseWriteState, onOptions: (SendOptions) -> Unit) = Column {
    val options = state.options
    StackSectionHeader(stringResource(Res.string.google_play_review))
    StackToggleRow(
        stringResource(Res.string.send_changes_for_review),
        options.sendForReview,
        { onOptions(options.copy(sendForReview = it)) },
        subtitle = stringResource(Res.string.off_keeps_them_in_play_console_until_you),
        position = RowPosition(0, 1),
    )
    val stop = stringResource(Res.string.stop_and_report)
    val cancel = stringResource(Res.string.cancel_review_and_resubmit)
    StackDropdownField(
        stringResource(Res.string.if_a_review_is_in_progress),
        listOf(false, true),
        options.cancelsReview,
        { if (it) cancel else stop },
        { onOptions(options.copy(cancelsReview = it)) },
        Modifier.padding(top = Spacing.l),
    )
    StackSectionFooter(
        stringResource(
            if (state.isGoogleLogin) Res.string.google_validates_the_edit_before else Res.string.google_validates_the_edit_before_c770,
        ),
    )
}

@Composable
private fun WriteFailure(failure: PlayFailure, onTap: (AnalyticsButton) -> Unit) {
    val message = failure.words()
    TrackErrorShown(message, AnalyticsErrorPresentation.INLINE, failure.category)
    val share = rememberReport(message, failure.report)
    StackMessageCard(
        message,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        title = stringResource(if (failure.isUncertain) Res.string.android_play_unknown_result else Res.string.validation_failed),
        tone = if (failure.isUncertain) StatusTone.WARNING else StatusTone.ERROR,
        actions = share?.let {
            {
                StackButton(
                    stringResource(Res.string.share_error),
                    {
                        onTap(AnalyticsButton.SHARE_ERROR)
                        it()
                    },
                    emphasis = ButtonEmphasis.TEXT,
                )
            }
        },
    )
}

private val previewChecklist = ReleaseWriteState(
    isReady = true,
    step = WriteStep.CHECKLIST,
    track = "production",
    summary = UiText.of(Res.string.will_serve_to_of_users, UiText.of(Res.string.production), "4.2.0", "50%"),
    items = reviewItems(
        GooglePlayReleaseChange.SetRollout(listOf("4210"), 0.5),
        ReviewSubject("production", previewRollout, emptyList(), listOf("en-US", "de-DE")),
    ),
)

@StackScreenPreview
@Composable
private fun ReviewChecklistPreview() = PreviewTheme { ReviewChecklist(previewChecklist, true, {}, {}, {}, {}) }

@StackScreenPreview
@Composable
private fun RefusedChecklistPreview() = PreviewTheme {
    val failure = PlayFailure(UiText.of(Res.string.another_change_to_this_app_is_in_review), report = listOf(UiText.Plain("HTTP 400")))
    ReviewChecklist(previewChecklist.copy(failure = failure), true, {}, {}, {}, {})
}

@StackScreenPreview
@Composable
private fun UnknownResultPreview() = PreviewTheme {
    val failure = PlayFailure(UiText.of(Res.string.android_play_unknown_result), isUncertain = true)
    ReviewChecklist(previewChecklist.copy(failure = failure), true, {}, {}, {}, {})
}
