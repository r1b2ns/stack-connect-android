package one.zerosixteen.stackconnect.feature.push.common

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.push.hooks.PushFailure
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.this_accounts_key_is_missing_connect_the

/** Why a change of a row did not work, and what can be done about it there. */
@Immutable
data class RowProblem(val text: UiText, val canRetry: Boolean = false, val request: AdminRequest? = null)

/** What goes on in the rows of a list: a change of one does not hold the others. */
@Immutable
data class RowsState(val busy: Set<String> = emptySet(), val problems: Map<String, RowProblem> = emptyMap())

/** What analytics hears of a change. */
class ChangeReport(val action: AnalyticsAction, val details: Map<String, AnalyticsValue> = emptyMap())

/** Turns things on and off, each in its row. Leaving the screen does not cut a change halfway: the host would keep a part. */
class RowChanges(private val scope: CoroutineScope, private val tracker: AnalyticsTracker, private val screen: AnalyticsScreen) {
    private val current = MutableStateFlow(RowsState())
    private val retries = mutableMapOf<String, () -> Unit>()
    val state: StateFlow<RowsState> = current.asStateFlow()

    /**
     * @param key the row, or a part of it
     * @param request what the user can send to who can solve the failure
     */
    fun run(key: String, report: ChangeReport, request: (PushFailure) -> AdminRequest? = { null }, change: suspend () -> Unit) {
        if (key in current.value.busy) return
        current.update { it.copy(busy = it.busy + key, problems = it.problems - key) }
        retries[key] = { run(key, report, request, change) }
        val _ = scope.launch {
            withContext(NonCancellable) {
                val failure = try {
                    change()
                    null
                } catch (failure: PushFailure) {
                    failure
                }
                track(report, failure)
                current.update { state ->
                    val problems = if (failure == null) state.problems else state.problems + (key to failure.toProblem(request(failure)))
                    RowsState(state.busy - key, problems)
                }
            }
        }
    }

    fun retry(key: String) = retries[key]?.invoke() ?: Unit

    fun show(key: String, problem: RowProblem) = current.update { it.copy(problems = it.problems + (key to problem)) }

    fun forget(key: String) = current.update { it.copy(problems = it.problems - key) }

    private fun track(report: ChangeReport, failure: PushFailure?) {
        val details = if (failure == null) {
            report.details
        } else {
            report.details + (AnalyticsParameterKey.ERROR_CATEGORY to failure.category.value.analytics)
        }
        val result = if (failure == null) AnalyticsResult.SUCCESS else AnalyticsResult.FAILURE
        tracker.track(AnalyticsEvent.action(report.action, result, screen, details))
    }
}

private val final = setOf(AnalyticsErrorCategory.VALIDATION, AnalyticsErrorCategory.DUPLICATE)

/** The same again would end the same way for what the app itself refuses. */
private fun PushFailure.toProblem(request: AdminRequest?) = RowProblem(
    text,
    canRetry = kind != PushFailure.Kind.LEFT_ON_HOST && category !in final,
    request,
)

/** The account was deleted while its row was still on screen. */
internal fun missingAccount() = PushFailure(
    PushFailure.Kind.OTHER,
    UiText.of(Res.string.this_accounts_key_is_missing_connect_the),
    AnalyticsErrorCategory.INVALID_CREDENTIALS,
)
