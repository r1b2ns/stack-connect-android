package one.zerosixteen.stackconnect.feature.appstore.submissions

import androidx.compose.runtime.Immutable
import androidx.compose.ui.semantics.error
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.catalog.ReviewSubmissionStates
import one.zerosixteen.stackconnect.core.catalog.StatusLabel
import one.zerosixteen.stackconnect.core.catalog.isUnfinished
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.ReviewContactModel
import one.zerosixteen.stackconnect.core.model.ReviewSubmissionModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.submission_discarded
import one.zerosixteen.stackconnect.core.resources.submission_resubmitted
import one.zerosixteen.stackconnect.core.resources.submission_submitted
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreSubmissionRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreMetadataRepository
import one.zerosixteen.stackconnect.core.sync.data.add
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureViewModel
import one.zerosixteen.stackconnect.feature.appstore.common.StoreAccess
import one.zerosixteen.stackconnect.feature.appstore.common.toProblem

enum class SubmissionAction { SUBMIT, DISCARD }

/** A change of a submission that waits for a yes. */
@Immutable
data class SubmissionPrompt(val action: SubmissionAction, val submission: ReviewSubmissionModel)

@Immutable
data class SubmissionRow(val submission: ReviewSubmissionModel, val canSubmit: Boolean = false, val canDiscard: Boolean = false) {
    val label: StatusLabel get() = ReviewSubmissionStates.listLabel(submission.state)
}

@Immutable
data class SubmissionsState(
    val appName: String? = null,
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val rows: List<SubmissionRow> = emptyList(),
    val isRefreshing: Boolean = false,
    /** The one a change is on its way for. */
    val busyId: String? = null,
    val prompt: SubmissionPrompt? = null,
    val showsIntro: Boolean = false,
) {
    val unfinished: Int get() = rows.count { it.submission.isUnfinished }
}

/** What a submission screen changed. The list below it tells the user and reads again. */
class SubmissionResults {
    private val results = MutableSharedFlow<SubmissionAction>(extraBufferCapacity = 1)
    val changes: Flow<SubmissionAction> = results

    fun add(action: SubmissionAction) {
        val _ = results.tryEmit(action)
    }
}

class SubmissionDependencies(
    val access: StoreAccess,
    val submissions: AppStoreSubmissionRepository,
    val metadata: AppStoreMetadataRepository,
    val preferences: PreferenceStore,
    val results: SubmissionResults,
)

class SubmissionsViewModel(
    private val accountId: String,
    private val appId: String,
    private val dependencies: SubmissionDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.SUBMISSIONS) {
    private val content = MutableStateFlow(Content())

    val state: StateFlow<SubmissionsState> = combine(
        content,
        dependencies.access.account(accountId),
        dependencies.access.app(accountId, appId),
        dependencies.preferences.observe(PreferenceKeys.submissionsIntroSeen),
    ) { content, account, app, isIntroSeen ->
        SubmissionsState(
            appName = app?.name,
            isLoading = content.all == null && content.error == null,
            error = content.error,
            rows = content.all.orEmpty().map { it.toRow(account) },
            isRefreshing = content.isRefreshing,
            busyId = content.busyId,
            prompt = content.prompt,
            showsIntro = !isIntroSeen,
        )
    }.stateIn(viewModelScope, whileShown, SubmissionsState())

    init {
        viewModelScope.launch { load() }
        viewModelScope.launch {
            dependencies.results.changes.collect {
                tell(if (it == SubmissionAction.SUBMIT) Res.string.submission_resubmitted else Res.string.submission_discarded)
                load()
            }
        }
    }

    fun refresh() {
        viewModelScope.launch { load()?.let { track(AnalyticsAction.REFRESH, it) } }
    }

    private suspend fun load(): Outcome<*>? {
        if (content.value.isRefreshing) return null
        content.update { it.copy(isRefreshing = true, error = null) }
        val outcome = dependencies.submissions.load(accountId, appId)
        val hadContent = content.value.all != null
        content.update {
            it.copy(
                all = outcome.getOrNull() ?: it.all,
                error = outcome.errorOrNull()?.takeIf { !hadContent }?.let(AppStoreErrors::text),
                isRefreshing = false,
            )
        }
        outcome.onFailure { if (hadContent) tellRefreshFailed(it, ::refresh) }
        return outcome
    }

    fun ask(action: SubmissionAction, submission: ReviewSubmissionModel) {
        if (isWriting.value) return
        tap(if (action == SubmissionAction.SUBMIT) AnalyticsButton.SUBMIT_FOR_REVIEW else AnalyticsButton.DISCARD)
        content.update { it.copy(prompt = SubmissionPrompt(action, submission)) }
    }

    fun closePrompt() {
        tap(AnalyticsButton.CANCEL)
        content.update { it.copy(prompt = null) }
    }

    fun confirm() {
        val prompt = content.value.prompt ?: return
        tap(if (prompt.action == SubmissionAction.SUBMIT) AnalyticsButton.CONFIRM_SUBMIT else AnalyticsButton.CONFIRM_DISCARD)
        content.update { it.copy(prompt = null, busyId = prompt.submission.id) }
        write(
            prompt.action.event,
            onFailure = {
                content.update { old -> old.copy(busyId = null) }
                show(it.toProblem(appId))
            },
            change = { dependencies.run(accountId, prompt) },
        ) {
            content.update { it.copy(busyId = null) }
            tell(if (prompt.action == SubmissionAction.SUBMIT) Res.string.submission_submitted else Res.string.submission_discarded)
            val _ = viewModelScope.launch { load() }
        }
    }

    fun closeIntro() {
        tap(AnalyticsButton.CONTINUE)
        viewModelScope.launch { dependencies.preferences.set(PreferenceKeys.submissionsIntroSeen, true) }
    }

    private data class Content(
        val all: List<ReviewSubmissionModel>? = null,
        val error: UiText? = null,
        val isRefreshing: Boolean = false,
        val busyId: String? = null,
        val prompt: SubmissionPrompt? = null,
    )
}

/** What the state of a submission and the account allow. */
internal fun ReviewSubmissionModel.toRow(account: AccountModel?) = SubmissionRow(
    this,
    canSubmit = state == AppStoreSubmissionRepository.DRAFT && account?.canEdit(AccountRuleResource.VERSION) == true,
    canDiscard = state in AppStoreSubmissionRepository.discardable && account?.canDelete(AccountRuleResource.VERSION) == true,
)

internal val SubmissionAction.event: AnalyticsAction
    get() = when (this) {
        SubmissionAction.SUBMIT -> AnalyticsAction.SUBMIT_SUBMISSION
        SubmissionAction.DISCARD -> AnalyticsAction.DISCARD_SUBMISSION
    }

internal suspend fun SubmissionDependencies.run(accountId: String, prompt: SubmissionPrompt): Outcome<Unit> =
    access.withAccount(accountId) { account ->
        when (prompt.action) {
            SubmissionAction.SUBMIT -> submissions.submit(account, prompt.submission)
            SubmissionAction.DISCARD -> submissions.discard(account, prompt.submission)
        }
    }

@Immutable
data class SubmissionDetailState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val row: SubmissionRow? = null,
    val contact: ReviewContactModel? = null,
    val prompt: SubmissionPrompt? = null,
    val isDone: Boolean = false,
)

class SubmissionDetailViewModel(
    private val accountId: String,
    private val appId: String,
    private val submissionId: String,
    private val dependencies: SubmissionDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.APP_REVIEW_DETAIL) {
    private val content = MutableStateFlow(Content())

    val state: StateFlow<SubmissionDetailState> =
        combine(content, dependencies.access.account(accountId)) { content, account ->
            SubmissionDetailState(
                isLoading = content.isLoading,
                error = content.error,
                row = content.submission?.toRow(account),
                contact = content.contact,
                prompt = content.prompt,
                isDone = content.isDone,
            )
        }.stateIn(viewModelScope, whileShown, SubmissionDetailState())

    init {
        load()
    }

    fun load() {
        content.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val outcome = dependencies.submissions.load(accountId, appId)
            val submission = outcome.getOrNull()?.firstOrNull { it.id == submissionId }
            val error = outcome.errorOrNull() ?: AppError.NotFound().takeIf { submission == null }
            content.update { it.copy(isLoading = false, submission = submission, error = error?.let(AppStoreErrors::text)) }
            // Only an extra: without it the rest is still right.
            submission?.versionId?.let { versionId ->
                val contact = dependencies.metadata.reviewContact(accountId, versionId).getOrNull()
                content.update { it.copy(contact = contact) }
            }
        }
    }

    fun ask(action: SubmissionAction) {
        val submission = content.value.submission ?: return
        if (isWriting.value) return
        tap(if (action == SubmissionAction.SUBMIT) AnalyticsButton.RESUBMIT else AnalyticsButton.DISCARD)
        content.update { it.copy(prompt = SubmissionPrompt(action, submission)) }
    }

    fun closePrompt() {
        tap(AnalyticsButton.CANCEL)
        content.update { it.copy(prompt = null) }
    }

    fun confirm() {
        val prompt = content.value.prompt ?: return
        tap(if (prompt.action == SubmissionAction.SUBMIT) AnalyticsButton.CONFIRM_RESUBMIT else AnalyticsButton.CONFIRM_DISCARD)
        content.update { it.copy(prompt = null) }
        write(
            prompt.action.event,
            onFailure = { show(it.toProblem(appId)) },
            change = { dependencies.run(accountId, prompt) },
        ) {
            dependencies.results.add(prompt.action)
            content.update { it.copy(isDone = true) }
            load()
        }
    }

    private data class Content(
        val submission: ReviewSubmissionModel? = null,
        val isLoading: Boolean = true,
        val error: UiText? = null,
        val contact: ReviewContactModel? = null,
        val prompt: SubmissionPrompt? = null,
        val isDone: Boolean = false,
    )
}
