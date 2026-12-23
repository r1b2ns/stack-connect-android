package one.zerosixteen.stackconnect.feature.code.common

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.providers.category
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.providers.needsReconnection
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_review_error_title
import one.zerosixteen.stackconnect.feature.code.refs.with
import org.jetbrains.compose.resources.StringResource

/** A failure in the words of its host. */
@Immutable
data class Problem(
    val text: UiText,
    val category: AnalyticsErrorCategory = AnalyticsErrorCategory.UNKNOWN,
    /** Another token solves it. */
    val needsToken: Boolean = false,
    /** Of its dialog, when it says more than that a change failed. */
    val title: StringResource? = null,
)

internal fun AppError.toProblem(
    host: CodeHostKind,
    operation: CodeHostErrors.Operation = CodeHostErrors.Operation.READ,
) = Problem(
    CodeHostErrors(host).text(this, operation).title,
    errorCategory,
    needsToken = needsReconnection || this is AppError.Unauthorized,
    title = Res.string.code_review_error_title.takeIf { operation in sending },
)

private val sending = setOf(CodeHostErrors.Operation.REVIEW, CodeHostErrors.Operation.MERGE)

/** For the analytics of a refresh. */
internal fun Problem?.outcome(): Outcome<Unit> = if (this == null) Outcome.Success(Unit) else Outcome.Failure(AppError.Unknown())

/** The token is right but may not do this: the answer to a change that was refused for a missing permission. */
internal val AppError.lacksPermission: Boolean
    get() = this is AppError.Forbidden || (this is AppError.Refused && reason == AppError.Refused.Reason.SCOPE_MISSING)

/** A part of a screen that loads on its own. What was read stays while it is read again, and when that fails. */
@Immutable
data class Part<T>(val value: T? = null, val isLoading: Boolean = true, val problem: Problem? = null) {
    fun loading() = copy(isLoading = true, problem = null)

    fun with(outcome: Outcome<T>, host: CodeHostKind): Part<T> = when (outcome) {
        is Outcome.Success -> Part(outcome.value, isLoading = false)
        is Outcome.Failure -> copy(isLoading = false, problem = outcome.error.toProblem(host))
    }

    companion object {
        /** Nothing was asked for. */
        fun <T> idle() = Part<T>(isLoading = false)
    }
}
