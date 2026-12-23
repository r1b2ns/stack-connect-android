package one.zerosixteen.stackconnect.feature.code.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackErrorShown
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.providers.category
import one.zerosixteen.stackconnect.core.push.approval.PermissionMessage
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.ask_an_admin
import one.zerosixteen.stackconnect.core.resources.code_write_error_title
import one.zerosixteen.stackconnect.core.resources.code_write_read_only_title
import one.zerosixteen.stackconnect.core.resources.not_now
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.resources.update_token
import one.zerosixteen.stackconnect.feature.code.list.host
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.core.module.dsl.viewModel

/** Counts the screen and shows the snackbars, the failures and the missing permissions of its [viewModel]. */
@Composable
internal fun CodeScreen(
    viewModel: CodeViewModel,
    snackbar: StackSnackbarState,
    navigator: Navigator,
    content: @Composable () -> Unit,
) {
    val problem by viewModel.problem.collectAsStateWithLifecycle()
    val missing by viewModel.missingPermission.collectAsStateWithLifecycle()
    ShowNotices(viewModel.notices, snackbar)
    TrackedScreen(viewModel.screen) {
        content()
        Refusals(viewModel, problem, missing, navigator)
    }
}

/** The same for a layer that belongs to a screen already counted, such as the form of a comment. */
@Composable
internal fun CodeScreenLayer(viewModel: CodeViewModel, navigator: Navigator, content: @Composable () -> Unit) {
    val problem by viewModel.problem.collectAsStateWithLifecycle()
    val missing by viewModel.missingPermission.collectAsStateWithLifecycle()
    content()
    Refusals(viewModel, problem, missing, navigator)
}

@Composable
private fun Refusals(viewModel: CodeViewModel, problem: Problem?, missing: MissingPermission?, navigator: Navigator) {
    problem?.let { ProblemDialog(it, viewModel::closeProblem) }
    missing?.let {
        ReadOnlyTokenSheet(it, onUpdate = {
            viewModel.tap(AnalyticsButton.UPDATE_TOKEN, AnalyticsScreen.CODE_READ_ONLY_TOKEN)
            viewModel.closeMissingPermission()
            navigator.updateToken(viewModel.accountId)
        }, onAsk = { request ->
            viewModel.tap(AnalyticsButton.SHARE_PERMISSION_REQUEST, AnalyticsScreen.CODE_READ_ONLY_TOKEN, request.details)
        }, onClose = viewModel::closeMissingPermission)
    }
}

internal fun Navigator.updateToken(accountId: String) = open(ConnectAccountRoute.reconnect(accountId, ConnectSource.CODE))

@Composable
internal fun ShowNotices(notices: Flow<Notice>, snackbar: StackSnackbarState) {
    LaunchedEffect(notices, snackbar) {
        notices.collect { notice ->
            launch {
                val action = notice.actionText?.resolve()
                if (action == null) {
                    snackbar.show(notice.text.resolve())
                } else if (snackbar.show(notice.text.resolve(), action)) {
                    notice.onAction()
                }
            }
        }
    }
}

@Composable
internal fun ProblemDialog(problem: Problem, onClose: () -> Unit) {
    val message = problem.text.asString()
    TrackErrorShown(message, AnalyticsErrorPresentation.INLINE, problem.category)
    StackErrorDialog(stringResource(problem.title ?: Res.string.code_write_error_title), message, onClose)
}

/** Which permission is missing, and the way to a token that has it. */
@Composable
internal fun ReadOnlyTokenSheet(
    missing: MissingPermission,
    onUpdate: () -> Unit,
    onAsk: (PermissionMessage) -> Unit,
    onClose: () -> Unit,
) {
    val (message, permission) = missing.explanation()
    StackBottomSheet(onClose) {
        TrackedScreen(AnalyticsScreen.CODE_READ_ONLY_TOKEN) {
            Column(
                Modifier.padding(horizontal = Spacing.xl).padding(bottom = Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.l),
            ) {
                StackIcon(StackIcons.Lock, contentDescription = null, size = Sizes.iconHero, tint = MaterialTheme.colorScheme.primary)
                Text(
                    stringResource(Res.string.code_write_read_only_title),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
                StackTag(permission, isMonospaced = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    StackButton(stringResource(Res.string.update_token), onUpdate)
                    missing.request?.let { AskAdminButton(it, onAsk) }
                    StackButton(stringResource(Res.string.not_now), onClose, emphasis = ButtonEmphasis.TEXT)
                }
            }
        }
    }
}

/** Shares the message for who can give the permission. */
@Composable
private fun AskAdminButton(request: PermissionMessage, onAsk: (PermissionMessage) -> Unit) {
    val share = rememberTextSharer()
    val app = koinInject<AppInfo>()
    val scope = rememberCoroutineScope()
    StackButton(
        stringResource(Res.string.ask_an_admin),
        {
            onAsk(request)
            val _ = scope.launch { share(request.text(app.storePage), request.subject.resolve()) }
        },
        emphasis = ButtonEmphasis.TONAL,
    )
}

/** A part that failed with nothing to show: the whole screen says so. */
@Composable
internal fun ProblemState(
    problem: Problem,
    onRetry: () -> Unit,
    onUpdateToken: () -> Unit,
    modifier: Modifier = Modifier,
    extra: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val message = problem.text.asString()
    val share = rememberTextSharer()
    TrackErrorShown(message, AnalyticsErrorPresentation.FULL_SCREEN, problem.category)
    StackErrorState(message, modifier, onRetry, onShare = { share(message, "") }) {
        if (problem.needsToken) {
            StackButton(stringResource(Res.string.update_token), onUpdateToken, emphasis = ButtonEmphasis.TONAL)
        }
        extra?.invoke(this)
    }
}

/** A part that failed while something older is on screen, or next to parts that did not. */
@Composable
internal fun ProblemRow(problem: Problem, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    val message = problem.text.asString()
    val share = rememberTextSharer()
    TrackErrorShown(message, AnalyticsErrorPresentation.INLINE, problem.category)
    StackInlineError(message, modifier, onRetry, onShare = { share(message, "") })
}

/** A screen that shows one thing: loading, failed or [content] with what went wrong since it was read above it. */
@Composable
internal fun <T : Any> PartContent(
    part: Part<T>,
    onRetry: () -> Unit,
    onUpdateToken: () -> Unit,
    padding: PaddingValues,
    loading: @Composable () -> Unit = { StackLoading(Modifier.padding(padding)) },
    content: @Composable (T) -> Unit,
) {
    val value = part.value
    when {
        value != null -> content(value)
        part.problem != null -> ProblemState(part.problem, onRetry, onUpdateToken, Modifier.padding(padding))
        part.isLoading -> loading()
    }
}

/** For a list below the app bar whose headers stay on top: they would hide behind the bar otherwise. */
internal fun PaddingValues.withoutTop(): PaddingValues = PaddingValues(bottom = calculateBottomPadding() + Spacing.xl)
