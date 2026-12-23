package one.zerosixteen.stackconnect.feature.code

import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRepositorySearchSort
import one.zerosixteen.stackconnect.feature.code.browsing.CiState
import one.zerosixteen.stackconnect.feature.code.list.HiddenRepositoriesViewModel
import one.zerosixteen.stackconnect.feature.code.list.NotImportedRepositoriesViewModel
import one.zerosixteen.stackconnect.feature.code.list.RepositoryListViewModel
import one.zerosixteen.stackconnect.feature.code.list.RepositoryScope
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RepositoryListTest {
    private fun Demo.list(accountId: String): RepositoryListViewModel = keep(koin.get { parametersOf(accountId) })

    @Test
    fun eachHostShowsItsListsWithTheirState() = demoTest {
        val list = list(GITHUB)
        val state = list.state.until { !it.isSyncing && it.counts.size == 3 }
        assertEquals(RepositoryScope.entries, state.scopes)
        assertEquals(3, state.rows.size)
        list.loadSummary("github:northwind-labs/ledger-pocket")
        val row = list.state.until { it.rows.any { row -> row.name == "ledger-pocket" && row.ci is CiState.Known } }.rows.first {
            it.name ==
                "ledger-pocket"
        }
        assertEquals(CiState.Known(CodePipelineStatus.FAILED), row.ci)

        val azure = list(AZURE).state.until { !it.isSyncing && it.rows.isNotEmpty() }
        assertTrue(azure.scopes.isEmpty())
        assertEquals("dev.azure.com/northwind", azure.location)
    }

    @Test
    fun pinsAndHidesOnTheDevice() = demoTest {
        val list = list(GITHUB)
        val row = list.state
            .until { it.rows.size == 3 }
            .rows
            .first()
        list.togglePin(row)
        assertEquals(
            listOf(row.id),
            list.state
                .until { it.pinned.isNotEmpty() }
                .pinned
                .map { it.id },
        )
        list.hide(row.id)
        val hidden = list.state.until { it.rows.size == 2 }
        assertTrue(hidden.hasHidden && hidden.pinned.isEmpty())

        val hiddenList = keep(koin.get<HiddenRepositoriesViewModel> { parametersOf(GITHUB) })
        assertEquals(
            listOf(row.id),
            hiddenList.state
                .until { it.rows.isNotEmpty() }
                .rows
                .map { it.id },
        )
        hiddenList.showAgain(row.id)
        assertEquals(
            3,
            list.state
                .until { it.rows.size == 3 }
                .rows.size,
        )
    }

    @Test
    fun whatIsLeftOutCanBeImportedAgainButTheLastOneStays() = demoTest {
        val list = list(GITHUB)
        val ids = list.state
            .until { !it.isSyncing && it.rows.size == 3 }
            .rows
            .map { it.id }
        list.stopImporting(ids[0])
        // A second tap while the first is on its way changes nothing.
        list.stopImporting(ids[1])
        assertEquals(
            ids.drop(1),
            list.state
                .until { it.rows.size == 2 && it.importsSubset }
                .rows
                .map { it.id },
        )
        list.isWriting.until { !it }
        list.stopImporting(ids[1])
        list.state.until { it.rows.size == 1 }
        list.isWriting.until { !it }
        list.stopImporting(ids[2])
        list.problem.until { it != null }
        assertEquals(1, list.state.value.rows.size)

        val left = keep(koin.get<NotImportedRepositoriesViewModel> { parametersOf(GITHUB) })
        assertEquals(
            2,
            left.state
                .until { it.part.value?.size == 2 }
                .part.value
                ?.size,
        )
        ids.take(2).forEach(left::import)
        left.state.until { it.part.value?.isEmpty() == true }
        // With everything back, what comes later is imported on its own.
        assertFalse(list.state.until { it.rows.size == 3 }.importsSubset)
        assertEquals(2, tracker.count(AnalyticsAction.IMPORT_REPOSITORY))
    }

    @Test
    fun searchesTheWholeHostOnceTheTypingStops() = demoTest {
        val list = list(GITHUB)
        list.state.until { it.rows.size == 3 }
        list.search("tr")
        list.search("trail")
        val found = list.search.until { !it.isLoading && it.results.isNotEmpty() }
        assertEquals("trail", found.query)
        assertTrue(found.results.all { "trail" in it.id })
        list.sort(CodeRepositorySearchSort.MOST_STARS)
        val sorted = list.search.until { it.sort == CodeRepositorySearchSort.MOST_STARS && !it.isLoading }
        assertEquals(sorted.results.sortedByDescending { it.stars }, sorted.results)
        list.search("")
        assertTrue(
            list.search
                .until { it.query.isEmpty() }
                .results
                .isEmpty(),
        )
    }

    @Test
    fun aTokenThatIsNotAcceptedAsksForAnotherAndKeepsTheList() = demoTest {
        val list = list(GITLAB)
        list.state.until { !it.isSyncing && it.rows.isNotEmpty() }
        useToken(GITLAB, "fake-invalid")
        list.refresh()
        val state = list.state.until { it.problem != null }
        assertTrue(state.problem?.needsToken == true && state.rows.isNotEmpty())
        // A new one is used at once, without a pull.
        useToken(GITLAB, "fake-token")
        list.state.until { it.problem == null && !it.isSyncing }
    }
}
