package one.zerosixteen.stackconnect.feature.code.issues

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
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsText
import one.zerosixteen.stackconnect.core.navigation.IssueRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.feature.code.common.CodeScreen
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.ScreenScope
import one.zerosixteen.stackconnect.feature.code.common.updateToken
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The issues, beside the one that is open when the window is wide. */
@Composable
internal fun IssuePanes(target: RepositoryRef, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selected, onOpen -> Issues(target, navigator, { onOpen(it.toString()) }, selected?.toInt()) },
            detail = { number, onBack -> key(number) { ScreenScope { Issue(target, number.toInt(), navigator, onBack) } } },
        )
    } else {
        Issues(target, navigator, onOpen = { navigator.open(IssueRoute(target.accountId, target.id, it)) })
    }
}

@Composable
private fun Issues(target: RepositoryRef, navigator: Navigator, onOpen: (Int) -> Unit, selected: Int? = null) {
    val viewModel = koinViewModel<IssuesViewModel> { parametersOf(target) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    var isCreating by rememberSaveable { mutableStateOf(false) }
    CodeScreen(viewModel, snackbar, navigator) {
        IssuesScreen(
            state,
            IssuesActions(
                onBack = navigator::back,
                onOpen = {
                    viewModel.tap(AnalyticsButton.CODE_ISSUE)
                    onOpen(it.number)
                },
                onNew = {
                    viewModel.tap(AnalyticsButton.NEW_ISSUE)
                    isCreating = true
                },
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
    if (isCreating) {
        NewIssue(target, navigator, onClose = { isCreating = false }) {
            isCreating = false
            onOpen(it)
        }
    }
}

@Composable
private fun NewIssue(target: RepositoryRef, navigator: Navigator, onClose: () -> Unit, onOpen: (Int) -> Unit) = ScreenScope {
    val viewModel = koinViewModel<NewIssueViewModel> { parametersOf(target) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepsText(viewModel.title, viewModel.body)
    CodeScreen(viewModel, rememberStackSnackbarState(), navigator) {
        NewIssueScreen(
            state,
            viewModel.title,
            viewModel.body,
            viewModel.hasChanges,
            NewIssueActions(
                onClose = onClose,
                onCreate = viewModel::create,
                onToggleLabel = viewModel::toggleLabel,
                onRetryLabels = viewModel::loadLabels,
                onType = viewModel::setType,
                onMine = viewModel::setMine,
                onTool = { viewModel.tap(it) },
                onOpen = {
                    viewModel.tap(AnalyticsButton.OPEN_CREATED_ISSUE)
                    onOpen(it)
                },
                onUpdateToken = {
                    viewModel.tap(AnalyticsButton.UPDATE_TOKEN)
                    navigator.updateToken(target.accountId)
                },
            ),
        )
    }
}

/** @param onBack `null` in a pane beside the list. */
@Composable
internal fun Issue(target: RepositoryRef, number: Int, navigator: Navigator, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<IssueViewModel> { parametersOf(target, number) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepsText(viewModel.comment)
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    CodeScreen(viewModel, snackbar, navigator) {
        IssueScreen(
            state,
            viewModel.comment,
            isWriting,
            IssueActions(
                onBack = onBack,
                onSetDone = viewModel::setDone,
                onSend = viewModel::sendComment,
                onClose = viewModel::close,
                onReopen = viewModel::reopen,
                onOpenIssue = {
                    viewModel.tap(AnalyticsButton.CODE_ISSUE)
                    navigator.open(IssueRoute(target.accountId, target.id, it))
                },
                onOpenOnHost = {
                    viewModel.tap(AnalyticsButton.OPEN_REPOSITORY)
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
