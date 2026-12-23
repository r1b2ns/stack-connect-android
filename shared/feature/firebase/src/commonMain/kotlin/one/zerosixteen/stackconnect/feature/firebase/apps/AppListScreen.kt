package one.zerosixteen.stackconnect.feature.firebase.apps

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.appstoreui.formatted
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.FirebaseAppModel
import one.zerosixteen.stackconnect.core.model.FirebaseAppPlatform
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_firebase_platform_failed
import one.zerosixteen.stackconnect.core.resources.android_firebase_showing_stored
import one.zerosixteen.stackconnect.core.resources.android_more_options
import one.zerosixteen.stackconnect.core.resources.apps_89dd
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_delete_this_bad8
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delete_app
import one.zerosixteen.stackconnect.core.resources.new_app
import one.zerosixteen.stackconnect.core.resources.no_apps
import one.zerosixteen.stackconnect.core.resources.no_apps_found_in_this_project
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.retry_9420
import one.zerosixteen.stackconnect.core.resources.search_by_name_id_or_bundle
import one.zerosixteen.stackconnect.core.resources.syncing_8a04
import one.zerosixteen.stackconnect.core.resources.the_service_is_temporarily_unavailable
import one.zerosixteen.stackconnect.feature.firebase.common.FailureActions
import one.zerosixteen.stackconnect.feature.firebase.common.FailureView
import one.zerosixteen.stackconnect.feature.firebase.common.IssueCard
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.PlatformTile
import one.zerosixteen.stackconnect.feature.firebase.common.title
import org.jetbrains.compose.resources.stringResource

internal class AppListActions(
    val onOpen: (String) -> Unit = {},
    val onAdd: () -> Unit = {},
    val onDelete: (FirebaseAppModel) -> Unit = {},
    val onRefresh: () -> Unit = {},
    val failure: FailureActions = FailureActions(onBack = {}),
)

/** @param selectedId the app open in the pane beside the list. */
@Composable
internal fun AppListScreen(
    state: AppListState,
    actions: AppListActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
) {
    var deleted by remember { mutableStateOf<FirebaseAppModel?>(null) }
    val failure = state.load.blocking(hasContent = state.apps != null)
    StackScaffold(
        topBar = {
            StackTopAppBar(
                stringResource(Res.string.apps_89dd),
                subtitle = state.projectName,
                onBack = actions.failure.onBack,
                menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh))),
                scrollBehavior = it,
            )
        },
        modifier = modifier,
        snackbar = snackbar,
        syncLabel = stringResource(Res.string.syncing_8a04).takeIf { state.load.isSyncing && state.apps != null },
        floatingActionButton = {
            if (failure == null && state.apps != null) StackFab(stringResource(Res.string.new_app), StackIcons.Add, actions.onAdd)
        },
    ) { padding ->
        StackPullToRefresh(state.load.isSyncing && state.apps != null, actions.onRefresh) {
            when {
                failure != null -> FailureView(failure, actions.failure, Modifier.padding(padding))
                state.apps == null -> StackSkeletonRows(Modifier.padding(padding))
                else -> AppRows(state, state.apps, actions, padding, selectedId, onDelete = { deleted = it })
            }
        }
    }
    deleted?.let { app ->
        DeleteAppDialog(app.displayName, onDelete = {
            deleted = null
            actions.onDelete(app)
        }, onDismiss = { deleted = null })
    }
}

@Composable
internal fun DeleteAppDialog(name: String, onDelete: () -> Unit, onDismiss: () -> Unit) = StackConfirmDialog(
    stringResource(Res.string.delete_app),
    stringResource(Res.string.are_you_sure_you_want_to_delete_this_bad8, name),
    stringResource(Res.string.delete),
    onDelete,
    onDismiss,
    isDestructive = true,
)

@Composable
private fun AppRows(
    state: AppListState,
    apps: List<FirebaseAppModel>,
    actions: AppListActions,
    padding: PaddingValues,
    selectedId: String?,
    onDelete: (FirebaseAppModel) -> Unit,
) = LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = ROOM_FOR_BUTTON)) {
    if (apps.isNotEmpty()) item(key = "search", contentType = "search") { AppSearch(apps, actions.onOpen) }
    if (state.issues.isNotEmpty()) item(key = "issue") { IssueCard(state.issues, actions.failure.onReconnect) }
    items(state.failedPlatforms, key = { "failed.${it.platform}" }) { FailedPlatformCard(it, actions.onRefresh) }
    // With a platform that failed nobody knows whether there are none.
    if (apps.isEmpty() && state.failedPlatforms.isEmpty()) {
        item(key = "empty") {
            StackEmptyState(
                stringResource(Res.string.no_apps),
                message = stringResource(Res.string.no_apps_found_in_this_project),
                icon = StackIcons.AppsFilled,
            )
        }
    }
    state.platforms.forEach { (platform, apps) ->
        item(key = platform, contentType = "header") {
            StackSectionHeader(platform.title.asString()) {
                Text(
                    apps.size.formatted(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        stackGroup(apps, key = FirebaseAppModel::appId) { app, position ->
            AppItem(app, selectedId, position, { actions.onOpen(app.appId) }, { onDelete(app) })
        }
    }
}

@Composable
private fun FailedPlatformCard(failure: FailedPlatform, onRetry: () -> Unit) = StackMessageCard(
    listOfNotNull(
        failure.message.asString(),
        if (failure.isStored) stringResource(Res.string.android_firebase_showing_stored) else null,
    ).joinToString("\n"),
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
    title = stringResource(Res.string.android_firebase_platform_failed, failure.platform.title.asString()),
    tone = StatusTone.WARNING,
    actions = { StackButton(stringResource(Res.string.retry_9420), onRetry, emphasis = ButtonEmphasis.TEXT) },
)

@Composable
private fun AppItem(app: FirebaseAppModel, selectedId: String?, position: RowPosition, onOpen: () -> Unit, onDelete: () -> Unit) {
    var isMenuOpen by remember { mutableStateOf(false) }
    Box {
        AppRow(app, RowAction.Click(selectedId?.let { it == app.appId }, onOpen), position) { isMenuOpen = true }
        Box(Modifier.align(Alignment.BottomStart).padding(start = screenMargin() + Spacing.l)) {
            StackMenu(
                isMenuOpen,
                onDismiss = { isMenuOpen = false },
                listOf(
                    listOf(StackAction(stringResource(Res.string.delete_app), StackIcons.Delete, isDestructive = true, onClick = onDelete)),
                ),
            )
        }
    }
}

@Composable
private fun AppRow(app: FirebaseAppModel, action: RowAction, position: RowPosition? = null, onLongClick: (() -> Unit)? = null) = StackRow(
    action = action,
    position = position,
    leading = { PlatformTile(app.platform) },
    supporting = {
        Column {
            app.identifier?.let { Text(it) }
            Text(app.appId, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    },
    onLongClick = onLongClick,
    onLongClickLabel = stringResource(Res.string.android_more_options),
) { Text(app.displayName) }

@Composable
private fun AppSearch(apps: List<FirebaseAppModel>, onOpen: (String) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_by_name_id_or_bundle), Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val found = StackSearch.filter(apps, text) { listOf(it.displayName, it.appId, it.identifier) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = FirebaseAppModel::appId) { app ->
                    AppRow(
                        app,
                        RowAction.Click {
                            close()
                            onOpen(app.appId)
                        },
                    )
                }
            }
        }
    }
}

/** The last row can be scrolled above the button. */
private val ROOM_FOR_BUTTON = 96.dp

internal val previewApps = listOf(
    FirebaseAppModel("1:483920175624:ios:8c1b2f3a4d5e6f70", FirebaseAppPlatform.IOS, "Trailhead iOS", "com.northwind.trailhead"),
    FirebaseAppModel(
        "1:483920175624:android:3e9d7c1b5a2f4e60",
        FirebaseAppPlatform.ANDROID,
        "Trailhead Android",
        "com.northwind.trailhead",
    ),
    FirebaseAppModel("1:483920175624:web:b7e1d4c9a2f05e31", FirebaseAppPlatform.WEB, "Trailhead Planner (Web)"),
)

@Composable
private fun PreviewApps(state: AppListState) =
    PreviewTheme { AppListScreen(state.copy(projectName = "Trailhead"), AppListActions(), rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun AppListPreview() = PreviewApps(AppListState(load = LoadState(isSyncing = false), apps = previewApps))

@StackScreenPreview
@Composable
private fun FailedPlatformPreview() {
    val message = UiText.of(Res.string.the_service_is_temporarily_unavailable)
    PreviewApps(
        AppListState(
            load = LoadState(isSyncing = false),
            apps = previewApps.take(1),
            failedPlatforms = listOf(FailedPlatform(FirebaseAppPlatform.ANDROID, message, isStored = false)),
        ),
    )
}

@StackScreenPreview
@Composable
private fun NoAppsPreview() = PreviewApps(AppListState(load = LoadState(isSyncing = false), apps = emptyList()))

@StackScreenPreview
@Composable
private fun LoadingAppsPreview() = PreviewApps(AppListState())
