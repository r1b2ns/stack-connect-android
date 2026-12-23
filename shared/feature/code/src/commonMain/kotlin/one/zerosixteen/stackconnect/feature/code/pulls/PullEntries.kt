package one.zerosixteen.stackconnect.feature.code.pulls

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsText
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.PullRequestRoute
import one.zerosixteen.stackconnect.feature.code.PullFileRoute
import one.zerosixteen.stackconnect.feature.code.PullFilesRoute
import one.zerosixteen.stackconnect.feature.code.common.CodeScreen
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.ScreenScope
import one.zerosixteen.stackconnect.feature.code.common.updateToken
import one.zerosixteen.stackconnect.feature.code.history.route
import one.zerosixteen.stackconnect.feature.code.merge.Merge
import one.zerosixteen.stackconnect.feature.code.review.Composer
import one.zerosixteen.stackconnect.feature.code.review.ComposerRequest
import one.zerosixteen.stackconnect.feature.code.review.Review
import one.zerosixteen.stackconnect.feature.code.review.composerSaver
import one.zerosixteen.stackconnect.feature.code.review.toReply
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The pull requests, beside the one that is open when the window is wide. */
@Composable
internal fun PullPanes(target: RepositoryRef, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selected, onOpen -> Pulls(target, navigator, { onOpen(it.toString()) }, selected?.toInt()) },
            detail = { number, onBack -> key(number) { ScreenScope { Pull(target, number.toInt(), navigator, onBack) } } },
        )
    } else {
        Pulls(target, navigator, onOpen = { navigator.open(PullRequestRoute(target.accountId, target.id, it)) })
    }
}

@Composable
private fun Pulls(target: RepositoryRef, navigator: Navigator, onOpen: (Int) -> Unit, selected: Int? = null) {
    val viewModel = koinViewModel<PullListViewModel> { parametersOf(target) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    CodeScreen(viewModel, snackbar, navigator) {
        PullListScreen(
            state,
            PullListActions(
                onBack = navigator::back,
                onOpen = {
                    viewModel.tap(AnalyticsButton.PULL_REQUEST)
                    onOpen(it.number)
                },
                onFilter = viewModel::setFilter,
                onOpenOnHost = {
                    viewModel.tap(AnalyticsButton.OPEN_REPOSITORY)
                    browser.openUri(it)
                },
                onRefresh = viewModel::refresh,
                onRetry = viewModel::retry,
                onUpdateToken = { navigator.updateToken(target.accountId) },
            ),
            snackbar,
            selected,
        )
    }
}

/** @param onBack `null` in a pane beside the list. */
@Composable
internal fun Pull(
    target: RepositoryRef,
    number: Int,
    navigator: Navigator,
    onBack: (() -> Unit)?,
    focusedComment: String? = null,
    opensReview: Boolean = false,
) {
    var layer by rememberSaveable { mutableStateOf(if (opensReview) PullLayer.REVIEW else null) }
    var reply by rememberSaveable(stateSaver = composerSaver) { mutableStateOf<ComposerRequest?>(null) }
    val viewModel = koinViewModel<PullDetailViewModel> { parametersOf(target, number) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepsText(viewModel.comment)
    val isSending by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    CodeScreen(viewModel, snackbar, navigator) {
        PullDetailScreen(
            state,
            viewModel.comment,
            isSending,
            PullDetailActions(
                onBack = onBack,
                onTab = { viewModel.tap(AnalyticsButton.PULL_REQUEST_TAB, details = mapOf(AnalyticsParameterKey.TAB to it.key.analytics)) },
                onConversationShown = viewModel::conversationShown,
                onOpenFiles = {
                    viewModel.tap(AnalyticsButton.PULL_REQUEST_FILES)
                    navigator.open(PullFilesRoute(target.accountId, target.id, number))
                },
                onOpenChecks = { checks ->
                    viewModel.tap(AnalyticsButton.PULL_REQUEST_CHECKS)
                    val route = checks.route(
                        target,
                        state.detail.value
                            ?.headSha
                            .orEmpty(),
                        state.detail.value?.sourceBranch,
                    )
                    if (route == null) state.webUrl?.let(browser::openUri) else navigator.open(route)
                },
                onOpenLine = {
                    viewModel.tap(AnalyticsButton.OPEN_FILE)
                    navigator.open(PullFileRoute(target.accountId, target.id, number, it.path))
                },
                onReply = {
                    viewModel.tap(AnalyticsButton.REPLY_THREAD)
                    reply = it.toReply()
                },
                onOpenOnHost = {
                    viewModel.tap(AnalyticsButton.OPEN_PULL_REQUEST)
                    browser.openUri(it)
                },
                onSend = viewModel::sendComment,
                onReview = {
                    viewModel.tap(AnalyticsButton.REVIEW)
                    layer = PullLayer.REVIEW
                },
                onMerge = {
                    viewModel.tap(AnalyticsButton.MERGE)
                    layer = PullLayer.MERGE
                },
                onRefresh = viewModel::refresh,
                onRetry = viewModel::retry,
                onRetryConversation = viewModel::retryConversation,
                onUpdateToken = { navigator.updateToken(target.accountId) },
            ),
            snackbar,
            focusedComment,
        )
    }
    reply?.let { open ->
        Composer(target, number, open, navigator, onClose = { reply = null }) { sent ->
            reply = null
            sent?.let(viewModel::announce)
        }
    }
    when (layer) {
        PullLayer.REVIEW -> Review(target, number, navigator) { layer = null }

        PullLayer.MERGE -> Merge(target, number, navigator, onClose = { layer = null }) {
            layer = null
            // Beside the list there is nowhere to go back to: the pull request says it is merged.
            onBack?.invoke()
        }

        null -> Unit
    }
}

/** What is open over a pull request. */
private enum class PullLayer { REVIEW, MERGE }
