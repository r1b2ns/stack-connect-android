package one.zerosixteen.stackconnect.feature.code.pulls

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeFileChange
import one.zerosixteen.stackconnect.core.model.CodePullRequest
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.model.CodeReviewComment
import one.zerosixteen.stackconnect.core.model.CodeReviewThread
import one.zerosixteen.stackconnect.core.sync.data.CodePullRequestKey
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Paged
import one.zerosixteen.stackconnect.feature.code.common.Pager
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.Viewers
import one.zerosixteen.stackconnect.feature.code.diff.change
import one.zerosixteen.stackconnect.feature.code.list.host

/** One pull request as its screens read it: the same text, comments and files on each of them. */
class PullRequestData(
    val target: RepositoryRef,
    val number: Int,
    /** What a list knew of it. */
    val row: CodePullRequest?,
    private val hosts: CodeHosts,
    private val viewers: Viewers,
    scope: CoroutineScope,
) {
    val key: CodePullRequestKey = target.pull(number)
    private val currentDetail = MutableStateFlow(Part<CodePullRequestDetail>())
    private val currentThreads = MutableStateFlow(Part<List<CodeReviewThread>>())
    private val pager = Pager<CodeFileChange>(
        scope,
        target.host,
        CodeFileChange::path,
        load = { cursor ->
            when (val detail = detail()) {
                is Outcome.Success -> hosts.ask(target) { pullRequests.changedFiles(it, detail.value, cursor) }
                is Outcome.Failure -> detail
            }
        },
    )
    private var filesAt: String? = null

    val detail: StateFlow<Part<CodePullRequestDetail>> = currentDetail.asStateFlow()
    val threads: StateFlow<Part<List<CodeReviewThread>>> = currentThreads.asStateFlow()
    val files: StateFlow<Paged<CodeFileChange>> get() = pager.state

    suspend fun detail(): Outcome<CodePullRequestDetail> = currentDetail.value.value?.let { Outcome.Success(it) } ?: readDetail()

    /** What was read stays while it is read again. */
    suspend fun readDetail(): Outcome<CodePullRequestDetail> {
        currentDetail.update { it.loading() }
        val outcome = hosts.ask(target) { pullRequests.detail(it, number, viewers.of(target.accountId)) }
        currentDetail.update { it.with(outcome, target.host) }
        return outcome
    }

    suspend fun readThreads(): Outcome<List<CodeReviewThread>> {
        currentThreads.update { it.loading() }
        val outcome = when (val detail = detail()) {
            is Outcome.Success -> hosts.ask(target) { pullRequests.conversation(it, detail.value, viewers.of(target.accountId)) }
            is Outcome.Failure -> detail
        }
        currentThreads.update { it.with(outcome, target.host) }
        return outcome
    }

    /** Reads the first page, unless the files of this commit are here. */
    suspend fun openFiles(isFresh: Boolean = false) {
        val head = detail().getOrNull()?.headSha
        if (!isFresh && files.value.items != null && head == filesAt) return
        filesAt = head
        pager.reload(clears = !isFresh).join()
    }

    fun moreFiles() = pager.more()

    /** A comment that was just sent: the host would only say the same. */
    fun add(thread: CodeReviewThread) =
        currentThreads.update { part -> part.copy(value = part.value.orEmpty().filterNot { it.id == thread.id } + thread) }

    fun addReply(threadId: String, comment: CodeReviewComment) = currentThreads.update { part ->
        part.copy(value = part.value?.map { if (it.id == threadId) it.copy(comments = it.comments + comment) else it })
    }

    fun change(change: (CodePullRequestDetail) -> CodePullRequestDetail) =
        currentDetail.update { part -> part.copy(value = part.value?.let(change)) }
}
