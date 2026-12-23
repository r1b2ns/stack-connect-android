package one.zerosixteen.stackconnect.feature.onboarding.flow

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.drop
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackColorDot
import one.zerosixteen.stackconnect.core.designsystem.component.StackColorPicker
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.a_project_has_no_environments_to_keep
import one.zerosixteen.stackconnect.core.resources.a_project_puts_one_products_pieces
import one.zerosixteen.stackconnect.core.resources.a_project_puts_one_products_pieces_f302
import one.zerosixteen.stackconnect.core.resources.android_app
import one.zerosixteen.stackconnect.core.resources.blue
import one.zerosixteen.stackconnect.core.resources.color
import one.zerosixteen.stackconnect.core.resources.description
import one.zerosixteen.stackconnect.core.resources.enter_a_name_for_the_project
import one.zerosixteen.stackconnect.core.resources.example_checkout_app
import one.zerosixteen.stackconnect.core.resources.find_it_in_projects_have_another_product
import one.zerosixteen.stackconnect.core.resources.firebase_project
import one.zerosixteen.stackconnect.core.resources.gray
import one.zerosixteen.stackconnect.core.resources.green
import one.zerosixteen.stackconnect.core.resources.group_everything_by_product
import one.zerosixteen.stackconnect.core.resources.ios_app
import one.zerosixteen.stackconnect.core.resources.is_ready
import one.zerosixteen.stackconnect.core.resources.name_your_project
import one.zerosixteen.stackconnect.core.resources.new_project_of_4
import one.zerosixteen.stackconnect.core.resources.no_matching_items_found_across_your
import one.zerosixteen.stackconnect.core.resources.onboarding_from_backup_count
import one.zerosixteen.stackconnect.core.resources.onboarding_project_review_title
import one.zerosixteen.stackconnect.core.resources.onboarding_projects_back_message
import one.zerosixteen.stackconnect.core.resources.onboarding_projects_back_title
import one.zerosixteen.stackconnect.core.resources.orange
import one.zerosixteen.stackconnect.core.resources.pink
import one.zerosixteen.stackconnect.core.resources.project_name
import one.zerosixteen.stackconnect.core.resources.projects_description_placeholder
import one.zerosixteen.stackconnect.core.resources.purple
import one.zerosixteen.stackconnect.core.resources.start_from_what_you_have
import one.zerosixteen.stackconnect.core.resources.suggestions
import one.zerosixteen.stackconnect.core.resources.text_2_repositories
import one.zerosixteen.stackconnect.core.resources.the_project_gets_its_own_dashboard_and
import one.zerosixteen.stackconnect.core.resources.these_items_look_like_the_same_product
import one.zerosixteen.stackconnect.core.resources.you_can_create_projects_once_you_connect
import one.zerosixteen.stackconnect.core.sync.data.ProjectSuggestion
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ProjectsStep(state: OnboardingUiState) = StepColumn {
    val hasRestored = state.restoredProjects.isNotEmpty()
    StackIconTile(StackIcons.FolderFilled, TileColors.orange, Modifier.padding(top = Spacing.l), size = PROJECTS_HERO)
    val explanation = if (state.hasGooglePlay) {
        Res.string.a_project_puts_one_products_pieces
    } else {
        Res.string.a_project_puts_one_products_pieces_f302
    }
    StackStepHeader(
        stringResource(if (hasRestored) Res.string.onboarding_projects_back_title else Res.string.group_everything_by_product),
        message = stringResource(if (hasRestored) Res.string.onboarding_projects_back_message else explanation),
    )
    if (hasRestored) {
        Column {
            StackSectionHeader(stringResource(Res.string.onboarding_from_backup_count, state.restoredProjects.size))
            ProjectRows(state.restoredProjects)
        }
        return@StepColumn
    }
    StackCard(title = stringResource(Res.string.example_checkout_app)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            StackTag(stringResource(Res.string.ios_app))
            if (state.hasGooglePlay) StackTag(stringResource(Res.string.android_app))
            StackTag(stringResource(Res.string.firebase_project))
            StackTag(stringResource(Res.string.text_2_repositories))
        }
    }
    if (state.accounts.isEmpty()) StackNoticeRow(stringResource(Res.string.you_can_create_projects_once_you_connect))
}

@Composable
private fun ProjectRows(projects: List<OnboardingProject>) = Column {
    projects.forEachIndexed { index, project ->
        StackListRow(
            project.name,
            value = itemCount(project.itemCount),
            leading = { StackColorDot(project.color.color) },
            position = RowPosition(index, projects.size),
        )
    }
}

@Composable
internal fun SuggestionsStep(suggestions: List<ProjectSuggestion>, onSelect: (ProjectSuggestion) -> Unit) = StepColumn {
    StackStepHeader(
        stringResource(Res.string.start_from_what_you_have),
        eyebrow = stringResource(Res.string.new_project_of_4, 1),
        message = stringResource(Res.string.these_items_look_like_the_same_product),
    )
    if (suggestions.isEmpty()) {
        StackNoticeRow(stringResource(Res.string.no_matching_items_found_across_your))
        return@StepColumn
    }
    StackSectionHeader(stringResource(Res.string.suggestions))
    suggestions.forEach { suggestion ->
        StackCard(title = suggestion.name, subtitle = itemCount(suggestion.items.size), onClick = { onSelect(suggestion) }) {
            suggestion.items.forEach { (candidate) ->
                Row(
                    Modifier.padding(vertical = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    StackProviderTile(candidate.account.providerType, size = Sizes.iconSmall, isDecorative = false)
                    Text(candidate.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
internal fun NameStep(state: OnboardingUiState, name: TextFieldState, actions: OnboardingActions) = StepColumn {
    StackStepHeader(stringResource(Res.string.name_your_project), eyebrow = stringResource(Res.string.new_project_of_4, 2))
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (name.text.isEmpty()) focus.requestFocus() }
    NameField(name, state.isNameMissing, actions.onNameChanged, Modifier.focusRequester(focus), actions.onPrimary)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(stringResource(Res.string.color), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
        val names = StackProjectColor.entries.associateWith { stringResource(it.title) }
        StackColorPicker(StackProjectColor.entries, state.draft.color, { it.color }, names::getValue, actions.onColor)
    }
    StackSectionFooter(stringResource(Res.string.a_project_has_no_environments_to_keep))
}

@Composable
private fun NameField(
    name: TextFieldState,
    isMissing: Boolean,
    onChange: () -> Unit,
    modifier: Modifier = Modifier,
    onNext: (() -> Unit)? = null,
) {
    val changed by rememberUpdatedState(onChange)
    LaunchedEffect(name) { snapshotFlow { name.text.toString() }.drop(1).collect { changed() } }
    StackTextField(
        name,
        stringResource(Res.string.project_name),
        modifier.fillMaxWidth(),
        errorText = stringResource(Res.string.enter_a_name_for_the_project).takeIf { isMissing },
        limit = StackProject.MAX_NAME_LENGTH,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = if (onNext == null) ImeAction.Done else ImeAction.Next,
        ),
        onImeAction = onNext,
    )
}

@Composable
internal fun ReviewStep(state: OnboardingUiState, fields: OnboardingFields, onNameChanged: () -> Unit) = StepColumn {
    val rows = state.draft.items.mapNotNull { item -> state.rows.firstOrNull { it.item == item } }
    StackStepHeader(
        stringResource(Res.string.onboarding_project_review_title),
        eyebrow = stringResource(Res.string.new_project_of_4, 4),
        message = itemCount(state.draft.items.size),
    )
    NameField(fields.name, state.isNameMissing, onNameChanged)
    StackTextField(
        fields.description,
        stringResource(Res.string.description),
        Modifier.fillMaxWidth(),
        supportingText = stringResource(Res.string.projects_description_placeholder),
        minLines = 3,
        maxLines = 5,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
    )
    ItemGroup.entries.forEach { group ->
        val items = rows.filter { it.group == group }
        if (items.isNotEmpty()) {
            Column {
                StackSectionHeader(group.title)
                items.forEachIndexed { index, row ->
                    StackListRow(
                        row.candidate.title,
                        subtitle = row.subtitle,
                        leading = { ItemIcon(row) },
                        trailing = row.lock,
                        position = RowPosition(index, items.size),
                    )
                }
            }
        }
    }
    StackSectionFooter(stringResource(Res.string.the_project_gets_its_own_dashboard_and))
}

/** @param projects the ones made here, the last of them just now */
@Composable
internal fun CreatedStep(projects: List<OnboardingProject>) = StepColumn {
    val project = projects.lastOrNull() ?: return@StepColumn
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(project.id) { haptics.performHapticFeedback(HapticFeedbackType.Confirm) }
    StackIconTile(StackIcons.Check, project.color.color, Modifier.padding(top = Spacing.l), size = PROJECTS_HERO)
    StackStepHeader(
        stringResource(Res.string.is_ready, project.name),
        message = stringResource(Res.string.find_it_in_projects_have_another_product),
    )
    ProjectRows(projects)
}

internal val StackProjectColor.color: Color
    get() = when (this) {
        StackProjectColor.BLUE -> TileColors.blue
        StackProjectColor.GREEN -> TileColors.green
        StackProjectColor.ORANGE -> TileColors.orange
        StackProjectColor.PURPLE -> TileColors.purple
        StackProjectColor.PINK -> TileColors.pink
        StackProjectColor.GRAY -> TileColors.gray
    }

private val StackProjectColor.title: StringResource
    get() = when (this) {
        StackProjectColor.BLUE -> Res.string.blue
        StackProjectColor.GREEN -> Res.string.green
        StackProjectColor.ORANGE -> Res.string.orange
        StackProjectColor.PURPLE -> Res.string.purple
        StackProjectColor.PINK -> Res.string.pink
        StackProjectColor.GRAY -> Res.string.gray
    }

private val PROJECTS_HERO = 72.dp

@StackScreenPreview
@Composable
private fun ProjectsPreview() = PreviewTheme {
    OnboardingScreen(OnboardingUiState(OnboardingStep.Projects, isLoaded = true), OnboardingFields(), OnboardingActions())
}
