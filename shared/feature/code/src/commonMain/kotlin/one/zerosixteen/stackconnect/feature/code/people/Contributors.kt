package one.zerosixteen.stackconnect.feature.code.people

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackPersonRow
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
import one.zerosixteen.stackconnect.core.model.CodeContributor
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_contributors_footer
import one.zerosixteen.stackconnect.core.resources.code_contributors_commits
import one.zerosixteen.stackconnect.core.resources.code_contributors_empty
import one.zerosixteen.stackconnect.core.resources.code_contributors_footer
import one.zerosixteen.stackconnect.core.resources.code_menu_contributors
import one.zerosixteen.stackconnect.feature.code.browsing.initials
import one.zerosixteen.stackconnect.feature.code.browsing.with
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.CodeScreen
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.updateToken
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Immutable
data class ContributorsState(
    val host: CodeHostKind,
    val people: Part<List<CodeContributor>> = Part(),
    val isRefreshing: Boolean = false,
)

/** Who committed the most. The host gives the first 30. */
class ContributorsViewModel(target: RepositoryRef, hosts: CodeHosts, tracker: AnalyticsTracker) :
    RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_CONTRIBUTORS, target) {
    private val current = MutableStateFlow(ContributorsState(host))
    val state: StateFlow<ContributorsState> = current.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load(): Outcome<List<CodeContributor>> {
        current.update { it.copy(people = it.people.loading()) }
        val people = ask { repositories.contributors(it) }
        current.update { it.copy(people = it.people.with(people, host)) }
        return people
    }

    fun refresh() {
        if (current.value.isRefreshing) return
        current.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            track(AnalyticsAction.REFRESH, load())
            current.update { it.copy(isRefreshing = false) }
        }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN)
        viewModelScope.launch { load() }
    }
}

@Composable
internal fun Contributors(target: RepositoryRef, navigator: Navigator) {
    val viewModel = koinViewModel<ContributorsViewModel> { parametersOf(target) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val browser = LocalUriHandler.current
    CodeScreen(viewModel, snackbar, navigator) {
        ContributorsScreen(
            state,
            onBack = navigator::back,
            onOpen = {
                viewModel.tap(AnalyticsButton.CODE_CONTRIBUTOR)
                browser.openUri(it)
            },
            onRefresh = viewModel::refresh,
            onRetry = viewModel::retry,
            onUpdateToken = { navigator.updateToken(target.accountId) },
            snackbar,
        )
    }
}

@Composable
internal fun ContributorsScreen(
    state: ContributorsState,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onUpdateToken: () -> Unit,
    snackbar: StackSnackbarState,
) = StackScaffold(
    topBar = { StackTopAppBar(stringResource(Res.string.code_menu_contributors), onBack = onBack, scrollBehavior = it) },
    snackbar = snackbar,
) { padding ->
    PartContent(state.people, onRetry, onUpdateToken, padding) { people ->
        StackPullToRefresh(state.isRefreshing, onRefresh) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
                state.people.problem?.let { problem ->
                    item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin())) }
                }
                if (people.isEmpty()) {
                    item(
                        key = "empty",
                    ) {
                        StackEmptyState(
                            stringResource(Res.string.code_contributors_empty),
                            Modifier.fillParentMaxWidth(),
                            icon = StackIcons.Group,
                        )
                    }
                    return@LazyColumn
                }
                stackGroup(people) { person, position ->
                    val name = person.displayName ?: person.login
                    val commits = pluralStringResource(Res.plurals.code_contributors_commits, person.contributions, person.contributions)
                    StackPersonRow(
                        name,
                        initials(name),
                        subtitle = if (name == person.login) commits else "${person.login} · $commits",
                        onClick = person.webUrl?.let { { onOpen(it) } },
                        position = position,
                    )
                }
                val footer = if (people.any {
                        it.webUrl != null
                    }
                ) {
                    Res.string.code_contributors_footer
                } else {
                    Res.string.android_contributors_footer
                }
                item(key = "footer") { StackSectionFooter(stringResource(footer)) }
            }
        }
    }
}

@StackScreenPreview
@Composable
private fun ContributorsPreview() = PreviewTheme {
    val people = listOf(
        CodeContributor("avery-j", "Jordan Avery", 612, webUrl = "https://example.com/avery-j"),
        CodeContributor("mateus-r", contributions = 341, webUrl = "https://example.com/mateus-r"),
        CodeContributor("lukas-k", contributions = 1, webUrl = "https://example.com/lukas-k"),
    )
    ContributorsScreen(ContributorsState(CodeHostKind.GITHUB, Part(people, isLoading = false)), {
    }, {}, {}, {}, {}, rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun NoContributorsPreview() = PreviewTheme {
    ContributorsScreen(ContributorsState(CodeHostKind.GITLAB, Part(emptyList(), isLoading = false)), {
    }, {}, {}, {}, {}, rememberStackSnackbarState())
}
