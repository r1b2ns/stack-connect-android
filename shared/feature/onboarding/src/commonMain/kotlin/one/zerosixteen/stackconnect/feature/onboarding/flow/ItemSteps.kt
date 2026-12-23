package one.zerosixteen.stackconnect.feature.onboarding.flow

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.apps_firebase_projects_and_repositories
import one.zerosixteen.stackconnect.core.resources.bundle_id_registered
import one.zerosixteen.stackconnect.core.resources.grouped_by_the_account_or_organization
import one.zerosixteen.stackconnect.core.resources.link_items
import one.zerosixteen.stackconnect.core.resources.new_project_of_4
import one.zerosixteen.stackconnect.core.resources.no_items_match
import one.zerosixteen.stackconnect.core.resources.no_items_yet_your_accounts_are_still
import one.zerosixteen.stackconnect.core.resources.now_row_private
import one.zerosixteen.stackconnect.core.resources.of_selected
import one.zerosixteen.stackconnect.core.resources.onboarding_connect_topic_code
import one.zerosixteen.stackconnect.core.resources.onboarding_project_items_added_by_you
import one.zerosixteen.stackconnect.core.resources.onboarding_project_items_all
import one.zerosixteen.stackconnect.core.resources.onboarding_project_items_deselect_all
import one.zerosixteen.stackconnect.core.resources.onboarding_project_items_select_all
import one.zerosixteen.stackconnect.core.resources.onboarding_project_items_suggested
import one.zerosixteen.stackconnect.core.resources.same_bundle_id
import one.zerosixteen.stackconnect.core.resources.same_package
import one.zerosixteen.stackconnect.core.resources.search_by_name_or_identifier
import one.zerosixteen.stackconnect.core.resources.similar_name
import one.zerosixteen.stackconnect.core.resources.variant_check_it
import one.zerosixteen.stackconnect.core.sync.data.SuggestionReason
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ItemsStep(state: OnboardingUiState, actions: OnboardingActions) {
    val groups = ItemGroup.entries.map { group -> group to state.rows.count { it.group == group } }.filter { it.second > 0 }
    val suggested = state.suggestedRows
    val added = state.addedRows
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = Spacing.l)) {
        item("header") {
            StackStepHeader(
                stringResource(Res.string.link_items),
                Modifier.padding(horizontal = screenMargin()).padding(bottom = Spacing.l),
                eyebrow = stringResource(Res.string.new_project_of_4, 3),
                message = stringResource(Res.string.apps_firebase_projects_and_repositories),
            )
        }
        if (groups.isEmpty()) item("empty") { StackPlaceholderRow(stringResource(Res.string.no_items_yet_your_accounts_are_still)) }
        if (suggested.isNotEmpty()) {
            item("suggested") { StackSectionHeader(stringResource(Res.string.onboarding_project_items_suggested)) }
            stackGroup(suggested, key = { "s-${it.item}" }) { row, position -> ItemRow(row, state, position, actions.onItem) }
        }
        if (added.isNotEmpty()) {
            item("added") { StackSectionHeader(stringResource(Res.string.onboarding_project_items_added_by_you)) }
            stackGroup(added, key = { "a-${it.item}" }) { row, position -> ItemRow(row, state, position, actions.onItem) }
        }
        if (groups.isNotEmpty() && (suggested.isNotEmpty() || added.isNotEmpty())) {
            item("all") { StackSectionHeader(stringResource(Res.string.onboarding_project_items_all)) }
        }
        stackGroup(groups, key = { it.first.name }) { (group, count), position ->
            val selected = state.draft.items.count { it.provider.group == group }
            StackListRow(
                group.title,
                subtitle = if (selected > 0) stringResource(Res.string.of_selected, selected, count) else itemCount(count),
                leading = { GroupIcon(group) },
                onClick = { actions.onGroup(group) },
                position = position,
            )
        }
    }
}

@Composable
internal fun GroupItemsStep(group: ItemGroup, state: OnboardingUiState, search: TextFieldState, actions: OnboardingActions) {
    val rows = state.rows.filter { it.group == group }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = Spacing.l)) {
        item("header") {
            StackStepHeader(
                group.title,
                Modifier.padding(horizontal = screenMargin()).padding(bottom = Spacing.l),
                message = stringResource(Res.string.grouped_by_the_account_or_organization),
            )
        }
        if (rows.size > SEARCH_FROM) {
            item("search") {
                StackSearchBar(search, stringResource(Res.string.search_by_name_or_identifier)) { _ ->
                    val query = search.text.toString()
                    val found = rows.byCompany(query)
                    TrackSearch(query, found.sumOf { it.rows.size })
                    if (found.isEmpty()) {
                        StackPlaceholderRow(stringResource(Res.string.no_items_match, query))
                    } else {
                        LazyColumn { companies(found, state, actions) }
                    }
                }
            }
        }
        companies(rows.byCompany(query = ""), state, actions)
    }
}

private fun LazyListScope.companies(companies: List<Company>, state: OnboardingUiState, actions: OnboardingActions) =
    companies.forEach { company ->
        item("c-${company.name}") {
            val isAll = company.rows.all { it.item in state.draft.items }
            StackSectionHeader(company.name) {
                val text = if (isAll) Res.string.onboarding_project_items_deselect_all else Res.string.onboarding_project_items_select_all
                StackButton(
                    stringResource(text),
                    onClick = { actions.onCompany(company, !isAll) },
                    emphasis = ButtonEmphasis.TEXT,
                    size = ButtonSize.EXTRA_SMALL,
                )
            }
        }
        stackGroup(company.rows, key = { "i-${it.item}" }) { row, position ->
            StackCheckRow(
                row.candidate.title,
                isChecked = row.item in state.draft.items,
                onChange = { actions.onItem(row.item) },
                subtitle = row.identifier,
                leading = { ItemIcon(row) },
                trailing = row.lock,
                position = position,
            )
        }
    }

@Composable
private fun ItemRow(
    row: ProjectItemRow,
    state: OnboardingUiState,
    position: RowPosition,
    onItem: (StackProjectItem) -> Unit,
) {
    val reason = state.draft.reason(row.item)?.let { stringResource(it.title) }
    StackCheckRow(
        row.candidate.title,
        isChecked = row.item in state.draft.items,
        onChange = { onItem(row.item) },
        subtitle = listOfNotNull(reason, row.subtitle).joinToString("\n"),
        leading = { ItemIcon(row) },
        trailing = row.lock,
        position = position,
    )
}

internal val ProjectItemRow.subtitle: String get() = listOfNotNull(candidate.account.name, identifier).joinToString(" · ")

/** The mark of a private repository. */
internal val ProjectItemRow.lock: (@Composable () -> Unit)?
    get() = if (candidate.isPrivate) {
        {
            StackIcon(
                StackIcons.LockFilled,
                contentDescription = stringResource(Res.string.now_row_private),
                size = Sizes.iconInText,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        null
    }

@Composable
internal fun ItemIcon(row: ProjectItemRow) = when (row.item) {
    is StackProjectItem.AppStoreApp, is StackProjectItem.GooglePlayApp -> StackAppIcon(row.candidate.iconUrl)
    else -> StackProviderTile(row.candidate.account.providerType, size = 40.dp)
}

@Composable
private fun GroupIcon(group: ItemGroup) = when (group) {
    ItemGroup.APP_STORE -> StackProviderTile(ProviderType.APPLE)
    ItemGroup.GOOGLE_PLAY -> StackProviderTile(ProviderType.GOOGLE_PLAY)
    ItemGroup.FIREBASE -> StackProviderTile(ProviderType.FIREBASE)
    ItemGroup.CODE -> StackIconTile(StackIcons.Code, TileColors.indigo)
}

internal val ItemGroup.title: String
    @Composable
    get() = when (this) {
        ItemGroup.APP_STORE -> ProviderType.APPLE.style.name
        ItemGroup.GOOGLE_PLAY -> ProviderType.GOOGLE_PLAY.style.name
        ItemGroup.FIREBASE -> ProviderType.FIREBASE.style.name
        ItemGroup.CODE -> stringResource(Res.string.onboarding_connect_topic_code)
    }

private val SuggestionReason.title: StringResource
    get() = when (this) {
        SuggestionReason.SAME_BUNDLE_ID -> Res.string.same_bundle_id
        SuggestionReason.SAME_PACKAGE -> Res.string.same_package
        SuggestionReason.REGISTERED_APP -> Res.string.bundle_id_registered
        SuggestionReason.SIMILAR_NAME -> Res.string.similar_name
        SuggestionReason.VARIANT -> Res.string.variant_check_it
    }

/** With this many items they can be read without a search. */
private const val SEARCH_FROM = 8
