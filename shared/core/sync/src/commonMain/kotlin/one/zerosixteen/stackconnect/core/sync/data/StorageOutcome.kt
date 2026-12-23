package one.zerosixteen.stackconnect.core.sync.data

import androidx.sqlite.SQLiteException
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.outcomeOf

/** A failure of the database is an `AppError.Storage`, like one of the secrets. */
internal suspend fun <T> storageOutcome(block: suspend () -> T): Outcome<T> = outcomeOf {
    try {
        block()
    } catch (error: SQLiteException) {
        throw AppError.Storage(error)
    }
}
