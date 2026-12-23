package one.zerosixteen.stackconnect.feature.code.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.collect
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.model.CodePushReference
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.feature.code.CommitRoute
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.CodeScreen
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.updateToken
import one.zerosixteen.stackconnect.feature.code.history.route
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun Feed(accountId: String, navigator: Navigator) {
    val viewModel = koinViewModel<FeedViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    LaunchedEffect(viewModel) {
        viewModel.opening.collect {
            when (it) {
                is FeedDestination.Screen -> navigator.open(it.route)
                is FeedDestination.Page -> browser.openUri(it.url)
            }
        }
    }
    CodeScreen(viewModel, snackbar, navigator) {
        FeedScreen(
            state,
            FeedActions(
                onBack = navigator::back,
                onShowTab = viewModel::show,
                onFilterActivity = viewModel::show,
                onFilterInbox = viewModel::show,
                onOpenEvent = viewModel::open,
                onOpenItem = viewModel::open,
                onMarkRead = viewModel::markRead,
                onMarkAllRead = viewModel::markAllRead,
                onMute = viewModel::mute,
                onRefresh = viewModel::refresh,
                onUpdateToken = {
                    viewModel.tap(AnalyticsButton.UPDATE_TOKEN)
                    navigator.updateToken(accountId)
                },
            ),
            snackbar,
        )
    }
}

@Composable
internal fun Push(target: RepositoryRef, reference: CodePushReference, navigator: Navigator) {
    val viewModel = koinViewModel<PushViewModel> { parametersOf(target, reference) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    CodeScreen(viewModel, snackbar, navigator) {
        PushScreen(
            state,
            PushActions(
                onBack = navigator::back,
                onOpenCommit = {
                    viewModel.tap(AnalyticsButton.CODE_COMMIT)
                    navigator.open(CommitRoute(target.accountId, target.id, it.sha))
                },
                onOpenChecks = { checks ->
                    val sha = reference.headSha ?: state.commits.firstOrNull()?.sha
                    val route = checks.route(target, sha.orEmpty(), reference.branch)
                    if (route == null) {
                        state.commits
                            .firstOrNull()
                            ?.webUrl
                            ?.let(browser::openUri)
                    } else {
                        navigator.open(route)
                    }
                },
                onCompare = {
                    viewModel.tap(AnalyticsButton.PUSH_COMPARE)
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
