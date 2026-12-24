package one.zerosixteen.stackconnect.feature.code

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.code.DiffRow
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeReviewLinePosition
import one.zerosixteen.stackconnect.core.model.CodeReviewLineSide
import one.zerosixteen.stackconnect.core.model.CodeReviewSubmission
import one.zerosixteen.stackconnect.core.model.CodeReviewSubmissionVerdict
import one.zerosixteen.stackconnect.core.model.CodeReviewThread
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostPullRequests
import one.zerosixteen.stackconnect.core.sync.data.CodeReviewRepository
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.diff.DiffContent
import one.zerosixteen.stackconnect.feature.code.diff.change
import one.zerosixteen.stackconnect.feature.code.history.summary
import one.zerosixteen.stackconnect.feature.code.pulls.PullRequestStore
import one.zerosixteen.stackconnect.feature.code.pulls.pull
import one.zerosixteen.stackconnect.feature.code.pulls.review
import one.zerosixteen.stackconnect.feature.code.review.ComposerRequest
import one.zerosixteen.stackconnect.feature.code.review.ComposerViewModel
import one.zerosixteen.stackconnect.feature.code.review.PullFileViewModel
import one.zerosixteen.stackconnect.feature.code.review.PullFilesViewModel
import one.zerosixteen.stackconnect.feature.code.review.ReviewPhase
import one.zerosixteen.stackconnect.feature.code.review.ReviewViewModel
import one.zerosixteen.stackconnect.feature.code.review.notes
import one.zerosixteen.stackconnect.feature.code.review.position
import one.zerosixteen.stackconnect.feature.code.review.setViewed
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ReviewTest {
    private val gitHubPath = "northwind-labs/trailhead-ios"
    private val gitLabPath = "northwind/mobile/trailhead-android"

    private suspend fun Demo.file(target: RepositoryRef, number: Int): PullFileViewModel {
        val files = keep(PullFilesViewModel(target, number, koin.get(), koin.get(), tracker)).state.until { it.files.items != null }
        val path = assertNotNull(
            files.files.items?.first {
                it.comments > 0 ||
                    files.files.items
                        .orEmpty()
                        .none { file -> file.comments > 0 }
            },
        ).file.path
        return keep(PullFileViewModel(target, number, path, koin.get(), koin.get(), tracker))
    }

    private fun Demo.review(target: RepositoryRef, number: Int, hosts: CodeHosts = koin.get()) =
        keep(ReviewViewModel(target, number, hosts, koin.get(), tracker))

    @Test
    fun aFileIsMarkedAsViewedUntilTheNextPush() = demoTest {
        val target = repository(GITHUB, gitHubPath)
        val model = keep(PullFilesViewModel(target, 42, koin.get(), koin.get(), tracker))
        val file = assertNotNull(
            model.state
                .until { it.files.items != null }
                .files.items
                ?.first(),
        ).file
        model.setViewed(file, true)
        assertEquals(1, model.state.until { it.viewedCount == 1 }.viewedCount)
        koin.get<PullRequestStore>().of(target, 42).change { it.copy(headSha = "another") }
        assertEquals(0, model.state.until { it.viewedCount == 0 }.viewedCount)
    }

    @Test
    fun commentsHangFromTheirLines() = demoTest {
        val state = file(repository(GITHUB, gitHubPath), 42).state.until {
            it.diff.content is DiffContent.Lines && (it.notes.isNotEmpty() || it.outside.threads.isNotEmpty())
        }
        assertTrue(state.canComment)
        assertTrue(state.outside.threads.all { it.isOutdated || state.notes.values.none { notes -> it in notes.threads } })
    }

    @Test
    fun aPendingCommentIsSentWithTheReview() = demoTest {
        val target = repository(GITHUB, gitHubPath)
        val model = file(target, 42)
        val open = model.state.until { it.diff.content is DiffContent.Lines }
        val row = (open.diff.content as DiffContent.Lines).rows.all.first { it.newNumber != null && it.kind != DiffRow.Kind.HUNK }
        val position = assertNotNull(row.position(assertNotNull(open.diff.file)))
        val composer = keep(ComposerViewModel(target, 42, koin.get(), koin.get(), tracker))
        composer.keep(ComposerRequest.NewComment(position, row.text), "Why not a constant?") { }
        assertEquals(
            1,
            model.state
                .until { it.pendingCount == 1 }
                .notes[row.id]
                ?.pending
                ?.size,
        )
        assertEquals(0, tracker.count(AnalyticsAction.SEND_REVIEW_COMMENT), "nothing was sent yet")

        val review = review(target, 42)
        review.state.until { it.comments.size == 1 }
        review.setVerdict(CodeReviewSubmissionVerdict.APPROVE)
        review.state.until { it.verdict == CodeReviewSubmissionVerdict.APPROVE }
        review.submit()
        review.submit()
        val sent = review.state.until { it.phase is ReviewPhase.Sent }.phase
        assertEquals(ReviewPhase.Sent(CodeReviewSubmissionVerdict.APPROVE, 1), sent)
        review.isWriting.until { !it }
        review.submit()
        assertEquals(sent, review.state.value.phase)
        assertEquals(1, tracker.count(AnalyticsAction.SUBMIT_REVIEW))
        val after = model.state.until { it.pendingCount == 0 && it.notes[row.id]?.threads?.isNotEmpty() == true }
        assertEquals(
            "Why not a constant?",
            after.notes[row.id]
                ?.threads
                ?.last()
                ?.comments
                ?.first()
                ?.body,
        )
    }

    @Test
    fun anEmptyReviewIsNotSentAndTheSummaryIsKept() = demoTest {
        val target = repository(GITHUB, gitHubPath)
        val model = review(target, 42)
        koin.get<PullRequestStore>().of(target, 42).readDetail()
        model.submit()
        assertTrue(model.state.until { it.showsEmpty }.showsEmpty)
        assertEquals(0, tracker.count(AnalyticsAction.SUBMIT_REVIEW))
        model.summary.setTextAndPlaceCursorAtEnd("Almost there")
        var isClosed = false
        model.close { isClosed = true }
        model.state.first()
        val draft = koin.get<CodeReviewRepository>().observeDraft(target.pull(42)).until { it.summary.isNotEmpty() }
        assertEquals("Almost there", draft.summary)
        assertTrue(isClosed)
    }

    @Test
    fun onesOwnPullRequestTakesOnlyComments() = demoTest {
        val target = repository(GITHUB, gitHubPath)
        koin.get<PullRequestStore>().of(target, 42).readDetail()
        koin.get<PullRequestStore>().of(target, 42).change { it.copy(isViewerAuthor = true) }
        val model = review(target, 42)
        model.setVerdict(CodeReviewSubmissionVerdict.APPROVE)
        assertEquals(CodeReviewSubmissionVerdict.COMMENT, model.state.until { it.isOwn }.verdict)
    }

    @Test
    fun aReviewThatFailsHalfwayKeepsOnlyWhatWasNotSent() = demoTest {
        val target = repository(GITLAB, gitLabPath)
        val number = assertNotNull(koin.get<CodeHosts>().ask(target) { pullRequests.open(it) }.getOrNull()).first().number
        // The first comment arrives, then the host fails.
        val connections = LostAnswers(koin.get(), pullRequests = { real ->
            object : CodeHostPullRequests by real {
                override suspend fun submitReview(
                    repository: CodeRepository,
                    pullRequest: CodePullRequestDetail,
                    submission: CodeReviewSubmission,
                ): Outcome<Unit> {
                    val first = submission.comments.first()
                    real.addLineComment(repository, pullRequest, first.position, first.body)
                    return Outcome.Failure(AppError.Refused(AppError.Refused.Reason.REJECTED))
                }
            }
        })
        val hosts = CodeHosts(connections, koin.get(), koin.get())
        val reviews = koin.get<CodeReviewRepository>()
        val key = target.pull(number)
        koin.get<PullRequestStore>().of(target, number).readThreads()
        reviews.addComment(key, CodeReviewLinePosition("app/Map.kt", newLine = 3, side = CodeReviewLineSide.NEW), "First")
        reviews.addComment(key, CodeReviewLinePosition("app/Map.kt", newLine = 9, side = CodeReviewLineSide.NEW), "Second")
        val model = review(target, number, hosts)
        model.state.until { it.comments.size == 2 }
        model.submit()
        val state = model.state.until { it.comments.size == 1 && it.phase == ReviewPhase.Editing }
        assertEquals("Second", state.comments.single().body)
        assertNotNull(model.problem.until { it != null })
    }

    @Test
    fun aLineCommentWhoseAnswerIsLostIsNotSentTwice() = demoTest {
        val target = repository(GITHUB, gitHubPath)
        val connections = LostAnswers(koin.get(), pullRequests = { real ->
            object : CodeHostPullRequests by real {
                override suspend fun addLineComment(
                    repository: CodeRepository,
                    pullRequest: CodePullRequestDetail,
                    position: CodeReviewLinePosition,
                    body: String,
                ): Outcome<CodeReviewThread> {
                    real.addLineComment(repository, pullRequest, position, body)
                    return lost
                }
            }
        })
        val pull = koin.get<PullRequestStore>().of(target, 42)
        val before = assertNotNull(pull.readThreads().getOrNull()).size
        val model = keep(ComposerViewModel(target, 42, CodeHosts(connections, koin.get(), koin.get()), koin.get(), tracker))
        val position = CodeReviewLinePosition("Trailhead/Map.swift", newLine = 3, side = CodeReviewLineSide.NEW)
        var told = 0
        model.send(ComposerRequest.NewComment(position, null), "Is this used?") { told++ }
        pull.threads.until { it.value?.size == before + 1 }
        model.isWriting.until { !it }
        assertEquals(1, told, "it is there: the form closes")
        assertFalse(model.problem.value != null)
    }
}
