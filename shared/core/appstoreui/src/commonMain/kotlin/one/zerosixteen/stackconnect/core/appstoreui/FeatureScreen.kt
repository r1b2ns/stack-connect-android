package one.zerosixteen.stackconnect.core.appstoreui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.catalog.StatusLabel
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackErrorShown
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.providers.category
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_admin_request
import one.zerosixteen.stackconnect.core.resources.app_store_connect_api_key_request
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.ask_an_admin
import one.zerosixteen.stackconnect.core.resources.click_generate_api_key_or_the_button
import one.zerosixteen.stackconnect.core.resources.click_generate_then_download_api_key_to
import one.zerosixteen.stackconnect.core.resources.close
import one.zerosixteen.stackconnect.core.resources.ill_reconnect_the_account_in
import one.zerosixteen.stackconnect.core.resources.in_app_store_connect_go_to_users_and
import one.zerosixteen.stackconnect.core.resources.name_it_for_example_stackconnect_and
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.resources.send_me_the_issuer_id_shown_above_the
import one.zerosixteen.stackconnect.core.resources.share_error
import one.zerosixteen.stackconnect.core.resources.thanks
import org.jetbrains.compose.resources.stringResource

/** Counts the screen and shows the snackbars and the failures of its [viewModel]. */
@Composable
fun FeatureScreen(viewModel: FeatureViewModel, snackbar: StackSnackbarState, content: @Composable () -> Unit) {
    val problem by viewModel.problem.collectAsStateWithLifecycle()
    ShowNotices(viewModel.notices, snackbar)
    TrackedScreen(viewModel.screen) {
        content()
        problem?.let { ProblemDialog(it, viewModel::closeProblem, viewModel::tap) }
    }
}

@Composable
fun ShowNotices(notices: Flow<Notice>, snackbar: StackSnackbarState) {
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

/** With a key that is not allowed to do something, it offers the message to send to who can give another one. */
@Composable
fun ProblemDialog(problem: Problem, onClose: () -> Unit, onTap: (AnalyticsButton) -> Unit = {}) {
    val share = rememberTextSharer()
    val message = listOfNotNull(problem.text.asString(), problem.detail).joinToString("\n\n")
    TrackErrorShown(message, AnalyticsErrorPresentation.INLINE, problem.category)
    if (problem.asksAdmin) {
        val subject = stringResource(Res.string.app_store_connect_api_key_request)
        val request = adminRequest()
        StackConfirmDialog(
            title = problem.title.asString(),
            message = message,
            confirmText = stringResource(Res.string.ask_an_admin),
            onConfirm = {
                onTap(AnalyticsButton.SHARE_PERMISSION_REQUEST)
                share(request, subject)
                onClose()
            },
            onDismiss = onClose,
            dismissText = stringResource(Res.string.close),
        )
    } else if (problem.link != null) {
        val browser = LocalUriHandler.current
        StackConfirmDialog(
            title = problem.title.asString(),
            message = message,
            confirmText = problem.link.text.asString(),
            onConfirm = {
                onTap(problem.link.button)
                browser.openUri(problem.link.url)
                onClose()
            },
            onDismiss = {
                onTap(AnalyticsButton.CLOSE)
                onClose()
            },
            dismissText = stringResource(Res.string.close),
        )
    } else {
        StackErrorDialog(
            problem.title.asString(),
            message,
            {
                onTap(AnalyticsButton.OK)
                onClose()
            },
            onShare = rememberReport(message, problem.report)?.let { shareReport ->
                {
                    onTap(AnalyticsButton.SHARE_ERROR)
                    shareReport()
                }
            },
        )
    }
}

/** Shares what an error said with its technical [lines]. `null` without any. */
@Composable
fun rememberReport(message: String, lines: List<UiText>): (() -> Unit)? {
    val share = rememberTextSharer()
    val subject = stringResource(Res.string.share_error)
    val text = (listOf(message) + lines.map { it.asString() }).joinToString("\n")
    return if (lines.isEmpty()) null else ({ share(text, subject) })
}

/** Never a key, an id or the name of the account: only what to do. */
@Composable
private fun adminRequest(): String = listOf(
    stringResource(Res.string.android_admin_request),
    listOf(
        stringResource(Res.string.in_app_store_connect_go_to_users_and, KEYS_PAGE),
        stringResource(Res.string.click_generate_api_key_or_the_button),
        stringResource(Res.string.name_it_for_example_stackconnect_and),
        stringResource(Res.string.click_generate_then_download_api_key_to),
        stringResource(Res.string.send_me_the_issuer_id_shown_above_the),
    ).mapIndexed { index, step -> "${index + 1}. $step" }.joinToString("\n"),
    stringResource(Res.string.ill_reconnect_the_account_in),
    stringResource(Res.string.thanks),
).joinToString("\n\n")

/** The state of something, in its color and words. */
@Composable
fun StatusLabelView(label: StatusLabel, modifier: Modifier = Modifier) =
    StackStatusLabel(label.text.asString(), label.tone, modifier)

private const val KEYS_PAGE = "https://appstoreconnect.apple.com/access/integrations/api"
