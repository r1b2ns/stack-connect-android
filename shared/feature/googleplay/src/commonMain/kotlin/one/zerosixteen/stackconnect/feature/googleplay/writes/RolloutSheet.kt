package one.zerosixteen.stackconnect.feature.googleplay.writes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import one.zerosixteen.stackconnect.core.appstoreui.ChoiceError
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChipFlow
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSlider
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.GooglePlayLocalizedTextModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseAction
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackKind
import one.zerosixteen.stackconnect.core.model.rolloutFraction
import one.zerosixteen.stackconnect.core.model.supportsStagedRollout
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_play_other_percentage
import one.zerosixteen.stackconnect.core.resources.android_play_rollout_hint
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.currently_live_for
import one.zerosixteen.stackconnect.core.resources.drag_to_change_or_pick_a_step
import one.zerosixteen.stackconnect.core.resources.halting_stops_new_users_from_getting
import one.zerosixteen.stackconnect.core.resources.of_users
import one.zerosixteen.stackconnect.core.resources.release_method
import one.zerosixteen.stackconnect.core.resources.release_to_a_percentage_of_users
import one.zerosixteen.stackconnect.core.resources.release_to_all_users_immediately
import one.zerosixteen.stackconnect.core.resources.rollout_status
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.saving_opens_a_play_edit_updates_the
import one.zerosixteen.stackconnect.core.resources.saving_opens_a_play_edit_updates_the_cd3e
import one.zerosixteen.stackconnect.core.resources.staged_rollout
import one.zerosixteen.stackconnect.core.resources.staged_rollout_is_available_for
import one.zerosixteen.stackconnect.core.resources.status
import one.zerosixteen.stackconnect.core.resources.users_receiving_update
import one.zerosixteen.stackconnect.feature.googleplay.common.InlineFailure
import one.zerosixteen.stackconnect.feature.googleplay.common.icon
import one.zerosixteen.stackconnect.feature.googleplay.common.percentText
import one.zerosixteen.stackconnect.feature.googleplay.common.releaseTitle
import one.zerosixteen.stackconnect.feature.googleplay.common.versionCodes
import org.jetbrains.compose.resources.stringResource

internal class RolloutActions(
    val onChange: (RolloutForm) -> Unit = {},
    val onSave: () -> Unit = {},
    val onHalt: () -> Unit = {},
    val onResume: () -> Unit = {},
)

/** Who gets a release, before the checklist. */
@Composable
internal fun RolloutSheet(state: ReleaseWriteState, actions: RolloutActions, onClose: () -> Unit) =
    StackBottomSheet(onClose, title = stringResource(Res.string.staged_rollout), opensFully = true) {
        CompositionLocalProvider(LocalGroupMargin provides Spacing.l) {
            Column(Modifier.fillMaxWidth().padding(bottom = Spacing.xl)) {
                state.release?.let { ReleaseCaption(state.track, it) }
                state.failure?.let { InlineFailure(it, Modifier.padding(Spacing.l)) }
                RolloutMethod(state.track, state.rollout, actions.onChange)
                if (!state.rollout.toEveryone) {
                    RolloutPercentage(state.rollout, actions.onChange, Modifier.padding(horizontal = Spacing.l))
                    StackSectionFooter(stringResource(Res.string.android_play_rollout_hint))
                }
                state.release?.let { RolloutStatus(it, actions) }
                val warning = if (state.isGoogleLogin) {
                    Res.string.saving_opens_a_play_edit_updates_the
                } else {
                    Res.string.saving_opens_a_play_edit_updates_the_cd3e
                }
                StackSectionFooter(stringResource(warning))
                if (state.isUnchanged) {
                    Box(Modifier.padding(horizontal = Spacing.l)) { ChoiceError(UiText.of(Res.string.android_play_other_percentage)) }
                }
                StackButton(
                    stringResource(Res.string.save),
                    actions.onSave,
                    Modifier.fillMaxWidth().padding(horizontal = Spacing.l).padding(top = Spacing.l),
                    size = ButtonSize.MEDIUM,
                )
            }
        }
    }

/** "Production · 4.2.0": the sheet covers the row it was opened from. */
@Composable
internal fun ReleaseCaption(track: String, release: GooglePlayReleaseModel, modifier: Modifier = Modifier) = Text(
    "${GooglePlayTrackKind.of(track).title.asString()} · ${release.releaseTitle.asString()}",
    modifier.padding(horizontal = Spacing.l),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    style = MaterialTheme.typography.bodyMedium,
)

@Composable
private fun RolloutMethod(track: String, form: RolloutForm, onChange: (RolloutForm) -> Unit) {
    StackSectionHeader(stringResource(Res.string.release_method))
    val canStage = GooglePlayTrackKind.of(track).supportsStagedRollout
    val count = if (canStage) 2 else 1
    Column(Modifier.selectableGroup()) {
        StackRadioRow(
            stringResource(Res.string.release_to_all_users_immediately),
            form.toEveryone || !canStage,
            { onChange(form.copy(toEveryone = true)) },
            position = RowPosition(0, count),
        )
        if (canStage) {
            StackRadioRow(
                stringResource(Res.string.release_to_a_percentage_of_users),
                !form.toEveryone,
                { onChange(form.copy(toEveryone = false)) },
                position = RowPosition(1, count),
            )
        }
    }
    if (!canStage) StackSectionFooter(stringResource(Res.string.staged_rollout_is_available_for))
}

/** The slider for any whole percentage, and the usual steps. */
@Composable
internal fun RolloutPercentage(form: RolloutForm, onChange: (RolloutForm) -> Unit, modifier: Modifier = Modifier) =
    Column(modifier.padding(top = Spacing.l)) {
        StackSlider(
            stringResource(Res.string.users_receiving_update),
            form.percent,
            { onChange(form.copy(percent = it)) },
            range = rolloutSteps.first()..rolloutSteps.last(),
            valueText = percentText(form.percent / 100.0),
        )
        Text(
            stringResource(Res.string.drag_to_change_or_pick_a_step),
            Modifier.padding(bottom = Spacing.s),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        StackFilterChipFlow(
            rolloutSteps,
            isSelected = { it == form.percent },
            text = { percentText(it / 100.0) },
            onClick = { onChange(form.copy(percent = it)) },
        )
    }

@Composable
private fun RolloutStatus(release: GooglePlayReleaseModel, actions: RolloutActions) {
    val isHalted = release.status == GooglePlayReleaseStatus.HALTED
    val fraction = release.rolloutFraction
    if (fraction == null) return
    StackSectionHeader(stringResource(Res.string.rollout_status))
    StackRow(
        position = RowPosition(0, 2),
        trailing = {
            StackStatusLabel(
                release.status.label.text
                    .asString(),
                release.status.label.tone,
            )
        },
    ) { Text(stringResource(Res.string.status)) }
    StackListRow(
        stringResource(Res.string.currently_live_for),
        value = stringResource(Res.string.of_users, percentText(fraction)),
        position = RowPosition(1, 2),
    )
    val action = if (isHalted) GooglePlayReleaseAction.RESUME else GooglePlayReleaseAction.HALT
    StackButton(
        action.title.asString(),
        if (isHalted) actions.onResume else actions.onHalt,
        Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
        emphasis = ButtonEmphasis.OUTLINED,
        icon = action.icon,
    )
    StackSectionFooter(stringResource(Res.string.halting_stops_new_users_from_getting))
}

internal val previewRollout = GooglePlayReleaseModel(
    name = "4.2.0 (4210)",
    versionCodes = listOf("4210"),
    status = GooglePlayReleaseStatus.IN_PROGRESS,
    userFraction = 0.2,
    releaseNotes = listOf(GooglePlayLocalizedTextModel("en-US", "Plan a hike with friends.")),
)

@StackScreenPreview
@Composable
private fun RolloutSheetPreview() = PreviewTheme {
    RolloutSheet(
        ReleaseWriteState(
            isReady = true,
            track = "production",
            release = previewRollout,
            rollout = RolloutForm(percent = 50),
            isUnchanged = true,
        ),
        RolloutActions(),
        {},
    )
}
