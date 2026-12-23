package one.zerosixteen.stackconnect.feature.code.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.markdown.MarkdownParser
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.open_on_9e23
import one.zerosixteen.stackconnect.feature.code.browsing.RepositoryDocument
import one.zerosixteen.stackconnect.feature.code.browsing.documentOf
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.browsing.with
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import org.jetbrains.compose.resources.stringResource

/** The READMEs that were read, so that the whole one opens at once from its first lines. */
class Readmes(private val hosts: CodeHosts) {
    private val known = MutableStateFlow<Map<RepositoryRef, RepositoryDocument>>(emptyMap())

    /** Of the default branch, whatever is being browsed; `null` when there is none. @param isFresh asks the host again. */
    suspend fun read(target: RepositoryRef, isFresh: Boolean): Outcome<RepositoryDocument?> {
        if (!isFresh) known.value[target]?.let { return Outcome.Success(it) }
        return hosts
            .ask(target) { repository ->
                contents.readme(repository).map { readme ->
                    readme?.let { documentOf(repository, it.path, it.text, repository.defaultBranch.orEmpty(), it.webUrl) }
                }
            }.onSuccess { document ->
                if (document !=
                    null
                ) {
                    known.update {
                        (it + (target to document))
                            .entries
                            .toList()
                            .takeLast(KEPT)
                            .associate { entry -> entry.toPair() }
                    }
                }
            }
    }

    private companion object {
        const val KEPT = 4
    }
}

@Immutable
data class ReadmeState(
    val host: CodeHostKind,
    val document: Part<RepositoryDocument> = Part(),
    val reference: CodeRef = CodeRef("", CodeRefKind.BRANCH),
)

class ReadmeViewModel(target: RepositoryRef, hosts: CodeHosts, private val readmes: Readmes, tracker: AnalyticsTracker) :
    RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_README, target) {
    private val current = MutableStateFlow(ReadmeState(host))
    val state: StateFlow<ReadmeState> = current.asStateFlow()

    init {
        load()
    }

    fun load() {
        current.update { it.copy(document = it.document.loading()) }
        viewModelScope.launch {
            val branch = hosts
                .repository(target)
                .getOrNull()
                ?.defaultBranch
                .orEmpty()
            val document = when (val read = readmes.read(target, isFresh = false)) {
                is Outcome.Success -> read.value?.let { Outcome.Success(it) } ?: Outcome.Failure(AppError.NotFound())
                is Outcome.Failure -> read
            }
            current.update { it.copy(document = it.document.with(document, host), reference = CodeRef(branch, CodeRefKind.BRANCH)) }
        }
    }
}

@Composable
internal fun ReadmeScreen(
    target: RepositoryRef,
    state: ReadmeState,
    onBack: () -> Unit,
    onOpenOnHost: (String) -> Unit,
    onRetry: () -> Unit,
    onUpdateToken: () -> Unit,
    snackbar: StackSnackbarState,
) = StackScaffold(
    topBar = { scroll ->
        val openLabel = stringResource(Res.string.open_on_9e23, state.host.displayName)
        val url = state.document.value?.webUrl
        StackTopAppBar(
            state.document.value
                ?.path
                .orEmpty(),
            onBack = onBack,
            actions = listOfNotNull(url?.let { StackAction(openLabel, StackIcons.OpenInNew) { onOpenOnHost(it) } }),
            scrollBehavior = scroll,
        )
    },
    snackbar = snackbar,
) { padding ->
    PartContent(state.document, onRetry, onUpdateToken, padding) { document ->
        ProvideRepositoryImages(target, state.reference) { DocumentText(document.blocks, padding.withExtra(bottom = Spacing.xl)) }
    }
}

@StackScreenPreview
@Composable
private fun ReadmePreview() = PreviewTheme {
    val document =
        RepositoryDocument(
            "README.md",
            MarkdownParser.parse("# Trailhead\n\nMaps that work **offline**.\n\n- Tiles\n- Routes"),
            "https://example.com",
        )
    ReadmeScreen(
        RepositoryRef("fake", "github:northwind-labs/trailhead-ios"),
        ReadmeState(CodeHostKind.GITHUB, Part(document, isLoading = false)),
        {},
        {},
        {},
        {},
        rememberStackSnackbarState(),
    )
}
