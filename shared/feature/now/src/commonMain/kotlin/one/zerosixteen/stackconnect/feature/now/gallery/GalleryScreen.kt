package one.zerosixteen.stackconnect.feature.now.gallery

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.catalog.body
import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.NowWidgetKind
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.now.NowWidgetGroup
import one.zerosixteen.stackconnect.core.now.pinsTarget
import one.zerosixteen.stackconnect.core.now.providers
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_now_widgets_intro
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.now_edit_enter
import one.zerosixteen.stackconnect.core.resources.now_target_picker_empty_message
import one.zerosixteen.stackconnect.core.resources.now_target_picker_empty_projects
import one.zerosixteen.stackconnect.core.resources.now_target_picker_empty_title
import one.zerosixteen.stackconnect.core.resources.now_target_picker_footer
import one.zerosixteen.stackconnect.core.resources.now_target_picker_on_now
import one.zerosixteen.stackconnect.core.resources.now_target_picker_remove_footer
import one.zerosixteen.stackconnect.core.resources.now_target_picker_remove_title
import one.zerosixteen.stackconnect.core.resources.now_target_picker_title
import one.zerosixteen.stackconnect.core.resources.now_widget_remove
import one.zerosixteen.stackconnect.core.resources.now_widget_remove_label
import one.zerosixteen.stackconnect.core.resources.now_widgets_add
import one.zerosixteen.stackconnect.core.resources.now_widgets_add_label
import one.zerosixteen.stackconnect.core.resources.now_widgets_connect
import one.zerosixteen.stackconnect.core.resources.now_widgets_connect_label
import one.zerosixteen.stackconnect.core.resources.now_widgets_empty_preview
import one.zerosixteen.stackconnect.core.resources.now_widgets_title
import one.zerosixteen.stackconnect.feature.now.EditNowRoute
import one.zerosixteen.stackconnect.feature.now.common.EmptyWidget
import one.zerosixteen.stackconnect.feature.now.common.ItemActions
import one.zerosixteen.stackconnect.feature.now.common.PreviewNow
import one.zerosixteen.stackconnect.feature.now.common.ProvideTime
import one.zerosixteen.stackconnect.feature.now.common.WidgetBody
import one.zerosixteen.stackconnect.feature.now.common.WidgetContext
import one.zerosixteen.stackconnect.feature.now.common.WidgetHeader
import one.zerosixteen.stackconnect.feature.now.common.connectText
import one.zerosixteen.stackconnect.feature.now.common.description
import one.zerosixteen.stackconnect.feature.now.common.icon
import one.zerosixteen.stackconnect.feature.now.common.title
import one.zerosixteen.stackconnect.feature.now.common.widgetTitle
import one.zerosixteen.stackconnect.feature.now.edit.RemoveWidgetDialog
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun NowGallery(source: String, navigator: Navigator) {
    val viewModel = koinViewModel<GalleryViewModel> { parametersOf(source) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    FeatureScreen(viewModel, rememberStackSnackbarState()) {
        GalleryScreen(
            state,
            GalleryActions(
                onClose = navigator::back,
                // Opened from there it only has to close.
                onEdit = {
                    navigator.back()
                    navigator.open(EditNowRoute("gallery"))
                }.takeIf { source != "edit_mode" },
                onAdd = viewModel::add,
                onRemove = viewModel::remove,
                onKeep = viewModel::keep,
                onConnect = { kind ->
                    val provider = kind.providers.singleOrNull()
                    navigator.open(
                        if (provider == null) {
                            ConnectAccountRoute.choose(ConnectSource.NOW)
                        } else {
                            ConnectAccountRoute.provider(provider, ConnectSource.NOW)
                        },
                    )
                },
            ),
        )
    }
}

@Immutable
internal class GalleryActions(
    val onClose: () -> Unit = {},
    val onEdit: (() -> Unit)? = null,
    val onAdd: (NowWidgetKind, NowWidgetTarget?) -> Unit = { _, _ -> },
    val onRemove: (NowWidgetKind, String) -> Unit = { _, _ -> },
    val onKeep: (NowWidgetKind) -> Unit = {},
    val onConnect: (NowWidgetKind) -> Unit = {},
)

/** What is open over the gallery. */
private sealed interface GalleryWindow {
    data class PickToAdd(val kind: NowWidgetKind) : GalleryWindow

    data class PickToRemove(val kind: NowWidgetKind) : GalleryWindow

    data class Remove(val kind: NowWidgetKind, val widgetId: String, val targetName: String?) : GalleryWindow
}

@Composable
internal fun GalleryScreen(state: GalleryState, actions: GalleryActions, modifier: Modifier = Modifier) {
    var window by remember { mutableStateOf<GalleryWindow?>(null) }
    StackScaffold(
        topBar = {
            StackTopAppBar(
                stringResource(Res.string.now_widgets_title),
                onBack = actions.onClose,
                isClose = true,
                actions = listOfNotNull(
                    actions.onEdit?.let { StackAction(stringResource(Res.string.now_edit_enter), StackIcons.Edit, onClick = it) },
                ),
                scrollBehavior = it,
            )
        },
        modifier = modifier,
    ) { padding ->
        if (state.isLoading) {
            StackLoading(Modifier.padding(padding))
        } else {
            ProvideTime(state.now, ticks = false) { Entries(state, actions, padding) { window = it } }
        }
    }
    val entries = state.groups.flatMap { it.second }
    when (val open = window) {
        null -> Unit

        is GalleryWindow.PickToAdd -> TargetPicker(
            open.kind,
            entries.first { it.kind == open.kind }.targets,
            isRemoving = false,
            onPick = {
                window = null
                actions.onAdd(open.kind, it.option.target)
            },
            onDismiss = { window = null },
        )

        is GalleryWindow.PickToRemove -> TargetPicker(
            open.kind,
            entries.first { it.kind == open.kind }.targets.filter { it.widgetId != null },
            isRemoving = true,
            onPick = {
                window = null
                it.widgetId?.let { id -> actions.onRemove(open.kind, id) }
            },
            onDismiss = { window = null },
        )

        is GalleryWindow.Remove -> RemoveWidgetDialog(
            widgetTitle(open.kind, open.targetName),
            onRemove = {
                window = null
                actions.onRemove(open.kind, open.widgetId)
            },
            onKeep = {
                window = null
                actions.onKeep(open.kind)
            },
        )
    }
}

@Composable
private fun Entries(state: GalleryState, actions: GalleryActions, padding: PaddingValues, onWindow: (GalleryWindow) -> Unit) {
    val margin = screenMargin()
    CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
        LazyVerticalStaggeredGrid(
            StaggeredGridCells.Adaptive(ENTRY_WIDTH),
            Modifier.fillMaxSize().padding(horizontal = margin),
            contentPadding = padding.withExtra(bottom = Spacing.xl),
            verticalItemSpacing = Spacing.l,
            horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            item(key = "intro", contentType = "intro", span = StaggeredGridItemSpan.FullLine) {
                Text(
                    stringResource(Res.string.android_now_widgets_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.groups.forEach { (group, entries) ->
                item(key = group.name, contentType = "group", span = StaggeredGridItemSpan.FullLine) {
                    StackSectionHeader(group.title.asString())
                }
                items(entries, key = { it.kind.raw }, contentType = { "entry" }) { Entry(it, state.context, actions, onWindow) }
            }
        }
    }
}

private val ENTRY_WIDTH = 320.dp

/** What a widget looks like with the data of the user, what it is for, and the button that adds it or takes it off. */
@Composable
private fun Entry(entry: GalleryEntry, context: WidgetContext, actions: GalleryActions, onWindow: (GalleryWindow) -> Unit) = OutlinedCard(
    Modifier.fillMaxWidth(),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        WidgetHeader(entry.kind, entry.preview?.targetName)
        // A picture of the widget: the words for TalkBack are the title and the description.
        Box(Modifier.clearAndSetSemantics { }) {
            when {
                entry.status == GalleryEntry.Status.NEEDS_ACCOUNT -> EmptyWidget(entry.kind.connectText.asString())
                entry.preview == null -> EmptyWidget(stringResource(Res.string.now_widgets_empty_preview))
                else -> WidgetBody(entry.kind, entry.preview, context, ItemActions())
            }
        }
        Text(
            entry.kind.description.asString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) { EntryButtons(entry, actions, onWindow) }
    }
}

@Composable
private fun EntryButtons(entry: GalleryEntry, actions: GalleryActions, onWindow: (GalleryWindow) -> Unit) {
    val kind = entry.kind
    val name = kind.title.asString()
    if (entry.status == GalleryEntry.Status.NEEDS_ACCOUNT) {
        val label = stringResource(Res.string.now_widgets_connect_label, name)
        StackButton(
            stringResource(Res.string.now_widgets_connect),
            { actions.onConnect(kind) },
            Modifier.semantics { contentDescription = label },
            emphasis = ButtonEmphasis.TONAL,
            icon = StackIcons.Link,
        )
    }
    if (entry.status == GalleryEntry.Status.CAN_ADD) {
        val label = stringResource(Res.string.now_widgets_add_label, name)
        StackButton(
            stringResource(Res.string.now_widgets_add),
            { if (kind.pinsTarget) onWindow(GalleryWindow.PickToAdd(kind)) else actions.onAdd(kind, null) },
            Modifier.semantics { contentDescription = label },
            emphasis = ButtonEmphasis.TONAL,
            icon = StackIcons.Add,
        )
    }
    if (entry.isOnNow) {
        val label = stringResource(Res.string.now_widget_remove_label, name)
        StackButton(
            stringResource(Res.string.now_widget_remove),
            { onWindow(entry.removal()) },
            Modifier.semantics { contentDescription = label },
            emphasis = ButtonEmphasis.OUTLINED,
            icon = StackIcons.Remove,
            isDestructive = true,
        )
    }
}

/** Of several, the user says which one first. */
private fun GalleryEntry.removal(): GalleryWindow {
    val onNow = targets.filter { it.widgetId != null }
    val single = widgetId ?: onNow.singleOrNull()?.widgetId ?: return GalleryWindow.PickToRemove(kind)
    return GalleryWindow.Remove(kind, single, onNow.singleOrNull()?.option?.name)
}

/** Which project a widget follows, or which of several widgets leaves. */
@Composable
internal fun TargetPicker(
    kind: NowWidgetKind,
    targets: List<GalleryTarget>,
    isRemoving: Boolean,
    onPick: (GalleryTarget) -> Unit,
    onDismiss: () -> Unit,
) = StackBottomSheet(
    onDismiss,
    title = stringResource(if (isRemoving) Res.string.now_target_picker_remove_title else Res.string.now_target_picker_title),
) {
    if (targets.isEmpty()) {
        StackEmptyState(
            stringResource(Res.string.now_target_picker_empty_title),
            message = stringResource(
                if (kind == NowWidgetKind.PROJECT_SPOTLIGHT) {
                    Res.string.now_target_picker_empty_projects
                } else {
                    Res.string.now_target_picker_empty_message
                },
            ),
            icon = kind.icon,
        )
        return@StackBottomSheet
    }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        targets.forEachIndexed { index, target ->
            val isUsed = target.widgetId != null && !isRemoving
            StackListRow(
                target.option.name,
                subtitle = listOfNotNull(
                    target.option.accountName,
                    stringResource(Res.string.now_target_picker_on_now).takeIf { isUsed },
                ).joinToString(" · ").ifEmpty { null },
                leading = {
                    if (target.option.target is NowWidgetTarget.FirebaseProject) {
                        StackProviderTile(ProviderType.FIREBASE)
                    } else {
                        StackIcon(StackIcons.Folder, contentDescription = null)
                    }
                },
                onClick = { onPick(target) },
                enabled = !isUsed,
                position = RowPosition(index, targets.size),
            )
        }
        StackSectionFooter(
            stringResource(if (isRemoving) Res.string.now_target_picker_remove_footer else Res.string.now_target_picker_footer),
        )
    }
}

@StackScreenPreview
@Composable
private fun GalleryPreview() = PreviewTheme {
    val live = PreviewNow.widgets.first()
    val entries = listOf(
        GalleryEntry(live.kind, live.body, GalleryEntry.Status.ON_NOW, widgetId = live.id),
        GalleryEntry(NowWidgetKind.NUMBERS, PreviewNow.widgets.last().body, GalleryEntry.Status.CAN_ADD),
        GalleryEntry(NowWidgetKind.PULL_REQUESTS, preview = null, GalleryEntry.Status.NEEDS_ACCOUNT),
    )
    GalleryScreen(
        GalleryState(
            isLoading = false,
            now = PreviewNow.now,
            groups = listOf(NowWidgetGroup.entries.first() to entries),
            context = PreviewNow.context,
        ),
        GalleryActions(),
    )
}
