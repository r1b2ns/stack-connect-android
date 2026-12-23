package one.zerosixteen.stackconnect.feature.code.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.collect
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.markdown.MarkdownAddress
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.navigation.CommitsRoute
import one.zerosixteen.stackconnect.core.navigation.IssuesRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NewProjectRoute
import one.zerosixteen.stackconnect.core.navigation.PipelineRunRoute
import one.zerosixteen.stackconnect.core.navigation.PipelineRunsRoute
import one.zerosixteen.stackconnect.core.navigation.PullRequestsRoute
import one.zerosixteen.stackconnect.core.navigation.ReleasesRoute
import one.zerosixteen.stackconnect.core.navigation.RepositoryRoute
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.feature.code.BranchesRoute
import one.zerosixteen.stackconnect.feature.code.CommitRoute
import one.zerosixteen.stackconnect.feature.code.ContributorsRoute
import one.zerosixteen.stackconnect.feature.code.FilesRoute
import one.zerosixteen.stackconnect.feature.code.ReadmeRoute
import one.zerosixteen.stackconnect.feature.code.RepositorySettingsRoute
import one.zerosixteen.stackconnect.feature.code.TagsRoute
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.CodeScreen
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.ScreenScope
import one.zerosixteen.stackconnect.feature.code.common.updateToken
import one.zerosixteen.stackconnect.feature.code.files.ProvideRepositoryImages
import one.zerosixteen.stackconnect.feature.code.isTag
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** What is open over the home of a repository. */
private enum class HomeLayer { FORK, PROJECTS }

/** @param onBack `null` in a pane beside the list. */
@Composable
internal fun RepositoryHome(target: RepositoryRef, navigator: Navigator, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<RepositoryHomeViewModel> { parametersOf(target) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    var layer by rememberSaveable { mutableStateOf<HomeLayer?>(null) }
    LifecycleResumeEffect(viewModel) {
        viewModel.shown()
        onPauseOrDispose { }
    }
    LaunchedEffect(viewModel) { viewModel.opening.collect { navigator.open(RepositoryRoute(target.accountId, it)) } }
    CodeScreen(viewModel, snackbar, navigator) {
        // The README shown is always that of the default branch.
        val branch = state.repository.value
            ?.defaultBranch
            .orEmpty()
        ProvideRepositoryImages(target, CodeRef(branch, CodeRefKind.BRANCH)) {
            RepositoryHomeScreen(
                target.path.substringAfterLast('/'),
                state,
                isWriting,
                RepositoryHomeActions(
                    onOpen = { destination ->
                        viewModel.tap(destination.button)
                        destination.route(target, state.reference)?.let(navigator::open)
                    },
                    onOpenCommit = {
                        viewModel.tap(AnalyticsButton.CODE_COMMIT)
                        navigator.open(CommitRoute(target.accountId, target.id, it))
                    },
                    onOpenRun = {
                        viewModel.tap(AnalyticsButton.VIEW_RUN)
                        navigator.open(PipelineRunRoute(target.accountId, target.id, it))
                    },
                    onOpenParent = viewModel::openParent,
                    onOpenWebsite = {
                        viewModel.tap(AnalyticsButton.REPOSITORY_WEBSITE)
                        MarkdownAddress.web(if ("://" in it) it else "https://$it")?.let(browser::openUri)
                    },
                    onOpenOnHost = {
                        viewModel.tap(AnalyticsButton.OPEN_REPOSITORY)
                        browser.openUri(it)
                    },
                    onTogglePin = viewModel::togglePin,
                    onToggleHidden = viewModel::toggleHidden,
                    onToggleStar = viewModel::toggleStar,
                    onToggleWatch = viewModel::toggleWatch,
                    onFork = {
                        viewModel.tap(AnalyticsButton.FORK_REPOSITORY)
                        layer = HomeLayer.FORK
                    },
                    onAddToProject = {
                        viewModel.tap(AnalyticsButton.REPOSITORY_PROJECT)
                        layer = HomeLayer.PROJECTS
                    },
                    onRestartFailed = viewModel::restartFailed,
                    onRefresh = viewModel::refresh,
                    onUpdateToken = { navigator.updateToken(target.accountId) },
                ),
                onBack,
                snackbar,
            )
        }
    }
    when (layer) {
        HomeLayer.FORK -> ScreenScope { Fork(target, navigator) { layer = null } }
        HomeLayer.PROJECTS -> ScreenScope { Projects(target, navigator) { layer = null } }
        null -> Unit
    }
}

@Composable
private fun Fork(target: RepositoryRef, navigator: Navigator, onClose: () -> Unit) {
    val viewModel = koinViewModel<ForkViewModel> { parametersOf(target) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    CodeScreen(viewModel, rememberStackSnackbarState(), navigator) {
        ForkScreen(
            state,
            viewModel.name,
            viewModel::select,
            viewModel::setDefaultBranchOnly,
            viewModel::create,
            viewModel::edit,
            viewModel::load,
            onUpdateToken = {
                onClose()
                navigator.updateToken(target.accountId)
            },
            onOpenFork = {
                viewModel.tap(AnalyticsButton.OPEN_FORK)
                onClose()
                navigator.open(RepositoryRoute(target.accountId, it))
            },
            onClose = { if (state.phase != ForkPhase.Creating) onClose() },
        )
    }
}

@Composable
private fun Projects(target: RepositoryRef, navigator: Navigator, onClose: () -> Unit) {
    val viewModel = koinViewModel<RepositoryProjectsViewModel> { parametersOf(target) }
    val choices by viewModel.choices.collectAsStateWithLifecycle()
    CodeScreen(viewModel, rememberStackSnackbarState(), navigator) {
        ProjectsSheet(choices, viewModel::setLinked, onNewProject = {
            onClose()
            navigator.open(NewProjectRoute)
        }, onClose)
    }
}

private val HomeDestination.button: AnalyticsButton
    get() = when (this) {
        HomeDestination.BRANCHES -> AnalyticsButton.SWITCH_BRANCH
        HomeDestination.FILES -> AnalyticsButton.CODE_FILES
        HomeDestination.COMMITS -> AnalyticsButton.CODE_COMMITS
        HomeDestination.ALL_COMMITS -> AnalyticsButton.SEE_ALL
        HomeDestination.PULL_REQUESTS -> AnalyticsButton.CODE_PULL_REQUESTS
        HomeDestination.ISSUES -> AnalyticsButton.CODE_ISSUES
        HomeDestination.RUNS -> AnalyticsButton.CODE_RUNS
        HomeDestination.RELEASES -> AnalyticsButton.CODE_RELEASES
        HomeDestination.TAGS -> AnalyticsButton.CODE_TAGS
        HomeDestination.CONTRIBUTORS -> AnalyticsButton.CODE_CONTRIBUTORS
        HomeDestination.README -> AnalyticsButton.READ_FULL_README
        HomeDestination.SETTINGS -> AnalyticsButton.CODE_REPOSITORY_SETTINGS
    }

private fun HomeDestination.route(target: RepositoryRef, reference: CodeRef?): Route? {
    val (account, id) = target
    return when (this) {
        HomeDestination.BRANCHES -> BranchesRoute(account, id)
        HomeDestination.FILES -> reference?.let { FilesRoute(account, id, it.name, it.isTag) }
        HomeDestination.COMMITS, HomeDestination.ALL_COMMITS -> reference?.let { CommitsRoute(account, id, it.name, it.isTag) }
        HomeDestination.PULL_REQUESTS -> PullRequestsRoute(account, id)
        HomeDestination.ISSUES -> IssuesRoute(account, id)
        HomeDestination.RUNS -> PipelineRunsRoute(account, id)
        HomeDestination.RELEASES -> ReleasesRoute(account, id)
        HomeDestination.TAGS -> TagsRoute(account, id)
        HomeDestination.CONTRIBUTORS -> ContributorsRoute(account, id)
        HomeDestination.README -> ReadmeRoute(account, id)
        HomeDestination.SETTINGS -> RepositorySettingsRoute(account, id)
    }
}
