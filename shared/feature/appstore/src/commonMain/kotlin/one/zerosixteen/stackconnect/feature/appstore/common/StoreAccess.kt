package one.zerosixteen.stackconnect.feature.appstore.common

import kotlinx.coroutines.flow.Flow
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository

/** The app and the account of a screen, which both can change or disappear while it is open. */
class StoreAccess(private val accounts: AccountRepository, private val apps: AppStoreAppRepository) {
    fun account(id: String): Flow<AccountModel?> = accounts.observe(id)

    fun app(accountId: String, appId: String): Flow<AppModel?> = apps.observeApp(accountId, appId)

    /** For a change: what the account may do at this moment. */
    suspend fun <T> withAccount(id: String, change: suspend (AccountModel) -> Outcome<T>): Outcome<T> =
        accounts.find(id)?.let { change(it) }
            ?: Outcome.Failure(AppError.Refused(AppError.Refused.Reason.MISSING_CREDENTIALS))
}
