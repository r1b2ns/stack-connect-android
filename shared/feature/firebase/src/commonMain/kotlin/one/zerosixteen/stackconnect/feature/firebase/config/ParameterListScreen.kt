package one.zerosixteen.stackconnect.feature.firebase.config

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import io.github.r1b2ns.stackcore.RemoteConfigValueType
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.asDateTime
import one.zerosixteen.stackconnect.core.appstoreui.formatted
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_more_options
import one.zerosixteen.stackconnect.core.resources.android_publish
import one.zerosixteen.stackconnect.core.resources.android_rc_publish_message
import one.zerosixteen.stackconnect.core.resources.android_rc_publish_title
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.conditions
import one.zerosixteen.stackconnect.core.resources.conditions_97d4
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.edited
import one.zerosixteen.stackconnect.core.resources.in_app_default
import one.zerosixteen.stackconnect.core.resources.last_published_by
import one.zerosixteen.stackconnect.core.resources.last_published_version
import one.zerosixteen.stackconnect.core.resources.new_parameter
import one.zerosixteen.stackconnect.core.resources.no_conditions
import one.zerosixteen.stackconnect.core.resources.no_parameters_defined
import one.zerosixteen.stackconnect.core.resources.parameters
import one.zerosixteen.stackconnect.core.resources.published_at
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.remote_config
import one.zerosixteen.stackconnect.core.resources.remote_config_history_title
import one.zerosixteen.stackconnect.core.resources.search_parameters
import one.zerosixteen.stackconnect.core.resources.syncing_8a04
import one.zerosixteen.stackconnect.core.resources.unpublished_changes
import one.zerosixteen.stackconnect.core.resources.version
import one.zerosixteen.stackconnect.feature.firebase.common.FailureActions
import one.zerosixteen.stackconnect.feature.firebase.common.FailureView
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import one.zerosixteen.stackconnect.feature.firebase.common.TILE
import one.zerosixteen.stackconnect.feature.firebase.history.joined
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

internal class ParameterListActions(
    val onOpen: (String) -> Unit = {},
    val onAdd: () -> Unit = {},
    val onConditions: () -> Unit = {},
    val onHistory: () -> Unit = {},
    val onDelete: (String) -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onPublish: () -> Unit = {},
    val onDiscard: () -> Unit = {},
    val onKeepEditing: () -> Unit = {},
    val onLoadLatest: () -> Unit = {},
    val onCloseIssue: () -> Unit = {},
    val failure: FailureActions = FailureActions(onBack = {}),
)

/** What waits for the answer about the pending changes. */
private enum class Leaving { SCREEN, RELOAD }

/** @param selectedName the parameter open in the pane beside the list. */
@Composable
internal fun ParameterListScreen(
    state: ParameterListState,
    actions: ParameterListActions,
    snackbar: StackSnackbarState,
    isPublishing: Boolean,
    modifier: Modifier = Modifier,
    selectedName: String? = null,
) {
    var leaving by rememberSaveable { mutableStateOf<Leaving?>(null) }
    var isPublishAsked by rememberSaveable { mutableStateOf(false) }
    val failure = state.load.blocking(hasContent = state.parameters != null)
    val isReady = failure == null && state.parameters != null
    val hasChanges = isReady && state.pendingCount > 0
    val refresh = { if (hasChanges) leaving = Leaving.RELOAD else actions.onRefresh() }
    StackBackHandler(isEnabled = hasChanges && actions.failure.onBack != null) { leaving = Leaving.SCREEN }
    StackScaffold(
        topBar = {
            StackTopAppBar(
                stringResource(Res.string.remote_config),
                onBack = actions.failure.onBack?.let { back -> { if (hasChanges) leaving = Leaving.SCREEN else back() } },
                actions = listOf(
                    StackAction(stringResource(Res.string.new_parameter), StackIcons.Add, isEnabled = isReady, onClick = actions.onAdd),
                ),
                menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = refresh))),
                scrollBehavior = it,
            )
        },
        modifier = modifier,
        snackbar = snackbar,
        syncLabel = stringResource(Res.string.syncing_8a04).takeIf { state.load.isSyncing && state.parameters != null },
        bottomBar = { if (hasChanges) PendingBar(state.pendingCount, isPublishing) { isPublishAsked = true } },
    ) { padding ->
        StackPullToRefresh(state.load.isSyncing && state.parameters != null, refresh) {
            when {
                failure != null -> FailureView(failure, actions.failure, Modifier.padding(padding))
                state.parameters == null -> StackSkeletonRows(Modifier.padding(padding))
                else -> Parameters(state, state.parameters, actions, padding, selectedName)
            }
        }
    }
    leaving?.let { reason ->
        DiscardDraftDialog(state.pendingCount, onDiscard = {
            leaving = null
            actions.onDiscard()
            if (reason == Leaving.SCREEN) actions.failure.onBack?.invoke() else actions.onRefresh()
        }, onKeep = {
            leaving = null
            actions.onKeepEditing()
        })
    }
    if (isPublishAsked && hasChanges) {
        PublishDialog(state.pendingCount, onPublish = {
            isPublishAsked = false
            actions.onPublish()
        }, onDismiss = { isPublishAsked = false })
    }
    state.issue?.let { PublishIssueDialog(it, actions.onLoadLatest, actions.onCloseIssue) }
}

@Composable
private fun PublishDialog(count: Int, onPublish: () -> Unit, onDismiss: () -> Unit) = StackConfirmDialog(
    pluralStringResource(Res.plurals.android_rc_publish_title, count, count),
    stringResource(Res.string.android_rc_publish_message),
    stringResource(Res.string.android_publish),
    onPublish,
    onDismiss,
)

@Composable
private fun PendingBar(count: Int, isPublishing: Boolean, onPublish: () -> Unit) = StackActionBar {
    Text(
        pluralStringResource(Res.plurals.unpublished_changes, count, count),
        Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.bodyMedium,
    )
    StackButton(stringResource(Res.string.android_publish), onPublish, isBusy = isPublishing)
}

@Composable
private fun Parameters(
    state: ParameterListState,
    parameters: List<ParameterItem>,
    actions: ParameterListActions,
    padding: PaddingValues,
    selectedName: String?,
) = LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
    if (parameters.isNotEmpty()) item(key = "search", contentType = "search") { ParameterSearch(parameters, actions.onOpen) }
    item(key = "conditions") {
        StackListRow(
            stringResource(Res.string.conditions_97d4),
            subtitle = if (state.conditionCount == 0) {
                stringResource(Res.string.no_conditions)
            } else {
                pluralStringResource(Res.plurals.conditions, state.conditionCount, state.conditionCount)
            },
            leading = { StackIconTile(StackIcons.FilterList, TileColors.indigo, size = TILE) },
            onClick = actions.onConditions,
            position = RowPosition(0, 2),
        )
    }
    item(key = "history") {
        StackListRow(
            stringResource(Res.string.remote_config_history_title),
            subtitle = state.lastPublished?.let { last ->
                joined(UiText.Plain("#${last.number}"), last.time?.let { UiText.Plain(it.asDateTime()) }, last.author?.let(UiText::Plain))
                    .asString()
            },
            leading = { StackIconTile(StackIcons.History, TileColors.teal, size = TILE) },
            onClick = actions.onHistory,
            position = RowPosition(1, 2),
        )
    }
    item(key = "header", contentType = "header") {
        StackSectionHeader(stringResource(Res.string.parameters)) {
            Text(
                parameters.size.formatted(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
    if (parameters.isEmpty()) {
        item(key = "empty") { StackPlaceholderRow(stringResource(Res.string.no_parameters_defined)) }
    }
    stackGroup(parameters, key = { "parameter.${it.name}" }) { item, position ->
        ParameterEntry(item, position, selectedName, { actions.onOpen(item.name) }, { actions.onDelete(item.name) })
    }
    state.lastPublished?.let { lastPublished(it) }
}

private fun LazyListScope.lastPublished(version: LastPublished) {
    val facts = listOfNotNull(
        Res.string.version to "#${version.number}",
        version.author?.let { Res.string.last_published_by to it },
        version.time?.let { Res.string.published_at to it.asDateTime() },
    )
    item(key = "last", contentType = "header") { StackSectionHeader(stringResource(Res.string.last_published_version)) }
    stackGroup(facts, key = { "last.${it.first.key}" }) { (title, value), position ->
        StackListRow(stringResource(title), subtitle = value, position = position)
    }
}

@Composable
private fun ParameterEntry(
    item: ParameterItem,
    position: RowPosition,
    selectedName: String?,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val delete = StackAction(stringResource(Res.string.delete), StackIcons.Delete, isDestructive = true, onClick = onDelete)
    StackSwipeRow(endAction = delete) {
        Box {
            ParameterRow(item, RowAction.Click(selectedName?.let { it == item.name }, onOpen), position) { isMenuOpen = true }
            Box(Modifier.align(Alignment.BottomStart).padding(start = screenMargin() + Spacing.l)) {
                StackMenu(isMenuOpen, onDismiss = { isMenuOpen = false }, listOf(listOf(delete)))
            }
        }
    }
}

@Composable
private fun ParameterRow(item: ParameterItem, action: RowAction, position: RowPosition? = null, onLongClick: (() -> Unit)? = null) =
    StackRow(
        action = action,
        position = position,
        leading = { ValueTypeTile(item.type) },
        trailing = if (item.isEdited) ({ StackStatusLabel(stringResource(Res.string.edited), StatusTone.WARNING) }) else null,
        supporting = {
            Column {
                Text(item.value.asString(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (item.conditionCount > 0) {
                    Text(pluralStringResource(Res.plurals.conditions, item.conditionCount, item.conditionCount))
                }
                item.description?.let { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            }
        },
        onLongClick = onLongClick,
        onLongClickLabel = stringResource(Res.string.android_more_options),
    ) { Text(item.name) }

@Composable
private fun ParameterSearch(parameters: List<ParameterItem>, onOpen: (String) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_parameters), Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val found = StackSearch.filter(parameters, text) { listOf(it.name, it.description) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = ParameterItem::name) { item ->
                    ParameterRow(
                        item,
                        RowAction.Click {
                            close()
                            onOpen(item.name)
                        },
                    )
                }
            }
        }
    }
}

private val previewParameters = listOf(
    ParameterItem(
        "shade_forecast_enabled",
        RemoteConfigValueType.Boolean,
        UiText.Plain("false"),
        2,
        "Shows the shade forecast layer",
        true,
    ),
    ParameterItem("gps_interval_seconds", RemoteConfigValueType.Number, UiText.Plain("5"), 1, "Sampling interval while tracking", false),
    ParameterItem("map_style_config", RemoteConfigValueType.Json, UiText.Plain("""{"darkMode":"auto"}"""), 0, null, false),
    ParameterItem(
        "welcome_message",
        RemoteConfigValueType.Text,
        UiText.of(Res.string.in_app_default),
        0,
        "Headline on the Explore tab",
        false,
    ),
)

@Composable
private fun PreviewList(state: ParameterListState) = PreviewTheme {
    ParameterListScreen(state, ParameterListActions(), rememberStackSnackbarState(), isPublishing = false)
}

private val previewState = ParameterListState(
    LoadState(isSyncing = false),
    previewParameters,
    conditionCount = 4,
    lastPublished = LastPublished("47", "mateus.rocha@northwind.example", Instant.parse("2026-12-20T12:00:00Z")),
)

@StackScreenPreview
@Composable
private fun PendingChangesPreview() = PreviewList(previewState.copy(pendingCount = 1))

@StackScreenPreview
@Composable
private fun NoParametersPreview() = PreviewList(ParameterListState(LoadState(isSyncing = false), emptyList()))

@StackScreenPreview
@Composable
private fun LoadingParametersPreview() = PreviewList(ParameterListState())

@StackScreenPreview
@Composable
private fun PublishConflictPreview() = PreviewList(previewState.copy(pendingCount = 2, issue = PublishIssue.CHANGED))
