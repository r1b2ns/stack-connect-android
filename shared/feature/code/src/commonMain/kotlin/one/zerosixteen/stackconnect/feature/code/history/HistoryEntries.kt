package one.zerosixteen.stackconnect.feature.code.history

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
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.PipelineRunRoute
import one.zerosixteen.stackconnect.core.navigation.PipelineRunsRoute
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.feature.code.CommitRoute
import one.zerosixteen.stackconnect.feature.code.FileDiffRoute
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.CodeScreen
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.ScreenScope
import one.zerosixteen.stackconnect.feature.code.common.rememberCopy
import one.zerosixteen.stackconnect.feature.code.common.rememberTextSharer
import one.zerosixteen.stackconnect.feature.code.common.shortSha
import one.zerosixteen.stackconnect.feature.code.common.updateToken
import one.zerosixteen.stackconnect.feature.code.diff.FileDiffActions
import one.zerosixteen.stackconnect.feature.code.diff.FileDiffScreen
import one.zerosixteen.stackconnect.feature.code.isTag
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The history, beside the commit that is open when the window is wide. */
@Composable
internal fun CommitPanes(target: RepositoryRef, reference: CodeRef, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selected, onOpen -> Commits(target, reference, navigator, onOpen, selected) },
            detail = { sha, onBack ->
                key(sha) {
                    ScreenScope {
                        Commit(target, sha, navigator, onBack, onOpenFile = {
                            navigator.open(FileDiffRoute(target.accountId, target.id, sha, it))
                        })
                    }
                }
            },
        )
    } else {
        Commits(target, reference, navigator, onOpen = { navigator.open(CommitRoute(target.accountId, target.id, it)) })
    }
}

@Composable
private fun Commits(
    target: RepositoryRef,
    reference: CodeRef,
    navigator: Navigator,
    onOpen: (String) -> Unit,
    selectedSha: String? = null,
) {
    val viewModel = koinViewModel<CommitsViewModel> { parametersOf(target, reference) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    CodeScreen(viewModel, snackbar, navigator) {
        CommitsScreen(
            state,
            CommitsActions(
                onBack = navigator::back,
                onOpen = {
                    viewModel.tap(AnalyticsButton.CODE_COMMIT)
                    onOpen(it.sha)
                },
                onOpenRuns = {
                    viewModel.tap(AnalyticsButton.BRANCH_RUNS)
                    navigator.open(PipelineRunsRoute(target.accountId, target.id, reference.name, reference.isTag))
                },
                onRefresh = viewModel::refresh,
                onRetry = viewModel::retry,
                onMore = viewModel::loadMore,
                onUpdateToken = { navigator.updateToken(target.accountId) },
            ),
            snackbar,
            selectedSha,
        )
    }
}

/** A commit, beside the file that is open when the window is wide. */
@Composable
internal fun CommitWithFiles(target: RepositoryRef, sha: String, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selected, onOpen -> Commit(target, sha, navigator, navigator::back, onOpen, selected) },
            detail = { path, onBack -> key(path) { ScreenScope { CommitFile(target, sha, path, navigator, onBack) } } },
        )
    } else {
        Commit(target, sha, navigator, navigator::back, onOpenFile = {
            navigator.open(FileDiffRoute(target.accountId, target.id, sha, it))
        })
    }
}

@Composable
private fun Commit(
    target: RepositoryRef,
    sha: String,
    navigator: Navigator,
    onBack: (() -> Unit)?,
    onOpenFile: (String) -> Unit,
    selectedPath: String? = null,
) {
    val viewModel = koinViewModel<CommitViewModel> { parametersOf(target, sha) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    val share = rememberTextSharer()
    val copy = rememberCopy()
    CodeScreen(viewModel, snackbar, navigator) {
        CommitScreen(
            state,
            CommitActions(
                onBack = onBack,
                onOpenFile = {
                    viewModel.tap(AnalyticsButton.OPEN_FILE)
                    onOpenFile(it.path)
                },
                onOpenChecks = { checks ->
                    viewModel.tap(AnalyticsButton.COMMIT_CHECKS)
                    val route = checks.route(target, sha, state.branch)
                    if (route == null) state.webUrl?.let(browser::openUri) else navigator.open(route)
                },
                onCopySha = {
                    viewModel.tap(AnalyticsButton.COPY_SHA)
                    copy(sha)
                },
                onShare = {
                    viewModel.tap(AnalyticsButton.SHARE_LINK)
                    share(it, sha.shortSha)
                },
                onOpenOnHost = {
                    viewModel.tap(AnalyticsButton.OPEN_COMMIT)
                    browser.openUri(it)
                },
                onRefresh = viewModel::refresh,
                onRetry = viewModel::retry,
                onUpdateToken = { navigator.updateToken(target.accountId) },
            ),
            snackbar,
            selectedPath,
        )
    }
}

/** One run opens; several open their list; without any only the host shows them. */
internal fun CommitChecks.route(target: RepositoryRef, sha: String, branch: String?): Route? = when (runs.size) {
    0 -> null
    1 -> PipelineRunRoute(target.accountId, target.id, runs.single().id)
    else -> PipelineRunsRoute(target.accountId, target.id, branch, commitSha = sha)
}

@Composable
internal fun CommitFile(target: RepositoryRef, sha: String, path: String, navigator: Navigator, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<CommitFileViewModel> { parametersOf(target, sha, path) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    CodeScreen(viewModel, snackbar, navigator) {
        FileDiffScreen(
            state,
            FileDiffActions(
                onBack = onBack,
                onStep = viewModel::step,
                onSetWrapsLines = viewModel::setWrapsLines,
                onSetOnlyChanges = viewModel::setOnlyChanges,
                onOpenOnHost = {
                    viewModel.tap(AnalyticsButton.OPEN_COMMIT)
                    browser.openUri(it)
                },
                onRetry = viewModel::retry,
                onUpdateToken = { navigator.updateToken(target.accountId) },
            ),
            snackbar,
        )
    }
}
