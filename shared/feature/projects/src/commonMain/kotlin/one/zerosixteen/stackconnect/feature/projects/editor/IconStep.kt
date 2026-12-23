package one.zerosixteen.stackconnect.feature.projects.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.ProjectLookTile
import one.zerosixteen.stackconnect.core.appstoreui.tileColor
import one.zerosixteen.stackconnect.core.designsystem.analytics.LocalAnalyticsTracker
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackColorPicker
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackTooltip
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.iconForSfSymbol
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_project_photo_no_camera_access
import one.zerosixteen.stackconnect.core.resources.blue
import one.zerosixteen.stackconnect.core.resources.color
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.gray
import one.zerosixteen.stackconnect.core.resources.green
import one.zerosixteen.stackconnect.core.resources.orange
import one.zerosixteen.stackconnect.core.resources.pink
import one.zerosixteen.stackconnect.core.resources.projects_icon_apps_empty_message
import one.zerosixteen.stackconnect.core.resources.projects_icon_apps_empty_title
import one.zerosixteen.stackconnect.core.resources.projects_icon_apps_footer
import one.zerosixteen.stackconnect.core.resources.projects_icon_initials
import one.zerosixteen.stackconnect.core.resources.projects_icon_photo_camera
import one.zerosixteen.stackconnect.core.resources.projects_icon_photo_error
import one.zerosixteen.stackconnect.core.resources.projects_icon_photo_footer
import one.zerosixteen.stackconnect.core.resources.projects_icon_photo_library
import one.zerosixteen.stackconnect.core.resources.projects_icon_tab_apps
import one.zerosixteen.stackconnect.core.resources.projects_icon_tab_photo
import one.zerosixteen.stackconnect.core.resources.projects_icon_tab_symbol
import one.zerosixteen.stackconnect.core.resources.projects_icon_title
import one.zerosixteen.stackconnect.core.resources.purple
import one.zerosixteen.stackconnect.core.sync.data.ProjectCandidate
import one.zerosixteen.stackconnect.core.sync.data.ProjectLook
import one.zerosixteen.stackconnect.core.sync.data.ProjectRules
import one.zerosixteen.stackconnect.feature.projects.platform.rememberPhotoSources
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal enum class IconTab(val title: StringResource, val analyticsValue: String) {
    SYMBOL(Res.string.projects_icon_tab_symbol, "symbol"),
    PHOTO(Res.string.projects_icon_tab_photo, "photo"),
    APPS(Res.string.projects_icon_tab_apps, "app"),
}

internal class IconActions(
    val onColor: (StackProjectColor) -> Unit = {},
    val onIcon: (StackProjectIcon) -> Unit = {},
    val onTab: (IconTab) -> Unit = {},
    val onChoosePhoto: () -> Unit = {},
    /** `null` without a camera. */
    val onTakePhoto: (() -> Unit)? = {},
    val onDone: () -> Unit = {},
    val onClose: () -> Unit = {},
)

/** The step of the editor that chooses the icon. Nothing changes in the form before Done. */
@Composable
internal fun IconStep(viewModel: EditorViewModel, state: EditorState, step: EditorStep.Icon) {
    val tracker = LocalAnalyticsTracker.current
    val screen = AnalyticsScreen.PROJECT_ICON_PICKER
    val sources = rememberPhotoSources(viewModel::usePhoto, viewModel::onCameraDenied)
    TrackedScreen(screen) {
        IconDialog(
            state,
            step,
            hasChanges = step.draft != state.icon,
            iconLook(state, step.draft, viewModel.name.text.toString()),
            IconActions(
                onColor = { color -> viewModel.setIcon { it.copy(color = color) } },
                onIcon = { icon -> viewModel.setIcon { it.copy(icon = icon, photo = null) } },
                onTab = {
                    val tab = mapOf(AnalyticsParameterKey.TAB to it.analyticsValue.analytics)
                    tracker?.track(AnalyticsEvent.buttonTap(AnalyticsButton.PROJECT_ICON_TAB, screen, tab))
                },
                onChoosePhoto = {
                    viewModel.tap(AnalyticsButton.CHOOSE_PHOTO, screen)
                    sources.choose()
                },
                onTakePhoto = sources.take?.let { take ->
                    {
                        viewModel.tap(AnalyticsButton.TAKE_PHOTO, screen)
                        take()
                    }
                },
                onDone = viewModel::applyIcon,
                onClose = viewModel::closeStep,
            ),
        )
    }
}

private fun iconLook(state: EditorState, draft: IconDraft, name: String): ProjectLook =
    ProjectRules.look(name.trim(), draft.color, draft.icon, state.links) { item -> state.apps.firstOrNull { it.item == item }?.iconUrl }

@Composable
internal fun IconDialog(state: EditorState, step: EditorStep.Icon, hasChanges: Boolean, look: ProjectLook, actions: IconActions) {
    var tab by rememberSaveable { mutableStateOf(step.draft.tab) }
    StackFormDialog(
        title = stringResource(Res.string.projects_icon_title),
        onClose = actions.onClose,
        confirmText = stringResource(Res.string.done),
        onConfirm = actions.onDone,
        hasChanges = hasChanges,
        isSaving = step.photo == PhotoStatus.READING,
        isNested = true,
    ) { padding ->
        LazyVerticalGrid(
            GridCells.Adaptive(Sizes.minTarget + Spacing.s),
            contentPadding = PaddingValues(
                start = screenMargin(),
                end = screenMargin(),
                top = padding.calculateTopPadding() + Spacing.l,
                bottom = padding.calculateBottomPadding() + Spacing.xl,
            ),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            wide("preview") { Preview(step, look) }
            wide("tabs") {
                val titles = IconTab.entries.associateWith { stringResource(it.title) }
                StackSegmentedChoice(IconTab.entries, tab, titles::getValue, {
                    tab = it
                    actions.onTab(it)
                })
            }
            when (tab) {
                IconTab.SYMBOL -> symbols(step.draft, look, actions)
                IconTab.PHOTO -> wide("photo") { PhotoTab(step, actions) }
                IconTab.APPS -> wide("apps") { AppsTab(state.apps, step.draft, actions) }
            }
        }
    }
}

private fun LazyGridScope.wide(key: String, content: @Composable () -> Unit) =
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { Block(content) }

/** Rows inside the grid have its margins already. */
@Composable
private fun Block(content: @Composable () -> Unit) = CompositionLocalProvider(LocalGroupMargin provides 0.dp) { Column { content() } }

private val IconDraft.tab: IconTab
    get() = when {
        photo != null || icon is StackProjectIcon.Photo -> IconTab.PHOTO
        icon is StackProjectIcon.App -> IconTab.APPS
        else -> IconTab.SYMBOL
    }

@Composable
private fun Preview(step: EditorStep.Icon, look: ProjectLook) = Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    DraftTile(step.draft, look, Sizes.iconHero * 2)
}

private fun LazyGridScope.symbols(draft: IconDraft, look: ProjectLook, actions: IconActions) {
    wide("color") {
        StackSectionHeader(stringResource(Res.string.color))
        val names = StackProjectColor.entries.associateWith { stringResource(it.title) }
        StackColorPicker(
            StackProjectColor.entries,
            draft.color ?: StackProjectColor.ORANGE,
            color = { it.tileColor },
            name = names::getValue,
            onSelect = actions.onColor,
        )
    }
    val hasPhoto = draft.photo != null
    val symbol = (look.content as? ProjectLook.Content.Symbol)?.name.takeIf { !hasPhoto }
    iconSections.forEachIndexed { index, section ->
        wide("section.$index") { StackSectionHeader(stringResource(section.title)) }
        if (index == 0) {
            item(key = "initials") {
                val isSelected = look.content is ProjectLook.Content.Initials && !hasPhoto
                SymbolCell(Res.string.projects_icon_initials, isSelected, { actions.onIcon(StackProjectIcon.Initials) }) {
                    val text = (look.content as? ProjectLook.Content.Initials)?.text ?: INITIALS_SAMPLE
                    Text(text, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        items(section.choices, key = { it.name }) { choice ->
            SymbolCell(choice.title, choice.name == symbol, { actions.onIcon(StackProjectIcon.Symbol(choice.name)) }) {
                StackIcon(iconForSfSymbol(choice.name) ?: StackIcons.LayersFilled, contentDescription = null)
            }
        }
    }
}

/** Stands for the letters of any name, as on iOS. */
private const val INITIALS_SAMPLE = "Aa"

private val StackProjectColor.title: StringResource
    get() = when (this) {
        StackProjectColor.BLUE -> Res.string.blue
        StackProjectColor.GREEN -> Res.string.green
        StackProjectColor.ORANGE -> Res.string.orange
        StackProjectColor.PURPLE -> Res.string.purple
        StackProjectColor.PINK -> Res.string.pink
        StackProjectColor.GRAY -> Res.string.gray
    }

@Composable
private fun SymbolCell(title: StringResource, isSelected: Boolean, onSelect: () -> Unit, content: @Composable () -> Unit) {
    val label = stringResource(title)
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    StackTooltip(label) {
        Box(
            Modifier
                .size(Sizes.minTarget + Spacing.s)
                .clip(shape)
                .background(if (isSelected) colors.secondaryContainer else colors.surfaceContainerHighest)
                .then(if (isSelected) Modifier.border(Spacing.xxs, colors.primary, shape) else Modifier)
                .selectable(isSelected, role = Role.RadioButton, onClick = onSelect)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides if (isSelected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                content = content,
            )
        }
    }
}

@Composable
private fun PhotoTab(step: EditorStep.Icon, actions: IconActions) {
    val isReading = step.photo == PhotoStatus.READING
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m), modifier = Modifier.padding(top = Spacing.l)) {
        StackButton(
            stringResource(Res.string.projects_icon_photo_library),
            actions.onChoosePhoto,
            Modifier.fillMaxWidth(),
            ButtonEmphasis.TONAL,
            icon = StackIcons.PhotoLibrary,
            enabled = !isReading,
        )
        if (actions.onTakePhoto != null) {
            StackButton(
                stringResource(Res.string.projects_icon_photo_camera),
                actions.onTakePhoto,
                Modifier.fillMaxWidth(),
                ButtonEmphasis.TONAL,
                icon = StackIcons.PhotoCamera,
                enabled = !isReading,
            )
        }
        val error = when (step.photo) {
            PhotoStatus.FAILED -> Res.string.projects_icon_photo_error
            PhotoStatus.NO_CAMERA_ACCESS -> Res.string.android_project_photo_no_camera_access
            PhotoStatus.IDLE, PhotoStatus.READING -> null
        }
        if (error != null) StackNoticeRow(stringResource(error), icon = StackIcons.Error, tone = StatusTone.ERROR)
        StackSectionFooter(stringResource(Res.string.projects_icon_photo_footer))
    }
}

@Composable
private fun AppsTab(apps: List<ProjectCandidate>, draft: IconDraft, actions: IconActions) {
    if (apps.isEmpty()) {
        StackEmptyState(
            stringResource(Res.string.projects_icon_apps_empty_title),
            message = stringResource(Res.string.projects_icon_apps_empty_message),
            icon = StackIcons.AppsFilled,
        )
        return
    }
    val picked = (draft.icon as? StackProjectIcon.App)?.item?.takeIf { draft.photo == null }
    Column(Modifier.selectableGroup().padding(top = Spacing.l)) {
        apps.forEachIndexed { index, app ->
            StackRadioRow(
                app.title,
                app.item == picked,
                { actions.onIcon(StackProjectIcon.App(app.item)) },
                subtitle = app.account.name,
                trailing = { StackAppIcon(app.iconUrl) },
                position = RowPosition(index, apps.size),
            )
        }
    }
    StackSectionFooter(stringResource(Res.string.projects_icon_apps_footer))
}
