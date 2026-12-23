package one.zerosixteen.stackconnect.feature.code.browsing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.catalog.runState
import one.zerosixteen.stackconnect.core.catalog.text
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackRepositoryName
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRunIcon
import one.zerosixteen.stackconnect.core.designsystem.component.StackRunLabel
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositorySummary
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.providers.codehosts.namespace
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_more_options
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.code_ci_none
import one.zerosixteen.stackconnect.core.resources.code_menu_open_count
import one.zerosixteen.stackconnect.core.resources.code_repositories_watching_badge
import one.zerosixteen.stackconnect.core.resources.loading
import one.zerosixteen.stackconnect.feature.code.common.pullRequestsTitle
import one.zerosixteen.stackconnect.feature.code.history.summary
import org.jetbrains.compose.resources.stringResource

/** The state of the pipeline of something: known, known to have none, or not asked yet. */
@Immutable
sealed interface CiState {
    data object Unknown : CiState

    data object None : CiState

    data class Known(val status: CodePipelineStatus) : CiState
}

/** A repository in a list. */
@Immutable
data class RepositoryRow(
    val id: String,
    val name: String,
    /** Its path, for the search. */
    val path: String,
    val namespace: String,
    val branch: String?,
    val host: CodeHostKind,
    val isPrivate: Boolean = false,
    val ci: CiState = CiState.Unknown,
    val openPullRequests: Int = 0,
    val isOpenCountLowerBound: Boolean = false,
    val isLoading: Boolean = false,
    val isWatched: Boolean = false,
    val isPinned: Boolean = false,
    /** The account imports it: it can be hidden or left out. */
    val isImported: Boolean = true,
) {
    val place: String get() = listOfNotNull(namespace.ifEmpty { null }, branch).joinToString(" · ")

    fun matches(query: String): Boolean = path.contains(query, ignoreCase = true) || branch?.contains(query, ignoreCase = true) == true
}

internal fun CodeRepository.toRow(
    summary: CodeRepositorySummary? = null,
    isPinned: Boolean = false,
    isWatched: Boolean = false,
    isImported: Boolean = true,
    isLoading: Boolean = false,
) = RepositoryRow(
    id = id,
    name = name,
    path = fullPath,
    namespace = namespace,
    branch = defaultBranch,
    host = host,
    isPrivate = visibility != CodeRepositoryVisibility.PUBLIC,
    ci = when {
        summary == null -> CiState.Unknown
        else -> summary.latestRun?.let { CiState.Known(it.pipelineStatus) } ?: CiState.None
    },
    openPullRequests = summary?.openPullRequestCount ?: 0,
    isOpenCountLowerBound = summary?.openPullRequestCountIsLowerBound == true,
    isLoading = isLoading,
    isWatched = isWatched,
    isPinned = isPinned,
    isImported = isImported,
)

/** What a repository is and how it is doing: its pipeline, its open pull requests, whether it is watched. */
@Composable
internal fun RepositoryFacts(row: RepositoryRow) {
    val count = if (row.isOpenCountLowerBound) "${row.openPullRequests}+" else "${row.openPullRequests}"
    val pullRequests = stringResource(row.host.pullRequestsTitle)
    val open = stringResource(Res.string.code_menu_open_count, count)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(row.place)
        val hasFacts = row.ci is CiState.Known || row.openPullRequests > 0 || row.isWatched || row.isLoading
        if (hasFacts) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (row.ci is CiState.Known) CiLabel(row.ci.status)
                if (row.openPullRequests > 0) {
                    Row(
                        Modifier.clearAndSetSemantics { contentDescription = "$pullRequests: $open" },
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StackIcon(StackIcons.GitPullRequest, contentDescription = null, size = Sizes.iconInText.scaledWithText())
                        Text(count, style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (row.isWatched) {
                    StackIcon(
                        StackIcons.Visibility,
                        stringResource(Res.string.code_repositories_watching_badge),
                        size = Sizes.iconInText.scaledWithText(),
                    )
                }
                if (row.isLoading) StackProgress(stringResource(Res.string.loading), size = Sizes.iconInText)
            }
        }
    }
}

@Composable
internal fun CiLabel(status: CodePipelineStatus, modifier: Modifier = Modifier) =
    StackRunLabel(status.runState, status.text.asString(), modifier)

/** The pipeline of a commit at the end of its row. Its place stays empty until it is known. */
@Composable
internal fun CiIcon(ci: CiState, modifier: Modifier = Modifier) {
    when (ci) {
        CiState.Unknown -> Unit

        CiState.None -> StackIcon(
            StackIcons.Remove,
            stringResource(Res.string.code_ci_none),
            modifier,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        is CiState.Known -> StackRunIcon(ci.status.runState, ci.status.text.asString(), modifier)
    }
}

/**
 * The row of a repository.
 *
 * @param actions what a long press offers.
 */
@Composable
internal fun RepositoryItem(
    row: RepositoryRow,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    position: RowPosition? = null,
    isSelected: Boolean? = null,
    actions: List<List<StackAction>> = emptyList(),
    trailing: (@Composable () -> Unit)? = null,
    badge: (@Composable () -> Unit)? = null,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val hasMenu = actions.isNotEmpty()
    Box(modifier) {
        StackRow(
            action = RowAction.Click(isSelected, onOpen),
            position = position,
            leading = { StackProviderTile(row.host.providerType, size = TILE) },
            trailing = trailing,
            badge = badge,
            name = row.name,
            supporting = { RepositoryFacts(row) },
            onLongClick = if (hasMenu) ({ isMenuOpen = true }) else null,
            onLongClickLabel = if (hasMenu) stringResource(Res.string.android_more_options) else null,
        ) { StackRepositoryName(row.name, row.isPrivate) }
        if (hasMenu) {
            Box(Modifier.align(Alignment.BottomStart).padding(start = screenMargin() + Spacing.l)) {
                StackMenu(isMenuOpen, onDismiss = { isMenuOpen = false }, actions)
            }
        }
    }
}

private val TILE = 40.dp

internal val previewRepositories = listOf(
    RepositoryRow(
        "github:northwind-labs/trailhead-ios",
        "trailhead-ios",
        "northwind-labs/trailhead-ios",
        "northwind-labs",
        "main",
        CodeHostKind.GITHUB,
        isPrivate = true,
        ci = CiState.Known(CodePipelineStatus.FAILED),
        openPullRequests = 7,
        isWatched = true,
        isPinned = true,
    ),
    RepositoryRow(
        "github:northwind-labs/ledger-pocket",
        "ledger-pocket",
        "northwind-labs/ledger-pocket",
        "northwind-labs",
        "main",
        CodeHostKind.GITHUB,
        isPrivate = true,
        ci = CiState.Known(CodePipelineStatus.RUNNING),
        openPullRequests = 100,
        isOpenCountLowerBound = true,
    ),
    RepositoryRow(
        "github:northwind-labs/design-tokens",
        "design-tokens",
        "northwind-labs/design-tokens",
        "northwind-labs",
        "main",
        CodeHostKind.GITHUB,
        isLoading = true,
    ),
)
