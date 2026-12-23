package one.zerosixteen.stackconnect.feature.onboarding

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import one.zerosixteen.stackconnect.core.backup.BackupImportReport
import one.zerosixteen.stackconnect.core.backup.OnboardingBackupStore
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.model.HomeWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.providers.ServiceCategory
import one.zerosixteen.stackconnect.core.security.OwnerCheck
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.feature.onboarding.flow.AccountSyncStatus
import one.zerosixteen.stackconnect.feature.onboarding.flow.AppLockTry
import one.zerosixteen.stackconnect.feature.onboarding.flow.ItemGroup
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingEnd
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingProfile
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingStep
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingViewModel
import one.zerosixteen.stackconnect.feature.onboarding.flow.byCompany
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    private val OnboardingViewModel.step get() = state.value.step

    private fun OnboardingViewModel.goTo(step: OnboardingStep) {
        var steps = 0
        while (this.step != step && steps++ < 12) onSkip()
        assertEquals(step, this.step)
    }

    private suspend fun OnboardingFixture.widgets(): List<HomeWidgetKind> =
        StackJson.decodeFromString<List<HomeWidgetConfiguration>>(preferences.get(PreferenceKeys.homeWidgetConfigurations)).map { it.kind }

    @Test
    fun theRoleGivesHomeItsWidgets() = onboardingTest { app ->
        val viewModel = app.onboarding()
        assertEquals("first_launch", app.event("onboarding_started")?.get("entry"))
        repeat(3) { viewModel.onPrimary() }
        assertEquals(OnboardingStep.Profile, viewModel.step)
        assertFalse(viewModel.state.value.isPrimaryEnabled)
        viewModel.onProfile(OnboardingProfile.MARKETING)
        viewModel.onPrimary()
        assertEquals(OnboardingStep.Connect(ServiceCategory.CODE), viewModel.step)
        assertEquals(OnboardingProfile.MARKETING.widgets, app.widgets())
        assertEquals("marketing", app.preferences.get(PreferenceKeys.onboardingProfile))
        assertEquals(
            setOf("marketing"),
            app.analytics.properties.values
                .toSet(),
        )
    }

    @Test
    fun withoutARoleHomeStartsWithABitOfEverything() = onboardingTest { app ->
        val viewModel = app.onboarding()
        viewModel.onSkip()
        viewModel.onSkip()
        assertEquals(OnboardingProfile.OTHER.widgets, app.widgets())
        assertEquals("", app.preferences.get(PreferenceKeys.onboardingProfile))
        assertEquals("none", app.event("onboarding_home_preset")?.get("kind"))
    }

    @Test
    fun aHomeThatTheUserArrangedStays() = onboardingTest { app ->
        app.preferences.set(PreferenceKeys.homeWidgetConfigurations, "[]")
        val viewModel = app.onboarding()
        viewModel.goTo(OnboardingStep.Projects)
        assertEquals("[]", app.preferences.get(PreferenceKeys.homeWidgetConfigurations))
        assertEquals("false", app.event("onboarding_home_preset")?.get("applied"))
    }

    @Test
    fun withoutAccountsItEndsAndDoesNotComeBack() = onboardingTest { app ->
        val viewModel = app.onboarding()
        viewModel.goTo(OnboardingStep.Projects)
        viewModel.onSecondary()
        assertEquals(OnboardingStep.Connect(ServiceCategory.CODE), viewModel.step, "Connect an account")
        viewModel.goTo(OnboardingStep.Projects)
        viewModel.onPrimary()
        advanceUntilIdle()
        assertEquals(OnboardingEnd.NO_ACCOUNTS, viewModel.state.value.end)
        assertTrue(app.preferences.get(PreferenceKeys.hasSeenWelcome))
        assertEquals("1.0.0", app.preferences.get(PreferenceKeys.lastSeenReleaseNotesVersion))
        assertEquals("", app.preferences.get(PreferenceKeys.onboardingSession))
        assertEquals("no_accounts", app.event("onboarding_completed")?.get("result"))
    }

    @Test
    fun aServiceThatCannotBeAddedHasNoPlace() = onboardingTest { app ->
        app.flags.set(FeatureFlag.GOOGLE_PLAY_ACCOUNTS, false)
        val state = app.onboarding().state.value
        assertEquals(listOf(ProviderType.APPLE), state.providers[ServiceCategory.STORES])
        assertFalse(state.hasGooglePlay)
    }

    @Test
    fun aClosedWizardIsACancel() = onboardingTest { app ->
        val viewModel = app.onboarding()
        viewModel.goTo(OnboardingStep.Connect(ServiceCategory.STORES))
        viewModel.accounts.onConnect(ProviderType.APPLE)
        assertTrue(viewModel.state.value.isBusy)
        assertNull(viewModel.state.value.previous)
        viewModel.onReturn()
        advanceUntilIdle()
        assertFalse(viewModel.state.value.isBusy)
        assertEquals("app_store_connect", app.event("onboarding_wizard_cancel")?.get("kind"))
        assertEquals(OnboardingStep.Connect(ServiceCategory.STORES), viewModel.step)
    }

    @Test
    fun newAccountsSyncBeforeTheWayOn() = onboardingTest { app ->
        val viewModel = app.onboarding()
        viewModel.goTo(OnboardingStep.Connect(ServiceCategory.STORES))
        viewModel.accounts.onConnect(ProviderType.APPLE)
        app.connectAccounts()
        viewModel.onReturn()
        advanceUntilIdle()
        val accounts = viewModel.state.value.accounts
        assertTrue(accounts.isNotEmpty())
        assertEquals(setOf(AccountSyncStatus.SYNCED), accounts.map { it.status }.toSet())
        assertFalse(viewModel.state.value.isLocked)
        assertNotNull(app.event("onboarding_account_connected"))
        assertEquals("success", app.event("onboarding_account_synced")?.get("result"))
    }

    @Test
    fun aProjectIsMadeFromASuggestion() = onboardingTest { app ->
        app.connectAccounts()
        val viewModel = app.onboarding()
        // Something the demo has already in a project is not suggested.
        val projects = app.koin.get<ProjectRepository>()
        val before = projects.observe().first()
        viewModel.goTo(OnboardingStep.Projects)
        viewModel.onPrimary()
        advanceUntilIdle()
        if (viewModel.step == OnboardingStep.Suggestions) {
            viewModel.projects.onSuggestion(
                viewModel.state.value.suggestions
                    .first(),
            )
        }
        assertEquals(OnboardingStep.Name, viewModel.step)
        viewModel.projects.name.setTextAndPlaceCursorAtEnd("  Trailhead  ")
        viewModel.projects.onColor(StackProjectColor.PINK)
        viewModel.onPrimary()
        assertEquals(OnboardingStep.Items, viewModel.step)

        viewModel.projects.onGroup(ItemGroup.APP_STORE)
        val rows = viewModel.state.value.rows
            .filter { it.group == ItemGroup.APP_STORE }
        val company = rows.byCompany("").first()
        viewModel.projects.onCompany(company, isOn = true)
        assertTrue(company.rows.all { it.item in viewModel.state.value.draft.items })
        viewModel.projects.onCompany(company, isOn = false)
        assertTrue(company.rows.none { it.item in viewModel.state.value.draft.items })
        viewModel.projects.onItem(company.rows.first().item)
        viewModel.onPrimary()
        viewModel.onPrimary()
        assertEquals(OnboardingStep.Review, viewModel.step)
        viewModel.onPrimary()
        advanceUntilIdle()

        assertEquals(OnboardingStep.Created, viewModel.step)
        val created = (projects.observe().first() - before.toSet()).single()
        assertEquals("Trailhead" to StackProjectColor.PINK, created.name to created.color)
        assertTrue(company.rows.first().item in created.items)
        assertEquals(before.size, created.sortIndex)
        assertEquals("success", app.event("onboarding_project_created")?.get("result"))
        assertNull(viewModel.state.value.previous)
        viewModel.onPrimary()
        advanceUntilIdle()
        assertEquals(OnboardingEnd.FINISHED, viewModel.state.value.end)
    }

    @Test
    fun aProjectNeedsANameThatFits() = onboardingTest { app ->
        app.connectAccounts()
        val viewModel = app.onboarding()
        viewModel.goTo(OnboardingStep.Projects)
        viewModel.onPrimary()
        advanceUntilIdle()
        if (viewModel.step == OnboardingStep.Suggestions) viewModel.onPrimary()
        viewModel.projects.name.setTextAndPlaceCursorAtEnd("   ")
        viewModel.onPrimary()
        assertTrue(viewModel.state.value.isNameMissing)
        viewModel.projects.name.setTextAndPlaceCursorAtEnd("a".repeat(41))
        viewModel.onPrimary()
        assertEquals(OnboardingStep.Name, viewModel.step)
        assertFalse(viewModel.state.value.isNameMissing)
    }

    @Test
    fun theAppLockIsTheLastQuestion() = onboardingTest { app ->
        app.owner.isAvailable = true
        app.owner.answer = OwnerCheck.CANCELLED
        val viewModel = app.onboarding()
        viewModel.goTo(OnboardingStep.Projects)
        viewModel.onPrimary()
        assertEquals(OnboardingStep.AppLock, viewModel.step)
        assertNull(viewModel.state.value.previous)
        viewModel.onPrimary()
        assertEquals(AppLockTry.CANCELLED, viewModel.state.value.appLockTry)
        assertNull(viewModel.state.value.end)
        app.owner.answer = OwnerCheck.SUCCESS
        viewModel.onPrimary()
        assertEquals(AppLockTry.SUCCEEDED, viewModel.state.value.appLockTry)
        assertNull(viewModel.state.value.end, "the confirmation shows for a moment")
        advanceUntilIdle()
        assertEquals(OnboardingEnd.NO_ACCOUNTS, viewModel.state.value.end)
        assertTrue(app.preferences.get(PreferenceKeys.appLockEnabled))
    }

    @Test
    fun aRestoredBackupBringsItsRole() = onboardingTest { app ->
        val viewModel = app.onboarding()
        val backups = app.koin.get<OnboardingBackupStore>()
        app.connectAccounts()
        val accounts = app.koin.get<AccountRepository>().all()
        backups.add(BackupImportReport(restoredProfile = "support", turnedOnAppLock = true, importedProjectIds = listOf("none")))
        viewModel.onReturn()
        advanceUntilIdle()
        assertEquals(OnboardingStep.Profile, viewModel.step)
        assertEquals(OnboardingProfile.SUPPORT, viewModel.state.value.profile)
        assertFalse(viewModel.state.value.offersAppLock)
        assertEquals(accounts.size, viewModel.state.value.accounts.size)
    }

    @Test
    fun anEarlierOneThatNeverEndedIsToldOnce() = onboardingTest { app ->
        app.onboarding().onPrimary()
        advanceUntilIdle()
        app.clock.advanceBy(5.minutes)
        val next = app.onboarding()
        assertEquals("onboarding_welcome", app.event("onboarding_abandoned")?.get("last_step"))
        assertEquals("resumed", app.event("onboarding_started")?.get("entry"))
        assertEquals(OnboardingStep.Welcome(1), next.step)
    }

    @Test
    fun itGoesOnAfterTheSystemClosedTheApp() = onboardingTest { app ->
        val saved = SavedStateHandle()
        app.onboarding(saved).goTo(OnboardingStep.Connect(ServiceCategory.STORES))
        advanceUntilIdle()
        val next = app.onboarding(SavedStateHandle(mapOf("step" to saved.get<String>("step"))))
        assertEquals(OnboardingStep.Connect(ServiceCategory.STORES), next.step)
        assertNull(app.event("onboarding_abandoned"))
    }

    @Test
    fun leavingTheAppIsCounted() = onboardingTest { app ->
        app.onboarding()
        app.isActive.value = false
        advanceTimeBy(2.seconds)
        assertEquals("false", app.event("onboarding_backgrounded")?.get("in_wizard"))
        app.clock.advanceBy(5.minutes)
        app.isActive.value = true
        runCurrent()
        assertEquals("1_10m", app.event("onboarding_resumed")?.get("away_bucket"))
    }

    @Test
    fun aSwipeIsNotAButton() = onboardingTest { app ->
        val viewModel = app.onboarding()
        viewModel.onSwipe(2)
        assertEquals(OnboardingStep.Welcome(2), viewModel.step)
        assertEquals("swipe", app.event("onboarding_step_exit")?.get("exit"))
        assertNull(app.event("onboarding_next"))
        viewModel.onBack()
        assertEquals(OnboardingStep.Welcome(1), viewModel.step)
        assertNull(viewModel.state.value.previous)
    }
}
