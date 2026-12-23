package one.zerosixteen.stackconnect.feature.now.homescreen

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.model.NowWidgetTarget
import one.zerosixteen.stackconnect.core.sync.PostSyncStep
import one.zerosixteen.stackconnect.core.sync.SyncChange
import one.zerosixteen.stackconnect.core.sync.SyncMode
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.deletion.ResetStep
import one.zerosixteen.stackconnect.feature.now.demoTest
import one.zerosixteen.stackconnect.feature.now.until
import org.koin.core.qualifier.named
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeScreenKeeperTest {
    private class Home(private val fails: Boolean = false) : HomeScreen {
        val calls = MutableStateFlow<List<String>>(emptyList())
        override val followedProjects = MutableStateFlow(emptySet<NowWidgetTarget.FirebaseProject>())

        override val lookChanges = MutableSharedFlow<Unit>()

        override suspend fun loadIcons() = calls.update { it + "icons" }

        override suspend fun update() {
            calls.update { it + "update" }
            check(!fails)
        }

        override suspend fun publishPreviews() = calls.update { it + "previews" }

        override suspend fun clear() = calls.update { it + "clear" }

        fun updates() = calls.value.count { it == "update" }
    }

    @Test
    fun theHomeScreenFollowsWhatChangesInTheAppAndOneLastTimeWhenItLeaves() = demoTest {
        val home = Home()
        val isActive = MutableStateFlow(false)
        val scope = CoroutineScope(Dispatchers.Default + Job())
        try {
            HomeScreenKeeper(koin.get(), home, scope).start(isActive)
            home.calls.until { "previews" in it && "update" in it }
            isActive.value = true
            home.calls.until { home.updates() >= 2 }
            val before = home.updates()
            koin.get<AccountRepository>().run { val _ = update(all().first().copy(name = "Another name")) }
            home.calls.until { home.updates() > before }
            val active = home.updates()
            isActive.value = false
            home.calls.until { home.updates() > active }
            val old = home.updates()
            home.lookChanges.emit(Unit)
            home.calls.until { home.updates() > old && it.count { call -> call == "previews" } == 2 }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun aLauncherThatRefusesAnUpdateDoesNotEndTheAppNorTheUpdates() = demoTest {
        val home = Home(fails = true)
        val scope = CoroutineScope(Dispatchers.Default + Job())
        try {
            HomeScreenKeeper(koin.get(), home, scope).start(flowOf(false, true))
            home.calls.until { home.updates() >= 2 }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun aSyncLoadsTheIconsBeforeItDrawsAndAResetForgetsBeforeItDraws() = runBlocking {
        val home = Home()
        val steps = listOf(HomeScreenStep(home), HomeScreenIconStep(home)).sortedBy { it.phase }
        steps.forEach { it.run(SyncMode.LIGHTWEIGHT, SyncChange()) }
        HomeScreenReset(home).run()
        assertEquals(listOf("icons", "update", "clear", "update"), home.calls.value)
    }

    @Test
    fun aDesktopHasNoHomeScreen() = demoTest {
        koin.get<HomeScreenKeeper>().start(flowOf(true))
        val parts = listOf(named("homeScreenIcons"), named("homeScreen"))
        parts.forEach { koin.get<PostSyncStep>(it).run(SyncMode.FULL, SyncChange()) }
        koin.get<ResetStep>(named("homeScreen")).run()
    }
}
