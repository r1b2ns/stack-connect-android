package one.zerosixteen.stackconnect.feature.appstoreteam.feedback

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.appstoreui.StoreAccess
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.model.BetaFeedbackModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.kind
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_feedback_saved
import one.zerosixteen.stackconnect.core.resources.android_save_failed
import one.zerosixteen.stackconnect.core.resources.android_share_log_instead
import one.zerosixteen.stackconnect.core.resources.crash_log_copied
import one.zerosixteen.stackconnect.core.resources.delete_failed
import one.zerosixteen.stackconnect.core.resources.feedback_deleted
import one.zerosixteen.stackconnect.core.resources.share_failed
import one.zerosixteen.stackconnect.core.resources.the_screenshot_couldnt_be_downloaded
import one.zerosixteen.stackconnect.core.resources.this_feedback_has_no_screenshots_to
import one.zerosixteen.stackconnect.core.resources.this_feedback_is_no_longer_available_on
import one.zerosixteen.stackconnect.core.sync.data.AppStoreFeedbackRepository
import one.zerosixteen.stackconnect.feature.appstoreteam.common.Export
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ExportType
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ListViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.prepare
import java.io.File
import kotlin.time.Clock
import kotlin.time.Instant

/** Which app, and crashes or screenshots. */
internal data class FeedbackSource(val accountId: String, val appId: String, val kind: BetaFeedbackKind)

class FeedbackDependencies(
    val access: StoreAccess,
    val feedback: AppStoreFeedbackRepository,
    val exporter: FeedbackExporter,
    val clock: Clock,
)

/** What goes on with one feedback, wherever it is on screen. */
@Immutable
data class FeedbackWork(
    /** The one that waits for a yes to be deleted. */
    val prompt: BetaFeedbackModel? = null,
    val deletingId: String? = null,
    val isPreparing: Boolean = false,
)

/** The list and the detail share and delete a feedback in the same way. */
internal abstract class FeedbackViewModel(
    protected val source: FeedbackSource,
    protected val dependencies: FeedbackDependencies,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
) : ListViewModel(tracker, screen) {
    private val current = MutableStateFlow(FeedbackWork())
    private val files = Channel<Export>(Channel.BUFFERED)

    val work: StateFlow<FeedbackWork> = current.asStateFlow()

    /** Files that are ready to leave the app. */
    val exports: Flow<Export> = files.receiveAsFlow()

    protected val items: Flow<List<BetaFeedbackModel>?> =
        dependencies.feedback.observe(source.accountId, source.appId, source.kind)

    override suspend fun read(): Outcome<*> = dependencies.feedback.refresh(source.accountId, source.appId, source.kind)

    protected suspend fun find(id: String): BetaFeedbackModel? = items.first()?.firstOrNull { it.id == id }

    fun askToDelete(feedback: BetaFeedbackModel) {
        if (isWriting.value) return
        tap(AnalyticsButton.DELETE)
        current.update { it.copy(prompt = feedback) }
    }

    fun closePrompt() {
        tap(AnalyticsButton.CANCEL)
        current.update { it.copy(prompt = null) }
    }

    fun confirmDelete() {
        val feedback = current.value.prompt ?: return
        tap(AnalyticsButton.CONFIRM_DELETE)
        current.update { it.copy(prompt = null, deletingId = feedback.id) }
        write(
            AnalyticsAction.DELETE_BETA_FEEDBACK,
            onFailure = { error ->
                current.update { it.copy(deletingId = null) }
                show(error.toProblem().copy(title = UiText.of(Res.string.delete_failed)))
            },
            change = {
                dependencies.access.withAccount(source.accountId) { dependencies.feedback.delete(it, feedback) }
            },
        ) {
            current.update { it.copy(deletingId = null) }
            onDeleted()
        }
    }

    /** The list tells it in a snackbar, whoever deleted it. */
    protected open fun onDeleted() = Unit

    /** The crash with its log, or all the screenshots. */
    fun share(feedback: BetaFeedbackModel, saves: Boolean = false) {
        val isCrash = feedback.kind == BetaFeedbackKind.CRASH
        tap(if (isCrash) AnalyticsButton.SHARE_LOGS else AnalyticsButton.SHARE_ALL)
        prepare(
            ExportType.ZIP,
            saves,
            if (isCrash) AnalyticsAction.SHARE_CRASH_FEEDBACK else AnalyticsAction.SHARE_FEEDBACK_SCREENSHOTS,
            if (isCrash) emptyMap() else mapOf(AnalyticsParameterKey.COUNT to feedback.screenshots.size.analytics),
        ) {
            val content = if (isCrash) ExportContent.Crash(crashLog(feedback.id).getOrThrow()) else ExportContent.Screenshots
            dependencies.exporter.create(fresh(feedback), content).getOrThrow()
        }
    }

    fun shareScreenshot(feedback: BetaFeedbackModel, index: Int) {
        tap(AnalyticsButton.SHARE_SCREENSHOT)
        prepare(ExportType.IMAGE, saves = false, AnalyticsAction.SHARE_FEEDBACK_SCREENSHOT) {
            dependencies.exporter.create(fresh(feedback), ExportContent.Screenshot(index)).getOrThrow()
        }
    }

    protected fun prepare(
        type: ExportType,
        saves: Boolean,
        action: AnalyticsAction?,
        details: Map<String, AnalyticsValue> = emptyMap(),
        create: suspend () -> File,
    ) {
        while (true) {
            val before = current.value
            if (before.isPreparing) return
            if (current.compareAndSet(before, before.copy(isPreparing = true))) break
        }
        val _ = viewModelScope.launch {
            try {
                val outcome = outcomeOf { create() }
                action?.let { track(it, outcome, details) }
                when (outcome) {
                    is Outcome.Success -> files.send(Export(outcome.value, type, saves))
                    is Outcome.Failure -> show(outcome.error.toShareProblem(source.kind))
                }
            } finally {
                current.update { it.copy(isPreparing = false) }
            }
        }
    }

    /** What a screen already has is not read again. */
    protected open suspend fun crashLog(id: String): Outcome<String?> = dependencies.feedback.crashLog(source.accountId, id)

    /** The addresses of the screenshots are good for a while. There is no call for one feedback: the list is read again. */
    private suspend fun fresh(feedback: BetaFeedbackModel): BetaFeedbackModel {
        if (feedback.kind == BetaFeedbackKind.CRASH) return feedback
        val current = if (feedback.isExpired(dependencies.clock.now())) {
            val _ = read().getOrThrow()
            find(feedback.id)
        } else {
            feedback
        }
        val problem = when {
            current == null -> GONE
            current.screenshots.isEmpty() -> NO_SCREENSHOTS
            else -> return current
        }
        throw AppError.Validation(problem)
    }

    fun onSaved(isSaved: Boolean) = tell(if (isSaved) Res.string.android_feedback_saved else Res.string.android_save_failed)
}

private const val NO_SCREENSHOTS = "screenshots"
private const val GONE = "feedback"

internal fun BetaFeedbackModel.isExpired(now: Instant): Boolean = screenshots.any { it.isExpired(now) }

/** Only screenshots are downloaded from somewhere else: without a connection the log of a crash has the usual words. */
internal fun AppError.toShareProblem(kind: BetaFeedbackKind): Problem {
    val text = when {
        this is AppError.Validation && field == NO_SCREENSHOTS -> Res.string.this_feedback_has_no_screenshots_to
        this is AppError.Validation && field == GONE -> Res.string.this_feedback_is_no_longer_available_on
        this is AppError.Network && kind == BetaFeedbackKind.SCREENSHOT -> Res.string.the_screenshot_couldnt_be_downloaded
        else -> null
    }
    val problem = text?.let { Problem(UiText.of(it), category = errorCategory) } ?: toProblem()
    return problem.copy(title = UiText.of(Res.string.share_failed))
}

@Immutable
data class FeedbackListState(
    val load: LoadState = LoadState(),
    val items: List<BetaFeedbackModel> = emptyList(),
    /** This account cannot read what testers send. */
    val isUnavailable: Boolean = false,
    val canDelete: Boolean = false,
)

internal class FeedbackListViewModel(source: FeedbackSource, dependencies: FeedbackDependencies, tracker: AnalyticsTracker) :
    FeedbackViewModel(
        source,
        dependencies,
        tracker,
        if (source.kind == BetaFeedbackKind.CRASH) {
            AnalyticsScreen.TEST_FLIGHT_CRASH_FEEDBACK
        } else {
            AnalyticsScreen.TEST_FLIGHT_SCREENSHOT_FEEDBACK
        },
    ) {
    private val isUnavailable = MutableStateFlow(false)

    val state: StateFlow<FeedbackListState> = combine(
        loading,
        items,
        isUnavailable,
        dependencies.access.account(source.accountId),
    ) { load, items, isUnavailable, account ->
        FeedbackListState(
            load = if (isUnavailable) LoadState(load.isRefreshing, hasContent = true) else load.copy(hasContent = items != null),
            items = items.orEmpty(),
            isUnavailable = isUnavailable,
            canDelete = account?.canDelete(AccountRuleResource.TEST_FLIGHT) == true,
        )
    }.stateIn(viewModelScope, whileShown, FeedbackListState())

    init {
        load()
        val _ = viewModelScope.launch { dependencies.feedback.deleted.collect { tell(Res.string.feedback_deleted) } }
    }

    override suspend fun read(): Outcome<*> {
        val outcome = super.read()
        val error = outcome.errorOrNull()
        isUnavailable.value = error is AppError.Unsupported || error is AppError.NotFound
        return outcome
    }

    override suspend fun hasRows(): Boolean = items.first() != null
}

/** The log of a crash can be long: it is only read when the user wants to see it. */
@Immutable
sealed interface CrashLogState {
    data object NotLoaded : CrashLogState

    data object Loading : CrashLogState

    data object Missing : CrashLogState

    @Immutable
    class Loaded(val text: String) : CrashLogState {
        val lines: List<String> = text.trimEnd().lines()
    }

    data class Failed(val text: UiText) : CrashLogState
}

@Immutable
data class FeedbackDetailState(
    val load: LoadState = LoadState(),
    val feedback: BetaFeedbackModel? = null,
    val log: CrashLogState = CrashLogState.NotLoaded,
    val canDelete: Boolean = false,
    /** It was deleted from here: the screen has to go. */
    val isDeleted: Boolean = false,
)

internal class FeedbackDetailViewModel(
    source: FeedbackSource,
    private val feedbackId: String,
    dependencies: FeedbackDependencies,
    tracker: AnalyticsTracker,
) : FeedbackViewModel(
        source,
        dependencies,
        tracker,
        if (source.kind == BetaFeedbackKind.CRASH) {
            AnalyticsScreen.TEST_FLIGHT_CRASH_FEEDBACK_DETAIL
        } else {
            AnalyticsScreen.TEST_FLIGHT_SCREENSHOT_FEEDBACK_DETAIL
        },
    ) {
    private val log = MutableStateFlow<CrashLogState>(CrashLogState.NotLoaded)
    private val isDeleted = MutableStateFlow(false)

    val state: StateFlow<FeedbackDetailState> = combine(
        loading,
        items,
        log,
        isDeleted,
        dependencies.access.account(source.accountId),
    ) { load, items, log, isDeleted, account ->
        val feedback = items?.firstOrNull { it.id == feedbackId }
        val gone = UiText.of(Res.string.this_feedback_is_no_longer_available_on).takeIf { items != null && !load.isRefreshing }
        FeedbackDetailState(
            load.copy(hasContent = feedback != null, error = load.error ?: gone),
            feedback,
            log,
            canDelete = account?.canDelete(AccountRuleResource.TEST_FLIGHT) == true,
            isDeleted,
        )
    }.stateIn(viewModelScope, whileShown, FeedbackDetailState())

    init {
        load()
    }

    /** The list has it, unless the app was closed in between or the addresses of the screenshots are too old. */
    override suspend fun read(): Outcome<*> {
        val known = find(feedbackId)
        return if (known == null || known.isExpired(dependencies.clock.now())) super.read() else Outcome.Success(Unit)
    }

    override suspend fun hasRows(): Boolean = find(feedbackId) != null

    override fun onDeleted() {
        isDeleted.value = true
    }

    fun loadLog() {
        if (log.value == CrashLogState.Loading) return
        tap(AnalyticsButton.LOAD_CRASH_LOG)
        val _ = viewModelScope.launch { track(AnalyticsAction.LOAD_CRASH_LOG, crashLog(feedbackId)) }
    }

    override suspend fun crashLog(id: String): Outcome<String?> {
        when (val known = log.value) {
            is CrashLogState.Loaded -> return Outcome.Success(known.text)
            CrashLogState.Missing -> return Outcome.Success(null)
            else -> Unit
        }
        log.value = CrashLogState.Loading
        val outcome = super.crashLog(id)
        log.value = when (outcome) {
            is Outcome.Success -> outcome.value?.let { text ->
                withContext(Dispatchers.Default) { CrashLogState.Loaded(text) }
            } ?: CrashLogState.Missing

            is Outcome.Failure -> CrashLogState.Failed(AppStoreErrors.text(outcome.error))
        }
        return outcome
    }

    /** Reads the log first when nobody did. [onText] copies it and says whether the system tells it was copied. */
    fun copyLog(onText: (String) -> Boolean) {
        tap(AnalyticsButton.COPY)
        val _ = viewModelScope.launch {
            val text = crashLog(feedbackId).getOrNull() ?: return@launch
            when {
                text.length > MAX_COPY -> show(Problem(UiText.of(Res.string.android_share_log_instead)))
                !onText(text) -> tell(Res.string.crash_log_copied)
            }
        }
    }

    /** As a text, or as a file when another app could not take so much. */
    fun shareText(onText: (String) -> Unit) {
        val text = (log.value as? CrashLogState.Loaded)?.text ?: return
        val feedback = state.value.feedback ?: return
        if (text.length <= MAX_TEXT) {
            onText(text)
        } else {
            prepare(ExportType.TEXT, saves = false, action = null) {
                dependencies.exporter.create(feedback, ExportContent.Log(text)).getOrThrow()
            }
        }
    }

    private companion object {
        /** Characters. Android refuses about a megabyte for everything that is on its way between two apps. */
        const val MAX_COPY = 300_000
        const val MAX_TEXT = 100_000
    }
}
