package one.zerosixteen.stackconnect.feature.code.list

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_repositories_import_action
import one.zerosixteen.stackconnect.core.resources.code_repositories_import_toast
import one.zerosixteen.stackconnect.core.resources.code_repositories_not_imported_empty_message
import one.zerosixteen.stackconnect.core.resources.code_repositories_not_imported_empty_title
import one.zerosixteen.stackconnect.core.resources.code_repositories_not_imported_footer
import one.zerosixteen.stackconnect.core.resources.code_repositories_not_imported_title
import one.zerosixteen.stackconnect.core.resources.open_ed07
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryRepository
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryScope
import one.zerosixteen.stackconnect.feature.code.browsing.CiState
import one.zerosixteen.stackconnect.feature.code.browsing.RepositoryItem
import one.zerosixteen.stackconnect.feature.code.browsing.RepositoryRow
import one.zerosixteen.stackconnect.feature.code.browsing.previewRepositories
import one.zerosixteen.stackconnect.feature.code.browsing.toRow
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.CodeViewModel
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.changesOfToken
import one.zerosixteen.stackconnect.feature.code.refs.with
import org.jetbrains.compose.resources.stringResource

@Immutable
data class NotImportedState(
    val part: Part<List<RepositoryRow>> = Part(),
    /** Being added to the account. */
    val importing: Set<String> = emptySet(),
)

/** What the token reaches and the user left out. It is always asked for: nothing of it is stored. */
class NotImportedRepositoriesViewModel(
    accountId: String,
    private val accounts: AccountRepository,
    private val repositories: CodeRepositoryRepository,
    private val hosts: CodeHosts,
    secrets: SecretStore,
    tracker: AnalyticsTracker,
) : CodeViewModel(tracker, AnalyticsScreen.NOT_IMPORTED_CODE_REPOSITORIES, accountId) {
    private val reachable = MutableStateFlow(Part<List<CodeRepository>>())
    private val importing = MutableStateFlow<Set<String>>(emptySet())

    /** Two imports at once would each write the scope the other changed. */
    private val imports = Mutex()

    /** To open what was just imported. */
    private val openings = Channel<String>(Channel.BUFFERED)
    val opening: Flow<String> = openings.receiveAsFlow()

    val state: StateFlow<NotImportedState> = combine(accounts.observe(accountId), reachable, importing) { account, all, importing ->
        val rows = all.value?.let { list ->
            CodeRepositoryScope.notImported(list, account?.appsBundles).map { it.toRow(isImported = false) }
        }
        NotImportedState(Part(rows, all.isLoading, all.problem), importing)
    }.stateIn(viewModelScope, whileShown, NotImportedState())

    init {
        load()
        viewModelScope.launch { secrets.changesOfToken(accountId).collect { load() } }
    }

    fun load() {
        viewModelScope.launch {
            reachable.update { it.loading() }
            val host = accounts.find(accountId)?.providerType.host
            val outcome = repositories.reachable(accountId).onSuccess { all -> all.forEach { hosts.remember(accountId, it) } }
            reachable.update { it.with(outcome, host) }
        }
    }

    fun import(id: String) {
        val all = reachable.value.value ?: return
        val repository = all.firstOrNull { it.id == id } ?: return
        if (id in importing.getAndUpdate { it + id }) return
        tap(AnalyticsButton.IMPORT_REPOSITORY)
        viewModelScope.launch {
            withContext(NonCancellable) {
                val outcome = imports.withLock { repositories.import(accountId, repository, all) }
                importing.update { it - id }
                track(AnalyticsAction.IMPORT_REPOSITORY, outcome)
                when (outcome) {
                    is Outcome.Success -> offer(UiText.of(Res.string.code_repositories_import_toast), UiText.of(Res.string.open_ed07)) {
                        openings.trySend(id)
                    }

                    is Outcome.Failure -> show(outcome.error.toImportProblem())
                }
            }
        }
    }
}

@Composable
internal fun NotImportedRepositoriesScreen(
    state: NotImportedState,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onImport: (String) -> Unit,
    onRefresh: () -> Unit,
    onUpdateToken: () -> Unit,
    snackbar: StackSnackbarState,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.code_repositories_not_imported_title),
            onBack = onBack,
            menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = onRefresh))),
            scrollBehavior = it,
        )
    },
    snackbar = snackbar,
) { padding ->
    StackPullToRefresh(state.part.isLoading && state.part.value != null, onRefresh) {
        PartContent(state.part, onRefresh, onUpdateToken, padding) { rows ->
            if (rows.isEmpty()) {
                StackEmptyState(
                    stringResource(Res.string.code_repositories_not_imported_empty_title),
                    Modifier.padding(padding),
                    message = stringResource(Res.string.code_repositories_not_imported_empty_message),
                    icon = StackIcons.CheckCircle,
                )
            } else {
                NotImportedRows(rows, state, onOpen, onImport, onRefresh, padding)
            }
        }
    }
}

@Composable
private fun NotImportedRows(
    rows: List<RepositoryRow>,
    state: NotImportedState,
    onOpen: (String) -> Unit,
    onImport: (String) -> Unit,
    onRefresh: () -> Unit,
    padding: PaddingValues,
) = LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
    item(key = "search") { SimpleRepositorySearch(rows, onOpen) }
    state.part.problem?.let { item(key = "problem") { ProblemRow(it, Modifier.padding(horizontal = screenMargin()), onRefresh) } }
    stackGroup(rows, key = RepositoryRow::id) { row, position ->
        RepositoryItem(row, onOpen = { onOpen(row.id) }, position = position, badge = {
            StackButton(
                stringResource(Res.string.code_repositories_import_action),
                { onImport(row.id) },
                emphasis = ButtonEmphasis.TONAL,
                size = ButtonSize.EXTRA_SMALL,
                isBusy = row.id in state.importing,
            )
        })
    }
    item(key = "footer") { StackSectionFooter(stringResource(Res.string.code_repositories_not_imported_footer)) }
}

@StackScreenPreview
@Composable
private fun NotImportedPreview() = PreviewTheme {
    val rows = previewRepositories.map { it.copy(ci = CiState.Unknown, openPullRequests = 0, isWatched = false, isLoading = false) }
    NotImportedRepositoriesScreen(NotImportedState(Part(rows, isLoading = false)), {}, {}, {}, {}, {}, rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun EverythingImportedPreview() = PreviewTheme {
    NotImportedRepositoriesScreen(NotImportedState(Part(emptyList(), isLoading = false)), {}, {}, {}, {}, {}, rememberStackSnackbarState())
}
