package one.zerosixteen.stackconnect.core.sync

import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.sync.data.AppAnnotations
import one.zerosixteen.stackconnect.core.testing.FixedClock
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/** A database in memory and what is built on it. */
internal class SyncFixture(context: CoroutineContext) : AutoCloseable {
    val clock = FixedClock()
    val database: StackDatabase = createInMemoryDatabase(context[ContinuationInterceptor] ?: EmptyCoroutineContext)
    val caches = CacheStore(database.cacheBlobDao(), clock)
    val annotations = AppAnnotations(database.recordAnnotationDao(), clock)
    val records =
        AccountRecords(database.accountDao(), database.customerReviewDao(), clock) { error, _ -> error::class.simpleName.orEmpty() }

    suspend fun account(id: String, provider: ProviderType, change: (AccountModel) -> AccountModel = { it }): AccountModel {
        val account = change(AccountModel(id, "Team $id", provider, clock.now()))
        database.accountDao().save(account.toEntity())
        return account
    }

    suspend fun lastError(accountId: String): String? = database.accountDao().syncMetadata(accountId)?.lastError

    override fun close() = database.close()
}

internal class RecordingAnalytics : AnalyticsTracker {
    val events = mutableListOf<AnalyticsEvent>()

    override fun track(event: AnalyticsEvent) {
        events += event
    }
}

internal fun <T> success(value: T): Outcome<T> = Outcome.Success(value)

internal fun failure(error: AppError): Outcome<Nothing> = Outcome.Failure(error)
