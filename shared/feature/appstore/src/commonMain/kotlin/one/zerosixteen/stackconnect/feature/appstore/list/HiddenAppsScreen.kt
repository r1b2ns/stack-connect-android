package one.zerosixteen.stackconnect.feature.appstore.list

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.hidden_apps
import one.zerosixteen.stackconnect.core.resources.hidden_apps_will_appear_here
import one.zerosixteen.stackconnect.core.resources.hide_item_action_show
import one.zerosixteen.stackconnect.core.resources.no_hidden_apps
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.search_by_name_or_bundle_id
import one.zerosixteen.stackconnect.core.resources.search_by_name_or_package
import one.zerosixteen.stackconnect.core.resources.syncing
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun HiddenAppsScreen(
    state: HiddenAppsState,
    snackbar: StackSnackbarState,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onShow: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.hidden_apps),
            onBack = onBack,
            menu = listOf(
                listOfNotNull(
                    StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = onRefresh).takeIf { !state.isGooglePlay },
                ),
            ).filter { it.isNotEmpty() },
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { state.isSyncing },
) { padding ->
    val content = @Composable {
        when {
            state.isLoading -> StackSkeletonRows(Modifier.padding(padding), count = 3)

            state.apps.isEmpty() -> StackEmptyState(
                stringResource(Res.string.no_hidden_apps),
                Modifier.padding(padding),
                stringResource(Res.string.hidden_apps_will_appear_here),
                StackIcons.VisibilityOff,
            )

            else -> HiddenRows(state, padding, onOpen, onShow)
        }
    }
    if (state.isGooglePlay) content() else StackPullToRefresh(state.isSyncing, onRefresh) { content() }
}

@Composable
private fun HiddenRows(state: HiddenAppsState, padding: PaddingValues, onOpen: (String) -> Unit, onShow: (String) -> Unit) =
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
        item(key = "search") {
            val hint = if (state.isGooglePlay) Res.string.search_by_name_or_package else Res.string.search_by_name_or_bundle_id
            AppSearch(state.apps, stringResource(hint), onOpen)
        }
        stackGroup(state.apps, key = AppRow::id) { row, position ->
            StackRow(
                Modifier,
                RowAction.Click { onOpen(row.id) },
                position,
                leading = { StackAppIcon(row.iconUrl, size = ICON) },
                badge = {
                    StackButton(
                        stringResource(Res.string.hide_item_action_show),
                        { onShow(row.id) },
                        emphasis = ButtonEmphasis.TEXT,
                    )
                },
                supporting = { AppStates(row) },
                name = row.name,
            ) { Text(row.name) }
        }
    }

@StackScreenPreview
@Composable
private fun HiddenAppsPreview() = PreviewTheme {
    HiddenAppsScreen(HiddenAppsState(isLoading = false, apps = previewApps), rememberStackSnackbarState(), {}, {}, {}, {})
}

@StackScreenPreview
@Composable
private fun NoHiddenAppsPreview() = PreviewTheme {
    HiddenAppsScreen(HiddenAppsState(isLoading = false), rememberStackSnackbarState(), {}, {}, {}, {})
}
