package one.zerosixteen.stackconnect.feature.code.browsing

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAvatar
import one.zerosixteen.stackconnect.core.model.CodeCommit
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.feature.code.common.ago
import one.zerosixteen.stackconnect.feature.code.common.asTime
import one.zerosixteen.stackconnect.feature.code.common.shortSha
import kotlin.time.Clock
import kotlin.time.Instant

/** A commit in a list. */
@Immutable
data class CommitRow(
    val sha: String,
    val title: String,
    val author: String? = null,
    val date: Instant? = null,
    val webUrl: String? = null,
    val ci: CiState = CiState.Unknown,
)

internal fun CodeCommit.toRow(ci: CiState = CiState.Unknown) = CommitRow(sha, title, author, date, webUrl, ci)

/** [statuses] has only the commits that ran something; `null` when it could not be read. */
internal fun List<CommitRow>.with(statuses: Map<String, CodePipelineStatus>?): List<CommitRow> =
    if (statuses == null) this else map { row -> row.copy(ci = statuses[row.sha]?.let { CiState.Known(it) } ?: CiState.None) }

/** @param showsTime the hour alone, in a list that says the day. */
@Composable
internal fun CommitItem(
    commit: CommitRow,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    position: RowPosition? = null,
    showsTime: Boolean = false,
    isSelected: Boolean? = null,
) = StackRow(
    modifier,
    RowAction.Click(isSelected, onOpen),
    position,
    leading = { StackAvatar(initials(commit.author)) },
    trailing = if (commit.ci == CiState.Unknown) null else ({ CiIcon(commit.ci) }),
    supporting = {
        val time = commit.date?.let { if (showsTime) it.asTime() else it.ago() }
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(commit.sha.shortSha) }
                listOfNotNull(commit.author, time).forEach { append(" · $it") }
            },
        )
    },
) { Text(commit.title, maxLines = 2, overflow = TextOverflow.Ellipsis) }

/** Two letters of a name, or the start of a login. */
internal fun initials(name: String?): String {
    val words = name.orEmpty().split(' ', '-', '_', '.', '/').filter { it.isNotEmpty() }
    return when (words.size) {
        0 -> "?"
        1 -> words.first().take(2)
        else -> "${words.first().first()}${words.last().first()}"
    }.uppercase()
}

internal val previewCommits = listOf(
    CommitRow(
        "8db10b9c2f",
        "Keep the camera where it was after a rotation",
        "avery-j",
        Clock.System.now(),
        ci = CiState.Known(CodePipelineStatus.SUCCEEDED),
    ),
    CommitRow(
        "1f22e7a001",
        "Read elevation from the tile header",
        "mateus-r",
        Clock.System.now(),
        ci = CiState.Known(CodePipelineStatus.FAILED),
    ),
    CommitRow("77ab301bcd", "Update the translations", "lukas-k", Clock.System.now(), ci = CiState.None),
)
