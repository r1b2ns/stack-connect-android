package one.zerosixteen.stackconnect.feature.code

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.model.CodeTagNameIssue
import one.zerosixteen.stackconnect.feature.code.browsing.RefSelections
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.home.shown
import one.zerosixteen.stackconnect.feature.code.refs.BranchFilter
import one.zerosixteen.stackconnect.feature.code.refs.BranchesViewModel
import one.zerosixteen.stackconnect.feature.code.refs.NewTagPhase
import one.zerosixteen.stackconnect.feature.code.refs.NewTagViewModel
import one.zerosixteen.stackconnect.feature.code.refs.TagSource
import one.zerosixteen.stackconnect.feature.code.refs.TagsViewModel
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RefsTest {
    private val hosts = listOf(
        GITHUB to "northwind-labs/trailhead-ios",
        GITLAB to "northwind/platform/api-gateway",
        AZURE to "northwind/Mobile/Trailhead",
    )

    private fun Demo.newTag(target: RepositoryRef): NewTagViewModel = keep(koin.get { parametersOf(target) })

    @Test
    fun branchesOpenAtTheFirstUsefulFilterAndSelect() = demoTest {
        for ((account, path) in hosts) {
            val target = repository(account, path)
            val branches = keep(koin.get<BranchesViewModel> { parametersOf(target) })
            val state = branches.state.until { it.filter != null && it.all.value != null && it.selected != null }
            assertEquals(BranchFilter.YOURS, state.filter)
            assertTrue(state.shown.first().isDefault)
            branches.show(BranchFilter.ALL)
            val all = branches.state.until { it.filter == BranchFilter.ALL }.shown
            assertTrue(all.size >= state.shown.size)
            branches.select(all.last())
            assertEquals(all.last().reference, koin.get<RefSelections>().of(target).value)
            branches.select(all.first())
            assertNull(koin.get<RefSelections>().of(target).value)
        }
    }

    @Test
    fun aTagIsMadeOnceOnTheTipOfTheBranch() = demoTest {
        for ((account, path) in hosts) {
            val target = repository(account, path)
            val tags = keep(koin.get<TagsViewModel> { parametersOf(target) })
            val before = tags.state
                .until { it.all.value != null }
                .shown.size
            val form = newTag(target)
            form.state.until { it.branch != null && !it.branches.isLoading }
            form.name.setTextAndPlaceCursorAtEnd("v9.1.0")
            assertEquals("Release v9.1.0", snapshotFlow { form.message.text.toString() }.until { it.endsWith("v9.1.0") })
            form.create()
            form.create()
            val created = assertIs<NewTagPhase.Created>(form.state.until { it.phase is NewTagPhase.Created }.phase)
            assertTrue(created.isAnnotated)
            tags.reload()
            tags.state.until { it.shown.size == before + 1 }
        }
        assertEquals(3, tracker.count(AnalyticsAction.CREATE_TAG))
    }

    @Test
    fun aTagOfACommitCanBeLightweight() = demoTest {
        val form = newTag(repository(GITHUB, "northwind-labs/trailhead-ios"))
        form.state.until { it.branch != null }
        form.setSource(TagSource.COMMIT)
        val commits = form.state
            .until { it.commits.value != null }
            .commits.value
            .orEmpty()
        assertEquals(10, commits.size)
        form.setCommit(commits[3])
        form.setAnnotated(false)
        form.name.setTextAndPlaceCursorAtEnd("build-88")
        form.create()
        val created = assertIs<NewTagPhase.Created>(form.state.until { it.phase is NewTagPhase.Created }.phase)
        assertEquals(commits[3].sha to false, created.sha to created.isAnnotated)
    }

    @Test
    fun whatIsWrongShowsBeforeAnythingIsSent() = demoTest {
        val target = repository(GITHUB, "northwind-labs/trailhead-ios")
        val form = newTag(target)
        val existing = form.state.until { it.branch != null && it.suggestions.latest != null }.suggestions
        assertEquals(existing.suggestions.first().name, snapshotFlow { form.name.text.toString() }.until { it.isNotEmpty() })
        for ((name, issue) in listOf(
            "" to CodeTagNameIssue.EMPTY,
            "with space" to CodeTagNameIssue.INVALID,
            existing.latest.orEmpty() to CodeTagNameIssue.EXISTS,
        )) {
            form.name.setTextAndPlaceCursorAtEnd(name)
            form.create()
            form.state.until { it.nameIssue == issue && it.showsProblems }
            form.isWriting.until { !it }
        }
        form.name.setTextAndPlaceCursorAtEnd("protected/one")
        form.message.setTextAndPlaceCursorAtEnd("")
        form.create()
        form.isWriting.until { !it }
        assertEquals(0, tracker.count(AnalyticsAction.CREATE_TAG))

        form.message.setTextAndPlaceCursorAtEnd("Mine")
        form.create()
        form.state.until { it.isBlocked }
        form.name.setTextAndPlaceCursorAtEnd("open/one")
        form.state.until { !it.isBlocked }
        assertEquals("Mine", form.message.text.toString())
    }

    @Test
    fun aTokenThatOnlyReadsIsToldInTheForm() = demoTest {
        useToken(GITLAB, "fake-read-only")
        val form = newTag(repository(GITLAB, "northwind/platform/api-gateway"))
        form.state.until { it.isReadOnly }
        form.create()
        assertEquals(0, tracker.count(AnalyticsAction.CREATE_TAG))
        form.name.setTextAndPlaceCursorAtEnd("typed-before")
        useToken(GITLAB, "fake-token")
        form.state.until { !it.isReadOnly }
        assertEquals("typed-before", form.name.text.toString())
    }
}
