package one.zerosixteen.stackconnect.feature.push.common

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.connect_account
import one.zerosixteen.stackconnect.core.resources.no_account
import one.zerosixteen.stackconnect.core.resources.refresh
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What the screens of all the providers can do. */
class ProviderActions(
    val conditions: ConditionActions = ConditionActions(),
    /** `null` beside the list it was opened from. */
    val onBack: (() -> Unit)? = {},
    val onRefresh: () -> Unit = {},
    val onConnect: () -> Unit = {},
    val onRetry: (String) -> Unit = {},
    val onShareRequest: (AdminRequest) -> Unit = {},
)

/** What the screen says when nothing of the provider is connected. */
class NoAccountText(val provider: ProviderType, val message: StringResource)

/**
 * @param side a second list beside the first, where there is room for both
 * @param content `null` until it is read
 */
@Composable
internal fun ProviderScaffold(
    title: String,
    conditions: PushConditions,
    actions: ProviderActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    noAccount: NoAccountText? = null,
    side: (LazyListScope.() -> Unit)? = null,
    content: (LazyListScope.() -> Unit)?,
) = StackScaffold(
    fillsWidth = side != null,
    topBar = { behavior ->
        StackTopAppBar(
            title,
            onBack = actions.onBack,
            menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh))),
            scrollBehavior = behavior,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
) { padding ->
    StackPullToRefresh(conditions.isRefreshing, actions.onRefresh) {
        when {
            content == null -> StackSkeletonRows(Modifier.padding(padding))

            noAccount != null -> NoAccount(noAccount, actions.onConnect.takeIf { conditions.canConnect }, Modifier.padding(padding))

            side == null -> LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl), content = content)

            else -> Row(Modifier.fillMaxSize()) {
                val half = Modifier.weight(1f).fillMaxHeight()
                LazyColumn(half, contentPadding = padding.withExtra(bottom = Spacing.xl), content = content)
                LazyColumn(half, contentPadding = padding.withExtra(bottom = Spacing.xl), content = side)
            }
        }
    }
}

@Composable
private fun NoAccount(text: NoAccountText, onConnect: (() -> Unit)?, modifier: Modifier) {
    val name = text.provider.style.name
    StackEmptyState(
        stringResource(Res.string.no_account, name),
        modifier,
        message = stringResource(text.message),
        icon = StackIcons.NotificationsOff,
        actionText = onConnect?.let { stringResource(Res.string.connect_account, name) },
        onAction = onConnect,
    )
}
