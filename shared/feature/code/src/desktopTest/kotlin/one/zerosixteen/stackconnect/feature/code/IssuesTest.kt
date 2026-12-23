package one.zerosixteen.stackconnect.feature.code

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.TextRange
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.CodeIssue
import one.zerosixteen.stackconnect.core.model.CodeIssueCloseReason
import one.zerosixteen.stackconnect.core.model.CodeIssueComment
import one.zerosixteen.stackconnect.core.model.CodeIssueDraft
import one.zerosixteen.stackconnect.core.model.CodeIssueEdit
import one.zerosixteen.stackconnect.core.model.CodeIssueFilter
import one.zerosixteen.stackconnect.core.model.CodeIssueState
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeTaskListSegment
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostIssues
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.providers.codehosts.issueFilters
import one.zerosixteen.stackconnect.core.providers.firebase.filters
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.issues.IssueDependencies
import one.zerosixteen.stackconnect.feature.code.issues.IssueStore
import one.zerosixteen.stackconnect.feature.code.issues.IssueViewModel
import one.zerosixteen.stackconnect.feature.code.issues.IssuesViewModel
import one.zerosixteen.stackconnect.feature.code.issues.NewIssuePhase
import one.zerosixteen.stackconnect.feature.code.issues.NewIssueViewModel
import one.zerosixteen.stackconnect.feature.code.issues.addTask
import one.zerosixteen.stackconnect.feature.code.issues.surround
import one.zerosixteen.stackconnect.feature.code.list.host
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IssuesTest {
    private val gitHubPath = "northwind-labs/trailhead-ios"

    private fun Demo.list(target: RepositoryRef) =
        keep(IssuesViewModel(target, koin.get(), koin.get(), koin.get(), koin.get(), tracker))

    private fun Demo.issue(target: RepositoryRef, number: Int, hosts: CodeHosts = koin.get()) =
        keep(IssueViewModel(target, number, hosts, IssueDependencies(koin.get(), koin.get(), koin.get()), tracker))

    private fun Demo.newIssue(target: RepositoryRef, hosts: CodeHosts = koin.get()) =
        keep(NewIssueViewModel(target, hosts, koin.get(), koin.get(), tracker))

    private suspend fun Demo.firstWithTasks(target: RepositoryRef): Int = list(target)
        .state
        .until { it.list.items != null }
        .list.items
        .orEmpty()
        .first()
        .number

    @Test
    fun everyFilterOfEachHostSaysHowManyItHas() = demoTest {
        val targets = listOf(
            repository(GITHUB, gitHubPath),
            repository(GITLAB, "northwind/mobile/trailhead-android"),
            repository(AZURE, "northwind/Mobile/Trailhead"),
        )
        for (target in targets) {
            val state = list(target).state.until { state -> state.lists.values.all { it.items != null } }
            assertEquals(target.host.issueFilters, state.filters)
            assertTrue(
                state.list.items
                    .orEmpty()
                    .isNotEmpty(),
                "${target.host} has open ones",
            )
        }
    }

    @Test
    fun aClosedIssueMovesToItsListAndCanBeReopened() = demoTest {
        val target = repository(GITHUB, gitHubPath)
        val list = list(target)
        val before = list.state.until { state -> state.lists.values.all { it.items != null } }
        val number = before.list.items
            .orEmpty()
            .first()
            .number
        val model = issue(target, number)
        assertNotNull(model.state.value.issue.value, "the list already knew it")
        model.state.until { it.comments.value != null }
        model.close(CodeIssueCloseReason.NOT_PLANNED)
        val after = list.state.until { state ->
            state.list.items
                .orEmpty()
                .none { it.number == number } && state.lists
                .getValue(CodeIssueFilter.CLOSED)
                .items
                .orEmpty()
                .any { it.number == number }
        }
        assertEquals(
            number,
            after.lists
                .getValue(CodeIssueFilter.CLOSED)
                .items
                .orEmpty()
                .first()
                .number,
        )

        val notice = model.notices.first()
        assertNotNull(notice.onAction).invoke()
        val reopened = model.state.until { it.issue.value?.state == CodeIssueState.OPEN }
        assertTrue(
            reopened.issue.value
                ?.subIssues
                .orEmpty()
                .isNotEmpty(),
            "the sub-issues stay",
        )
        list.state.until { state ->
            state.list.items
                .orEmpty()
                .any { it.number == number }
        }
        assertEquals(1, tracker.count(AnalyticsAction.CLOSE_ISSUE))
        assertEquals(1, tracker.count(AnalyticsAction.REOPEN_ISSUE))
    }

    @Test
    fun aTaskIsCheckedInTheTextThatIsOnTheHostNow() = demoTest {
        val target = repository(GITHUB, gitHubPath)
        val number = firstWithTasks(target)
        val model = issue(target, number)
        val task = model.state
            .until { state -> state.body.any { it is CodeTaskListSegment.Task && !it.isDone } }
            .body
            .filterIsInstance<CodeTaskListSegment.Task>()
            .first { !it.isDone }
        // Someone else writes another paragraph meanwhile.
        val hosts = koin.get<CodeHosts>()
        val body = model.state.value.issue.value
            ?.body
        hosts.ask(target) { issues.edit(it, number, CodeIssueEdit(body = "$body\n\nAnd one more thing.")) }
        model.setDone(task, true)
        val saved = model.state.until {
            it.issue.value
                ?.body
                .orEmpty()
                .endsWith("one more thing.")
        }
        assertTrue(
            saved.body
                .filterIsInstance<CodeTaskListSegment.Task>()
                .first { it.index == task.index }
                .isDone,
        )

        model.isWriting.until { !it }
        hosts.ask(target) { issues.edit(it, number, CodeIssueEdit(body = "- [ ] Something else")) }
        model.setDone(task.copy(isDone = true), false)
        assertNotNull(model.problem.until { it != null })
        model.state.until { it.body.size == 1 }
        assertEquals(
            "- [ ] Something else",
            model.state.value.issue.value
                ?.body,
            "nothing was overwritten",
        )
    }

    @Test
    fun aCommentWhoseAnswerIsLostIsNotSentTwice() = demoTest {
        val target = repository(GITHUB, gitHubPath)
        val number = firstWithTasks(target)
        val connections = LostAnswers(koin.get(), issues = { real ->
            object : CodeHostIssues by real {
                override suspend fun addComment(repository: CodeRepository, number: Int, body: String): Outcome<CodeIssueComment> {
                    real.addComment(repository, number, body)
                    return lost
                }
            }
        })
        val model = issue(target, number, CodeHosts(connections, koin.get(), koin.get()))
        val before = model.state
            .until { it.comments.value != null }
            .comments.value
            .orEmpty()
            .size
        model.comment.setTextAndPlaceCursorAtEnd("Same here")
        model.sendComment()
        model.sendComment()
        val state = model.state.until {
            it.comments.value
                .orEmpty()
                .size > before
        }
        assertEquals(
            "Same here",
            state.comments.value
                ?.last()
                ?.body,
        )
        model.isWriting.until { !it }
        assertEquals("", model.comment.text.toString())
        assertNull(model.problem.value)
    }

    @Test
    fun aNewIssueIsCreatedOnceAndShowsOnTheList() = demoTest {
        val target = repository(GITHUB, gitHubPath)
        val list = list(target)
        val before = list.state
            .until { state -> state.lists.values.all { it.items != null } }
            .list.items
            .orEmpty()
        val connections = LostAnswers(koin.get(), issues = { real ->
            object : CodeHostIssues by real {
                override suspend fun create(repository: CodeRepository, draft: CodeIssueDraft): Outcome<CodeIssue> {
                    real.create(repository, draft)
                    return lost
                }
            }
        })
        val model = newIssue(target, CodeHosts(connections, koin.get(), koin.get()))
        model.create()
        assertTrue(model.state.value.showsProblems, "it needs a title")
        val label = model.state
            .until { it.labels.value != null }
            .labels.value
            .orEmpty()
            .first()
        model.toggleLabel(label)
        model.title.setTextAndPlaceCursorAtEnd("Tiles stay blank offline")
        model.create()
        model.create()
        val created = model.state.until { it.phase is NewIssuePhase.Created }.phase as NewIssuePhase.Created
        assertEquals("Tiles stay blank offline", created.title)
        val after = list.state.until {
            it.list.items
                .orEmpty()
                .size == before.size + 1
        }
        assertEquals(
            created.number,
            after.list.items
                .orEmpty()
                .first()
                .number,
        )
        assertEquals(
            listOf(label.name),
            after.list.items
                .orEmpty()
                .first()
                .labels
                .map { it.name },
        )
        assertEquals(1, tracker.count(AnalyticsAction.CREATE_ISSUE))
    }

    @Test
    fun aWorkItemHasItsType() = demoTest {
        val model = newIssue(repository(AZURE, "northwind/Mobile/Trailhead"))
        assertNull(model.state.value.labels.value)
        model.setType("Task")
        model.title.setTextAndPlaceCursorAtEnd("Update the map key")
        model.create()
        val created = model.state.until { it.phase is NewIssuePhase.Created }.phase as NewIssuePhase.Created
        val issue = koin
            .get<IssueStore>()
            .issues.value.values
            .first { it.number == created.number }
        assertEquals("Task", issue.workItem?.itemType)
    }

    @Test
    fun aTokenThatOnlyReadsKeepsTheIssueAsItWas() = demoTest {
        useToken(GITHUB, "fake-read-only")
        val target = repository(GITHUB, gitHubPath)
        val model = issue(target, firstWithTasks(target))
        model.state.until { it.comments.value != null }
        model.close(CodeIssueCloseReason.COMPLETED)
        assertEquals(CodeHostWrite.ISSUES, model.missingPermission.until { it != null }?.write)
        assertEquals(
            CodeIssueState.OPEN,
            model.state.value.issue.value
                ?.state,
        )

        val form = newIssue(target)
        form.state.until { it.isReadOnly }
        useToken(GITHUB, "fake-token")
        form.state.until { !it.isReadOnly }
    }

    @Test
    fun theToolsWriteAroundWhatIsSelected() {
        val text = TextFieldState("Look here")
        text.edit { selection = TextRange(5, 9) }
        text.surround("**", "bold")
        assertEquals("Look **here**", text.text.toString())
        assertEquals(TextRange(7, 11), text.selection)
        text.edit { selection = TextRange(length) }
        text.addTask("Task")
        assertEquals("Look **here**\n- [ ] Task", text.text.toString())
        assertEquals("Task", text.text.substring(text.selection.min, text.selection.max))
    }
}
