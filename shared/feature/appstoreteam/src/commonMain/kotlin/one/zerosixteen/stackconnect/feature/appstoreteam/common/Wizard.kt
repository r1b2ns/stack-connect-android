package one.zerosixteen.stackconnect.feature.appstoreteam.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.state.ToggleableState
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_step_of
import one.zerosixteen.stackconnect.core.resources.select_all
import one.zerosixteen.stackconnect.core.resources.selected_f384
import org.jetbrains.compose.resources.stringResource

/** The way of a flow in steps. Back goes to the step before, and out of the first one. */
@Composable
internal fun WizardScaffold(
    title: String,
    snackbar: StackSnackbarState,
    /** The step on screen, from 1, out of how many, and its name. `null` when it is over. */
    step: WizardStep?,
    onBack: () -> Unit,
    onClose: () -> Unit,
    bottomBar: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            title,
            onBack = if (step == null || step.current == 1) onClose else onBack,
            isClose = step == null || step.current == 1,
            scrollBehavior = it,
        )
    },
    snackbar = snackbar,
    bottomBar = bottomBar,
) { padding ->
    StackBackHandler { if (step == null || step.current == 1) onClose() else onBack() }
    Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        if (step != null) {
            val label = stringResource(Res.string.android_step_of, step.current, step.total, step.name)
            Column(Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s), Arrangement.spacedBy(Spacing.xs)) {
                StackStepProgress(step.current, step.total, label)
                // The bar says it already.
                Text(
                    label,
                    Modifier.clearAndSetSemantics {},
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        content(PaddingValues(bottom = padding.calculateBottomPadding()))
    }
}

internal class WizardStep(val current: Int, val total: Int, val name: String)

/** All of a list, some of it or nothing. The whole row changes it. */
@Composable
internal fun SelectAllRow(selected: Int, total: Int, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val state = when (selected) {
        0 -> ToggleableState.Off
        total -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
    StackRow(
        modifier.triStateToggleable(state, enabled = total > 0, role = Role.Checkbox) { onChange(state != ToggleableState.On) },
        position = RowPosition(0, 1),
        leading = { TriStateCheckbox(state, onClick = null) },
        supporting = { Text(stringResource(Res.string.selected_f384, selected)) },
    ) { Text(stringResource(Res.string.select_all)) }
}
