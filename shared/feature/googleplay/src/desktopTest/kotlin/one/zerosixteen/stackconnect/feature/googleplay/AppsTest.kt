package one.zerosixteen.stackconnect.feature.googleplay

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.navigation.GooglePlayReleaseRoute
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayConnection
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.permission_denied
import one.zerosixteen.stackconnect.feature.googleplay.app.AppSection
import one.zerosixteen.stackconnect.feature.googleplay.app.AppViewModel
import one.zerosixteen.stackconnect.feature.googleplay.list.AddAppViewModel
import one.zerosixteen.stackconnect.feature.googleplay.list.AppListViewModel
import one.zerosixteen.stackconnect.feature.googleplay.tracks.ReleaseViewModel
import one.zerosixteen.stackconnect.feature.googleplay.tracks.TracksViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppsTest {
    private fun Demo.list() = keep(AppListViewModel(NORTHWIND, koin.get(), tracker))

    private fun Demo.app(packageName: String = TRAILHEAD) =
        keep(AppViewModel(NORTHWIND, packageName, koin.get(), koin.get(), tracker))

    @Test
    fun theListShowsWhatEachTrackDoes() = demoTest {
        val state = list().state.until { !it.isLoading && it.apps.any { app -> app.lines.isNotEmpty() } }
        val trailhead = state.apps.first { it.packageName == TRAILHEAD }
        assertEquals("Trailhead", trailhead.name)
        assertTrue(trailhead.lines.isNotEmpty())
        assertTrue(state.canViewUsers)
    }

    @Test
    fun aHiddenAppCanBeTakenBack() = demoTest {
        val model = list()
        val row = model.state
            .until { it.apps.isNotEmpty() }
            .apps
            .first()
        model.hide(row)
        assertTrue(model.state.until { it.apps.none { app -> app.packageName == row.packageName } }.hasHidden)
        model.notices.first { it.actionText != null }.onAction()
        val _ = model.state.until { it.apps.any { app -> app.packageName == row.packageName } }
    }

    @Test
    fun anAppIsAddedOnlyWhenTheAccountCanReadIt() = demoTest {
        val model = keep(AddAppViewModel(NORTHWIND, koin.get(), koin.get(), koin.get(), koin.get(), tracker))
        model.add("  ")
        assertTrue(model.state.value.fieldError != null)
        model.add("com.unknown.nothing")
        assertTrue(
            model.state
                .until { it.failure != null }
                .isDone
                .not(),
        )
        val _ = model.isWriting.until { !it }
        model.add(TRAILHEAD)
        val _ = model.state.until { it.isDone }
        val _ = model.isWriting.until { !it }
        model.add(TRAILHEAD)
        assertFalse(model.isWriting.value)
    }

    @Test
    fun theAppFollowsTheFlagOfTheReleases() = demoTest {
        val model = app()
        val open = model.state.until { !it.isLoading && it.tracks.isNotEmpty() }
        assertTrue(open.canAdd)
        assertEquals("Trailhead", open.app?.name)
        flags.allowReleases(false)
        val closed = model.state.until { !it.canAdd }
        assertFalse(closed.canAct)
        assertTrue(closed.tracks.isNotEmpty())
    }

    @Test
    fun aSectionWithoutPermissionSaysWhy() = demoTest {
        setAccount { it.copy(origin = AccountOrigin.IMPORTED, rules = it.rules.copy(review = emptyList())) }
        val model = app()
        var isOpened = false
        model.open(AppSection.REVIEWS) { isOpened = true }
        val problem = model.problem.until { it != null }
        assertEquals(UiText.of(Res.string.permission_denied), problem?.title)
        assertFalse(isOpened)
    }

    @Test
    fun anAppOutsideTheScopeIsUnavailable() = demoTest {
        setAccount { it.copy(appsBundles = listOf(LEDGER)) }
        assertTrue(app().state.until { !it.isLoading }.isOutOfScope)
        assertFalse(app(LEDGER).state.until { !it.isLoading }.isOutOfScope)
    }

    @Test
    fun aSectionTheAccountMayNotSeeIsNeverRead() = demoTest {
        setAccount { it.copy(appsBundles = listOf(LEDGER)) }
        var reads = 0
        answer { real ->
            object : PlayConnection by real {
                override suspend fun tracks(packageName: String): Outcome<List<GooglePlayTrackModel>> {
                    reads++
                    return real.tracks(packageName)
                }
            }
        }
        val model = keep(TracksViewModel(NORTHWIND, TRAILHEAD, koin.get(), koin.get(), koin.get(), tracker))
        val _ = model.state.until { it.denial != null && !it.isLoading }
        assertEquals(0, reads)
    }

    @Test
    fun editsOfAReleaseAreKeptUntilTheyAreSaved() = demoTest {
        val tracks = keep(TracksViewModel(NORTHWIND, TRAILHEAD, koin.get(), koin.get(), koin.get(), tracker))
        val _ = tracks.state.until { it.content != null && !it.isSyncing }
        val route = GooglePlayReleaseRoute.of(NORTHWIND, TRAILHEAD, "production", listOf("4210"))
        val model = keep(ReleaseViewModel(route, koin.get(), koin.get(), tracker))
        val state = model.state.until { !it.isLoading && it.row != null }
        assertTrue(state.canEdit)
        assertFalse(model.hasChanges)
        model.name.state.setTextAndPlaceCursorAtEnd("Autumn")
        assertTrue(model.hasChanges)
        val change = model.changes()
        assertEquals("Autumn", change.name)
        assertEquals(null, change.notes)
        model.discard()
        assertFalse(model.hasChanges)
    }

    @Test
    fun aReleaseThatIsGoneSaysSo() = demoTest {
        val route = GooglePlayReleaseRoute.of(NORTHWIND, TRAILHEAD, "production", listOf("1"))
        val model = keep(ReleaseViewModel(route, koin.get(), koin.get(), tracker))
        assertTrue(model.state.until { !it.isLoading }.isGone)
    }
}
