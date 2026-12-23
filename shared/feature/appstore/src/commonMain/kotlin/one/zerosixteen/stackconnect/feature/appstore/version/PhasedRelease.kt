package one.zerosixteen.stackconnect.feature.appstore.version

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import one.zerosixteen.stackconnect.core.appstoreui.StatusLabelView
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgressBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseSchedule
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.day_of_7
import one.zerosixteen.stackconnect.core.resources.manage
import one.zerosixteen.stackconnect.core.resources.of_users_on_automatic_updates
import one.zerosixteen.stackconnect.core.resources.pause_phased_release
import one.zerosixteen.stackconnect.core.resources.phased_release
import one.zerosixteen.stackconnect.core.resources.phased_release_status
import one.zerosixteen.stackconnect.core.resources.release_update_over_7_day_period_using
import one.zerosixteen.stackconnect.core.resources.release_update_to_all_users_immediately
import one.zerosixteen.stackconnect.core.resources.resume_phased_release
import one.zerosixteen.stackconnect.core.resources.started
import org.jetbrains.compose.resources.stringResource

/** How far an update is, first thing in a version that is going out. */
@Composable
internal fun PhasedReleaseCard(phased: PhasedReleaseModel, onManage: () -> Unit) = StackCard(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
    title = stringResource(Res.string.phased_release),
    accessory = { phased.state?.label?.let { StatusLabelView(it) } },
) {
    val day = phased.shownDay
    if (day != null) {
        Text(stringResource(Res.string.day_of_7, day), style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(Res.string.of_users_on_automatic_updates, PhasedReleaseSchedule.percentage(day)),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    Timeline(PhasedReleaseSchedule.steps(phased))
    phased.startDate?.let {
        Text(
            stringResource(Res.string.started, it.asDate()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    StackButton(stringResource(Res.string.manage), onManage, Modifier.align(Alignment.End), ButtonEmphasis.TEXT)
}

/** A complete release has reached everybody: its last day counts no more. */
private val PhasedReleaseModel.shownDay: Int?
    get() = currentDayNumber?.takeIf { state != PhasedReleaseStatus.COMPLETE }?.coerceIn(1, PhasedReleaseSchedule.percentages.size)

/** The share of each day. The words above say the same, so TalkBack skips it and large text shows only the bars. */
@Composable
private fun Timeline(steps: List<PhasedReleaseSchedule.Step>) = Row(
    Modifier.fillMaxWidth().padding(vertical = Spacing.s).clearAndSetSemantics { },
    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    val scheme = MaterialTheme.colorScheme
    val hasRoom = LocalDensity.current.fontScale <= LARGE_TEXT
    steps.forEach { step ->
        val isCurrent = step.progress == PhasedReleaseSchedule.Progress.CURRENT
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(if (isCurrent) Spacing.s else Spacing.xs)
                    .background(
                        if (step.progress == PhasedReleaseSchedule.Progress.UPCOMING) scheme.surfaceVariant else scheme.primary,
                        CircleShape,
                    ),
            )
            if (hasRoom) {
                Text(
                    "${step.percentage}%",
                    Modifier.padding(top = Spacing.xs),
                    color = if (isCurrent) scheme.onSurface else scheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold.takeIf { isCurrent },
                    maxLines = 1,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

/** Every option acts at once. */
@Composable
internal fun PhasedReleaseSheet(
    state: VersionDetailState,
    isWriting: Boolean,
    onUse: (Boolean) -> Unit,
    onPause: (Boolean) -> Unit,
    onClose: () -> Unit,
) = StackBottomSheet(onClose, title = stringResource(Res.string.phased_release), opensFully = true) {
    val phased = state.phased
    Column(Modifier.selectableGroup()) {
        StackRadioRow(
            stringResource(Res.string.release_update_to_all_users_immediately),
            isSelected = phased == null,
            onSelect = { onUse(false) },
            enabled = !isWriting && (phased == null || state.canRemovePhasedRelease),
        )
        StackRadioRow(
            stringResource(Res.string.release_update_over_7_day_period_using),
            isSelected = phased != null,
            onSelect = { onUse(true) },
            enabled = !isWriting,
        )
    }
    if (isWriting) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.s))
    if (phased != null) {
        Column(Modifier.padding(horizontal = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Text(
                stringResource(Res.string.phased_release_status),
                Modifier.padding(top = Spacing.l).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            phased.state?.label?.let { StatusLabelView(it) }
            phased.shownDay?.let { day ->
                val share = PhasedReleaseSchedule.percentage(day)
                Text(stringResource(Res.string.day_of_7, day))
                Text(stringResource(Res.string.of_users_on_automatic_updates, share))
                StackProgressBar(share / PERCENT)
            }
            when {
                state.version?.appStoreState != AppStoreState.READY_FOR_SALE -> Unit

                phased.state == PhasedReleaseStatus.ACTIVE -> StackButton(
                    stringResource(Res.string.pause_phased_release),
                    { onPause(true) },
                    emphasis = ButtonEmphasis.OUTLINED,
                    icon = StackIcons.PauseCircle,
                    enabled = !isWriting,
                )

                phased.state == PhasedReleaseStatus.PAUSED -> StackButton(
                    stringResource(Res.string.resume_phased_release),
                    { onPause(false) },
                    emphasis = ButtonEmphasis.OUTLINED,
                    icon = StackIcons.PlayCircle,
                    enabled = !isWriting,
                )
            }
        }
    }
}

private const val LARGE_TEXT = 1.5f
private const val PERCENT = 100f

@StackScreenPreview
@Composable
private fun PhasedReleaseSheetPreview() = PreviewTheme {
    val phased = PhasedReleaseModel("p", PhasedReleaseStatus.PAUSED, currentDayNumber = 4)
    PhasedReleaseSheet(previewVersionDetail(AppStoreState.READY_FOR_SALE, phased), isWriting = false, {}, {}, {})
}
