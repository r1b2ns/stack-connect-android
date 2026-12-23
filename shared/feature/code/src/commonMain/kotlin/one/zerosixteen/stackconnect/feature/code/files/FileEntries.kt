package one.zerosixteen.stackconnect.feature.code.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeTreeEntryKind
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.feature.code.FileRoute
import one.zerosixteen.stackconnect.feature.code.FilesRoute
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.CodeScreen
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.ScreenScope
import one.zerosixteen.stackconnect.feature.code.common.rememberCopy
import one.zerosixteen.stackconnect.feature.code.common.updateToken
import one.zerosixteen.stackconnect.feature.code.isTag
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** A folder, beside the file that is open when the window is wide. */
@Composable
internal fun FilePanes(target: RepositoryRef, reference: CodeRef, path: String, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selected, onOpen -> Files(target, reference, path, navigator, onOpen, selected) },
            detail = { file, onBack -> key(file) { ScreenScope { FileContents(target, reference, file, navigator, onBack) } } },
        )
    } else {
        Files(target, reference, path, navigator, onOpenFile = {
            navigator.open(FileRoute(target.accountId, target.id, reference.name, reference.isTag, it))
        })
    }
}

@Composable
private fun Files(
    target: RepositoryRef,
    reference: CodeRef,
    path: String,
    navigator: Navigator,
    onOpenFile: (String) -> Unit,
    selectedPath: String? = null,
) {
    val viewModel = koinViewModel<FilesViewModel> { parametersOf(target, reference, path) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    CodeScreen(viewModel, snackbar, navigator) {
        FilesScreen(
            target.path.substringAfterLast('/'),
            state,
            FilesActions(
                onBack = navigator::back,
                onOpen = { entry ->
                    viewModel.tap(AnalyticsButton.CODE_FILE_ENTRY)
                    if (entry.kind == CodeTreeEntryKind.DIRECTORY) {
                        navigator.open(FilesRoute(target.accountId, target.id, reference.name, reference.isTag, entry.path))
                    } else {
                        onOpenFile(entry.path)
                    }
                },
                // Every folder above is a screen below this one.
                onUp = { levels -> repeat(levels) { navigator.back() } },
                onRefresh = viewModel::refresh,
                onRetry = viewModel::retry,
                onUpdateToken = { navigator.updateToken(target.accountId) },
            ),
            snackbar,
            selectedPath,
        )
    }
}

@Composable
internal fun FileContents(target: RepositoryRef, reference: CodeRef, path: String, navigator: Navigator, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<FileViewModel> { parametersOf(target, reference, path) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    val copy = rememberCopy()
    CodeScreen(viewModel, snackbar, navigator) {
        FileScreen(
            target,
            state,
            FileActions(
                onBack = onBack,
                onOpenOnHost = {
                    viewModel.tap(AnalyticsButton.OPEN_FILE_ON_HOST)
                    browser.openUri(it)
                },
                onCopy = copy,
                onToggleWrap = viewModel::toggleWrap,
                onShowSource = viewModel::showSource,
                onRetry = viewModel::retry,
                onUpdateToken = { navigator.updateToken(target.accountId) },
            ),
            snackbar,
        )
    }
}

@Composable
internal fun Readme(target: RepositoryRef, navigator: Navigator) {
    val viewModel = koinViewModel<ReadmeViewModel> { parametersOf(target) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    CodeScreen(viewModel, snackbar, navigator) {
        ReadmeScreen(
            target,
            state,
            onBack = navigator::back,
            onOpenOnHost = {
                viewModel.tap(AnalyticsButton.OPEN_REPOSITORY)
                browser.openUri(it)
            },
            onRetry = viewModel::load,
            onUpdateToken = { navigator.updateToken(target.accountId) },
            snackbar,
        )
    }
}
