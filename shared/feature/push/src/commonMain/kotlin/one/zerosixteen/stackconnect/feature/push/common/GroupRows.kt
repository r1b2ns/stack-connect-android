package one.zerosixteen.stackconnect.feature.push.common

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.contentDescription
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.appstoreui.rememberTextSharer
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.SaveState
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.ask_an_admin
import one.zerosixteen.stackconnect.core.resources.loading
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.resources.retry_9420
import org.jetbrains.compose.resources.stringResource

/** A row of a group. An app or a repository is one row, and more below it while it is on. */
class GroupRow(val key: String, val content: @Composable (RowPosition) -> Unit)

fun LazyListScope.rowGroup(rows: List<GroupRow>) = stackGroup(rows, GroupRow::key) { row, position -> row.content(position) }

/** What did not work in the row above, with what can be done about it. */
fun problemRow(
    key: String,
    problem: RowProblem,
    onRetry: () -> Unit,
    onShare: (AdminRequest) -> Unit,
) = GroupRow("$key.problem") { position ->
    StackRow(
        position = position,
        leading = { StackIcon(StackIcons.WarningFilled, contentDescription = null, tint = StatusTone.WARNING.colors.color) },
        supporting = if (!problem.canRetry && problem.request == null) {
            null
        } else {
            {
                FlowRow {
                    if (problem.canRetry) StackButton(stringResource(Res.string.retry_9420), onRetry, emphasis = ButtonEmphasis.TEXT)
                    problem.request?.let { ShareRequestButton(it, onShare) }
                }
            }
        },
    ) { Text(problem.text.asString(), style = MaterialTheme.typography.bodyMedium) }
}

/** Sends the message to who can solve it. */
@Composable
fun ShareRequestButton(request: AdminRequest, onShare: (AdminRequest) -> Unit, text: String = stringResource(Res.string.ask_an_admin)) {
    val share = rememberTextSharer()
    val scope = rememberCoroutineScope()
    StackButton(
        text,
        {
            onShare(request)
            val _ = scope.launch { share(request.text(), request.subject.resolve()) }
        },
        emphasis = ButtonEmphasis.TEXT,
        icon = StackIcons.Share,
    )
}

@Composable
fun savingIf(isBusy: Boolean): SaveState = if (isBusy) SaveState.Saving(stringResource(Res.string.loading)) else SaveState.Idle
