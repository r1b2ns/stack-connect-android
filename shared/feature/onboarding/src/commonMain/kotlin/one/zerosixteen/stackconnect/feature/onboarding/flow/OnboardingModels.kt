package one.zerosixteen.stackconnect.feature.onboarding.flow

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.providers.ServiceCategory
import one.zerosixteen.stackconnect.core.providers.category
import one.zerosixteen.stackconnect.core.sync.data.ProjectCandidate
import one.zerosixteen.stackconnect.core.sync.data.ProjectSuggestion
import one.zerosixteen.stackconnect.core.sync.data.SuggestionReason

/** What the user does. [raw] is stored, is in backups and goes to analytics. */
internal enum class OnboardingProfile(val raw: String, val widgets: List<HomeWidgetKind>) {
    DEVELOPER(
        "developer",
        listOf(
            HomeWidgetKind.RUNNING_PIPELINES,
            HomeWidgetKind.IN_REVIEW,
            HomeWidgetKind.AWAITING_RELEASE,
            HomeWidgetKind.FIREBASE_STABILITY,
        ),
    ),
    MARKETING(
        "marketing",
        listOf(HomeWidgetKind.FIREBASE_ACTIVE_USERS, HomeWidgetKind.FIREBASE_REALTIME, HomeWidgetKind.RECENT_REVIEWS),
    ),
    MANAGER(
        "manager",
        listOf(
            HomeWidgetKind.IN_REVIEW,
            HomeWidgetKind.AWAITING_RELEASE,
            HomeWidgetKind.FIREBASE_ACTIVE_USERS,
            HomeWidgetKind.FIREBASE_STABILITY,
        ),
    ),
    SUPPORT("support", listOf(HomeWidgetKind.RECENT_REVIEWS, HomeWidgetKind.FIREBASE_STABILITY, HomeWidgetKind.IN_REVIEW)),
    ADMIN(
        "admin",
        listOf(
            HomeWidgetKind.IN_REVIEW,
            HomeWidgetKind.AWAITING_RELEASE,
            HomeWidgetKind.RUNNING_PIPELINES,
            HomeWidgetKind.FIREBASE_ACTIVE_USERS,
        ),
    ),
    OTHER("other", listOf(HomeWidgetKind.IN_REVIEW, HomeWidgetKind.RECENT_REVIEWS, HomeWidgetKind.FIREBASE_ACTIVE_USERS)),
    ;

    companion object {
        fun fromRaw(raw: String?): OnboardingProfile? = entries.firstOrNull { it.raw == raw }
    }
}

/** The rows of "All items": each store, and the code hosts together. [value] goes to analytics. */
internal enum class ItemGroup(val value: String) {
    APP_STORE("app_store_connect"),
    GOOGLE_PLAY("google_play"),
    FIREBASE("firebase"),
    CODE("code"),
}

internal val ProviderType?.group: ItemGroup?
    get() = when (this) {
        ProviderType.APPLE -> ItemGroup.APP_STORE
        ProviderType.GOOGLE_PLAY -> ItemGroup.GOOGLE_PLAY
        ProviderType.FIREBASE -> ItemGroup.FIREBASE
        ProviderType.GITHUB, ProviderType.GITLAB, ProviderType.AZURE_DEV_OPS -> ItemGroup.CODE
        ProviderType.UNKNOWN, null -> null
    }

internal sealed interface OnboardingStep {
    val screen: AnalyticsScreen

    /** @param page from 1 */
    data class Welcome(val page: Int) : OnboardingStep {
        override val screen get() = AnalyticsScreen.ONBOARDING_WELCOME
    }

    data object Profile : OnboardingStep {
        override val screen get() = AnalyticsScreen.ONBOARDING_PROFILE
    }

    data class Connect(val category: ServiceCategory) : OnboardingStep {
        override val screen get() = AnalyticsScreen.ONBOARDING_CONNECT
    }

    data object Projects : OnboardingStep {
        override val screen get() = AnalyticsScreen.ONBOARDING_PROJECTS
    }

    data object Suggestions : OnboardingStep {
        override val screen get() = AnalyticsScreen.ONBOARDING_PROJECT_SUGGESTIONS
    }

    data object Name : OnboardingStep {
        override val screen get() = AnalyticsScreen.ONBOARDING_PROJECT_NAME
    }

    data object Items : OnboardingStep {
        override val screen get() = AnalyticsScreen.ONBOARDING_PROJECT_ITEMS
    }

    data class GroupItems(val group: ItemGroup) : OnboardingStep {
        override val screen get() = AnalyticsScreen.ONBOARDING_PROJECT_ITEMS_PROVIDER
    }

    data object Review : OnboardingStep {
        override val screen get() = AnalyticsScreen.ONBOARDING_PROJECT_REVIEW
    }

    data object Created : OnboardingStep {
        override val screen get() = AnalyticsScreen.ONBOARDING_PROJECT_CREATED
    }

    data object Push : OnboardingStep {
        override val screen get() = AnalyticsScreen.ONBOARDING_PUSH
    }

    data object AppLock : OnboardingStep {
        override val screen get() = AnalyticsScreen.ONBOARDING_APP_LOCK
    }

    companion object {
        const val WELCOME_PAGES = 3

        /** The order of the connection steps. */
        val categories = listOf(ServiceCategory.CODE, ServiceCategory.STORES, ServiceCategory.GROWTH)

        /** What the onboarding starts again from after the system closed the app. A project in the making starts over. */
        fun fromSaved(value: String?): OnboardingStep? {
            val argument = value?.substringAfter(':', "")
            return when (value?.substringBefore(':')) {
                "welcome" -> Welcome(argument?.toIntOrNull()?.coerceIn(1, WELCOME_PAGES) ?: 1)
                "profile" -> Profile
                "connect" -> categories.firstOrNull { it.name == argument }?.let(::Connect)
                "projects" -> Projects
                "push" -> Push
                "appLock" -> AppLock
                else -> null
            }
        }
    }
}

internal val OnboardingStep.saved: String
    get() = when (this) {
        is OnboardingStep.Welcome -> "welcome:$page"

        OnboardingStep.Profile -> "profile"

        is OnboardingStep.Connect -> "connect:${category.name}"

        OnboardingStep.Push -> "push"

        OnboardingStep.AppLock -> "appLock"

        OnboardingStep.Projects,
        OnboardingStep.Suggestions,
        OnboardingStep.Name,
        OnboardingStep.Items,
        is OnboardingStep.GroupItems,
        OnboardingStep.Review,
        OnboardingStep.Created,
        -> "projects"
    }

/** Making a project, from the suggestions to the review: one step of the progress bar. */
internal val OnboardingStep.isMakingProject: Boolean
    get() = when (this) {
        OnboardingStep.Suggestions, OnboardingStep.Name, OnboardingStep.Items, OnboardingStep.Review -> true
        is OnboardingStep.GroupItems -> true
        else -> false
    }

/** How it ended. [value] goes to analytics. */
internal enum class OnboardingEnd(val value: String) {
    FINISHED("finished"),
    SKIPPED_PROJECTS("skipped_projects"),
    NO_ACCOUNTS("no_accounts"),
}

internal enum class AccountSyncStatus { SYNCING, SYNCED, FAILED }

@Immutable
internal data class OnboardingAccount(val account: AccountModel, val status: AccountSyncStatus, val isFromBackup: Boolean)

/** @param company the owner of a repository, or the account: the sections of the items of one store */
@Immutable
internal data class ProjectItemRow(val candidate: ProjectCandidate) {
    val item: StackProjectItem get() = candidate.item
    val identifier: String? get() = candidate.detail?.takeIf { it.isNotEmpty() && it != candidate.title }
    val group: ItemGroup? get() = item.provider.group

    val company: String
        get() {
            val parts = (item as? StackProjectItem.Repository)
                ?.path
                .orEmpty()
                .split('/')
                .filter { it.isNotEmpty() }
            return if (parts.size > 1) parts.first() else candidate.account.name
        }
}

@Immutable
internal data class Company(val name: String, val rows: List<ProjectItemRow>)

/** The rows whose name or identifier has [query], by company. */
internal fun List<ProjectItemRow>.byCompany(query: String): List<Company> =
    StackSearch
        .filter(this, query) { listOf(it.candidate.title, it.identifier) }
        .groupBy { StackSearch.fold(it.company) }
        .values
        .map { rows -> Company(rows.first().company, rows) }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, Company::name))

/** A project in the making. [items] are in the order they were checked. */
@Immutable
internal data class ProjectDraft(
    val color: StackProjectColor = StackProjectColor.BLUE,
    val items: List<StackProjectItem> = emptyList(),
    val suggestion: ProjectSuggestion? = null,
    /** The name when the review opened. */
    val reviewedName: String? = null,
    val hasEditedNameInReview: Boolean = false,
) {
    fun reason(item: StackProjectItem): SuggestionReason? = suggestion?.items?.firstOrNull { it.candidate.item == item }?.reason
}

@Immutable
internal data class OnboardingProject(val id: String, val name: String, val color: StackProjectColor, val itemCount: Int)

/** What the last try to turn on the app lock gave. */
internal enum class AppLockTry { CANCELLED, FAILED, SUCCEEDED }

@Immutable
internal data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.Welcome(1),
    val isLoaded: Boolean = false,
    /** By category; one without providers has no step. */
    val providers: Map<ServiceCategory, List<ProviderType>> = emptyMap(),
    val offersRestore: Boolean = false,
    val offersPush: Boolean = false,
    val offersAppLock: Boolean = false,
    val profile: OnboardingProfile? = null,
    val accounts: List<OnboardingAccount> = emptyList(),
    /** Accounts connected here that still sync hold the way on, but not for ever. */
    val isWaitingForSync: Boolean = false,
    val isConnecting: Boolean = false,
    val isLoadingItems: Boolean = false,
    val suggestions: List<ProjectSuggestion> = emptyList(),
    val rows: List<ProjectItemRow> = emptyList(),
    val draft: ProjectDraft = ProjectDraft(),
    val isNameMissing: Boolean = false,
    val isCreating: Boolean = false,
    val hasFailedToCreate: Boolean = false,
    val createdProjects: List<OnboardingProject> = emptyList(),
    val restoredProjects: List<OnboardingProject> = emptyList(),
    val isAskingOwner: Boolean = false,
    val appLockTry: AppLockTry? = null,
    val isEnding: Boolean = false,
    /** Set when it is over. */
    val end: OnboardingEnd? = null,
) {
    val connectSteps: List<OnboardingStep.Connect>
        get() = OnboardingStep.categories.filter { !providers[it].isNullOrEmpty() }.map(OnboardingStep::Connect)

    val isBusy: Boolean get() = isConnecting || isLoadingItems || isCreating || isAskingOwner || isEnding ||
        appLockTry == AppLockTry.SUCCEEDED

    /** An account connected here still syncs, also when nothing waits for it any more. */
    val isSyncingNewAccount: Boolean get() = accounts.any { it.status == AccountSyncStatus.SYNCING && !it.isFromBackup }

    val isLocked: Boolean get() = isWaitingForSync && step !is OnboardingStep.Welcome

    val isPrimaryEnabled: Boolean
        get() = !isBusy && !isLocked && end == null && when (step) {
            OnboardingStep.Profile -> profile != null
            OnboardingStep.Projects -> restoredProjects.isNotEmpty() || !isSyncingNewAccount
            OnboardingStep.Items -> draft.items.isNotEmpty()
            else -> true
        }

    val isSecondaryEnabled: Boolean get() = !isBusy && !isLocked && end == null

    val canSkip: Boolean
        get() = isSecondaryEnabled && step != OnboardingStep.Created && step != OnboardingStep.Push

    /** Where Back leads, `null` where there is no way back. */
    val previous: OnboardingStep?
        get() = if (isBusy || end != null) {
            null
        } else {
            when (step) {
                is OnboardingStep.Welcome -> OnboardingStep.Welcome(step.page - 1).takeIf { step.page > 1 }
                OnboardingStep.Profile -> OnboardingStep.Welcome(OnboardingStep.WELCOME_PAGES)
                is OnboardingStep.Connect -> connectSteps.getOrNull(connectSteps.indexOf(step) - 1) ?: OnboardingStep.Profile
                OnboardingStep.Projects -> connectSteps.lastOrNull() ?: OnboardingStep.Profile
                OnboardingStep.Suggestions -> OnboardingStep.Projects
                OnboardingStep.Name -> if (suggestions.isEmpty()) OnboardingStep.Projects else OnboardingStep.Suggestions
                OnboardingStep.Items -> OnboardingStep.Name
                is OnboardingStep.GroupItems -> OnboardingStep.Items
                OnboardingStep.Review -> OnboardingStep.Items
                OnboardingStep.Created, OnboardingStep.Push, OnboardingStep.AppLock -> null
            }
        }

    /** The steps of the progress bar. Making a project is one. */
    val progressSteps: List<OnboardingStep>
        get() = buildList {
            add(OnboardingStep.Profile)
            addAll(connectSteps)
            add(OnboardingStep.Projects)
            if (offersPush && (accounts.isNotEmpty() || step == OnboardingStep.Push)) add(OnboardingStep.Push)
            if (offersAppLock) add(OnboardingStep.AppLock)
        }

    /** From 0, `null` on the welcome pages. */
    val progress: Int?
        get() {
            val current = if (step.isMakingProject || step == OnboardingStep.Created) OnboardingStep.Projects else step
            return progressSteps.indexOf(current).takeIf { it >= 0 }
        }

    val hasGooglePlay: Boolean get() = ProviderType.GOOGLE_PLAY in providers[ServiceCategory.STORES].orEmpty()

    fun accountsOf(category: ServiceCategory): List<OnboardingAccount> = accounts.filter { it.account.providerType.category == category }

    val suggestedRows: List<ProjectItemRow>
        get() = draft.suggestion
            ?.items
            .orEmpty()
            .mapNotNull { suggested -> rows.firstOrNull { it.item == suggested.candidate.item } }

    /** Checked, and not of the suggestion, in the order they were checked. */
    val addedRows: List<ProjectItemRow>
        get() {
            val suggested = suggestedRows.mapTo(mutableSetOf()) { it.item }
            return draft.items.filter { it !in suggested }.mapNotNull { item -> rows.firstOrNull { it.item == item } }
        }
}
