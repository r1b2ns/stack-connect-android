package one.zerosixteen.stackconnect.feature.code.review

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.feature.code.PullFileRoute
import one.zerosixteen.stackconnect.feature.code.common.CodeScreen
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.ScreenScope
import one.zerosixteen.stackconnect.feature.code.common.updateToken
import one.zerosixteen.stackconnect.feature.code.diff.FileDiffActions
import one.zerosixteen.stackconnect.feature.code.history.summary
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** What a pull request changes, beside the file that is open when the window is wide. */
@Composable
internal fun PullFilePanes(target: RepositoryRef, number: Int, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selected, onOpen -> PullFiles(target, number, navigator, onOpen, selected) },
            detail = { path, onBack -> key(path) { ScreenScope { PullFile(target, number, path, navigator, onBack) } } },
        )
    } else {
        PullFiles(target, number, navigator, onOpen = { navigator.open(PullFileRoute(target.accountId, target.id, number, it)) })
    }
}

@Composable
private fun PullFiles(target: RepositoryRef, number: Int, navigator: Navigator, onOpen: (String) -> Unit, selectedPath: String? = null) {
    val viewModel = koinViewModel<PullFilesViewModel> { parametersOf(target, number) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    var isReviewing by rememberSaveable { mutableStateOf(false) }
    CodeScreen(viewModel, snackbar, navigator) {
        PullFilesScreen(
            state,
            PullFilesActions(
                onBack = navigator::back,
                onOpen = {
                    viewModel.tap(AnalyticsButton.OPEN_FILE)
                    onOpen(it.path)
                },
                onSetViewed = viewModel::setViewed,
                onReview = {
                    viewModel.tap(AnalyticsButton.REVIEW)
                    isReviewing = true
                },
                onRefresh = viewModel::refresh,
                onRetry = viewModel::retry,
                onMore = viewModel::loadMore,
                onUpdateToken = { navigator.updateToken(target.accountId) },
            ),
            snackbar,
            selectedPath,
        )
    }
    if (isReviewing) Review(target, number, navigator) { isReviewing = false }
}

@Composable
internal fun PullFile(target: RepositoryRef, number: Int, path: String, navigator: Navigator, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<PullFileViewModel> { parametersOf(target, number, path) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    var request by rememberSaveable(stateSaver = composerSaver) { mutableStateOf<ComposerRequest?>(null) }
    var isReviewing by rememberSaveable { mutableStateOf(false) }
    CodeScreen(viewModel, snackbar, navigator) {
        PullFileScreen(
            state,
            PullFileActions(
                FileDiffActions(
                    onBack = onBack,
                    onStep = viewModel::step,
                    onSetWrapsLines = viewModel::setWrapsLines,
                    onSetOnlyChanges = viewModel::setOnlyChanges,
                    onOpenOnHost = {
                        viewModel.tap(AnalyticsButton.OPEN_PULL_REQUEST)
                        browser.openUri(it)
                    },
                    onRetry = viewModel::retry,
                    onUpdateToken = { navigator.updateToken(target.accountId) },
                ),
                onSetViewed = viewModel::setViewed,
                onCompose = {
                    viewModel.tap(it.button)
                    request = it
                },
                onDeletePending = viewModel::deletePending,
                onReview = {
                    viewModel.tap(AnalyticsButton.REVIEW)
                    isReviewing = true
                },
            ),
            snackbar,
        )
    }
    request?.let { open ->
        Composer(target, number, open, navigator, onClose = { request = null }) { sent ->
            request = null
            sent?.let(viewModel::announce)
        }
    }
    if (isReviewing) Review(target, number, navigator) { isReviewing = false }
}

internal val ComposerRequest.button: AnalyticsButton
    get() = when (this) {
        is ComposerRequest.NewComment -> AnalyticsButton.REVIEW_LINE_COMMENT
        is ComposerRequest.Edit -> AnalyticsButton.EDIT_PENDING_COMMENT
        is ComposerRequest.Reply -> AnalyticsButton.REPLY_THREAD
    }

@Composable
internal fun Review(target: RepositoryRef, number: Int, navigator: Navigator, onClose: () -> Unit) = ScreenScope {
    val viewModel = koinViewModel<ReviewViewModel> { parametersOf(target, number) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    CodeScreen(viewModel, snackbar, navigator) {
        ReviewScreen(
            state,
            viewModel.summary,
            ReviewActions(
                onClose = { viewModel.close(onClose) },
                onOpen = { comment ->
                    viewModel.close {
                        onClose()
                        navigator.open(PullFileRoute(target.accountId, target.id, number, comment.position.path))
                    }
                },
                onDelete = viewModel::delete,
                onVerdict = viewModel::setVerdict,
                onSubmit = viewModel::submit,
                onReload = viewModel::reload,
                onDismissHeadChanged = viewModel::dismissHeadChanged,
            ),
            snackbar,
        )
    }
}
