package one.zerosixteen.stackconnect.feature.appstore

import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.feature.appstore.common.toProblem
import one.zerosixteen.stackconnect.feature.appstore.submissions.SubmissionAction
import one.zerosixteen.stackconnect.feature.appstore.submissions.SubmissionDetailViewModel
import one.zerosixteen.stackconnect.feature.appstore.submissions.SubmissionsViewModel
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SubmissionsViewModelTest {
    private fun Demo.list() = keep(koin.get<SubmissionsViewModel> { parametersOf(STUDIO, LEDGER) })

    @Test
    fun whatIsOverCannotBeDiscarded() = demoTest {
        val state = list().state.until { it.rows.isNotEmpty() }
        assertTrue(state.showsIntro)
        assertTrue(state.rows.none { it.canDiscard && it.submission.state == "COMPLETE" })
        assertEquals(state.rows.count { it.submission.state != "COMPLETE" }, state.unfinished)
    }

    @Test
    fun aSubmissionIsDiscardedOnceAfterAYes() = demoTest {
        val list = list()
        val row = list.state
            .until { state -> state.rows.any { it.canDiscard } }
            .rows
            .first { it.canDiscard }
        list.ask(SubmissionAction.DISCARD, row.submission)
        assertEquals(
            row.submission,
            list.state
                .until { it.prompt != null }
                .prompt
                ?.submission,
        )

        list.confirm()
        list.confirm()

        list.isWriting.until { !it }
        val after = list.state.until { state -> state.rows.none { it.submission.id == row.submission.id && it.canDiscard } }
        assertTrue(after.unfinished >= 0)
        assertEquals(1, tracker.count(AnalyticsAction.DISCARD_SUBMISSION))
    }

    @Test
    fun theListReadsAgainAfterItsDetailChangedSomething() = demoTest {
        val list = list()
        val row = list.state
            .until { state -> state.rows.any { it.canDiscard } }
            .rows
            .first { it.canDiscard }
        val detail = keep(koin.get<SubmissionDetailViewModel> { parametersOf(STUDIO, LEDGER, row.submission.id) })
        detail.state.until { it.row != null }
        detail.ask(SubmissionAction.DISCARD)
        detail.confirm()
        assertTrue(detail.state.until { it.isDone || detail.problem.value != null }.isDone)
        list.state.until { state -> state.rows.none { it.submission.id == row.submission.id && it.canDiscard } }
    }

    @Test
    fun aRoleThatOnlyLooksHasNoActions() = demoTest {
        setRules { it.copy(version = listOf(AccountPermission.VIEW)) }
        assertTrue(
            list()
                .state
                .until { it.rows.isNotEmpty() }
                .rows
                .none { it.canSubmit || it.canDiscard },
        )
    }

    @Test
    fun whatTheApiCannotRemoveLeadsToTheWebsite() {
        val problem = AppError.Refused(AppError.Refused.Reason.SUBMISSION_NOT_REMOVABLE).toProblem("42")
        assertEquals("https://appstoreconnect.apple.com/apps/42/distribution", problem.link?.url)
        assertNull(AppError.Offline().toProblem("42").link)
    }
}
