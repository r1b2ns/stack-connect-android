package one.zerosixteen.stackconnect.feature.code.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackMonogramTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepositorySearchSort
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostCapability
import one.zerosixteen.stackconnect.core.providers.codehosts.capabilities
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_home_stars
import one.zerosixteen.stackconnect.core.resources.code_repositories_global_empty
import one.zerosixteen.stackconnect.core.resources.code_repositories_global_footer_github
import one.zerosixteen.stackconnect.core.resources.code_repositories_global_footer_gitlab
import one.zerosixteen.stackconnect.core.resources.code_repositories_global_title
import one.zerosixteen.stackconnect.core.resources.code_repositories_in_this_account
import one.zerosixteen.stackconnect.core.resources.code_repositories_no_match
import one.zerosixteen.stackconnect.core.resources.code_repositories_sort_best_match
import one.zerosixteen.stackconnect.core.resources.code_repositories_sort_label
import one.zerosixteen.stackconnect.core.resources.code_repositories_sort_most_stars
import one.zerosixteen.stackconnect.core.resources.code_repositories_sort_recently_updated
import one.zerosixteen.stackconnect.core.resources.code_repositories_watching_badge
import one.zerosixteen.stackconnect.core.resources.repositories_1e32
import one.zerosixteen.stackconnect.core.resources.search_repositories
import one.zerosixteen.stackconnect.feature.code.browsing.RepositoryItem
import one.zerosixteen.stackconnect.feature.code.browsing.RepositoryRow
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.compact
import one.zerosixteen.stackconnect.feature.code.refs.with
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Finds in the list that shows as one types, and in the whole host a moment later where it can be searched. */
@Composable
internal fun RepositorySearch(state: RepositoryListState, search: HostSearchState, actions: RepositoryListActions) {
    val query = rememberTextFieldState()
    LaunchedEffect(query) { snapshotFlow { query.text.toString() }.collect(actions.onSearch) }
    StackSearchBar(query, stringResource(Res.string.search_repositories), Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val found = if (text.isEmpty()) emptyList() else state.rows.filter { it.matches(text) }

        fun open(id: String) {
            close()
            actions.onOpen(id)
        }
        TrackSearch(text, found.size)
        if (text.isNotEmpty()) SearchResults(state, search, found, actions, ::open)
    }
}

@Composable
private fun SearchResults(
    state: RepositoryListState,
    search: HostSearchState,
    found: List<RepositoryRow>,
    actions: RepositoryListActions,
    onOpen: (String) -> Unit,
) {
    val searchesHost = CodeHostCapability.REPOSITORY_SEARCH in state.host.capabilities
    val scope = stringResource(if (state.scope == RepositoryScope.MINE) Res.string.repositories_1e32 else state.scope.title)
    LazyColumn {
        item(key = "own", contentType = "header") {
            StackSectionHeader(if (searchesHost) stringResource(Res.string.code_repositories_in_this_account, scope) else scope)
        }
        items(found, key = RepositoryRow::id, contentType = { "row" }) { row -> RepositoryItem(row, onOpen = { onOpen(row.id) }) }
        if (found.isEmpty()) {
            item(key = "no match") {
                StackPlaceholderRow(stringResource(Res.string.code_repositories_no_match), Modifier.padding(horizontal = screenMargin()))
            }
        }
        if (!searchesHost) return@LazyColumn
        item(key = "host", contentType = "header") { HostHeader(state, search.sort, actions.onSort) }
        items(search.results, key = { "host ${it.id}" }, contentType = { "found" }) { repository ->
            if (search.hasMore && repository == search.results.last()) LaunchedEffect(repository.id) { actions.onMoreResults() }
            FoundRow(repository, onOpen = { onOpen(repository.id) })
        }
        item(key = "host state") { HostSearchFooter(state.host, search, actions.onRetrySearch) }
    }
}

@Composable
private fun HostHeader(state: RepositoryListState, sort: CodeRepositorySearchSort, onSort: (CodeRepositorySearchSort) -> Unit) {
    val name =
        state.location.takeIf { state.host == CodeHostKind.GITLAB && it != GITLAB_COM }
            ?: if (state.host == CodeHostKind.GITLAB) "GitLab.com" else state.host.displayName
    StackSectionHeader(stringResource(Res.string.code_repositories_global_title, name)) {
        var isOpen by remember { mutableStateOf(false) }
        val label = stringResource(Res.string.code_repositories_sort_label)
        val current = stringResource(sort.title)
        Box {
            StackButton(
                current,
                { isOpen = true },
                Modifier.semantics { contentDescription = "$label: $current" },
                emphasis = ButtonEmphasis.TEXT,
                icon = StackIcons.SwapVert,
            )
            StackMenu(
                isOpen,
                onDismiss = { isOpen = false },
                listOf(
                    CodeRepositorySearchSort.entries.map { StackAction(stringResource(it.title), isChecked = it == sort) { onSort(it) } },
                ),
            )
        }
    }
}

@Composable
private fun HostSearchFooter(host: CodeHostKind, search: HostSearchState, onRetry: () -> Unit) = Column {
    when {
        search.isLoading -> {
            StackLoading(Modifier.fillMaxWidth().padding(Spacing.l))
        }

        search.problem != null -> {
            ProblemRow(search.problem, Modifier.padding(horizontal = screenMargin()), onRetry)
        }

        search.results.isEmpty() -> {
            StackPlaceholderRow(stringResource(Res.string.code_repositories_global_empty), Modifier.padding(horizontal = screenMargin()))
        }
    }
    StackSectionFooter(
        stringResource(
            if (host ==
                CodeHostKind.GITLAB
            ) {
                Res.string.code_repositories_global_footer_gitlab
            } else {
                Res.string.code_repositories_global_footer_github
            },
        ),
    )
}

@Composable
private fun FoundRow(repository: FoundRepository, onOpen: () -> Unit) = StackRow(
    action = RowAction.Click(onClick = onOpen),
    leading = { StackMonogramTile(repository.name.take(1).uppercase(), repositoryColor(repository.name)) },
    trailing = if (repository.isWatched) {
        { StackIcon(StackIcons.Visibility, stringResource(Res.string.code_repositories_watching_badge)) }
    } else {
        null
    },
    supporting = {
        val stars = repository.stars?.compact()
        val description = stars?.let { stringResource(Res.string.code_home_stars, it) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(repository.owner)
            if (stars != null) {
                Row(
                    Modifier.clearAndSetSemantics { contentDescription = description.orEmpty() },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StackIcon(StackIcons.StarFilled, contentDescription = null, size = Sizes.iconInText.scaledWithText())
                    Text(stars)
                }
            }
            repository.language?.let { Text(it) }
        }
    },
) { Text(repository.name) }

/** Picked from the name, so it never changes. */
internal fun repositoryColor(name: String): Color = with(TileColors) {
    listOf(orange, blue, indigo, purple, teal, pink, green, gray)
}.let { colors -> colors[name.codePoints().sum() % colors.size] }

private val CodeRepositorySearchSort.title: StringResource
    get() = when (this) {
        CodeRepositorySearchSort.BEST_MATCH -> Res.string.code_repositories_sort_best_match
        CodeRepositorySearchSort.MOST_STARS -> Res.string.code_repositories_sort_most_stars
        CodeRepositorySearchSort.RECENTLY_UPDATED -> Res.string.code_repositories_sort_recently_updated
    }

private const val GITLAB_COM = "gitlab.com"
