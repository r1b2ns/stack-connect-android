package one.zerosixteen.stackconnect.feature.authenticator.add

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackCover
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.security.ProtectedWindow
import one.zerosixteen.stackconnect.feature.authenticator.imports.ImportSource
import one.zerosixteen.stackconnect.feature.authenticator.platform.rememberCameraAccess
import one.zerosixteen.stackconnect.feature.authenticator.platform.rememberExportPicker
import one.zerosixteen.stackconnect.feature.authenticator.platform.rememberPicturePicker
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Everything that adds codes, over the list. Its steps are not destinations: they hold keys, which a route would write
 * into the saved state of the app. When the system ends the app, the flow is gone.
 */
@Composable
internal fun AddCodeFlow(viewModel: AddCodeViewModel, isLocked: Boolean, onImported: (count: Int, source: ImportSource) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pickPicture = rememberPicturePicker(viewModel::onPicturePicked)
    val pickExport = rememberExportPicker(viewModel::onBitwardenFilePicked)
    val step = state.current ?: return
    // Every other step fills a phone with a window of its own. This one stays under them, so the list does not show between two steps.
    if (step !is AddStep.Options && currentWidthClass() == WidthClass.COMPACT) {
        StackCover(viewModel::back) { ProtectedWindow() }
    }
    // Each step starts over: what it holds goes away with it.
    key(state.steps.size, step::class) {
        when (step) {
            AddStep.Options -> {
                TrackedScreen(AnalyticsScreen.AUTHENTICATOR_ADD) {
                    AddOptionsSheet(
                        state.isReading,
                        state.problem?.asString(),
                        onScan = { viewModel.goTo(AddStep.Scanner()) },
                        onEnterKey = { viewModel.goTo(AddStep.Form(FormMode.Typed)) },
                        onChoosePhoto = pickPicture,
                        onImportGoogle = { viewModel.goTo(AddStep.Scanner(isImport = true)) },
                        onImportBitwarden = pickExport,
                        onDismiss = viewModel::close,
                    )
                }
            }

            is AddStep.Scanner -> {
                val screen = if (step.isImport) AnalyticsScreen.AUTHENTICATOR_IMPORT_SCANNER else AnalyticsScreen.AUTHENTICATOR_SCANNER
                StackCover(viewModel::back) {
                    ProtectedWindow()
                    TrackedScreen(screen) { Scanner(state, step, viewModel, isLocked, pickPicture) }
                }
            }

            is AddStep.Form -> {
                TrackedScreen(AnalyticsScreen.AUTHENTICATOR_ENTRY) {
                    CodeForm(step.mode, onClose = viewModel::back, onSaved = viewModel::close, isNested = state.hasPrevious)
                }
            }

            is AddStep.Preview -> {
                TrackedScreen(AnalyticsScreen.AUTHENTICATOR_IMPORT_PREVIEW) {
                    ImportPreview(step, onClose = viewModel::back, isNested = state.hasPrevious) { count ->
                        viewModel.close()
                        onImported(count, step.source)
                    }
                }
            }
        }
    }
}

@Composable
private fun Scanner(
    state: AddCodeState,
    step: AddStep.Scanner,
    viewModel: AddCodeViewModel,
    isLocked: Boolean,
    pickPicture: (() -> Unit)?,
) {
    val haptics = LocalHapticFeedback.current
    ScannerScreen(
        ScannerState(step.isImport, step.parts.count, step.parts.total, state.problem, state.isReading),
        rememberCameraAccess(),
        ScannerActions(
            onBack = viewModel::back,
            onText = {
                val before = viewModel.state.value.steps
                viewModel.onScanned(it)
                if (viewModel.state.value.steps != before) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            },
            onEnterKey = viewModel::enterKeyInstead,
            onChoosePhoto = pickPicture,
            onContinue = viewModel::continueWithScannedCodes,
        ),
        isCameraOn = !isLocked,
    )
}

/** Its own ViewModel store, so that the keys of a form or an import are gone when it closes. */
@Composable
internal fun StepScope(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalViewModelStoreOwner provides rememberViewModelStoreOwner(), content = content)

@Composable
internal fun CodeForm(mode: FormMode, onClose: () -> Unit, onSaved: () -> Unit, isNested: Boolean = false) = StepScope {
    val viewModel = koinViewModel<CodeFormViewModel> { parametersOf(mode) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onSaved() }
    CodeFormScreen(
        mode,
        state,
        CodeFormFields(viewModel.service, viewModel.account, viewModel.key),
        CodeFormActions(
            onClose,
            viewModel::save,
            viewModel::link,
            viewModel::setAlgorithm,
            viewModel::setDigits,
            viewModel::setPeriod,
            onProblemClosed = { if (state.isMissing) onClose() else viewModel.onProblemClosed() },
        ),
        isNested,
    )
}

@Composable
private fun ImportPreview(step: AddStep.Preview, onClose: () -> Unit, isNested: Boolean, onImported: (Int) -> Unit) = StepScope {
    val viewModel = koinViewModel<ImportPreviewViewModel> { parametersOf(step.source, step.codes) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.importedCount) { state.importedCount?.let(onImported) }
    ImportPreviewScreen(
        step.source,
        state,
        ImportPreviewActions(onClose, viewModel::toggle, viewModel::toggleAll, viewModel::save, viewModel::onProblemClosed),
        isNested,
    )
}
