package one.zerosixteen.stackconnect.feature.code.pulls

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodePullRequestClosure
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.sync.data.CodePullRequestKey
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.Viewers
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Instant

/**
 * What the screens of the pull requests share while the app runs. Nothing is stored: a pull request is read again when it
 * is opened.
 */
class PullRequestStore(private val hosts: CodeHosts, private val viewers: Viewers, private val scope: CoroutineScope) {
    // The last few: a diff can be long.
    private val open = object : LinkedHashMap<CodePullRequestKey, PullRequestData>(MAX_OPEN, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: Map.Entry<CodePullRequestKey, PullRequestData>) = size > MAX_OPEN
    }
    private val rows = ConcurrentHashMap<CodePullRequestKey, CodePullRequest>()
    private val merged = MutableStateFlow<Map<CodePullRequestKey, CodePullRequest>>(emptyMap())

    private val noBypass = ConcurrentHashMap.newKeySet<String>()

    /** What was merged here: the host may still list it as open for a moment. */
    val merges: StateFlow<Map<CodePullRequestKey, CodePullRequest>> = merged.asStateFlow()

    fun remember(target: RepositoryRef, pulls: List<CodePullRequest>) = pulls.forEach { rows[target.pull(it.number)] = it }

    fun of(target: RepositoryRef, number: Int): PullRequestData = synchronized(open) {
        val key = target.pull(number)
        open.getOrPut(key) { PullRequestData(target, number, rows[key], hosts, viewers, scope) }
    }

    /** The server of the account cannot bypass the rules: it is not offered again while the app runs. */
    fun bypassRefused(accountId: String) {
        noBypass += accountId
    }

    fun offersBypass(accountId: String): Boolean = accountId !in noBypass

    fun recordMerge(target: RepositoryRef, detail: CodePullRequestDetail, at: Instant) {
        val key = target.pull(detail.number)
        val row = rows[key] ?: CodePullRequest(detail.number, detail.title, detail.author, detail.createdAt, detail.webUrl)
        merged.update { it + (key to row.copy(closure = CodePullRequestClosure.MERGED, closedAt = at)) }
    }

    private companion object {
        const val MAX_OPEN = 6
        const val LOAD_FACTOR = 0.75f
    }
}

internal fun RepositoryRef.pull(number: Int) = CodePullRequestKey(accountId, id, number)
