package one.zerosixteen.stackconnect.feature.googleplay.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.appstoreui.rememberReport
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.message
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackErrorShown
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackMoreButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgressBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.opens
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.rolloutFraction
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_more_options
import one.zerosixteen.stackconnect.core.resources.android_play_no_app_opens_it
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.discard
import one.zerosixteen.stackconnect.core.resources.permission_denied
import one.zerosixteen.stackconnect.core.resources.re_import_file
import one.zerosixteen.stackconnect.core.resources.reconnect_account
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.sign_in_again
import org.jetbrains.compose.resources.stringResource

/** What is wrong with the account, over what it last read. */
@Composable
internal fun IssueCard(issue: AccountIssue, onReconnect: () -> Unit) {
    val action = when (issue) {
        AccountIssue.SIGN_IN_EXPIRED -> stringResource(Res.string.sign_in_again)
        AccountIssue.SHARE_EXPIRED -> stringResource(Res.string.re_import_file)
        AccountIssue.MISSING_CREDENTIALS -> stringResource(Res.string.reconnect_account)
        else -> null
    }
    StackMessageCard(
        issue.message.asString(),
        Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
        title = issue.label.text.asString(),
        tone = issue.label.tone,
        actions = action?.let { { StackButton(it, onReconnect, emphasis = ButtonEmphasis.TEXT) } },
    )
}

/** The first load failed: there is nothing else to show. */
@Composable
internal fun FailureState(failure: PlayFailure, onRetry: () -> Unit, modifier: Modifier = Modifier, onTap: (AnalyticsButton) -> Unit = {}) {
    val message = failure.words()
    TrackErrorShown(message, AnalyticsErrorPresentation.FULL_SCREEN, failure.category)
    val share = rememberReport(message, failure.report)
    StackErrorState(
        message,
        modifier,
        onRetry = {
            onTap(AnalyticsButton.TRY_AGAIN)
            onRetry()
        },
        onShare = share?.let {
            {
                onTap(AnalyticsButton.SHARE_ERROR)
                it()
            }
        },
    )
}

/** The last request failed, and what was there before stays below. */
@Composable
internal fun InlineFailure(
    failure: PlayFailure,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    onTap: (AnalyticsButton) -> Unit = {},
) {
    val message = failure.words()
    TrackErrorShown(message, AnalyticsErrorPresentation.INLINE, failure.category)
    val share = rememberReport(message, failure.report)
    StackInlineError(
        message,
        modifier,
        onRetry = onRetry?.let {
            {
                onTap(AnalyticsButton.TRY_AGAIN)
                it()
            }
        },
        onShare = share?.let {
            {
                onTap(AnalyticsButton.SHARE_ERROR)
                it()
            }
        },
    )
}

/** A section the account may not open. */
@Composable
internal fun DeniedState(denial: UiText, modifier: Modifier = Modifier) =
    StackEmptyState(stringResource(Res.string.permission_denied), modifier, denial.asString(), StackIcons.Lock)

/** Opens a page outside the app, or says that nothing can. */
@Composable
internal fun rememberPageOpener(snackbar: StackSnackbarState): (String) -> Unit {
    val browser = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val failed = stringResource(Res.string.android_play_no_app_opens_it)
    return { address -> if (!browser.opens(address)) scope.launch { snackbar.show(failed) } }
}

/** The bar and the words of a rollout. The words carry the value: the bar only shows it. */
@Composable
internal fun RolloutProgress(release: GooglePlayReleaseModel, modifier: Modifier = Modifier) {
    val fraction = release.rolloutFraction ?: return
    val tone = if (release.status == GooglePlayReleaseStatus.HALTED) StatusTone.WARNING else StatusTone.INFO
    Column(modifier.padding(top = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        StackProgressBar(fraction.toFloat(), Modifier.fillMaxWidth(), tone)
        rolloutText(release)?.let { Text(it.asString()) }
    }
}

/** Shows instead of the other actions while something was edited. */
@Composable
internal fun EditBar(onDiscard: () -> Unit, onSave: () -> Unit, isSaving: Boolean = false) = StackActionBar {
    StackButton(
        stringResource(Res.string.discard),
        onDiscard,
        Modifier.weight(1f),
        emphasis = ButtonEmphasis.OUTLINED,
        enabled = !isSaving,
    )
    StackButton(stringResource(Res.string.save), onSave, Modifier.weight(1f), isBusy = isSaving)
}

/** A row with the same actions behind its menu button and a long press. */
@Composable
internal fun MenuRow(
    title: String,
    menu: List<List<StackAction>>,
    modifier: Modifier = Modifier,
    position: RowPosition? = null,
    action: RowAction = RowAction.None,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    supporting: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val groups = menu.filter { it.isNotEmpty() }
    Box(modifier) {
        StackRow(
            action = action,
            position = position,
            enabled = enabled,
            leading = leading,
            trailing = if (trailing == null && groups.isEmpty()) {
                null
            } else {
                {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        trailing?.invoke()
                        if (groups.isNotEmpty()) StackMoreButton({ isMenuOpen = true })
                    }
                }
            },
            supporting = supporting,
            onLongClick = if (groups.isEmpty()) null else ({ isMenuOpen = true }),
            onLongClickLabel = stringResource(Res.string.android_more_options),
        ) { Text(title) }
        Box(Modifier.align(Alignment.BottomEnd).padding(end = screenMargin() + Spacing.l)) {
            StackMenu(isMenuOpen, onDismiss = { isMenuOpen = false }, groups)
        }
    }
}
