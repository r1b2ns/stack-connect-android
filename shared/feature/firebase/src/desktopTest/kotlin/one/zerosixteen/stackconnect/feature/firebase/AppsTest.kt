package one.zerosixteen.stackconnect.feature.firebase

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import io.github.r1b2ns.stackcore.FirebaseAppKind
import io.github.r1b2ns.stackcore.FirebaseAppsFailure
import io.github.r1b2ns.stackcore.FirebaseAppsResult
import io.github.r1b2ns.stackcore.GoogleApiException
import io.github.r1b2ns.stackcore.NewFirebaseApp
import io.github.r1b2ns.stackcore.StackException
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.FirebaseAppPlatform
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.providers.firebase.FirebaseConnection
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_firebase_bundle_id_missing
import one.zerosixteen.stackconnect.core.resources.android_firebase_uncertain
import one.zerosixteen.stackconnect.core.resources.app_removed
import one.zerosixteen.stackconnect.core.sync.data.FirebaseProjectRepository
import one.zerosixteen.stackconnect.feature.firebase.apps.AppDetailViewModel
import one.zerosixteen.stackconnect.feature.firebase.apps.AppListViewModel
import one.zerosixteen.stackconnect.feature.firebase.apps.ConfigFile
import one.zerosixteen.stackconnect.feature.firebase.apps.NewAppViewModel
import org.koin.core.parameter.parametersOf
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppsTest {
    private fun Demo.list() = keep(koin.get<AppListViewModel> { parametersOf(NORTHWIND, TRAILHEAD) })

    private fun Demo.detail(appId: String) = keep(koin.get<AppDetailViewModel> { parametersOf(NORTHWIND, TRAILHEAD, appId) })

    private fun Demo.newApp() = keep(koin.get<NewAppViewModel> { parametersOf(NORTHWIND, TRAILHEAD) })

    private suspend fun AppListViewModel.loaded() = state.until { it.apps != null && !it.load.isSyncing }

    /** @param isMade the change reaches Google and only its answer gets lost. */
    private class LostAnswers(private val real: FirebaseConnection, private val isMade: Boolean) : FirebaseConnection by real {
        var creations = 0

        override suspend fun createApp(projectId: String, app: NewFirebaseApp): Outcome<Unit> {
            creations++
            if (isMade) real.createApp(projectId, app)
            return lost()
        }

        override suspend fun removeApp(projectId: String, kind: FirebaseAppKind, appId: String): Outcome<Unit> {
            if (isMade) real.removeApp(projectId, kind, appId)
            return lost()
        }
    }

    private class NoAndroid(private val real: FirebaseConnection) : FirebaseConnection by real {
        override suspend fun apps(projectId: String) = real.apps(projectId).map { all ->
            FirebaseAppsResult(
                all.apps.filter { it.kind != FirebaseAppKind.ANDROID },
                listOf(FirebaseAppsFailure(FirebaseAppKind.ANDROID, GoogleApiException.Core(StackException.Network("no answer")))),
            )
        }
    }

    @Test
    fun appsComeByPlatform() = demoTest {
        // The name comes with the projects, which are read before their apps.
        koin.get<FirebaseProjectRepository>().refreshProjects(NORTHWIND)
        val state = list().loaded()
        assertEquals(
            listOf(FirebaseAppPlatform.IOS, FirebaseAppPlatform.ANDROID, FirebaseAppPlatform.WEB),
            state.platforms.map { it.first },
        )
        assertEquals("Trailhead", state.projectName)
    }

    @Test
    fun aPlatformThatFailsIsNamedAndKeepsItsApps() = demoTest {
        val list = list()
        val before = list.loaded().apps
        answer(::NoAndroid)
        list.refresh()
        val state = list.state.until { it.failedPlatforms.isNotEmpty() }
        assertEquals(before, state.apps)
        assertEquals(FirebaseAppPlatform.ANDROID, state.failedPlatforms.single().platform)
        assertTrue(state.failedPlatforms.single().isStored)
    }

    @Test
    fun aPlatformThatNeverLoadedDoesNotLookEmpty() = demoTest {
        forgetLists()
        answer(::NoAndroid)
        val state = list().state.until { it.failedPlatforms.isNotEmpty() && it.apps != null }
        assertFalse(state.failedPlatforms.single().isStored)
        assertTrue(state.apps.orEmpty().none { it.platform == FirebaseAppPlatform.ANDROID })
    }

    @Test
    fun aNewNameShowsInTheListAndTheDetail() = demoTest {
        val list = list()
        val app = list
            .loaded()
            .apps
            .orEmpty()
            .first()
        val detail = detail(app.appId)
        detail.state.until { it.app != null }
        detail.startRenaming()
        detail.rename("Trailhead next")
        assertFalse(detail.state.until { it.app?.displayName == "Trailhead next" && !it.isRenaming }.isRenaming)
        list.state.until { state -> state.apps.orEmpty().any { it.displayName == "Trailhead next" } }
    }

    @Test
    fun theConfigurationFileKeepsItsName() = demoTest {
        val android = list()
            .loaded()
            .apps
            .orEmpty()
            .first { it.platform == FirebaseAppPlatform.ANDROID }
        val detail = detail(android.appId)
        val config = detail.state.until { it.config is ConfigFile.Ready }.config as ConfigFile.Ready
        assertEquals("google-services.json", config.name)
        val folder = createTempDirectory().toFile()
        try {
            val file = assertNotNull(detail.exportConfig(folder))
            assertEquals("google-services.json", file.name)
            assertTrue(android.appId in file.readText())
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun aDeletedAppLeavesTheListThatTellsIt() = demoTest {
        val list = list()
        val app = list
            .loaded()
            .apps
            .orEmpty()
            .first()
        val detail = detail(app.appId)
        detail.state.until { it.app != null }
        detail.delete()
        assertTrue(detail.state.until { it.isDeleted }.isDeleted)
        list.state.until { state -> state.apps.orEmpty().none { it.appId == app.appId } }
        assertEquals(UiText.of(Res.string.app_removed), list.notices.first().text)
    }

    @Test
    fun aDeletionWhoseAnswerGotLostIsFoundMade() = demoTest {
        val list = list()
        val app = list
            .loaded()
            .apps
            .orEmpty()
            .first()
        answer { LostAnswers(it, isMade = true) }
        list.delete(app)
        list.state.until { state -> state.apps.orEmpty().none { it.appId == app.appId } }
        assertEquals(UiText.of(Res.string.app_removed), list.notices.first().text)
        assertNull(list.problem.value)
    }

    @Test
    fun aNewAppNeedsItsIdentifier() = demoTest {
        val form = newApp()
        form.next()
        form.create()
        assertEquals(UiText.of(Res.string.android_firebase_bundle_id_missing), form.state.value.identifierError)
        assertEquals(0, tracker.count(AnalyticsAction.CREATE_FIREBASE_APP))
    }

    @Test
    fun aNewAppShowsInTheList() = demoTest {
        val list = list()
        list.loaded()
        val form = newApp()
        form.pick(FirebaseAppPlatform.ANDROID)
        form.next()
        form.identifier.setTextAndPlaceCursorAtEnd(" com.northwind.fresh ")
        form.create()
        form.create()
        assertTrue(form.state.until { it.isSent }.isSent)
        // The form is still closing.
        form.isWriting.until { !it }
        form.create()
        assertFalse(form.isWriting.value)
        val state = list.state.until { state -> state.apps.orEmpty().any { it.identifier == "com.northwind.fresh" } }
        assertEquals(1, state.apps.orEmpty().count { it.identifier == "com.northwind.fresh" })
        assertEquals(1, tracker.count(AnalyticsAction.CREATE_FIREBASE_APP))
    }

    @Test
    fun aCreationWithoutAnAnswerIsUncertainAndNotOfferedAgain() = demoTest {
        val list = list()
        list.loaded()
        var google: LostAnswers? = null
        answer { real -> google ?: LostAnswers(real, isMade = false).also { google = it } }
        val form = newApp()
        form.pick(FirebaseAppPlatform.WEB)
        form.next()
        form.create()
        form.state.until { it.isSent }
        val problem = list.problem.until { it != null }
        assertEquals(UiText.of(Res.string.android_firebase_uncertain), problem?.title)
        assertEquals(1, google?.creations)
    }
}
