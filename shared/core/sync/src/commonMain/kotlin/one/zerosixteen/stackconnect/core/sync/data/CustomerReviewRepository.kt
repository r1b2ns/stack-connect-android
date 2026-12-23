package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.CustomerReviewDao
import one.zerosixteen.stackconnect.core.database.CustomerReviewEntity
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.model.withResponse
import one.zerosixteen.stackconnect.core.providers.reviews.CustomerReviewsProvider
import one.zerosixteen.stackconnect.core.providers.reviews.ReviewSort
import one.zerosixteen.stackconnect.core.sync.appstore.require

/** A review and the account it was read with. Its `appId` is the App Store Connect id or the Google Play package. */
data class AccountReview(val accountId: String, val review: CustomerReviewModel)

/** The reviews of both stores. */
class CustomerReviewRepository(private val dao: CustomerReviewDao, private val reviews: CustomerReviewsProvider) {
    /** The newest of every app of every account. */
    fun observeNewest(limit: Int): Flow<List<AccountReview>> =
        dao.observeNewest(limit).map { rows -> rows.map { AccountReview(it.accountId, it.toModel()) } }

    fun observe(accountId: String, appRef: String): Flow<List<CustomerReviewModel>> =
        dao.observe(accountId, appRef).map { rows -> rows.map(CustomerReviewEntity::toModel) }

    /** Reads a page and stores it. Show the answer itself when the list is filtered or sorted. */
    suspend fun load(
        account: AccountModel,
        appRef: String,
        sort: ReviewSort = ReviewSort.NEWEST,
        rating: Int? = null,
        pageToken: String? = null,
    ): Outcome<Page<CustomerReviewModel>> = storageOutcome {
        val page = reviews
            .of(account)
            .getOrThrow()
            .page(appRef, sort, rating, pageToken = pageToken)
            .getOrThrow()
        val items = page.items.map { it.copy(appId = appRef) }
        save(account.id, items)
        page.copy(items = items)
    }

    suspend fun reply(account: AccountModel, review: CustomerReviewModel, body: String): Outcome<CustomerReviewModel> = storageOutcome {
        account.require(AccountModel::canEdit, AccountRuleResource.REVIEW)
        val answer = reviews
            .of(account)
            .getOrThrow()
            .reply(review.id, body, review.responseId)
            .getOrThrow()
        review.withResponse(answer).also { save(account.id, listOf(it)) }
    }

    suspend fun deleteReply(account: AccountModel, review: CustomerReviewModel): Outcome<CustomerReviewModel> = storageOutcome {
        account.require(AccountModel::canDelete, AccountRuleResource.REVIEW)
        review.responseId?.let {
            reviews
                .of(account)
                .getOrThrow()
                .deleteReply(it)
                .getOrThrow()
        }
        review.withResponse(null).also { save(account.id, listOf(it)) }
    }

    private suspend fun save(accountId: String, items: List<CustomerReviewModel>) =
        saveUnlessGone { dao.save(items.map { it.toEntity(accountId) }) }
}
