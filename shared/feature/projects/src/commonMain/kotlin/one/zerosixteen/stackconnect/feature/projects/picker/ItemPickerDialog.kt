package one.zerosixteen.stackconnect.feature.projects.picker

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FilterField
import one.zerosixteen.stackconnect.core.appstoreui.ShowNotices
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.LocalNavigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.add_account
import one.zerosixteen.stackconnect.core.resources.add_an_account_first_its_apps_firebase
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.resources.link_items
import one.zerosixteen.stackconnect.core.resources.loading
import one.zerosixteen.stackconnect.core.resources.no_accounts
import one.zerosixteen.stackconnect.core.resources.no_apps_saved_for_this_account_yet_open
import one.zerosixteen.stackconnect.core.resources.no_firebase_projects_found_for_this
import one.zerosixteen.stackconnect.core.resources.no_repositories_saved_for_this_account
import one.zerosixteen.stackconnect.core.resources.open_this_account_once_to_load_its
import one.zerosixteen.stackconnect.core.resources.private_text
import one.zerosixteen.stackconnect.core.resources.search_apps_projects_and_repositories
import one.zerosixteen.stackconnect.core.sync.data.ProjectCandidate
import one.zerosixteen.stackconnect.feature.projects.common.ProjectItemIcon
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

internal class ItemPickerActions(
    val onToggle: (StackProjectItem) -> Unit = {},
    val onRetry: (accountId: String) -> Unit = {},
    val onAddAccount: () -> Unit = {},
    val onDone: () -> Unit = {},
    val onClose: () -> Unit = {},
)

/** @param session another one starts with [initial] again */
@Composable
internal fun ItemPicker(
    session: String,
    initial: List<StackProjectItem>,
    onDone: (List<StackProjectItem>) -> Unit,
    onClose: () -> Unit,
    isNested: Boolean = false,
) {
    val navigator = LocalNavigator.current
    // It lives with the screen below, so that the selection is still there after an account was added.
    val viewModel = koinViewModel<ItemPickerViewModel>(key = "items.$session") { parametersOf(initial) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    TrackedScreen(viewModel.screen) {
        ItemPickerDialog(
            state,
            ItemPickerActions(
                onToggle = viewModel::toggle,
                onRetry = viewModel::retry,
                onAddAccount = {
                    viewModel.tap(AnalyticsButton.ADD_ACCOUNT)
                    navigator.open(ConnectAccountRoute.choose(ConnectSource.PROJECTS))
                },
                onDone = {
                    viewModel.tap(AnalyticsButton.DONE)
                    onDone(viewModel.state.value.picked)
                },
                onClose = onClose,
            ),
            isNested,
        )
    }
}

@Composable
internal fun ItemPickerDialog(state: ItemPickerState, actions: ItemPickerActions, isNested: Boolean = false) {
    val query = rememberTextFieldState()
    StackFormDialog(
        title = stringResource(Res.string.link_items),
        onClose = actions.onClose,
        confirmText = stringResource(Res.string.done),
        onConfirm = actions.onDone,
        hasChanges = state.hasChanges,
        isNested = isNested,
    ) { padding ->
        when {
            state.isLoading -> {
                StackLoading(Modifier.padding(padding))
            }

            state.sections.isEmpty() -> {
                StackEmptyState(
                    title = stringResource(Res.string.no_accounts),
                    modifier = Modifier.padding(padding),
                    message = stringResource(Res.string.add_an_account_first_its_apps_firebase),
                    icon = StackIcons.AccountCircle,
                    actionText = stringResource(Res.string.add_account),
                    onAction = actions.onAddAccount,
                )
            }

            else -> {
                val text = query.text.toString()
                val isSearching = StackSearch.isActive(text)
                val found = state.sections.map { section ->
                    section.found(text)
                }
                if (isSearching) TrackSearch(text, found.sumOf { it.rows.size })
                LazyColumn(contentPadding = padding) {
                    item(key = "search", contentType = "search") {
                        FilterField(
                            query,
                            stringResource(Res.string.search_apps_projects_and_repositories),
                            Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
                        )
                    }
                    if (!isSearching) item(key = "add", contentType = "add") { AddAccountRow(actions.onAddAccount) }
                    if (isSearching && found.all { it.rows.isEmpty() }) item(key = "nothing") { StackNoResults(text) }
                    found.forEach { section(it, state.picked, isSearching, actions) }
                }
            }
        }
    }
}

/** The name of an account or of its service finds all it has. */
private fun PickerSection.found(query: String): PickerSection {
    if (StackSearch.matches(query, account.name, account.providerType.style.name)) return this
    return copy(rows = StackSearch.filter(rows, query) { listOf(it.title, it.detail) })
}

@Composable
private fun AddAccountRow(onClick: () -> Unit) = StackListRow(
    stringResource(Res.string.add_account),
    leading = { StackIcon(StackIcons.Add, contentDescription = null) },
    onClick = onClick,
)

private fun LazyListScope.section(
    section: PickerSection,
    picked: List<StackProjectItem>,
    isSearching: Boolean,
    actions: ItemPickerActions,
) {
    if (isSearching && section.rows.isEmpty()) return
    val id = section.account.id
    item(key = "header.$id", contentType = "header") {
        StackSectionHeader("${section.account.providerType.style.name} · ${section.account.name}")
    }
    stackGroup(section.rows, key = { it.item.toString() }) { row, position -> CandidateRow(row, row.item in picked, position, actions) }
    item(key = "status.$id", contentType = "status") {
        when (val status = section.status) {
            PickerSection.Status.Loading -> StackProgress(
                stringResource(Res.string.loading),
                Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
            )

            is PickerSection.Status.Failed -> StackInlineError(
                status.text.asString(),
                Modifier.padding(horizontal = screenMargin()),
                onRetry = { actions.onRetry(id) },
            )

            PickerSection.Status.Loaded -> if (section.rows.isEmpty()) {
                StackPlaceholderRow(stringResource(section.account.providerType.emptyText), Modifier.padding(horizontal = screenMargin()))
            }
        }
    }
}

private val ProviderType.emptyText: StringResource
    get() = when (this) {
        ProviderType.APPLE, ProviderType.GOOGLE_PLAY, ProviderType.UNKNOWN -> Res.string.no_apps_saved_for_this_account_yet_open
        ProviderType.FIREBASE -> Res.string.no_firebase_projects_found_for_this
        ProviderType.GITHUB, ProviderType.GITLAB, ProviderType.AZURE_DEV_OPS -> Res.string.no_repositories_saved_for_this_account
    }

@Composable
private fun CandidateRow(row: ProjectCandidate, isPicked: Boolean, position: RowPosition, actions: ItemPickerActions) = StackCheckRow(
    row.title.ifEmpty { row.detail.orEmpty() },
    isPicked,
    { actions.onToggle(row.item) },
    subtitle = if (row.isMissing) stringResource(Res.string.open_this_account_once_to_load_its) else row.detail,
    leading = { ProjectItemIcon(row) },
    trailing = if (row.isPrivate) {
        {
            StackIcon(
                StackIcons.Lock,
                stringResource(Res.string.private_text),
                size = Sizes.iconInText,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        null
    },
    position = position,
)
