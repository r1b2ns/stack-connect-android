package one.zerosixteen.stackconnect.feature.code.history

import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.model.CodeCommitDetail
import one.zerosixteen.stackconnect.feature.code.browsing.CommitRow
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef

/**
 * The commits of this visit. A commit opens with what its list knew, and the diffs of its files need no second request.
 * Only the last ones are kept: a commit may bring hundreds of patches.
 */
class HistoryStore(private val hosts: CodeHosts) {
    private val rows = MutableStateFlow<Map<Pair<RepositoryRef, String>, CommitRow>>(emptyMap())
    private val details = LinkedHashMap<Pair<RepositoryRef, String>, CodeCommitDetail>()

    fun remember(target: RepositoryRef, commits: List<CommitRow>) = rows.update { known ->
        (known + commits.associateBy { target to it.sha })
            .entries
            .toList()
            .takeLast(ROWS)
            .associate { it.toPair() }
    }

    fun row(target: RepositoryRef, sha: String): CommitRow? = rows.value[target to sha]

    /** @param isFresh asks the host although it is known. */
    suspend fun detail(target: RepositoryRef, sha: String, isFresh: Boolean = false): Outcome<CodeCommitDetail> {
        val key = target to sha
        if (!isFresh) synchronized(details) { details[key] }?.let { return Outcome.Success(it) }
        return hosts.ask(target) { history.commit(it, sha) }.onSuccess { detail ->
            synchronized(details) {
                details.remove(key)
                details[key] = detail
                while (details.size > DETAILS) details.remove(details.keys.first())
            }
        }
    }

    private companion object {
        const val ROWS = 600
        const val DETAILS = 6
    }
}
