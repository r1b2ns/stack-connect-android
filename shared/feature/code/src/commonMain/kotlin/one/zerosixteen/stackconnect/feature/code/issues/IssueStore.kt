package one.zerosixteen.stackconnect.feature.code.issues

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.model.CodeIssue
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef

data class IssueKey(val target: RepositoryRef, val number: Int)

/** What the screens of the issues share while the app runs: a change shows on all of them. */
class IssueStore {
    private val known = MutableStateFlow<Map<IssueKey, CodeIssue>>(emptyMap())
    private val news = MutableSharedFlow<Pair<RepositoryRef, CodeIssue>>(extraBufferCapacity = 16)
    val issues: StateFlow<Map<IssueKey, CodeIssue>> = known.asStateFlow()

    /** Issues that were just created or changed here. */
    val changes: SharedFlow<Pair<RepositoryRef, CodeIssue>> = news.asSharedFlow()

    /** What a list knew: the detail opens with it. One that was read in full stays. */
    fun remember(target: RepositoryRef, issues: List<CodeIssue>) =
        known.update { old -> issues.associateBy { IssueKey(target, it.number) } + old }

    fun read(target: RepositoryRef, issue: CodeIssue) = known.update { it + (IssueKey(target, issue.number) to issue) }

    fun changed(target: RepositoryRef, issue: CodeIssue) {
        read(target, issue)
        val _ = news.tryEmit(target to issue)
    }
}
