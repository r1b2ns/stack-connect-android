package one.zerosixteen.stackconnect.core.common

import kotlin.coroutines.cancellation.CancellationException

/** The result of an operation whose failure is an [AppError] the caller has to handle. */
sealed interface Outcome<out T> {
    data class Success<T>(val value: T) : Outcome<T>

    data class Failure(val error: AppError) : Outcome<Nothing>
}

/** Runs [block] and turns what it throws into a [Outcome.Failure]. Cancellation always passes through. */
@Suppress("TooGenericExceptionCaught")
inline fun <T> outcomeOf(block: () -> T): Outcome<T> = try {
    Outcome.Success(block())
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (error: Exception) {
    Outcome.Failure(error.toAppError())
}

fun <T> Outcome<T>.getOrNull(): T? = (this as? Outcome.Success)?.value

/** For work made of several steps, inside an [outcomeOf]. */
fun <T> Outcome<T>.getOrThrow(): T = when (this) {
    is Outcome.Success -> value
    is Outcome.Failure -> throw error
}

fun Outcome<*>.errorOrNull(): AppError? = (this as? Outcome.Failure)?.error

inline fun <T, R> Outcome<T>.map(transform: (T) -> R): Outcome<R> = when (this) {
    is Outcome.Success -> Outcome.Success(transform(value))
    is Outcome.Failure -> this
}

inline fun <T> Outcome<T>.onSuccess(action: (T) -> Unit): Outcome<T> = also { if (it is Outcome.Success) action(it.value) }

inline fun <T> Outcome<T>.onFailure(action: (AppError) -> Unit): Outcome<T> = also { if (it is Outcome.Failure) action(it.error) }
