package one.zerosixteen.stackconnect.feature.code.runs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.PipelineRunRoute
import one.zerosixteen.stackconnect.feature.code.common.CodeScreen
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.ScreenScope
import one.zerosixteen.stackconnect.feature.code.common.rememberCopy
import one.zerosixteen.stackconnect.feature.code.common.updateToken
import one.zerosixteen.stackconnect.feature.code.home.shown
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The runs, beside the one that is open when the window is wide. */
@Composable
internal fun RunPanes(target: RepositoryRef, scope: RunScope, onlyFailed: Boolean, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selected, onOpen -> Runs(target, scope, onlyFailed, navigator, onOpen, selected) },
            detail = { id, onBack -> key(id) { ScreenScope { Run(target, id, null, navigator, onBack) } } },
        )
    } else {
        Runs(target, scope, onlyFailed, navigator, onOpen = { navigator.open(PipelineRunRoute(target.accountId, target.id, it)) })
    }
}

@Composable
private fun Runs(
    target: RepositoryRef,
    scope: RunScope,
    onlyFailed: Boolean,
    navigator: Navigator,
    onOpen: (String) -> Unit,
    selected: String? = null,
) {
    val viewModel = koinViewModel<RunsViewModel> { parametersOf(target, scope, onlyFailed) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    var isStarting by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(viewModel) {
        viewModel.shown()
        onPauseOrDispose { }
    }
    CodeScreen(viewModel, snackbar, navigator) {
        RunsScreen(
            state,
            RunsActions(
                onBack = navigator::back,
                onOpen = {
                    viewModel.tap(AnalyticsButton.CODE_RUN)
                    onOpen(it.id)
                },
                onRun = { viewModel.askToRun { isStarting = true } },
                onFilter = viewModel::setFilter,
                onOpenOnHost = {
                    viewModel.tap(AnalyticsButton.OPEN_REPOSITORY)
                    browser.openUri(it)
                },
                onRefresh = viewModel::refresh,
                onRetry = viewModel::retry,
                onMore = viewModel::loadMore,
                onUpdateToken = { navigator.updateToken(target.accountId) },
            ),
            snackbar,
            selected,
        )
    }
    val branch = state.branch
    if (isStarting && branch != null) {
        RunWorkflow(target, branch, navigator, onClose = { isStarting = false }) { run, workflow ->
            isStarting = false
            viewModel.started(run, workflow)
        }
    }
}

@Composable
private fun RunWorkflow(
    target: RepositoryRef,
    reference: CodeRef,
    navigator: Navigator,
    onClose: () -> Unit,
    onStarted: (CodePipelineRun?, String) -> Unit,
) = ScreenScope {
    val viewModel = koinViewModel<RunWorkflowViewModel> { parametersOf(target, reference) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    CodeScreen(viewModel, rememberStackSnackbarState(), navigator) {
        RunWorkflowScreen(
            state,
            RunWorkflowActions(
                onClose = {
                    viewModel.tap(AnalyticsButton.CANCEL)
                    onClose()
                },
                onWorkflow = viewModel::setWorkflow,
                onBranch = viewModel::setBranch,
                onSet = viewModel::set,
                onAddVariable = viewModel::addVariable,
                onRemoveVariable = viewModel::removeVariable,
                onStart = { viewModel.start(onStarted) },
                onRetry = viewModel::loadWorkflows,
            ),
        )
    }
}

/**
 * @param jobId the job to show first.
 * @param onBack `null` in a pane beside the list.
 */
@Composable
internal fun Run(target: RepositoryRef, runId: String, jobId: String?, navigator: Navigator, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<RunViewModel> { parametersOf(target, runId, jobId.orEmpty()) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    val copy = rememberCopy()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.follow() } }
    CodeScreen(viewModel, snackbar, navigator) {
        RunScreen(
            state,
            isWriting,
            RunActions(
                onBack = onBack,
                onAsk = viewModel::ask,
                onConfirm = viewModel::confirm,
                onDismiss = viewModel::dismiss,
                onToggleJob = viewModel::toggleJob,
                onCopyBranch = {
                    viewModel.tap(AnalyticsButton.COPY_BRANCH)
                    copy(it)
                },
                onCopySha = {
                    viewModel.tap(AnalyticsButton.COPY_SHA)
                    copy(it)
                },
                onOpenOnHost = {
                    viewModel.tap(AnalyticsButton.OPEN_PIPELINE_RUN)
                    browser.openUri(it)
                },
                onRefresh = viewModel::refresh,
                onRetry = viewModel::retry,
                onUpdateToken = { navigator.updateToken(target.accountId) },
            ),
            snackbar,
        )
    }
}
