package one.zerosixteen.stackconnect.feature.onboarding.flow

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsStepExit
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.providers.category
import one.zerosixteen.stackconnect.core.sync.data.ProjectSuggestion
import one.zerosixteen.stackconnect.core.sync.data.ProjectSuggestions
import java.util.UUID

/** The project in the making: its suggestions, name, items and what is saved. */
@Suppress("TooManyFunctions")
internal class ProjectMaker(
    private val scope: CoroutineScope,
    private val dependencies: OnboardingDependencies,
    private val current: MutableStateFlow<OnboardingUiState>,
    private val report: OnboardingReport,
    private val accounts: OnboardingAccounts,
    private val go: (OnboardingStep, AnalyticsStepExit) -> Unit,
) {
    val name = TextFieldState()
    val description = TextFieldState()
    val search = TextFieldState()

    /** The apps registered in Firebase, asked once for the same accounts. */
    private var registeredApps: Map<StackProjectItem, List<String>>? = null

    fun forgetRegisteredApps() {
        registeredApps = null
    }

    val trimmedName: String get() = name.text.trim().toString()

    /** Reads what there is, after the syncs that still run, and looks for products in it. */
    fun start() {
        val origin = current.value.step
        current.update { it.copy(isLoadingItems = true) }
        scope.launch {
            accounts.awaitFirstSyncs()
            val candidates = dependencies.inventory.candidates()
            val apps = registeredApps ?: dependencies.inventory.registeredApps(candidates).also { registeredApps = it }
            val used = dependencies.projects
                .observe()
                .first()
                .flatMapTo(mutableSetOf()) { it.items }
            val suggestions = withContext(dependencies.dispatchers.default) { ProjectSuggestions.find(candidates, apps, used) }
            current.update { it.copy(isLoadingItems = false) }
            if (current.value.step != origin) return@launch
            current.update { it.copy(suggestions = suggestions, rows = candidates.map(::ProjectItemRow)) }
            startDraft()
            go(if (suggestions.isEmpty()) OnboardingStep.Name else OnboardingStep.Suggestions, AnalyticsStepExit.NEXT)
        }
    }

    fun startDraft(suggestion: ProjectSuggestion? = null) {
        name.setTextAndPlaceCursorAtEnd(suggestion?.name?.take(StackProject.MAX_NAME_LENGTH).orEmpty())
        description.clearText()
        val colors = StackProjectColor.entries
        current.update { state ->
            val items = suggestion
                ?.items
                .orEmpty()
                .filter { it.isPreselected }
                .map { it.candidate.item }
            state.copy(draft = ProjectDraft(colors[state.createdProjects.size % colors.size], items, suggestion))
        }
    }

    fun onSuggestion(suggestion: ProjectSuggestion) {
        report.tap(AnalyticsButton.ONBOARDING_PROJECT_SUGGESTION, AnalyticsParameterKey.COUNT to suggestion.items.size.analytics)
        startDraft(suggestion)
        go(OnboardingStep.Name, AnalyticsStepExit.NEXT)
    }

    fun onColor(color: StackProjectColor) = current.update { it.copy(draft = it.draft.copy(color = color)) }

    fun onNameChanged() = current.update { it.copy(isNameMissing = false) }

    /** Too long is said by the counter of the field. */
    fun checkName(): Boolean {
        current.update { it.copy(isNameMissing = trimmedName.isEmpty()) }
        return trimmedName.length in 1..StackProject.MAX_NAME_LENGTH
    }

    fun onItem(item: StackProjectItem) {
        val state = current.value
        val isChecked = item in state.draft.items
        val isSuggested = state.draft.reason(item) != null
        val section = when {
            state.step is OnboardingStep.GroupItems -> "provider"
            isSuggested -> "suggested"
            else -> "manual"
        }
        report.tap(
            AnalyticsButton.ONBOARDING_PROJECT_ITEM,
            AnalyticsParameterKey.KIND to (item.provider ?: ProviderType.UNKNOWN).analyticsValue.analytics,
            AnalyticsParameterKey.SELECTED to (!isChecked).analytics,
            AnalyticsParameterKey.SUGGESTED to isSuggested.analytics,
            AnalyticsParameterKey.SECTION to section.analytics,
        )
        check(listOf(item), isOn = !isChecked)
    }

    fun onCompany(company: Company, isOn: Boolean) {
        val group = (current.value.step as? OnboardingStep.GroupItems)?.group ?: return
        report.tap(
            AnalyticsButton.ONBOARDING_PROJECT_SELECT_ALL,
            AnalyticsParameterKey.KIND to group.value.analytics,
            AnalyticsParameterKey.SELECTED to isOn.analytics,
        )
        check(company.rows.map { it.item }, isOn)
    }

    private fun check(items: List<StackProjectItem>, isOn: Boolean) = current.update { state ->
        val rest = state.draft.items
        state.copy(draft = state.draft.copy(items = if (isOn) rest + (items - rest.toSet()) else rest - items.toSet()))
    }

    fun onGroup(group: ItemGroup) {
        val count = current.value.rows.count { it.group == group }
        report.tap(
            AnalyticsButton.ONBOARDING_PROJECT_PROVIDER,
            AnalyticsParameterKey.KIND to group.value.analytics,
            AnalyticsParameterKey.COUNT to count.analytics,
        )
        search.clearText()
        go(OnboardingStep.GroupItems(group), AnalyticsStepExit.NEXT)
    }

    /** Also when the user goes back from the review and comes again. */
    fun noteEditedName() = current.update {
        val isEdited = it.draft.hasEditedNameInReview || (it.draft.reviewedName != null && it.draft.reviewedName != trimmedName)
        it.copy(draft = it.draft.copy(hasEditedNameInReview = isEdited))
    }

    fun create() {
        if (!checkName()) return
        noteEditedName()
        val draft = current.value.draft
        report.tap(AnalyticsButton.ONBOARDING_PROJECT_CREATE)
        current.update { it.copy(isCreating = true, hasFailedToCreate = false) }
        val project = StackProject(
            id = UUID.randomUUID().toString().uppercase(),
            name = trimmedName,
            items = draft.items,
            createdAt = dependencies.clock.now(),
            sortIndex = 0,
            color = draft.color,
            description = description.text
                .trim()
                .toString()
                .ifEmpty { null },
        )
        scope.launch {
            val outcome = dependencies.projects.add(project)
            current.update { it.copy(isCreating = false, hasFailedToCreate = outcome is Outcome.Failure) }
            reportCreated(project, draft, outcome)
            if (outcome is Outcome.Failure) return@launch
            current.update { it.copy(createdProjects = it.createdProjects + project.summary) }
            go(OnboardingStep.Created, AnalyticsStepExit.NEXT)
        }
    }

    private fun reportCreated(project: StackProject, draft: ProjectDraft, outcome: Outcome<Unit>) {
        if (outcome is Outcome.Failure) {
            val category = AnalyticsErrorCategory.STORAGE
            val details = mapOf(AnalyticsParameterKey.ERROR_CATEGORY to category.value.analytics)
            report.action(AnalyticsAction.ONBOARDING_PROJECT_CREATED, result = AnalyticsResult.FAILURE, details = details)
            report.errorShown(category)
            return
        }
        val suggested = draft.suggestion
            ?.items
            .orEmpty()
            .map { it.candidate.item }
        report.action(
            AnalyticsAction.ONBOARDING_PROJECT_CREATED,
            result = AnalyticsResult.SUCCESS,
            details = mapOf(
                AnalyticsParameterKey.COUNT to project.items.size.analytics,
                AnalyticsParameterKey.SECTION_COUNT to
                    project.items
                        .mapNotNull { it.provider.group }
                        .distinct()
                        .size.analytics,
                AnalyticsParameterKey.FROM_SUGGESTION to (draft.suggestion != null).analytics,
                AnalyticsParameterKey.SUGGESTED_KEPT to project.items.count { it in suggested }.analytics,
                AnalyticsParameterKey.HAS_DESCRIPTION to (project.description != null).analytics,
                AnalyticsParameterKey.NAME_EDITED_IN_REVIEW to draft.hasEditedNameInReview.analytics,
            ),
        )
    }
}
