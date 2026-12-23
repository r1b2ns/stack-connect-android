package one.zerosixteen.stackconnect.feature.code.releases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.markdown.MarkdownBlock
import one.zerosixteen.stackconnect.core.designsystem.markdown.MarkdownParser
import one.zerosixteen.stackconnect.core.designsystem.markdown.StackMarkdownBlocks
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRelease
import one.zerosixteen.stackconnect.core.model.CodeReleaseAsset
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_new_release_tag
import one.zerosixteen.stackconnect.core.resources.code_release_files
import one.zerosixteen.stackconnect.core.resources.code_release_files_footer
import one.zerosixteen.stackconnect.core.resources.code_release_no_notes
import one.zerosixteen.stackconnect.core.resources.code_release_notes
import one.zerosixteen.stackconnect.core.resources.code_release_published_by
import one.zerosixteen.stackconnect.core.resources.code_release_read_all
import one.zerosixteen.stackconnect.core.resources.code_release_show_less
import one.zerosixteen.stackconnect.core.resources.code_release_source_code
import one.zerosixteen.stackconnect.core.resources.code_release_title
import one.zerosixteen.stackconnect.core.resources.open_on_9e23
import one.zerosixteen.stackconnect.core.resources.share
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.PartContent
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.ago
import one.zerosixteen.stackconnect.feature.code.common.asFileSize
import one.zerosixteen.stackconnect.feature.code.common.shortSha
import one.zerosixteen.stackconnect.feature.code.list.host
import one.zerosixteen.stackconnect.feature.code.review.notes
import org.jetbrains.compose.resources.stringResource

@Immutable
internal class ReleaseActions(
    /** `null` in a pane beside the list. */
    val onBack: (() -> Unit)?,
    val onToggleNotes: () -> Unit,
    val onOpenFile: (String) -> Unit,
    val onOpenTag: (String) -> Unit,
    val onShare: (String) -> Unit,
    val onOpenOnHost: (String) -> Unit,
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onUpdateToken: () -> Unit,
)

@Composable
internal fun ReleaseScreen(state: ReleaseState, actions: ReleaseActions, snackbar: StackSnackbarState) = StackScaffold(
    topBar = { scroll ->
        val openLabel = stringResource(Res.string.open_on_9e23, state.host.displayName)
        val share = stringResource(Res.string.share)
        StackTopAppBar(
            stringResource(Res.string.code_release_title),
            onBack = actions.onBack,
            actions = state.release.value
                ?.webUrl
                ?.let { url ->
                    listOf(
                        StackAction(share, StackIcons.Share) { actions.onShare(url) },
                        StackAction(openLabel, StackIcons.OpenInNew) { actions.onOpenOnHost(url) },
                    )
                }.orEmpty(),
            scrollBehavior = scroll,
        )
    },
    snackbar = snackbar,
) { padding ->
    PartContent(state.release, actions.onRetry, actions.onUpdateToken, padding) { release ->
        var showsAll by rememberSaveable { mutableStateOf(false) }
        StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
                item(key = "header") { Header(release, state) }
                state.release.problem?.let { problem ->
                    item(key = "problem") { ProblemRow(problem, Modifier.padding(horizontal = screenMargin()), actions.onRetry) }
                }
                item(key = "notes") {
                    Notes(release, state.notes, showsAll) {
                        showsAll = !showsAll
                        actions.onToggleNotes()
                    }
                }
                files(release.assets, actions.onOpenFile)
                item(key = "tag") {
                    StackListRow(
                        release.tagName,
                        Modifier.padding(top = Spacing.l),
                        overline = stringResource(Res.string.code_new_release_tag),
                        value = release.commitSha?.shortSha,
                        leading = { StackIcon(StackIcons.Sell, contentDescription = null) },
                        // The tag of a draft does not exist yet.
                        onClick = if (release.isDraft) null else ({ actions.onOpenTag(release.tagName) }),
                        position = RowPosition(0, 1),
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(release: CodeRelease, state: ReleaseState) = Column(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.m),
    verticalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    Text(state.path, style = MaterialTheme.typography.bodySmall, color = variant)
    Text(release.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
    if (release.hasBadge) ReleaseBadge(release, state.host)
    val author = release.author?.let { stringResource(Res.string.code_release_published_by, it) }
    val published = listOfNotNull(author, release.publishedAt?.ago())
    if (published.isNotEmpty()) Text(published.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = variant)
}

/** Long notes start folded, so that the files are not far. */
@Composable
private fun Notes(release: CodeRelease, notes: List<MarkdownBlock>?, showsAll: Boolean, onToggle: () -> Unit) = Column {
    StackSectionHeader(stringResource(Res.string.code_release_notes))
    val margin = Modifier.padding(horizontal = screenMargin())
    when {
        release.body.isNullOrBlank() -> {
            StackPlaceholderRow(stringResource(Res.string.code_release_no_notes), margin)
        }

        notes == null -> {
            StackLoading(Modifier.fillMaxWidth().padding(Spacing.l))
        }

        else -> {
            StackMarkdownBlocks(if (showsAll) notes else notes.take(FOLDED), margin)
            if (notes.size > FOLDED) {
                StackButton(
                    stringResource(if (showsAll) Res.string.code_release_show_less else Res.string.code_release_read_all),
                    onToggle,
                    margin,
                    emphasis = ButtonEmphasis.TEXT,
                )
            }
        }
    }
}

private const val FOLDED = 6

private fun LazyListScope.files(assets: List<CodeReleaseAsset>, onOpen: (String) -> Unit) {
    if (assets.isEmpty()) return
    item(key = "files") { StackSectionHeader(stringResource(Res.string.code_release_files) + " · ${assets.size}") }
    stackGroup(assets.sortedBy { it.isSourceArchive }, key = { "file ${it.id}" }) { asset, position ->
        val url = asset.downloadUrl?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
        StackListRow(
            // GitLab only says the format of an archive.
            if (asset.isSourceArchive && asset.name.length <= FORMAT_LENGTH) {
                stringResource(Res.string.code_release_source_code, asset.name)
            } else {
                asset.name
            },
            subtitle = asset.sizeBytes?.asFileSize(),
            leading = { StackIcon(if (asset.isSourceArchive) StackIcons.Code else StackIcons.Download, contentDescription = null) },
            onClick = { url?.let(onOpen) },
            enabled = url != null,
            position = position,
        )
    }
    item(key = "files footer") { StackSectionFooter(stringResource(Res.string.code_release_files_footer)) }
}

/** "tar.bz2" */
private const val FORMAT_LENGTH = 7

@StackScreenPreview
@Composable
private fun ReleasePreview() = PreviewTheme {
    val release = previewReleases.first()
    ReleaseScreen(
        ReleaseState(
            CodeHostKind.GITHUB,
            "northwind-labs/trailhead-ios",
            Part(release, isLoading = false),
            MarkdownParser.parse(release.body.orEmpty()),
        ),
        ReleaseActions({}, {}, {}, {}, {}, {}, {}, {}, {}),
        rememberStackSnackbarState(),
    )
}
