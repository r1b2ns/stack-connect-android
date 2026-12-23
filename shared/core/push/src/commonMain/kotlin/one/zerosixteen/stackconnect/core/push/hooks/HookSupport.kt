package one.zerosixteen.stackconnect.core.push.hooks

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.push.relay.RelayError

/** Runs [block]; what the push service or a provider refuses comes out as the [PushFailure] of [map]. */
internal inline fun <T> failing(map: (AppError) -> PushFailure, block: () -> T): T = try {
    block()
} catch (error: RelayError) {
    throw PushFailure.of(error)
} catch (error: AppError) {
    throw map(error)
}

internal inline fun <T> onPushService(block: () -> T): T = try {
    block()
} catch (error: RelayError) {
    throw PushFailure.of(error)
}

/** For clean-up nobody waits for. `false` when it did not work. */
internal inline fun attempt(onFailure: (String) -> Unit = {}, block: () -> Unit): Boolean = try {
    block()
    true
} catch (error: RelayError) {
    onFailure(error.category)
    false
} catch (error: AppError) {
    onFailure(error::class.simpleName.orEmpty())
    false
} catch (error: PushFailure) {
    onFailure(error.category.value)
    false
}

/** Like [attempt], but only a failure that another try can help counts as one. */
internal inline fun settled(onFailure: (String) -> Unit, block: () -> Unit): Boolean = try {
    block()
    true
} catch (failure: PushFailure) {
    onFailure(failure.category.value)
    !failure.isRetryable
}

/** Runs [block], and [undo] when it fails or is canceled. */
internal suspend fun <T> orUndo(undo: suspend () -> Unit, block: suspend () -> T): T {
    var isDone = false
    try {
        return block().also { isDone = true }
    } finally {
        if (!isDone) withContext(NonCancellable) { undo() }
    }
}

/** Something the push service does not have any more counts as deleted. */
internal suspend fun ignoringGone(delete: suspend () -> Unit) {
    try {
        delete()
    } catch (_: RelayError.NotFound) {
        return
    } catch (_: RelayError.NotRegistered) {
        return
    } catch (_: RelayError.Unauthorized) {
        return
    }
}

/** An answer that says nothing about whether the change was made. */
internal val AppError.isUnanswered: Boolean
    get() = when (this) {
        is AppError.Offline, is AppError.Network, is AppError.RateLimited -> true
        is AppError.Server -> status >= SERVER_ERROR
        else -> false
    }

internal val AppError.isServerError: Boolean get() = this is AppError.Server && status >= SERVER_ERROR

private const val SERVER_ERROR = 500
