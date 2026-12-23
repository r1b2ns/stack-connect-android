package one.zerosixteen.stackconnect.feature.code.refs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.catalog.text
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackOverflowMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.model.CodeBranch
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.model.CodeTag
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_branches_ahead_behind
import one.zerosixteen.stackconnect.core.resources.code_branches_default
import one.zerosixteen.stackconnect.core.resources.code_branches_protected
import one.zerosixteen.stackconnect.core.resources.code_branches_view_commits
import one.zerosixteen.stackconnect.core.resources.code_new_release_open
import one.zerosixteen.stackconnect.core.resources.code_tags_release
import one.zerosixteen.stackconnect.core.resources.selected_57fd
import one.zerosixteen.stackconnect.feature.code.browsing.CiIcon
import one.zerosixteen.stackconnect.feature.code.browsing.CiState
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.ago
import one.zerosixteen.stackconnect.feature.code.common.shortSha
import one.zerosixteen.stackconnect.feature.code.isTag
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Instant

/** A branch or a tag in a list. */
@Immutable
data class RefRow(
    val reference: CodeRef,
    val sha: String? = null,
    /** Who, for a branch; the commit, for a tag. */
    val about: String? = null,
    val date: Instant? = null,
    val isDefault: Boolean = false,
    val isProtected: Boolean = false,
    val hasRelease: Boolean = false,
    val ahead: Int? = null,
    val behind: Int? = null,
    val ci: CiState = CiState.Unknown,
    /** More text the search looks at. */
    val searchable: String = "",
) {
    val name: String get() = reference.name
    val hasTags: Boolean get() = isDefault || isProtected || hasRelease

    fun matches(query: String): Boolean =
        listOfNotNull(name, about, searchable).any { it.contains(query, ignoreCase = true) }
}

internal fun CodeBranch.toRow() = RefRow(
    CodeRef(name, CodeRefKind.BRANCH),
    commitSha,
    lastCommitAuthor,
    lastCommitAt,
    isDefault,
    isProtected,
    ahead = aheadCount,
    behind = behindCount,
    searchable = lastCommitTitle.orEmpty(),
)

internal fun CodeTag.toRow() = RefRow(
    CodeRef(name, CodeRefKind.TAG),
    commitSha,
    commitTitle ?: commitSha?.shortSha,
    date,
    hasRelease = hasRelease == true,
    searchable = message.orEmpty(),
)

/** Fills the pipelines of the first rows. [statuses] is `null` when they could not be read. */
internal fun List<RefRow>.with(statuses: Map<String, CodePipelineStatus>?, asked: Set<String>): List<RefRow> = map { row ->
    if (statuses == null || row.sha !in asked) row else row.copy(ci = statuses[row.sha]?.let { CiState.Known(it) } ?: CiState.None)
}

/**
 * @param isSelected whether the repository is being browsed at it.
 * @param onOpenCommits its history, without selecting it.
 */
@Composable
internal fun RefItem(
    row: RefRow,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    position: RowPosition? = null,
    onOpenRelease: (() -> Unit)? = null,
    onOpenCommits: (() -> Unit)? = null,
) = StackRow(
    modifier,
    RowAction.Click(isSelected.takeIf { it }, onSelect),
    position,
    leading = {
        if (row.ci is CiState.Known) {
            CiIcon(row.ci)
        } else {
            StackIcon(if (row.reference.isTag) StackIcons.Sell else StackIcons.GitBranch, contentDescription = null)
        }
    },
    trailing = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isSelected) {
                StackIcon(StackIcons.Check, stringResource(Res.string.selected_57fd), tint = MaterialTheme.colorScheme.primary)
            }
            if (onOpenCommits != null) {
                val label = stringResource(Res.string.code_branches_view_commits)
                val release = stringResource(Res.string.code_new_release_open)
                StackOverflowMenu(
                    listOf(
                        listOfNotNull(
                            StackAction(label, StackIcons.Commit, onClick = onOpenCommits),
                            onOpenRelease?.let { StackAction(release, StackIcons.Package2, onClick = it) },
                        ),
                    ),
                )
            }
        }
    },
    supporting = { RefFacts(row) },
) { Text(row.name) }

@Composable
private fun RefFacts(row: RefRow) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
    val about = listOfNotNull(row.about, row.date?.ago())
    if (about.isNotEmpty()) Text(about.joinToString(" · "))
    if (row.hasTags || row.ahead != null) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            if (row.isDefault) StackTag(stringResource(Res.string.code_branches_default))
            if (row.isProtected) StackTag(stringResource(Res.string.code_branches_protected), icon = StackIcons.Lock)
            if (row.hasRelease) StackTag(stringResource(Res.string.code_tags_release), icon = StackIcons.Package2)
            if (row.ahead != null && row.behind != null) {
                val spoken = stringResource(Res.string.code_branches_ahead_behind, row.ahead, row.behind)
                Text("↑${row.ahead} ↓${row.behind}", Modifier.clearAndSetSemantics { contentDescription = spoken })
            }
        }
    }
}

/** Finds in every branch or tag, whatever the list shows. */
@Composable
internal fun RefSearch(rows: List<RefRow>, hint: String, selected: CodeRef?, onSelect: (RefRow) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(query, hint, Modifier.padding(bottom = Spacing.s)) { close ->
        val text = query.text.trim().toString()
        val found = if (text.isEmpty()) emptyList() else rows.filter { it.matches(text) }
        TrackSearch(text, found.size)
        if (text.isNotEmpty() && found.isEmpty()) StackNoResults(text)
        LazyColumn {
            items(found, key = RefRow::name) { row ->
                RefItem(row, row.reference == selected, onSelect = {
                    close()
                    onSelect(row)
                })
            }
        }
    }
}

internal val previewBranches = listOf(
    RefRow(
        CodeRef("main", CodeRefKind.BRANCH),
        "8db10b9c2f",
        "avery-j",
        Clock.System.now(),
        isDefault = true,
        isProtected = true,
        ci = CiState.Known(CodePipelineStatus.FAILED),
    ),
    RefRow(CodeRef("feature/offline-tiles", CodeRefKind.BRANCH), "1f22e7a001", "mateus-r", Clock.System.now(), ahead = 3, behind = 12),
    RefRow(CodeRef("release/3.2", CodeRefKind.BRANCH), "77ab301bcd", "lukas-k", Clock.System.now(), isProtected = true),
)
