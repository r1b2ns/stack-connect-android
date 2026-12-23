package one.zerosixteen.stackconnect.feature.code.list

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackSwipeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.hidden_repositories
import one.zerosixteen.stackconnect.core.resources.hidden_repositories_will_appear_here
import one.zerosixteen.stackconnect.core.resources.hide_item_action_show
import one.zerosixteen.stackconnect.core.resources.no_hidden_repositories
import one.zerosixteen.stackconnect.core.resources.now_card_undo
import one.zerosixteen.stackconnect.core.resources.repository_visible_again
import one.zerosixteen.stackconnect.core.resources.search_repositories
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryRepository
import one.zerosixteen.stackconnect.feature.code.browsing.RepositoryItem
import one.zerosixteen.stackconnect.feature.code.browsing.RepositoryRow
import one.zerosixteen.stackconnect.feature.code.browsing.previewRepositories
import one.zerosixteen.stackconnect.feature.code.browsing.toRow
import one.zerosixteen.stackconnect.feature.code.common.CodeViewModel
import one.zerosixteen.stackconnect.feature.code.history.summary
import org.jetbrains.compose.resources.stringResource

@Immutable
data class HiddenRepositoriesState(val isLoading: Boolean = true, val rows: List<RepositoryRow> = emptyList())

/** The repositories the user hid. Nothing is asked of the host. */
class HiddenRepositoriesViewModel(accountId: String, private val repositories: CodeRepositoryRepository, tracker: AnalyticsTracker) :
    CodeViewModel(tracker, AnalyticsScreen.ARCHIVED_CODE_REPOSITORIES, accountId) {
    val state: StateFlow<HiddenRepositoriesState> = repositories
        .observe(accountId)
        .map { items ->
            HiddenRepositoriesState(
                isLoading = false,
                rows = items.filter { it.isArchived }.map { it.repository.toRow(it.summary, it.isFavorite) },
            )
        }.stateIn(viewModelScope, whileShown, HiddenRepositoriesState())

    fun showAgain(id: String) {
        tap(AnalyticsButton.UNARCHIVE)
        viewModelScope.launch {
            if (repositories.setArchived(accountId, id, false).getOrNull() != true) return@launch
            trackToggle(AnalyticsAction.TOGGLE_ARCHIVE, isOn = false)
            offer(UiText.of(Res.string.repository_visible_again), UiText.of(Res.string.now_card_undo)) { hide(id) }
        }
    }

    private fun hide(id: String) {
        viewModelScope.launch {
            if (repositories.setArchived(accountId, id, true).getOrNull() == true) trackToggle(AnalyticsAction.TOGGLE_ARCHIVE, isOn = true)
        }
    }
}

@Composable
internal fun HiddenRepositoriesScreen(
    state: HiddenRepositoriesState,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onShow: (String) -> Unit,
    snackbar: StackSnackbarState,
) = StackScaffold(
    topBar = { StackTopAppBar(stringResource(Res.string.hidden_repositories), onBack = onBack, scrollBehavior = it) },
    snackbar = snackbar,
) { padding ->
    when {
        state.isLoading -> {
            StackLoading(Modifier.padding(padding))
        }

        state.rows.isEmpty() -> {
            StackEmptyState(
                stringResource(Res.string.no_hidden_repositories),
                Modifier.padding(padding),
                message = stringResource(Res.string.hidden_repositories_will_appear_here),
                icon = StackIcons.VisibilityOff,
            )
        }

        else -> {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
                item(key = "search") { SimpleRepositorySearch(state.rows, onOpen) }
                stackGroup(state.rows, key = RepositoryRow::id) { row, position ->
                    val show = StackAction(stringResource(Res.string.hide_item_action_show), StackIcons.Visibility) { onShow(row.id) }
                    StackSwipeRow(endAction = show) {
                        RepositoryItem(
                            row,
                            onOpen = { onOpen(row.id) },
                            position = position,
                            actions = listOf(listOf(show)),
                            trailing = { StackIconButton(StackIcons.Visibility, show.label, show.onClick) },
                        )
                    }
                }
            }
        }
    }
}

/** Finds in a list that is already on screen. */
@Composable
internal fun SimpleRepositorySearch(rows: List<RepositoryRow>, onOpen: (String) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_repositories), Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val found = if (text.isEmpty()) emptyList() else rows.filter { it.matches(text) }
        TrackSearch(text, found.size)
        if (text.isNotEmpty() && found.isEmpty()) StackNoResults(text)
        LazyColumn {
            items(found, key = RepositoryRow::id) { row ->
                RepositoryItem(row, onOpen = {
                    close()
                    onOpen(row.id)
                })
            }
        }
    }
}

@StackScreenPreview
@Composable
private fun HiddenRepositoriesPreview() = PreviewTheme {
    HiddenRepositoriesScreen(HiddenRepositoriesState(isLoading = false, previewRepositories), {}, {}, {}, rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun NoHiddenRepositoriesPreview() = PreviewTheme {
    HiddenRepositoriesScreen(HiddenRepositoriesState(isLoading = false), {}, {}, {}, rememberStackSnackbarState())
}
