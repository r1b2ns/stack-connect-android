package one.zerosixteen.stackconnect.core.providers.codehosts

import io.github.r1b2ns.stackcore.CodeCommit
import io.github.r1b2ns.stackcore.CodeCommitPage
import io.github.r1b2ns.stackcore.CodeHostHistory
import io.github.r1b2ns.stackcore.CodeHostIssues
import io.github.r1b2ns.stackcore.CodeHostProvider
import io.github.r1b2ns.stackcore.CodeHostPullRequests
import io.github.r1b2ns.stackcore.CodeHostRepository
import io.github.r1b2ns.stackcore.CodeHostUser
import io.github.r1b2ns.stackcore.CodeIssue
import io.github.r1b2ns.stackcore.CodeIssueDraft
import io.github.r1b2ns.stackcore.CodeMergeOptions
import io.github.r1b2ns.stackcore.CodePullRequestDetail
import io.github.r1b2ns.stackcore.CodeRef
import io.github.r1b2ns.stackcore.NoHandle

/** A code host of the core that answers what a test tells it to. */
internal class ScriptedCodeHost : CodeHostProvider(NoHandle) {
    var failure: Exception? = null
    val calls = mutableListOf<String>()
    var openAreas = 0
        private set
    var isClosed = false
        private set

    private fun answer(call: String) {
        check(!isClosed) { "CodeHostProvider object has already been destroyed" }
        calls += call
        failure?.let { throw it }
    }

    override suspend fun currentUser(): CodeHostUser {
        answer("user")
        return CodeHostUser("dana", "Dana Reyes", null)
    }

    override fun history(): CodeHostHistory {
        openAreas++
        return object : CodeHostHistory(NoHandle) {
            override suspend fun commits(repository: CodeHostRepository, reference: CodeRef, cursor: String?): CodeCommitPage {
                answer("commits ${repository.fullPath} ${reference.name} $cursor")
                return CodeCommitPage(listOf(CodeCommit("abc", "Fix", "Dana", 0L, null)), "2")
            }

            override fun close() {
                openAreas--
            }
        }
    }

    override fun pullRequests(): CodeHostPullRequests {
        openAreas++
        return object : CodeHostPullRequests(NoHandle) {
            override suspend fun merge(repository: CodeHostRepository, pullRequest: CodePullRequestDetail, options: CodeMergeOptions) =
                answer("merge ${pullRequest.number} ${options.method}")

            override fun close() {
                openAreas--
            }
        }
    }

    override fun issues(): CodeHostIssues {
        openAreas++
        return object : CodeHostIssues(NoHandle) {
            override suspend fun create(repository: CodeHostRepository, draft: CodeIssueDraft): CodeIssue {
                answer("create ${draft.title}")
                error("Not scripted")
            }

            override fun close() {
                openAreas--
            }
        }
    }

    override fun close() {
        isClosed = true
    }
}
