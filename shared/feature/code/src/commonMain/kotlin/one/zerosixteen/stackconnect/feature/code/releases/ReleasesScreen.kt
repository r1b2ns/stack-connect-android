package one.zerosixteen.stackconnect.feature.code.releases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRelease
import one.zerosixteen.stackconnect.core.model.CodeReleaseAsset
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_menu_releases
import one.zerosixteen.stackconnect.core.resources.code_new_release_title
import one.zerosixteen.stackconnect.core.resources.code_releases_empty
import one.zerosixteen.stackconnect.core.resources.open_on_9e23
import one.zerosixteen.stackconnect.feature.code.common.PageEnd
import one.zerosixteen.stackconnect.feature.code.common.Paged
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.ago
import one.zerosixteen.stackconnect.feature.code.list.host
import one.zerosixteen.stackconnect.feature.code.refs.BELOW_THE_BUTTON
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

@Immutable
internal class ReleasesActions(
    val onBack: () -> Unit,
    val onOpen: (CodeRelease) -> Unit,
    val onNew: () -> Unit,
    val onOpenOnHost: (String) -> Unit,
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onMore: () -> Unit,
    val onUpdateToken: () -> Unit,
)

@Composable
internal fun ReleasesScreen(state: ReleasesState, actions: ReleasesActions, snackbar: StackSnackbarState, selected: String? = null) {
    val list = rememberLazyListState()
    StackScaffold(
        topBar = { scroll ->
            val openLabel = stringResource(Res.string.open_on_9e23, state.host.displayName)
            StackTopAppBar(
                stringResource(Res.string.code_menu_releases),
                onBack = actions.onBack,
                actions = listOfNotNull(state.webUrl?.let { StackAction(openLabel, StackIcons.OpenInNew) { actions.onOpenOnHost(it) } }),
                scrollBehavior = scroll,
            )
        },
        snackbar = snackbar,
        floatingActionButton = {
            StackFab(
                stringResource(Res.string.code_new_release_title),
                StackIcons.Add,
                actions.onNew,
                isExtended = !list.canScrollBackward,
            )
        },
    ) { padding ->
        PartContent(state.list.asPart, actions.onRetry, actions.onUpdateToken, padding) { releases ->
            StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
                LazyColumn(Modifier.fillMaxSize(), list, contentPadding = padding.withExtra(bottom = BELOW_THE_BUTTON)) {
                    state.list.problem?.let { problem ->
                        item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin()), actions.onRetry) }
                    }
                    if (releases.isEmpty() && !state.list.hasMore) {
                        item(key = "empty") {
                            StackEmptyState(
                                stringResource(Res.string.code_releases_empty),
                                Modifier.fillParentMaxWidth(),
                                icon = StackIcons.Package2,
                            )
                        }
                    }
                    stackGroup(releases, key = CodeRelease::id) { release, position ->
                        ReleaseRow(release, state.host, { actions.onOpen(release) }, position, selected?.let { it == release.id })
                    }
                    item(key = "end") { PageEnd(state.list, actions.onMore) }
                }
            }
        }
    }
}

@Composable
private fun ReleaseRow(
    release: CodeRelease,
    host: CodeHostKind,
    onOpen: () -> Unit,
    position: RowPosition,
    isSelected: Boolean?,
) = StackRow(
    action = RowAction.Click(isSelected, onOpen),
    position = position,
    leading = { StackIcon(StackIcons.Package2, contentDescription = null) },
    supporting = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(listOfNotNull(release.tagName, release.publishedAt?.ago()).joinToString(" · "))
            if (release.hasBadge) ReleaseBadge(release, host)
        }
    },
) { Text(release.title, maxLines = 2, overflow = TextOverflow.Ellipsis) }

internal val previewReleases = listOf(
    CodeRelease(
        "1",
        "v3.2.0",
        "Offline maps",
        "## What's changed\n\n- Maps work offline\n- Faster cold start",
        "avery-j",
        Clock.System.now(),
        isLatest = true,
        commitSha = "8db10b9c2f",
        assets = listOf(
            CodeReleaseAsset("a", "trailhead-v3.2.0.zip", 8_400_000, 120, "https://example.com/a.zip"),
            CodeReleaseAsset("s", "Source code (zip)", downloadUrl = "https://example.com/s.zip", isSourceArchive = true),
        ),
        webUrl = "https://example.com/v3.2.0",
    ),
    CodeRelease("2", "v3.2.0-beta.1", "Offline maps beta", author = "mateus-r", publishedAt = Clock.System.now(), isPrerelease = true),
    CodeRelease("3", "v3.3.0", isDraft = true),
)

@StackScreenPreview
@Composable
private fun ReleasesPreview() = PreviewTheme {
    ReleasesScreen(
        ReleasesState(CodeHostKind.GITHUB, Paged(previewReleases, isLoading = false)),
        ReleasesActions({}, {}, {}, {}, {}, {}, {}, {}),
        rememberStackSnackbarState(),
    )
}
