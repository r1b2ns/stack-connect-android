package one.zerosixteen.stackconnect.feature.onboarding.flow

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.UserPropertySetter
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsStepExit
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsUserProperty
import one.zerosixteen.stackconnect.core.backup.OnboardingBackup
import one.zerosixteen.stackconnect.core.backup.OnboardingBackupStore
import one.zerosixteen.stackconnect.core.backup.transfer.AccountAvailability
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.HomeWidgetConfiguration
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.navigation.OnboardingPushPages
import one.zerosixteen.stackconnect.core.navigation.OnboardingPushResult
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.providers.category
import one.zerosixteen.stackconnect.core.security.AppLock
import one.zerosixteen.stackconnect.core.security.OwnerCheck
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.ProjectInventory
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.feature.onboarding.notices.steady
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

internal class OnboardingDependencies(
    val status: OnboardingStatus,
    val accounts: AccountRepository,
    val providers: AccountAvailability,
    val sync: SyncService,
    val inventory: ProjectInventory,
    val projects: ProjectRepository,
    val backups: OnboardingBackupStore,
    val appLock: AppLock,
    val flags: FeatureFlags,
    val preferences: PreferenceStore,
    val userProperties: UserPropertySetter,
    /** `null` until the app has push. */
    val push: OnboardingPushPages?,
    val clock: Clock,
    val dispatchers: AppDispatchers,
    val isAppActive: Flow<Boolean>,
    /** The last events and settings are written although the screen is already gone. */
    val applicationScope: CoroutineScope,
)

/** The first launch: what the app is, the role, the accounts, the first projects and the app lock. */
@Suppress("TooManyFunctions")
internal class OnboardingViewModel(
    private val saved: SavedStateHandle,
    private val dependencies: OnboardingDependencies,
    analytics: AnalyticsTracker,
) : ViewModel() {
    private val report = OnboardingReport(analytics, dependencies.preferences, dependencies.clock, dependencies.applicationScope)
    private val current = MutableStateFlow(OnboardingUiState())
    val state: StateFlow<OnboardingUiState> = current.asStateFlow()
    val accounts = OnboardingAccounts(viewModelScope, dependencies, current, report) { projects.forgetRegisteredApps() }
    val projects: ProjectMaker = ProjectMaker(viewModelScope, dependencies, current, report, accounts, ::go)

    private var restored = OnboardingBackup()

    /** Only a Home that nobody arranged takes the widgets of the role. */
    private var canApplyPreset = true

    /** How it ends once the pages about push and the app lock are behind. */
    private var pendingEnd: OnboardingEnd? = null
    private var pushResult: OnboardingPushResult? = null

    init {
        viewModelScope.launch { start() }
    }

    private suspend fun start() {
        val earlier = report.takeEarlier()
        val savedStep = OnboardingStep.fromSaved(saved[STEP])
        // With a saved step it is the same onboarding, only the process is another one.
        if (earlier != null && savedStep == null) report.abandoned(earlier)
        val providers = OnboardingStep.categories.associateWith { category ->
            ProviderType.entries.filter { it.category == category && dependencies.providers.canAdd(it) }
        }
        val offersPush = dependencies.push?.isOffered() == true
        current.update {
            it.copy(
                providers = providers,
                offersPush = offersPush,
                offersAppLock = dependencies.appLock.isAvailable && !dependencies.preferences.get(PreferenceKeys.appLockEnabled),
                profile = OnboardingProfile.fromRaw(dependencies.preferences.get(PreferenceKeys.onboardingProfile)),
            )
        }
        accounts.reload()
        restored = dependencies.backups.read()
        accounts.fromBackup = restored.accountIds.toSet()
        showRestored()
        canApplyPreset = isHomeUntouched()
        current.update { state -> state.copy(isLoaded = true, step = savedStep?.takeIf { state.has(it) } ?: state.step) }
        val entry = when {
            earlier != null -> OnboardingEntry.RESUMED
            dependencies.status.resets > 0 -> OnboardingEntry.RESET
            else -> OnboardingEntry.FIRST_LAUNCH
        }
        report.started(current.value, entry, earlier?.takeIf { savedStep != null })
        viewModelScope.launch {
            dependencies.isAppActive.steady().collect { isActive ->
                if (isActive) report.onForeground() else report.onBackground(isInWizard = current.value.isConnecting)
            }
        }
        dependencies.flags.changes.collect { flags ->
            current.update { it.copy(offersRestore = flags.isEnabled(FeatureFlag.FULL_BACKUP)) }
        }
    }

    private fun OnboardingUiState.has(step: OnboardingStep): Boolean =
        step is OnboardingStep.Welcome || step in progressSteps

    private suspend fun isHomeUntouched(): Boolean =
        current.value.accounts.isEmpty() && dependencies.preferences.get(PreferenceKeys.homeWidgetConfigurations).isEmpty()

    // The buttons

    fun onPrimary() {
        val state = current.value
        if (!state.isLoaded || !state.isPrimaryEnabled) return
        when (val step = state.step) {
            is OnboardingStep.Welcome -> {
                report.tap(AnalyticsButton.ONBOARDING_NEXT, AnalyticsParameterKey.PAGE to step.page.analytics)
                val isLast = step.page == OnboardingStep.WELCOME_PAGES
                go(if (isLast) OnboardingStep.Profile else OnboardingStep.Welcome(step.page + 1), AnalyticsStepExit.NEXT)
            }

            OnboardingStep.Profile -> {
                val profile = state.profile ?: return
                report.tap(AnalyticsButton.ONBOARDING_CONTINUE, AnalyticsParameterKey.KIND to profile.raw.analytics)
                leaveProfile(AnalyticsStepExit.NEXT)
            }

            is OnboardingStep.Connect -> {
                report.tap(
                    AnalyticsButton.ONBOARDING_CONTINUE,
                    AnalyticsParameterKey.CATEGORY to step.category.analyticsValue.analytics,
                    AnalyticsParameterKey.COUNT to state.accountsOf(step.category).size.analytics,
                )
                leaveConnect(step, AnalyticsStepExit.NEXT)
            }

            OnboardingStep.Projects -> {
                continueFromProjects(state)
            }

            OnboardingStep.Created -> {
                val count = state.createdProjects.size.analytics
                report.tap(AnalyticsButton.ONBOARDING_GO_HOME, AnalyticsParameterKey.PROJECT_COUNT to count)
                finish(OnboardingEnd.FINISHED, AnalyticsStepExit.NEXT)
            }

            OnboardingStep.AppLock -> {
                turnOnAppLock()
            }

            OnboardingStep.Push -> {}

            else -> {
                continueProject(state, step)
            }
        }
    }

    private fun continueProject(state: OnboardingUiState, step: OnboardingStep) {
        when (step) {
            OnboardingStep.Suggestions -> {
                report.tap(AnalyticsButton.ONBOARDING_PROJECT_SCRATCH)
                projects.startDraft()
                go(OnboardingStep.Name, AnalyticsStepExit.NEXT)
            }

            OnboardingStep.Name -> {
                if (!projects.checkName()) return
                report.tap(
                    AnalyticsButton.ONBOARDING_CONTINUE,
                    AnalyticsParameterKey.STEP to "name".analytics,
                    AnalyticsParameterKey.FROM_SUGGESTION to (state.draft.suggestion != null).analytics,
                )
                go(OnboardingStep.Items, AnalyticsStepExit.NEXT)
            }

            OnboardingStep.Items -> {
                report.tap(
                    AnalyticsButton.ONBOARDING_CONTINUE,
                    AnalyticsParameterKey.STEP to "items".analytics,
                    AnalyticsParameterKey.COUNT to state.draft.items.size.analytics,
                )
                current.update { it.copy(draft = it.draft.copy(reviewedName = projects.trimmedName)) }
                go(OnboardingStep.Review, AnalyticsStepExit.NEXT)
            }

            is OnboardingStep.GroupItems -> {
                val checked = state.draft.items.count { it.provider.group == step.group }
                report.tap(
                    AnalyticsButton.ONBOARDING_CONTINUE,
                    AnalyticsParameterKey.STEP to "items_provider".analytics,
                    AnalyticsParameterKey.KIND to step.group.value.analytics,
                    AnalyticsParameterKey.COUNT to checked.analytics,
                )
                go(OnboardingStep.Items, AnalyticsStepExit.NEXT)
            }

            OnboardingStep.Review -> {
                projects.create()
            }

            else -> {}
        }
    }

    private fun continueFromProjects(state: OnboardingUiState) = when {
        state.restoredProjects.isNotEmpty() -> {
            report.tap(
                AnalyticsButton.ONBOARDING_CONTINUE,
                AnalyticsParameterKey.STEP to "projects_restored".analytics,
                AnalyticsParameterKey.COUNT to state.restoredProjects.size.analytics,
            )
            finish(OnboardingEnd.FINISHED, AnalyticsStepExit.NEXT)
        }

        state.accounts.isEmpty() -> {
            report.tap(AnalyticsButton.ONBOARDING_GO_HOME)
            finish(OnboardingEnd.NO_ACCOUNTS, AnalyticsStepExit.NEXT)
        }

        else -> {
            createProject(state)
        }
    }

    private fun createProject(state: OnboardingUiState) {
        val count = state.createdProjects.size.analytics
        report.tap(AnalyticsButton.ONBOARDING_CREATE_PROJECT, AnalyticsParameterKey.COUNT to count)
        projects.start()
    }

    fun onSecondary() {
        val state = current.value
        if (!state.isLoaded || !state.isSecondaryEnabled) return
        when (state.step) {
            OnboardingStep.Projects -> {
                when {
                    state.restoredProjects.isNotEmpty() -> {
                        createProject(state)
                    }

                    state.accounts.isEmpty() -> {
                        report.tap(AnalyticsButton.ONBOARDING_CONNECT_FIRST)
                        go(state.connectSteps.firstOrNull() ?: OnboardingStep.Profile, AnalyticsStepExit.NEXT)
                    }

                    else -> {
                        report.tap(AnalyticsButton.ONBOARDING_PROJECTS_LATER)
                        finish(OnboardingEnd.FINISHED, AnalyticsStepExit.SKIP)
                    }
                }
            }

            OnboardingStep.Created -> {
                val count = state.createdProjects.size.analytics
                report.tap(AnalyticsButton.ONBOARDING_PROJECT_ANOTHER, AnalyticsParameterKey.PROJECT_COUNT to count)
                projects.start()
            }

            OnboardingStep.AppLock -> {
                report.tap(AnalyticsButton.ONBOARDING_APP_LOCK_LATER)
                finish(pendingEnd ?: OnboardingEnd.FINISHED, AnalyticsStepExit.SKIP)
            }

            else -> {}
        }
    }

    fun onRestore() = report.tap(AnalyticsButton.ONBOARDING_RESTORE_BACKUP)

    fun onSkip() {
        val state = current.value
        if (!state.isLoaded || !state.canSkip) return
        val scope = when {
            state.step is OnboardingStep.Welcome -> "intro"
            state.step.isMakingProject -> "project"
            else -> "step"
        }
        report.tap(AnalyticsButton.ONBOARDING_SKIP, AnalyticsParameterKey.SCOPE to scope.analytics)
        when (val step = state.step) {
            is OnboardingStep.Welcome -> {
                go(OnboardingStep.Profile, AnalyticsStepExit.SKIP)
            }

            OnboardingStep.Profile -> {
                leaveProfile(AnalyticsStepExit.SKIP)
            }

            is OnboardingStep.Connect -> {
                leaveConnect(step, AnalyticsStepExit.SKIP)
            }

            OnboardingStep.AppLock -> {
                finish(pendingEnd ?: OnboardingEnd.FINISHED, AnalyticsStepExit.SKIP)
            }

            else -> {
                val end = if (state.createdProjects.isEmpty()) OnboardingEnd.SKIPPED_PROJECTS else OnboardingEnd.FINISHED
                finish(end, AnalyticsStepExit.SKIP)
            }
        }
    }

    fun onBack() {
        val previous = current.value.previous ?: return
        if (current.value.step == OnboardingStep.Review) projects.noteEditedName()
        report.tap(AnalyticsButton.ONBOARDING_BACK)
        go(previous, AnalyticsStepExit.BACK)
    }

    /** The pages of the start can be swiped. No button was used, so none is counted. */
    fun onSwipe(page: Int) {
        val state = current.value
        val shown = (state.step as? OnboardingStep.Welcome)?.page
        if (shown == null || shown == page || state.isBusy) return
        report.left(AnalyticsStepExit.SWIPE)
        move(OnboardingStep.Welcome(page), isSwipe = true)
    }

    private fun go(step: OnboardingStep, exit: AnalyticsStepExit) {
        report.left(exit)
        move(step)
    }

    private fun move(step: OnboardingStep, isSwipe: Boolean = false) {
        current.update { it.copy(step = step, isNameMissing = false, hasFailedToCreate = false) }
        saved[STEP] = step.saved
        report.entered(current.value, isSwipe)
    }

    // The role

    fun onProfile(profile: OnboardingProfile) {
        report.tap(AnalyticsButton.ONBOARDING_PROFILE, AnalyticsParameterKey.KIND to profile.raw.analytics)
        current.update { it.copy(profile = profile) }
    }

    /** Without a choice Home starts with the widgets of "Other". */
    private fun leaveProfile(exit: AnalyticsStepExit) {
        val chosen = current.value.profile
        val widgets = (chosen ?: OnboardingProfile.OTHER).widgets
        val isApplied = canApplyPreset
        dependencies.applicationScope.launch {
            if (isApplied) {
                val layout = widgets.map { HomeWidgetConfiguration(UUID.randomUUID().toString().uppercase(), it) }
                dependencies.preferences.set(PreferenceKeys.homeWidgetConfigurations, StackJson.encodeToString(layout))
            }
            if (chosen != null) dependencies.preferences.set(PreferenceKeys.onboardingProfile, chosen.raw)
        }
        if (chosen != null) dependencies.userProperties.setUserProperties(mapOf(AnalyticsUserProperty.USER_PROFILE to chosen.raw))
        report.action(
            AnalyticsAction.ONBOARDING_HOME_PRESET,
            details = mapOf(
                AnalyticsParameterKey.KIND to (chosen?.raw ?: "none").analytics,
                AnalyticsParameterKey.COUNT to widgets.size.analytics,
                AnalyticsParameterKey.APPLIED to isApplied.analytics,
            ),
        )
        go(current.value.connectSteps.firstOrNull() ?: OnboardingStep.Projects, exit)
    }

    // The accounts

    private fun leaveConnect(step: OnboardingStep.Connect, exit: AnalyticsStepExit) {
        val steps = current.value.connectSteps
        go(steps.getOrNull(steps.indexOf(step) + 1) ?: OnboardingStep.Projects, exit)
    }

    /** What lay over the onboarding has closed: the wizard, or the import of a backup. */
    fun onReturn() {
        viewModelScope.launch {
            val before = current.value.accounts.mapTo(mutableSetOf()) { it.account.id }
            accounts.reload()
            val brought = dependencies.backups.read()
            val isRestored = brought != restored
            restored = brought
            accounts.fromBackup = brought.accountIds.toSet()
            current.update { it.copy(isConnecting = false) }
            report.resumeStep()
            val added = current.value.accounts.filter { it.account.id !in before && it.account.id !in brought.accountIds }
            if (added.isNotEmpty() || isRestored) projects.forgetRegisteredApps()
            accounts.onAdded(added)
            if (isRestored) onRestored(brought.accountIds.filter { it !in before })
        }
    }

    // The backup

    private suspend fun onRestored(newAccountIds: List<String>) {
        showRestored()
        canApplyPreset = isHomeUntouched()
        if (newAccountIds.isNotEmpty()) accounts.sync(newAccountIds, holdsSteps = false)
        if (current.value.step is OnboardingStep.Welcome) {
            go(OnboardingStep.Profile, AnalyticsStepExit.NEXT)
        } else {
            report.viewed(current.value, mapOf(AnalyticsParameterKey.RETURNING to true.analytics))
        }
    }

    private suspend fun showRestored() {
        if (restored.isEmpty) return
        val projects = dependencies.projects
            .observe()
            .first()
            .filter { it.id in restored.projectIds }
        current.update {
            it.copy(
                profile = it.profile ?: OnboardingProfile.fromRaw(restored.profile),
                offersAppLock = it.offersAppLock && !restored.turnedOnAppLock,
                restoredProjects = projects.map { project -> project.summary },
            )
        }
        accounts.showStatus()
    }

    // The projects

    // The app lock

    private fun turnOnAppLock() {
        report.tap(AnalyticsButton.ONBOARDING_APP_LOCK_ENABLE)
        current.update { it.copy(isAskingOwner = true, appLockTry = null) }
        viewModelScope.launch {
            val (tried, result) = when (dependencies.appLock.setEnabled(true)) {
                OwnerCheck.SUCCESS -> AppLockTry.SUCCEEDED to AnalyticsResult.SUCCESS
                OwnerCheck.CANCELLED -> AppLockTry.CANCELLED to AnalyticsResult.CANCELLED
                OwnerCheck.FAILED -> AppLockTry.FAILED to AnalyticsResult.FAILURE
            }
            current.update { it.copy(isAskingOwner = false, appLockTry = tried) }
            report.action(AnalyticsAction.ONBOARDING_APP_LOCK_ENABLED, result = result)
            if (tried == AppLockTry.SUCCEEDED) {
                delay(CONFIRMATION)
                finish(pendingEnd ?: OnboardingEnd.FINISHED, AnalyticsStepExit.NEXT)
            } else {
                val reason = if (tried == AppLockTry.CANCELLED) "cancelled" else "failed"
                report.errorShown(AnalyticsErrorCategory.UNKNOWN, AnalyticsParameterKey.REASON to reason.analytics)
            }
        }
    }

    // The end

    fun onPushEnd(result: OnboardingPushResult) {
        if (current.value.step != OnboardingStep.Push || pushResult != null) return
        pushResult = result
        finish(pendingEnd ?: OnboardingEnd.FINISHED, AnalyticsStepExit.NEXT)
    }

    /** Every way out passes by push and the app lock, when they are offered. */
    private fun finish(end: OnboardingEnd, exit: AnalyticsStepExit) {
        val state = current.value
        if (state.end != null) return
        val isBeforePush = state.step != OnboardingStep.Push && state.step != OnboardingStep.AppLock
        when {
            isBeforePush && state.offersPush && state.accounts.isNotEmpty() -> {
                pendingEnd = end
                go(OnboardingStep.Push, exit)
            }

            state.step != OnboardingStep.AppLock && state.offersAppLock -> {
                pendingEnd = end
                go(OnboardingStep.AppLock, exit)
            }

            else -> {
                complete(end)
            }
        }
    }

    private fun complete(end: OnboardingEnd) {
        report.completed(current.value, end, dependencies.appLock.status.value.isEnabled, pushResult)
        current.update { it.copy(isEnding = true) }
        saved.remove<String>(STEP)
        dependencies.applicationScope.launch {
            dependencies.status.complete()
            current.update { it.copy(isEnding = false, end = end) }
        }
    }

    private companion object {
        const val STEP = "step"
        val CONFIRMATION = 1200.milliseconds
    }
}

internal val StackProject.summary: OnboardingProject
    get() = OnboardingProject(id, name, color ?: StackProjectColor.BLUE, items.size)
