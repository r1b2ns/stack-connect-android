package one.zerosixteen.stackconnect.feature.code.common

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
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors.Operation
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.push.approval.PermissionMessage
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.sync.appstore.isAmbiguous
import one.zerosixteen.stackconnect.feature.code.diff.change
import org.jetbrains.compose.resources.StringResource

/** A snackbar. With an [actionText] it stays until the user answers. */
class Notice(val text: UiText, val actionText: UiText? = null, val onAction: () -> Unit = {})

/**
 * The permission a token lacks, for the sheet that explains it.
 *
 * @param repositoryId where it lacks it, when the screen is about one repository
 */
@Immutable
data class MissingPermission(val host: CodeHostKind, val write: CodeHostWrite, val repositoryId: String? = null) {
    /** What to send to who can give it. `null` for what is only a choice of the token's owner. */
    val request: PermissionMessage?
        get() {
            val permission = when (write) {
                CodeHostWrite.PIPELINES -> PermissionMessage.Permission.RUN_PIPELINES
                CodeHostWrite.REVIEWS -> PermissionMessage.Permission.REVIEW_PULL_REQUESTS
                CodeHostWrite.MERGE -> PermissionMessage.Permission.MERGE_PULL_REQUESTS
                CodeHostWrite.DEPLOYMENTS -> PermissionMessage.Permission.APPROVE_DEPLOYMENTS
                else -> return null
            }
            return repositoryId?.let { PermissionMessage(permission, it) }
        }
}

/**
 * What every screen of this area does: it tells results in a snackbar, failures in a dialog, explains a token that only
 * reads, and makes one change at a time.
 */
abstract class CodeViewModel(protected val tracker: AnalyticsTracker, val screen: AnalyticsScreen, val accountId: String) : ViewModel() {
    /** The repository of the screen, when there is one. */
    protected open val repositoryId: String? = null

    private val queue = Channel<Notice>(Channel.BUFFERED)
    private val currentProblem = MutableStateFlow<Problem?>(null)
    private val missing = MutableStateFlow<MissingPermission?>(null)
    private val writing = MutableStateFlow(false)

    val notices: Flow<Notice> = queue.receiveAsFlow()
    val problem: StateFlow<Problem?> = currentProblem.asStateFlow()
    val missingPermission: StateFlow<MissingPermission?> = missing.asStateFlow()

    /** A change is on its way to the host. */
    val isWriting: StateFlow<Boolean> = writing.asStateFlow()

    /** @param from the sheet or the dialog above the screen that has the button. */
    fun tap(button: AnalyticsButton, from: AnalyticsScreen = screen, details: Map<String, AnalyticsValue> = emptyMap()) =
        tracker.track(AnalyticsEvent.buttonTap(button, from, details))

    fun closeProblem() {
        currentProblem.value = null
    }

    fun closeMissingPermission() {
        missing.value = null
    }

    protected fun show(problem: Problem) {
        currentProblem.value = problem
    }

    protected fun tell(text: UiText) {
        val _ = queue.trySend(Notice(text))
    }

    protected fun tell(resource: StringResource) = tell(UiText.of(resource))

    /** What a sheet that just closed did: its own snackbars go with it. */
    fun announce(resource: StringResource) = tell(resource)

    protected fun offer(text: UiText, actionText: UiText, onAction: () -> Unit) {
        val _ = queue.trySend(Notice(text, actionText, onAction))
    }

    protected fun track(action: AnalyticsAction, outcome: Outcome<*>, details: Map<String, AnalyticsValue> = emptyMap()) = tracker.track(
        AnalyticsEvent.action(
            action,
            if (outcome is Outcome.Success) AnalyticsResult.SUCCESS else AnalyticsResult.FAILURE,
            screen,
            details,
        ),
    )

    protected fun trackToggle(action: AnalyticsAction, isOn: Boolean, outcome: Outcome<*> = Outcome.Success(Unit)) =
        track(action, outcome, mapOf(AnalyticsParameterKey.ENABLED to isOn.analytics))

    /** What a refused change shows: the permission to ask for, or what the host said. */
    protected fun showRefusal(
        error: AppError,
        host: CodeHostKind,
        write: CodeHostWrite,
        operation: Operation,
        title: StringResource? = null,
    ) {
        if (error.lacksPermission) {
            missing.value = MissingPermission(host, write, repositoryId)
        } else {
            val problem = error.toProblem(host, operation)
            show(if (title == null) problem else problem.copy(title = title))
        }
    }

    /**
     * Runs one change at a time. A second tap while one is on its way does nothing, and leaving the screen does not cut it
     * halfway: what was sent has to be stored too.
     */
    protected fun single(change: suspend () -> Unit) {
        if (!writing.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            withContext(NonCancellable) {
                try {
                    change()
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

/** A screen of one repository. */
abstract class RepositoryViewModel(
    protected val hosts: CodeHosts,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
    val target: RepositoryRef,
) : CodeViewModel(tracker, screen, target.accountId) {
    val host: CodeHostKind get() = target.host
    override val repositoryId: String get() = target.id

    protected suspend fun <T> ask(question: suspend CodeHostConnection.(CodeRepository) -> Outcome<T>): Outcome<T> =
        hosts.ask(target, question)

    /** Goes on with [then], unless the host already refused such a change: the sheet that explains it shows at once. */
    protected fun ifAllowed(write: CodeHostWrite, then: () -> Unit) {
        viewModelScope.launch {
            val denied = hosts
                .connection(accountId)
                .getOrNull()
                ?.deniedWrites
                ?.value
                .orEmpty()
            if (write in denied) showRefusal(AppError.Forbidden(), host, write, Operation.READ) else then()
        }
    }

    /**
     * Makes a change on the host. When it already refused one of the same kind for the lack of a permission, it is not asked
     * again: the sheet that explains it shows at once.
     *
     * @param recover for what must not be made twice: the answer never came, so it reads whether the change was made. Without
     * an answer the user is told that it may have been.
     * @param failureTitle of the dialog that says it failed, when it is not the usual one.
     * @param handles a refusal the screen answers in its own way: the user is not told again.
     */
    protected fun <T> write(
        write: CodeHostWrite,
        action: AnalyticsAction,
        operation: Operation = Operation.READ,
        details: Map<String, AnalyticsValue> = emptyMap(),
        onFailure: (AppError) -> Unit = {},
        failureTitle: StringResource? = null,
        recover: (suspend () -> Outcome<T>?)? = null,
        handles: (AppError) -> Boolean = { false },
        change: suspend CodeHostConnection.(CodeRepository) -> Outcome<T>,
        onSuccess: suspend (T) -> Unit,
    ) = single {
        val answer = ask { repository ->
            if (write in deniedWrites.value) Outcome.Failure(AppError.Forbidden()) else change(repository)
        }
        val outcome = if (recover != null && answer is Outcome.Failure && answer.error.isAmbiguous) {
            recover() ?: Outcome.Failure(AppError.Refused(AppError.Refused.Reason.RESULT_UNKNOWN))
        } else {
            answer
        }
        track(action, outcome, details)
        when (outcome) {
            is Outcome.Success -> {
                onSuccess(outcome.value)
            }

            is Outcome.Failure -> {
                onFailure(outcome.error)
                if (!handles(outcome.error)) showRefusal(outcome.error, host, write, operation, failureTitle)
            }
        }
    }
}
