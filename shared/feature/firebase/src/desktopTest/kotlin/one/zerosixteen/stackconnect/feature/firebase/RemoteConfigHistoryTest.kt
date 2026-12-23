package one.zerosixteen.stackconnect.feature.firebase

import androidx.lifecycle.viewModelScope
import io.github.r1b2ns.stackcore.RemoteConfigSnapshotInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueContent
import io.github.r1b2ns.stackcore.RemoteConfigVersionInfo
import io.github.r1b2ns.stackcore.RemoteConfigVersionPage
import io.ktor.client.request.parameter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withTimeout
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.designsystem.component.ChangeKind
import one.zerosixteen.stackconnect.core.providers.firebase.FirebaseConnection
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigChangeFilter
import one.zerosixteen.stackconnect.feature.firebase.history.ChangePart
import one.zerosixteen.stackconnect.feature.firebase.history.ComparisonViewModel
import one.zerosixteen.stackconnect.feature.firebase.history.ContentsViewModel
import one.zerosixteen.stackconnect.feature.firebase.history.ValueKey
import one.zerosixteen.stackconnect.feature.firebase.history.ValueViewModel
import one.zerosixteen.stackconnect.feature.firebase.history.VersionContent
import one.zerosixteen.stackconnect.feature.firebase.history.VersionDetailViewModel
import one.zerosixteen.stackconnect.feature.firebase.history.VersionListViewModel
import one.zerosixteen.stackconnect.feature.firebase.history.contents
import one.zerosixteen.stackconnect.feature.firebase.history.inOrder
import one.zerosixteen.stackconnect.feature.firebase.history.isExpired
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds

class RemoteConfigHistoryTest {
    private fun Demo.versions(isPicker: Boolean = false, project: String = TRAILHEAD) =
        keep(koin.get<VersionListViewModel> { parametersOf(NORTHWIND, project, isPicker) })

    private fun Demo.version(number: String, project: String = TRAILHEAD) =
        keep(koin.get<VersionDetailViewModel> { parametersOf(NORTHWIND, project, number) })

    private fun Demo.comparison(from: String, to: String, project: String = TRAILHEAD) =
        keep(koin.get<ComparisonViewModel> { parametersOf(NORTHWIND, project, from, to) })

    private fun Demo.value(from: String?, to: String, key: ValueKey) =
        keep(koin.get<ValueViewModel> { parametersOf(NORTHWIND, TRAILHEAD, from, to, key) })

    private fun Demo.contents(number: String, parameter: String? = null) =
        keep(koin.get<ContentsViewModel> { parametersOf(NORTHWIND, TRAILHEAD, number, parameter) })

    private suspend fun VersionDetailViewModel.changes() = state.until { it.changes != null && !it.load.isSyncing }

    /** The list two at a time, and what stops it. */
    private class Pages(private val real: FirebaseConnection, var failure: Outcome.Failure? = null) : FirebaseConnection by real {
        override suspend fun versions(projectId: String, pageToken: String?): Outcome<RemoteConfigVersionPage> {
            if (pageToken != null) failure?.let { return it }
            return real.versions(projectId, null).map { all ->
                val start = pageToken?.toInt() ?: 0
                val next = (start + 2).takeIf { it < all.versions.size }
                all.copy(versions = all.versions.drop(start).take(2), nextPageToken = next?.toString())
            }
        }
    }

    /** A version whose content cannot be read. */
    private class Missing(private val real: FirebaseConnection, private val number: String, private val answer: Outcome.Failure) :
        FirebaseConnection by real {
        override suspend fun snapshot(projectId: String, version: RemoteConfigVersionInfo): Outcome<RemoteConfigSnapshotInfo> =
            if (version.number == number) answer else real.snapshot(projectId, version)
    }

    @Test
    fun theVersionsSayWhatTheyAre() = demoTest {
        val versions = versions().state.until { it.days != null }.versions
        assertEquals((47 downTo 41).map(Int::toString), versions.map { it.number })
        assertTrue(versions.first().isCurrent)
        assertEquals("43", versions.first { it.isRollback }.rollbackSource)
        assertTrue(versions.first { it.number == "44" }.isForced)
        assertNotNull(versions.first { it.number == "46" }.serviceEmail)
    }

    @Test
    fun theNextPageComesOnceAndAFailureWaitsForTheUser() = demoTest {
        var pages: Pages? = null
        answer { real -> Pages(real, offline()).also { pages = it } }
        val model = versions()
        model.state.until { it.versions.size == 2 && it.hasMore }
        model.loadMore()
        assertEquals(
            2,
            model.state
                .until { it.isMoreFailed }
                .versions.size,
        )
        answer { Pages(it) }
        model.loadMore()
        assertTrue(model.state.value.isMoreFailed)
        model.loadMore(isRetry = true)
        model.state.until { it.versions.size == 4 }
        assertNotNull(pages)
    }

    @Test
    fun aThirdChoiceTakesThePlaceOfTheFirst() = demoTest {
        val model = versions()
        model.state.until { it.days != null }
        model.pick("47")
        assertNull(model.state.value.picked)
        model.startPicking()
        listOf("47", "45", "43").forEach(model::pick)
        assertEquals(listOf("45", "43"), model.state.until { it.picked?.size == 2 && "43" in it.picked }.picked)
        assertEquals("43" to "45", inOrder("45", "43"))
    }

    @Test
    fun aVersionShowsWhatChangedSinceTheOneBefore() = demoTest {
        val changes = checkNotNull(version("47").changes().changes)
        assertEquals("46", changes.since)
        assertEquals(6, changes.parameterCount)
        assertEquals(1, changes.conditionCount)
        assertNotNull(
            changes.cards.conditions
                .single()
                .order,
        )
        assertEquals(
            ChangeKind.ADDED,
            changes.cards.parameters
                .first { it.key == "parameter/offline_maps_v2_enabled" }
                .kind,
        )
        assertEquals(
            ChangeKind.REMOVED,
            changes.cards.parameters
                .first { it.key == "parameter/legacy_banner_text" }
                .kind,
        )
        assertTrue(
            changes.cards.parameters
                .first { it.key == "parameter/map_style_config" }
                .parts
                .first() is ChangePart.Lines,
        )
    }

    @Test
    fun theChangesAreFilteredAndSearched() = demoTest {
        val model = version("47")
        model.changes()
        model.pick(RemoteConfigChangeFilter.ADDED)
        assertEquals(
            1,
            model.state
                .until { it.filter == RemoteConfigChangeFilter.ADDED }
                .changes
                ?.cards
                ?.all
                ?.size,
        )
        model.pick(RemoteConfigChangeFilter.ALL)
        model.search("gps")
        assertEquals(
            1,
            model.state
                .until {
                    it.changes
                        ?.cards
                        ?.all
                        ?.size == 1
                }.changes
                ?.parameterCount,
        )
    }

    @Test
    fun aPublicationThatOnlyMovedSpacesHasNoKindOfChange() = demoTest {
        val cards = checkNotNull(version("43").changes().changes).cards.parameters
        assertNull(cards.first { it.key == "parameter/map_style_config" }.kind)
        assertEquals(true, version("42").changes().changes?.isSame)
    }

    @Test
    fun whatTheAppCannotDescribeIsSaid() = demoTest {
        assertEquals(true, version("111", MOSAIC).changes().changes?.hasUnknown)
    }

    @Test
    fun versionsGoogleDroppedAreSaid() = demoTest {
        assertIs<VersionContent.NoEarlier>(version("110", MOSAIC).state.until { it.content != null }.content)
        assertTrue(version("109", MOSAIC).state.until { it.isExpired }.isExpired)
        assertTrue(version("7").state.until { it.isExpired }.isExpired)
    }

    @Test
    fun theListIsReadAgainAlthoughTheExpiredVersionCloses() = demoTest {
        val asked = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<Unit>()
        val done = CompletableDeferred<Unit>()
        val model = version("7")
        model.state.until { it.isExpired }
        answer { real ->
            object : FirebaseConnection by real {
                override suspend fun versions(projectId: String, pageToken: String?): Outcome<RemoteConfigVersionPage> {
                    val _ = asked.complete(Unit)
                    answer.await()
                    return real.versions(projectId, pageToken).also { val _ = done.complete(Unit) }
                }
            }
        }
        model.reloadList()
        withTimeout(20.seconds) { asked.await() }
        model.viewModelScope.cancel()
        val _ = answer.complete(Unit)
        withTimeout(20.seconds) { done.await() }
    }

    @Test
    fun theOlderAndTheNewerVersionShowInPlace() = demoTest {
        val model = version("47")
        assertFalse(model.changes().hasNewer)
        model.showOlder()
        val older = model.state.until { it.number == "46" && it.changes != null }
        assertEquals("45", older.changes?.since)
        assertTrue(older.hasNewer)
        model.showNewer()
        model.state.until { it.number == "47" && it.changes != null }
    }

    @Test
    fun aComparisonGoesFromTheOlderToTheNewer() = demoTest {
        val state = comparison("47", "44").state.until { it.changes != null }
        assertEquals("44" to "47", state.from to state.to)
        assertEquals(true, state.toVersion?.isCurrent)
        assertEquals(
            true,
            comparison("43", "45")
                .state
                .until { it.changes != null }
                .changes
                ?.isSame,
        )
    }

    @Test
    fun oneSideThatFailsIsNamedAndCanBeReplaced() = demoTest {
        answer { Missing(it, "44", offline()) }
        val model = comparison("44", "47")
        val failed = model.state.until { it.failedSide != null }.failedSide
        assertEquals("44" to "47", failed?.number to failed?.loaded)
        assertEquals(false, failed?.isExpired)
        model.replaceFailed("46")
        assertEquals("46" to "47", model.state.until { it.changes != null }.let { it.from to it.to })
    }

    @Test
    fun aVersionThatExpiredIsNotTriedAgain() = demoTest {
        answer { Missing(it, "44", Outcome.Failure(AppError.Refused(Reason.VERSION_EXPIRED))) }
        assertEquals(
            true,
            comparison("44", "47")
                .state
                .until { it.failedSide != null }
                .failedSide
                ?.isExpired,
        )
    }

    @Test
    fun aValueShowsLineByLineAndKeepsWhatWasPublished() = demoTest {
        val state = value("46", "47", ValueKey("map_style_config")).state.until { it.after != null }
        assertTrue(state.isJson)
        assertTrue(checkNotNull(state.diff).additions > 0)
        assertFalse('\n' in state.after?.text.orEmpty())
        val formatted = value("42", "43", ValueKey("map_style_config")).state.until { it.after != null }
        assertNull(formatted.diff)
        assertTrue('\n' in formatted.after?.text.orEmpty())
    }

    @Test
    fun aValueOfOneVersionAndTheWholeTemplateShow() = demoTest {
        val single = value(null, "46", ValueKey("max_offline_regions", "Premium")).state.until { it.after != null }
        assertEquals("50", single.after?.text)
        assertNull(single.before)
        val template = value("46", "47", ValueKey()).state.until { it.after != null }
        assertNotNull(template.diff)
    }

    @Test
    fun theContentsOfAVersionAreReadOnlyAndSearched() = demoTest {
        val model = contents("46")
        val contents = checkNotNull(model.state.until { it.contents != null }.contents)
        assertEquals(listOf(1, 2, 3, 4), contents.conditions.map { it.priority })
        assertNull(contents.groups.last().name)
        model.search("offline")
        assertTrue(
            model.state
                .until { it.contents?.conditions?.isEmpty() == true }
                .contents
                ?.groups
                .orEmpty()
                .isNotEmpty(),
        )
        assertEquals(
            "5",
            contents("45", "gps_interval_seconds").state.until { it.parameter != null }.parameter?.let {
                (it.defaultValue?.content as? RemoteConfigValueContent.Text)?.value
            },
        )
    }
}
