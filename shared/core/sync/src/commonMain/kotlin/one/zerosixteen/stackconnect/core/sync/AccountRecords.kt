package one.zerosixteen.stackconnect.core.sync

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.database.AccountDao
import one.zerosixteen.stackconnect.core.database.CustomerReviewDao
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.unlessAccountIsGone
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.SyncMetadata
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.providers.errors.PlayCaller
import one.zerosixteen.stackconnect.core.providers.errors.PlayErrors
import one.zerosixteen.stackconnect.core.providers.errors.text
import one.zerosixteen.stackconnect.core.resources.resolve
import kotlin.time.Clock

/** The words saved with an account whose sync failed, in the language of that moment. */
fun interface SyncErrorWords {
    suspend fun of(error: AppError, account: AccountModel): String
}

val syncErrorWords = SyncErrorWords { error, account ->
    when (account.providerType) {
        ProviderType.APPLE -> AppStoreErrors.text(error)
        ProviderType.GOOGLE_PLAY -> PlayErrors.text(error, caller = PlayCaller.of(account.authMethod)).title
        else -> account.providerType.codeHost?.let { CodeHostErrors(it).text(error).title } ?: error.text.title
    }.resolve()
}

/** What every kind of account writes about its own sync. */
class AccountRecords(
    private val accounts: AccountDao,
    private val reviews: CustomerReviewDao,
    private val clock: Clock,
    private val words: SyncErrorWords = syncErrorWords,
) {
    suspend fun succeeded(account: AccountModel, appsSynced: Int) = save(SyncMetadata(account.id, clock.now(), null, appsSynced))

    suspend fun failed(account: AccountModel, error: AppError): SyncChange {
        save(SyncMetadata(account.id, clock.now(), words.of(error, account), appsSynced = 0))
        return SyncChange.failed(account.id, error.errorCategory)
    }

    /** Saves the newest reviews of an app and answers the ones that were not known. */
    suspend fun saveReviews(
        accountId: String,
        appRef: String,
        appName: String,
        page: List<CustomerReviewModel>,
    ): List<SyncChange.NewReview> {
        val known = reviews.ids(accountId, appRef).toSet()
        val isSaved = unlessAccountIsGone { reviews.save(page.map { it.copy(appId = appRef).toEntity(accountId) }) }
        return page
            .filter { isSaved && it.id !in known }
            .map { SyncChange.NewReview(accountId, appRef, appName, it.id) }
    }

    private suspend fun save(metadata: SyncMetadata) = unlessAccountIsGone { accounts.saveSyncMetadata(metadata.toEntity()) }

    companion object {
        const val REVIEWS_PER_APP = 10
        const val REVIEW_CALLS_AT_ONCE = 5
    }
}
