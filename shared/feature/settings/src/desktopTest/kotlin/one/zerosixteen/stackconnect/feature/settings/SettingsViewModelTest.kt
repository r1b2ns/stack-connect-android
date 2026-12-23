package one.zerosixteen.stackconnect.feature.settings

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsService
import one.zerosixteen.stackconnect.core.analytics.NoOpAnalyticsSender
import one.zerosixteen.stackconnect.core.common.DebugInspector
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.security.AppLock
import one.zerosixteen.stackconnect.core.security.AppLockInterval
import one.zerosixteen.stackconnect.core.security.OwnerCheck
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.feature.settings.root.AccountsSummary
import one.zerosixteen.stackconnect.feature.settings.root.SettingsDialog
import one.zerosixteen.stackconnect.feature.settings.root.SettingsViewModel
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private var deletions = 0
    private val sharing = MutableStateFlow(true)
    private val inspector = ScriptedInspector()

    private fun TestScope.viewModel(app: SettingsFixture): SettingsViewModel {
        val viewModel = SettingsViewModel(
            app.koin.get<AccountRepository>().accounts,
            app.attention,
            app.preferences,
            app.koin.get<AppLock>(),
            app.flags,
            app.koin.get(),
            { sharing.value = it },
            { deletions++ },
            app.analytics,
            inspector,
        )
        with(app) { viewModel.watched() }
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    @Test
    fun anAccountThatSignsInAgainByItselfCountsToo() = settingsTest { app ->
        app.seed()
        val account = app.koin
            .get<AccountRepository>()
            .all()
            .first()
        app.issues.value = mapOf(account.id to AccountIssue.RECONNECTING)
        app.koin.loadModules(
            listOf(module { single { AnalyticsService(NoOpAnalyticsSender, get(), backgroundScope, get(), flowOf(false)) } }),
        )
        val viewModel = app.koin.get<SettingsViewModel>()
        with(app) { viewModel.watched() }
        assertEquals(
            1,
            viewModel.state
                .first { (it.accounts?.count ?: 0) > 0 }
                .accounts
                ?.attentionCount,
        )
    }

    @Test
    fun theAccountsAreSummedUp() = settingsTest { app ->
        app.seed()
        val accounts = app.koin.get<AccountRepository>().all()
        app.attention.value = setOf(accounts.first().id, "gone")
        val summary = assertNotNull(viewModel(app).state.first { it.accounts?.count == accounts.size }.accounts)
        assertEquals(1, summary.attentionCount)
        assertEquals(accounts.size, summary.providers.sumOf { it.second })
        assertEquals(ProviderType.APPLE, summary.providers.first().first)
        assertEquals(AccountsSummary(), AccountsSummary.of(emptyList(), setOf("gone")))
    }

    @Test
    fun theRowsFollowTheFlags() = settingsTest { app ->
        val viewModel = viewModel(app)
        app.flags[FeatureFlag.FULL_BACKUP] = false
        app.flags[FeatureFlag.NETWORK_AUDIT] = false
        runCurrent()
        assertFalse(viewModel.state.value.hasBackup || viewModel.state.value.hasAudit)
        app.flags[FeatureFlag.FULL_BACKUP] = true
        runCurrent()
        assertTrue(viewModel.state.value.hasBackup)
        app.flags[FeatureFlag.TIP_JAR] = false
        runCurrent()
        assertFalse(viewModel.state.value.hasTipJar)
        app.flags[FeatureFlag.TIP_JAR] = true
        runCurrent()
        assertTrue(viewModel.state.value.hasTipJar)
    }

    @Test
    fun theInspectorShowsOnlyWhileItRuns() = settingsTest { app ->
        assertNull(viewModel(app).state.value.inspectorName)
        inspector.isRunning = true
        val viewModel = viewModel(app)
        assertEquals("Inspector", viewModel.state.value.inspectorName)
        viewModel.openInspector()
        assertEquals(1, inspector.opened)
    }

    @Test
    fun theLockMovesOnlyAfterTheOwnerConfirmed() = settingsTest { app ->
        val viewModel = viewModel(app)
        app.owner.answer = OwnerCheck.CANCELLED
        viewModel.setLock(true)
        runCurrent()
        assertFalse(viewModel.state.value.lock.isEnabled)
        assertEquals("cancelled", app.event("toggle_app_lock")?.get("result"))
        app.owner.answer = OwnerCheck.SUCCESS
        viewModel.setLock(true)
        viewModel.setLockInterval(AppLockInterval.FIVE_MINUTES)
        runCurrent()
        assertTrue(viewModel.state.value.lock.isEnabled)
        assertEquals(AppLockInterval.FIVE_MINUTES, viewModel.state.value.lock.interval)
        assertEquals("five_minutes", app.event("set_app_lock_interval")?.get("kind"))
    }

    @Test
    fun withoutAScreenLockItSaysWhatToDo() = settingsTest { app ->
        app.owner.isAvailable = false
        val viewModel = viewModel(app)
        viewModel.setLock(true)
        runCurrent()
        assertEquals(SettingsDialog.SetScreenLock, viewModel.state.value.dialog)
        viewModel.openScreenLockSettings()
        runCurrent()
        assertNull(viewModel.state.value.dialog)
        assertEquals(1, app.owner.openedSettings)
    }

    @Test
    fun theSwitchesAreKept() = settingsTest { app ->
        val viewModel = viewModel(app)
        viewModel.setAsksBeforeReview(false)
        viewModel.setUsesDynamicColor(true)
        viewModel.setSharesAnalytics(false)
        runCurrent()
        assertFalse(app.preferences.get(PreferenceKeys.preReviewChecklistEnabled))
        assertTrue(app.preferences.get(PreferenceKeys.usesDynamicColor))
        assertFalse(sharing.value)
        assertEquals("false", app.event("toggle_pre_review_checklist")?.get("enabled"))
    }

    @Test
    fun nothingIsDeletedBeforeTheAnswer() = settingsTest { app ->
        val viewModel = viewModel(app)
        viewModel.askDeleteAll()
        runCurrent()
        assertEquals(SettingsDialog.DeleteAll(0), viewModel.state.value.dialog)
        viewModel.closeDialog()
        assertEquals(0, deletions)
        viewModel.askDeleteAll()
        viewModel.deleteAll()
        runCurrent()
        assertEquals(1, deletions)
        assertNull(viewModel.state.value.dialog)
        assertNotNull(app.event("confirm_delete_all_accounts"))
    }
}

private class ScriptedInspector : DebugInspector {
    override val name = "Inspector"
    override var isRunning = false
    var opened = 0

    override fun start() = Unit

    override fun open(): Boolean {
        opened++
        return isRunning
    }
}
