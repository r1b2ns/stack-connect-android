package one.zerosixteen.stackconnect.feature.appstore.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.ScreenshotThumbnail
import one.zerosixteen.stackconnect.core.appstoreui.inches
import one.zerosixteen.stackconnect.core.catalog.ScreenshotDisplays
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSelectionTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.ScreenshotModel
import one.zerosixteen.stackconnect.core.model.ScreenshotSetModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_deleting
import one.zerosixteen.stackconnect.core.resources.android_screenshot_position
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delete_screenshots
import one.zerosixteen.stackconnect.core.resources.delete_selected_screenshots
import one.zerosixteen.stackconnect.core.resources.screenshots_0673
import one.zerosixteen.stackconnect.core.resources.select
import one.zerosixteen.stackconnect.core.resources.this_permanently_removes_the_selected
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun GridScreen(
    set: ScreenshotSetModel?,
    canDelete: Boolean,
    isDeleting: Boolean,
    snackbar: StackSnackbarState,
    onBack: () -> Unit,
    onTap: (AnalyticsButton) -> Unit,
    onOpen: (Int) -> Unit,
    onDelete: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shots = set?.screenshots.orEmpty()
    // `null`: not selecting.
    var selection by rememberSaveable { mutableStateOf<List<String>?>(null) }
    var asksToDelete by rememberSaveable { mutableStateOf(false) }
    val selected = selection.orEmpty().filter { id -> shots.any { it.id == id } }

    fun toggle(id: String) {
        selection = if (id in selected) selected - id else selected + id
    }
    StackBackHandler(selection != null) { selection = null }
    StackScaffold(
        topBar = { behavior ->
            if (selection != null) {
                StackSelectionTopAppBar(
                    selected.size,
                    onClose = {
                        onTap(AnalyticsButton.CANCEL)
                        selection = null
                    },
                    actions = listOf(
                        StackAction(
                            stringResource(Res.string.delete_selected_screenshots),
                            StackIcons.Delete,
                            isEnabled = selected.isNotEmpty() && !isDeleting,
                            isDestructive = true,
                        ) {
                            onTap(AnalyticsButton.DELETE)
                            asksToDelete = true
                        },
                    ),
                )
            } else {
                StackTopAppBar(
                    stringResource(Res.string.screenshots_0673),
                    subtitle = set?.let { ScreenshotDisplays.name(it.displayType, ::inches).asString() },
                    onBack = onBack,
                    actions = listOf(
                        StackAction(stringResource(Res.string.select), StackIcons.CheckBox) {
                            onTap(AnalyticsButton.SELECT)
                            selection = emptyList()
                        },
                    ).takeIf { canDelete && shots.isNotEmpty() }.orEmpty(),
                    scrollBehavior = behavior,
                )
            }
        },
        modifier = modifier,
        snackbar = snackbar,
        syncLabel = stringResource(Res.string.android_deleting).takeIf { isDeleting },
    ) { padding ->
        LazyVerticalGrid(
            GridCells.Adaptive(110.dp),
            Modifier.fillMaxSize().padding(horizontal = screenMargin()),
            contentPadding = padding.withExtra(top = Spacing.s, bottom = Spacing.xl),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            itemsIndexed(shots, key = { _, shot -> shot.id }) { index, shot ->
                GridCell(
                    shot,
                    stringResource(Res.string.android_screenshot_position, index + 1, shots.size),
                    isSelected = if (selection == null) null else shot.id in selected,
                    canSelect = canDelete,
                    onClick = {
                        if (selection != null) {
                            toggle(shot.id)
                        } else {
                            onTap(AnalyticsButton.SCREENSHOT)
                            onOpen(index)
                        }
                    },
                    onLongClick = { toggle(shot.id) },
                )
            }
        }
    }
    if (asksToDelete) {
        StackConfirmDialog(
            stringResource(Res.string.delete_screenshots),
            stringResource(Res.string.this_permanently_removes_the_selected, selected.size),
            stringResource(Res.string.delete),
            {
                asksToDelete = false
                selection = null
                onDelete(selected)
            },
            {
                asksToDelete = false
                onTap(AnalyticsButton.CANCEL)
            },
            isDestructive = true,
        )
    }
}

@Composable
private fun GridCell(
    shot: ScreenshotModel,
    label: String,
    isSelected: Boolean?,
    canSelect: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    val ratio = shot.width?.takeIf { it > 0 }?.let { width -> shot.height?.takeIf { it > 0 }?.let { width / it.toFloat() } } ?: PORTRAIT
    Box(
        Modifier
            .aspectRatio(ratio)
            .clip(shape)
            .then(if (isSelected == true) Modifier.border(3.dp, scheme.primary, shape) else Modifier)
            .combinedClickable(
                role = if (isSelected == null) Role.Button else Role.Checkbox,
                onLongClick = onLongClick.takeIf { canSelect },
                onLongClickLabel = stringResource(Res.string.select),
                onClick = onClick,
            ).semantics { if (isSelected != null) selected = isSelected },
    ) {
        ScreenshotThumbnail(shot.imageUrl, label, Modifier.fillMaxSize())
        if (isSelected != null) {
            StackIcon(
                if (isSelected) StackIcons.CheckCircleFilled else StackIcons.RadioButtonUnchecked,
                contentDescription = null,
                Modifier.align(Alignment.TopEnd).padding(Spacing.s).background(scheme.surface, CircleShape),
                tint = if (isSelected) scheme.primary else scheme.onSurfaceVariant,
            )
        }
    }
}

private const val PORTRAIT = 0.46f

@StackScreenPreview
@Composable
private fun GridPreview() =
    PreviewTheme { GridScreen(previewSets.first(), canDelete = true, isDeleting = false, rememberStackSnackbarState(), {}, {}, {}, {}) }
