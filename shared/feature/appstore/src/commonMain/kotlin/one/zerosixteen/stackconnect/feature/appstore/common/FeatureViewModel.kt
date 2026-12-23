package one.zerosixteen.stackconnect.feature.appstore.common

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.cant_remove_via_api
import one.zerosixteen.stackconnect.core.resources.error
import one.zerosixteen.stackconnect.core.resources.open_app_store_connect
import one.zerosixteen.stackconnect.core.resources.retry_9420
import org.jetbrains.compose.resources.StringResource

/** A snackbar. With an [actionText] it stays until the user answers. */
class Notice(val text: UiText, val actionText: UiText? = null, val onAction: () -> Unit = {})

/** A failure the user has to read. */
@Immutable
data class Problem(
    val text: UiText,
    val detail: String? = null,
    val category: AnalyticsErrorCategory = AnalyticsErrorCategory.UNKNOWN,
    /** The key is not allowed to do it: somebody with more rights can give another one. */
    val asksAdmin: Boolean = false,
    val title: UiText = UiText.of(Res.string.error),
    val link: Link? = null,
) {
    /** The page that can do what the app could not. */
    data class Link(val text: UiText, val url: String)
}

internal fun AppError.toProblem(): Problem {
    val words = AppStoreErrors.verbatim(this)
    return Problem(
        AppStoreErrors.text(this).takeIf { words.detail == null } ?: words.title,
        words.detail,
        errorCategory,
        asksAdmin = this is AppError.Forbidden && !AppStoreErrors.isPendingAgreement(this),
    )
}

/** With the way out on the website for a submission that the API cannot remove. */
internal fun AppError.toProblem(appId: String): Problem {
    val problem = toProblem()
    val isStuck = this is AppError.Refused && reason == AppError.Refused.Reason.SUBMISSION_NOT_REMOVABLE
    if (!isStuck) return problem
    return problem.copy(
        title = UiText.of(Res.string.cant_remove_via_api),
        link = Problem.Link(UiText.of(Res.string.open_app_store_connect), AppStoreLinks.distribution(appId)),
    )
}

/**
 * What every screen of this area does: it tells results in a snackbar, failures in a dialog, and makes one change at a
 * time.
 */
abstract class FeatureViewModel(protected val tracker: AnalyticsTracker, val screen: AnalyticsScreen) : ViewModel() {
    private val queue = Channel<Notice>(Channel.BUFFERED)
    private val currentProblem = MutableStateFlow<Problem?>(null)
    private val writing = MutableStateFlow(false)

    val notices: Flow<Notice> = queue.receiveAsFlow()
    val problem: StateFlow<Problem?> = currentProblem.asStateFlow()

    /** A change is on its way to the service. */
    val isWriting: StateFlow<Boolean> = writing.asStateFlow()

    /** @param from the sheet or the dialog above the screen that has the button. */
    fun tap(button: AnalyticsButton, from: AnalyticsScreen = screen) = tracker.track(AnalyticsEvent.buttonTap(button, from))

    fun closeProblem() {
        currentProblem.value = null
    }

    protected fun show(problem: Problem) {
        currentProblem.value = problem
    }

    protected fun tell(text: UiText) {
        val _ = queue.trySend(Notice(text))
    }

    protected fun tell(resource: StringResource) = tell(UiText.of(resource))

    protected fun offer(text: UiText, actionText: UiText, onAction: () -> Unit) {
        val _ = queue.trySend(Notice(text, actionText, onAction))
    }

    /** What is on screen stays: the failure is only told. */
    protected fun tellRefreshFailed(error: AppError, retry: () -> Unit) =
        offer(AppStoreErrors.text(error), UiText.of(Res.string.retry_9420), retry)

    protected fun track(action: AnalyticsAction, outcome: Outcome<*>, details: Map<String, AnalyticsValue> = emptyMap()) =
        tracker.track(
            AnalyticsEvent.action(
                action,
                if (outcome is Outcome.Success) AnalyticsResult.SUCCESS else AnalyticsResult.FAILURE,
                screen,
                details,
            ),
        )

    /**
     * Makes a change. A second tap while one is on its way does nothing, and leaving the screen does not cut it halfway:
     * what was sent has to be stored too.
     */
    protected fun <T> write(
        action: AnalyticsAction,
        details: Map<String, AnalyticsValue> = emptyMap(),
        onFailure: (AppError) -> Unit = { show(it.toProblem()) },
        change: suspend () -> Outcome<T>,
        onSuccess: suspend (T) -> Unit,
    ) {
        if (!writing.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            withContext(NonCancellable) {
                try {
                    val outcome = change()
                    track(action, outcome, details)
                    when (outcome) {
                        is Outcome.Success -> onSuccess(outcome.value)
                        is Outcome.Failure -> onFailure(outcome.error)
                    }
                } finally {
                    writing.value = false
                }
            }
        }
    }

    protected companion object {
        /** A state survives a rotation, not a long time in the background. */
        val whileShown: SharingStarted = SharingStarted.WhileSubscribed(5_000)
    }
}
