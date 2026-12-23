package one.zerosixteen.stackconnect.feature.appstore.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlatformIcon
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.add
import one.zerosixteen.stackconnect.core.resources.android_pick_a_platform
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.create_platform
import one.zerosixteen.stackconnect.core.resources.platforms
import one.zerosixteen.stackconnect.core.resources.required
import one.zerosixteen.stackconnect.core.resources.something_went_wrong_try_again
import one.zerosixteen.stackconnect.core.resources.version
import one.zerosixteen.stackconnect.feature.appstore.common.ScreenScope
import one.zerosixteen.stackconnect.feature.appstore.common.glyph
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun NewVersion(accountId: String, appId: String, onClose: () -> Unit) = ScreenScope {
    val viewModel = koinViewModel<NewVersionViewModel> { parametersOf(accountId, appId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onClose() }
    TrackedScreen(viewModel.screen) {
        NewVersionForm(state, viewModel.version, isWriting, viewModel.hasChanges, viewModel::toggle, viewModel::create) {
            viewModel.tap(AnalyticsButton.CANCEL)
            onClose()
        }
    }
}

@Composable
internal fun NewVersionForm(
    state: NewVersionState,
    version: TextFieldState,
    isCreating: Boolean,
    hasChanges: Boolean,
    onToggle: (AppPlatform, Boolean) -> Unit,
    onCreate: () -> Unit,
    onClose: () -> Unit,
) = StackFormDialog(
    stringResource(Res.string.create_platform),
    onClose,
    stringResource(Res.string.add),
    onCreate,
    hasChanges,
    isSaving = isCreating,
) { padding ->
    StackFormColumn(padding) {
        state.error?.let { StackInlineError(it.asString()) }
        Column {
            StackSectionHeader(stringResource(Res.string.platforms))
            platforms.forEachIndexed { index, platform ->
                StackToggleRow(
                    Platforms.name(platform.raw).asString(),
                    platform in state.platforms,
                    { onToggle(platform, it) },
                    leading = { StackPlatformIcon(platform.glyph, isDecorative = true, size = Sizes.icon) },
                    enabled = !isCreating,
                    position = RowPosition(index, platforms.size),
                )
            }
            if (state.isPlatformMissing) {
                Text(
                    stringResource(Res.string.android_pick_a_platform),
                    Modifier.padding(top = Spacing.s).semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        StackTextField(
            version,
            stringResource(Res.string.version),
            errorText = stringResource(Res.string.required).takeIf { state.isVersionMissing && version.text.isBlank() },
            enabled = !isCreating,
            keyboardOptions = KeyboardOptions(
                KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done,
            ),
        )
    }
}

private val platforms = listOf(AppPlatform.IOS, AppPlatform.MAC_OS, AppPlatform.TV_OS, AppPlatform.VISION_OS)

@StackScreenPreview
@Composable
private fun NewVersionPreview() = PreviewTheme {
    NewVersionForm(NewVersionState(setOf(AppPlatform.IOS)), TextFieldState("4.3.0"), false, false, { _, _ -> }, {}, {})
}

@StackScreenPreview
@Composable
private fun NewVersionErrorPreview() = PreviewTheme {
    val state =
        NewVersionState(isVersionMissing = true, isPlatformMissing = true, error = UiText.of(Res.string.something_went_wrong_try_again))
    NewVersionForm(state, TextFieldState(), false, false, { _, _ -> }, {}, {})
}
