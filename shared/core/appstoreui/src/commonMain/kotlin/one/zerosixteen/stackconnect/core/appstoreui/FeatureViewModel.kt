package one.zerosixteen.stackconnect.core.appstoreui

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
    /** Technical lines, without secrets, for whoever can help. With them the dialog offers to share the error. */
    val report: List<UiText> = emptyList(),
) {
    /** The page that can do what the app could not. */
    data class Link(val text: UiText, val url: String, val button: AnalyticsButton = AnalyticsButton.OPEN_APP_STORE_CONNECT)
}

fun AppError.toProblem(): Problem {
    val words = AppStoreErrors.verbatim(this)
    return Problem(
        AppStoreErrors.text(this).takeIf { words.detail == null } ?: words.title,
        words.detail,
        errorCategory,
        asksAdmin = this is AppError.Forbidden && !AppStoreErrors.isPendingAgreement(this),
    )
}

/**
 * What every screen of App Store Connect does: it tells results in a snackbar, failures in a dialog, and makes one change at a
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

    /**
     * What a form was opened to make is made. It stays on screen for a moment, and a tap in that moment must not make it
     * again.
     */
    protected open val isFinished: Boolean get() = false

    /** @param from the sheet or the dialog above the screen that has the button. */
    fun tap(button: AnalyticsButton, from: AnalyticsScreen = screen, details: Map<String, AnalyticsValue> = emptyMap()) =
        tracker.track(AnalyticsEvent.buttonTap(button, from, details))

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
     * Makes a change. A second tap while one is on its way, or after a form [isFinished], does nothing, and leaving the screen does not cut it halfway:
     * what was sent has to be stored too.
     *
     * @param isStillDue `false` when the change before did the same already: a tap can come before the screen shows it
     */
    protected fun <T> write(
        action: AnalyticsAction,
        details: Map<String, AnalyticsValue> = emptyMap(),
        onFailure: (AppError) -> Unit = { show(it.toProblem()) },
        isStillDue: () -> Boolean = { true },
        change: suspend () -> Outcome<T>,
        onSuccess: suspend (T) -> Unit,
    ) {
        if (!writing.compareAndSet(expect = false, update = true)) return
        // Looked at only now: the change before says that it is finished while it still holds the turn.
        if (isFinished || !isStillDue()) {
            writing.value = false
            return
        }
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
