package one.zerosixteen.stackconnect.feature.appstore

import androidx.compose.ui.semantics.error
import one.zerosixteen.stackconnect.core.catalog.activity
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.ReviewSubmissionModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.rejected_by_app_review
import one.zerosixteen.stackconnect.feature.appstore.history.AppHistoryViewModel
import one.zerosixteen.stackconnect.feature.appstore.history.HistoryWords
import one.zerosixteen.stackconnect.feature.appstore.history.buildHistory
import one.zerosixteen.stackconnect.feature.appstore.history.searchHistory
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class HistoryTest {
    private val first = Instant.parse("2026-01-01T10:00:00Z")

    private fun version(id: String, state: AppStoreState, createdAfter: Int) =
        AppStoreVersionModel(id, AppPlatform.IOS, state, versionString = "$id.0", createdDate = first + createdAfter.days, appId = "1")

    private fun submission(id: String, versionId: String?, state: String, sentAfter: Int?) = ReviewSubmissionModel(
        id,
        "1",
        "IOS",
        sentAfter?.let { first + it.days },
        state,
        versionId = versionId,
        submittedByName = "Ana Souza",
    )

    private val history = buildHistory(
        listOf(version("1", AppStoreState.READY_FOR_SALE, 0), version("2", AppStoreState.REJECTED, 10)),
        listOf(
            submission("draft", "2", "READY_FOR_REVIEW", null),
            submission("old", "2", "COMPLETE", 11),
            submission("new", "2", "UNRESOLVED_ISSUES", 13),
            submission("none", null, "COMPLETE", 13),
        ),
    )

    @Test
    fun theNewestVersionComesFirstAndItsCreationLast() {
        assertEquals(listOf("2", "1"), history.map { it.versionId })
        assertEquals(listOf("2/now", "new", "old", "draft", "2/created"), history.first().entries.map { it.id })
        assertNull(
            history
                .first()
                .entries
                .first()
                .date,
        )
        assertEquals(
            UiText.of(Res.string.rejected_by_app_review),
            history
                .first()
                .entries
                .first()
                .activity,
        )
        assertEquals(listOf("1/now", "1/created"), history.last().entries.map { it.id })
    }

    @Test
    fun aSearchKeepsTheWholeVersionOrOnlyWhatMatches() {
        val words = history.map { section ->
            Triple(section, "iOS", section.entries.map { HistoryWords(it, "activity ${it.id}", "status") })
        }
        assertEquals(listOf(history.last()), searchHistory(words, "1.0"))
        assertEquals(2, searchHistory(words, "ios").size)
        assertEquals(listOf("old"), searchHistory(words, "activity old").single().entries.map { it.id })
        assertTrue(searchHistory(words, "nothing").isEmpty())
    }

    @Test
    fun theDemoHasAHistory() = demoTest {
        val model = keep(koin.get<AppHistoryViewModel> { parametersOf(STUDIO, TRAILHEAD) })
        val state = model.state.until { !it.isLoading }
        assertNull(state.error)
        assertTrue(
            state.sections
                .first()
                .entries
                .isNotEmpty(),
        )
    }
}
