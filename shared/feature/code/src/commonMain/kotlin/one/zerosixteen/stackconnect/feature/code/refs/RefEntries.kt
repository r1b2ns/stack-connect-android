package one.zerosixteen.stackconnect.feature.code.refs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsText
import one.zerosixteen.stackconnect.core.navigation.CommitsRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NewReleaseRoute
import one.zerosixteen.stackconnect.core.navigation.ReleaseRoute
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostCapability
import one.zerosixteen.stackconnect.core.providers.codehosts.capabilities
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.CodeScreen
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.ScreenScope
import one.zerosixteen.stackconnect.feature.code.common.updateToken
import one.zerosixteen.stackconnect.feature.code.isTag
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun Branches(target: RepositoryRef, navigator: Navigator) {
    val viewModel = koinViewModel<BranchesViewModel> { parametersOf(target) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    CodeScreen(viewModel, snackbar, navigator) {
        BranchesScreen(state, refsActions(viewModel, target, navigator, AnalyticsButton.BRANCH_COMMITS), viewModel::show, snackbar)
    }
}

@Composable
internal fun Tags(target: RepositoryRef, navigator: Navigator, createsTag: Boolean = false) {
    val viewModel = koinViewModel<TagsViewModel> { parametersOf(target) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    var isCreating by rememberSaveable { mutableStateOf(createsTag) }
    val hasReleases = CodeHostCapability.RELEASES in target.host.capabilities

    // A release made on its own screen may bring a tag.
    LifecycleResumeEffect(viewModel) {
        viewModel.reload()
        onPauseOrDispose { }
    }
    CodeScreen(viewModel, snackbar, navigator) {
        TagsScreen(
            state,
            refsActions(viewModel, target, navigator, AnalyticsButton.TAG_COMMITS),
            onNewTag = {
                viewModel.tap(AnalyticsButton.CODE_NEW_TAG)
                isCreating = true
            },
            onNewRelease = if (hasReleases) {
                {
                    viewModel.tap(AnalyticsButton.CODE_NEW_RELEASE)
                    navigator.open(NewReleaseRoute(target.accountId, target.id))
                }
            } else {
                null
            },
            snackbar,
        )
    }
    if (isCreating) {
        ScreenScope {
            NewTag(target, navigator, onClose = { isCreated ->
                isCreating = false
                if (isCreated) viewModel.reload()
            })
        }
    }
}

@Composable
private fun refsActions(viewModel: RefsViewModel, target: RepositoryRef, navigator: Navigator, commits: AnalyticsButton) = RefsActions(
    onBack = navigator::back,
    onSelect = {
        viewModel.select(it)
        navigator.back()
    },
    onOpenCommits = {
        viewModel.tap(commits)
        navigator.open(CommitsRoute(target.accountId, target.id, it.name, it.reference.isTag))
    },
    onRefresh = viewModel::refresh,
    onRetry = viewModel::retry,
    onUpdateToken = { navigator.updateToken(target.accountId) },
    onOpenRelease = {
        viewModel.tap(AnalyticsButton.CODE_RELEASE)
        navigator.open(ReleaseRoute(target.accountId, target.id, it.name))
    },
)

@Composable
private fun NewTag(target: RepositoryRef, navigator: Navigator, onClose: (isCreated: Boolean) -> Unit) {
    val viewModel = koinViewModel<NewTagViewModel> { parametersOf(target) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepsText(viewModel.name, viewModel.message)
    val isCreated = state.phase is NewTagPhase.Created
    CodeScreen(viewModel, rememberStackSnackbarState(), navigator) {
        NewTagScreen(
            state,
            viewModel.name,
            viewModel.message,
            viewModel.hasChanges,
            NewTagActions(
                onClose = { onClose(isCreated) },
                onCreate = viewModel::create,
                onSuggest = viewModel::suggest,
                onSetSource = viewModel::setSource,
                onSetBranch = viewModel::setBranch,
                onSetCommit = viewModel::setCommit,
                onSetAnnotated = viewModel::setAnnotated,
                onReload = viewModel::load,
                onUpdateToken = {
                    viewModel.tap(AnalyticsButton.UPDATE_TOKEN)
                    onClose(false)
                    navigator.updateToken(target.accountId)
                },
                onNewRelease = if (CodeHostCapability.RELEASES in target.host.capabilities) {
                    { tag ->
                        viewModel.tap(AnalyticsButton.CREATE_RELEASE_WITH_TAG)
                        onClose(true)
                        navigator.open(NewReleaseRoute(target.accountId, target.id, tag))
                    }
                } else {
                    null
                },
            ),
        )
    }
}
