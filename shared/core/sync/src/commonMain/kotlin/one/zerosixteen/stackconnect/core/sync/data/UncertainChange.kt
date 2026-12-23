package one.zerosixteen.stackconnect.core.sync.data

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.sync.appstore.isAmbiguous

/** The change was sent and nobody knows whether it was made. */
val AppError.isUncertain: Boolean
    get() = isAmbiguous || this is AppError.InvalidResponse || (this is AppError.Refused && reason == Reason.RESULT_UNKNOWN)

/** Throws the failure of a change, unless [isDone] finds it made after its answer got lost. */
internal suspend fun <T> settled(outcome: Outcome<T>, isDone: suspend () -> Boolean) {
    val error = outcome.errorOrNull() ?: return
    if (!error.isUncertain) throw error
    if (!isDone()) throw AppError.Refused(Reason.RESULT_UNKNOWN)
}
