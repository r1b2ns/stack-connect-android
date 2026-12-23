package one.zerosixteen.stackconnect.core.sync.appstore

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.withMissingRules

/** One change of a resource at a time: a second tap waits for the first and then finds its result. */
internal class WriteLocks {
    private val lock = Any()
    private val mutexes = mutableMapOf<String, Mutex>()

    suspend fun <T> withLock(vararg key: String, block: suspend () -> T): T =
        synchronized(lock) { mutexes.getOrPut(key.joinToString("/"), ::Mutex) }.withLock { block() }
}

/** The change may have been made although its answer never came: read again before saying that it failed. */
internal val AppError.isAmbiguous: Boolean
    get() = this is AppError.Network || (this is AppError.Server && status >= SERVER_ERRORS)

private const val SERVER_ERRORS = 500

/** The texts come from the screens, which do not offer what the account may not do. */
internal fun AccountModel.require(isAllowed: AccountModel.(AccountRuleResource) -> Boolean, resource: AccountRuleResource) {
    if (!withMissingRules().isAllowed(resource)) throw AppError.Refused(AppError.Refused.Reason.NOT_ALLOWED_BY_ACCOUNT)
}
