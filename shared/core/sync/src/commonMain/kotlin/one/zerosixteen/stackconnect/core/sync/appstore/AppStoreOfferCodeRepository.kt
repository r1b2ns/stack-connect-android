package one.zerosixteen.stackconnect.core.sync.appstore

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import one.zerosixteen.stackconnect.core.providers.appstore.CustomCodeModel
import one.zerosixteen.stackconnect.core.providers.appstore.NewFreeOffer
import one.zerosixteen.stackconnect.core.providers.appstore.OfferCodeEnvironment
import one.zerosixteen.stackconnect.core.providers.appstore.OfferCodeModel
import one.zerosixteen.stackconnect.core.providers.appstore.OneTimeCodeBatchModel
import one.zerosixteen.stackconnect.core.providers.appstore.SubscriptionGroupModel
import one.zerosixteen.stackconnect.core.providers.appstore.offerCodeRedemptionLink
import java.time.LocalDate

/**
 * The offer codes of the subscriptions of an app. Only whether the app has any to offer is stored, so that its entry shows
 * at once; the lists are not (decision D6): they are small and only the service knows how many codes were redeemed. A
 * change needs the right to edit the app.
 */
@Suppress("TooManyFunctions")
class AppStoreOfferCodeRepository(private val connections: AccountConnections, private val caches: CacheStore) {
    private val locks = WriteLocks()
    private val changeCount = MutableStateFlow(0)

    /** Counts the changes made from this app, so that a list shown elsewhere reads again. */
    val changes: StateFlow<Int> = changeCount.asStateFlow()

    /** Groups without subscriptions are left out. */
    suspend fun groups(accountId: String, appId: String): Outcome<List<SubscriptionGroupModel>> = outcomeOf {
        connection(accountId)
            .subscriptionGroups(appId)
            .getOrThrow()
            .filter { it.subscriptions.isNotEmpty() }
    }

    /** The last known answer of [refreshOffered], `null` before the first one. */
    fun observeOffered(accountId: String, appId: String): Flow<Boolean?> =
        caches.observe(CacheTypes.offerCodesAvailability, CacheIds.offerCodesAvailability(accountId, appId))

    /**
     * Asks again whether the app has subscriptions to make offer codes for, and keeps the answer. It is `false` without
     * subscriptions, for a key without the right role (403) and for a connection that cannot manage offer codes. Any
     * other failure (offline, a server error) keeps the last known answer.
     */
    suspend fun refreshOffered(accountId: String, appId: String) {
        val isOffered = when (val groups = groups(accountId, appId)) {
            is Outcome.Success -> groups.value.isNotEmpty()

            is Outcome.Failure -> when (groups.error) {
                is AppError.Forbidden, is AppError.Unsupported -> false
                else -> return
            }
        }
        val id = CacheIds.offerCodesAvailability(accountId, appId)
        if (caches.find(CacheTypes.offerCodesAvailability, id) == isOffered) return
        val _ = caches.save(CacheTypes.offerCodesAvailability, id, isOffered, accountId)
    }

    /** Active ones first, then by name. */
    suspend fun offers(accountId: String, subscriptionId: String): Outcome<List<OfferCodeModel>> = outcomeOf {
        connection(accountId)
            .offerCodes(subscriptionId)
            .getOrThrow()
            .sortedWith(compareBy<OfferCodeModel> { it.isInactive }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name.orEmpty() })
    }

    suspend fun createFreeOffer(account: AccountModel, offer: NewFreeOffer): Outcome<OfferCodeModel> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.APPS)
        locks.withLock(account.id, offer.subscriptionId, offer.name) {
            connection(account.id).createFreeOfferCode(offer).getOrThrow().also { changed() }
        }
    }

    suspend fun deactivateOffer(account: AccountModel, offerId: String): Outcome<OfferCodeModel> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.APPS)
        locks.withLock(account.id, offerId) {
            connection(account.id).deactivateOfferCode(offerId).getOrThrow().also { changed() }
        }
    }

    /** Newest first. */
    suspend fun batches(accountId: String, offerId: String): Outcome<List<OneTimeCodeBatchModel>> = outcomeOf {
        connection(accountId)
            .oneTimeUseBatches(offerId)
            .getOrThrow()
            .sortedByDescending { it.createdDate }
    }

    /** Refuses a [count] outside the limits of the [environment] before anything is sent. */
    suspend fun createBatch(
        account: AccountModel,
        offerId: String,
        count: Int,
        expirationDate: LocalDate,
        environment: OfferCodeEnvironment,
    ): Outcome<OneTimeCodeBatchModel> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.APPS)
        if (count !in environment.batchSizes) throw AppError.Validation("numberOfCodes", "Out of ${environment.batchSizes}")
        locks.withLock(account.id, offerId, BATCH) {
            connection(account.id)
                .createOneTimeUseBatch(offerId, count, expirationDate, environment)
                .getOrThrow()
                .also { changed() }
        }
    }

    suspend fun codeValues(accountId: String, batchId: String): Outcome<List<String>> = outcomeOf {
        connection(accountId).oneTimeUseCodeValues(batchId).getOrThrow()
    }

    suspend fun deactivateBatch(account: AccountModel, batchId: String): Outcome<OneTimeCodeBatchModel> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.APPS)
        locks.withLock(account.id, batchId) {
            connection(account.id).deactivateOneTimeUseBatch(batchId).getOrThrow().also { changed() }
        }
    }

    /** Active ones first, then the newest. */
    suspend fun customCodes(accountId: String, offerId: String): Outcome<List<CustomCodeModel>> = outcomeOf {
        connection(accountId)
            .customCodes(offerId)
            .getOrThrow()
            .sortedWith(compareBy<CustomCodeModel> { it.isInactive }.thenByDescending { it.createdDate })
    }

    /** Refuses a [redemptionLimit] outside [REDEMPTIONS] before anything is sent. */
    suspend fun createCustomCode(
        account: AccountModel,
        offerId: String,
        code: String,
        redemptionLimit: Int,
        expirationDate: LocalDate?,
    ): Outcome<CustomCodeModel> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.APPS)
        if (redemptionLimit !in REDEMPTIONS) throw AppError.Validation("numberOfCodes", "Out of $REDEMPTIONS")
        locks.withLock(account.id, offerId, code) {
            connection(account.id)
                .createCustomCode(offerId, code, redemptionLimit, expirationDate)
                .getOrThrow()
                .also { changed() }
        }
    }

    suspend fun deactivateCustomCode(account: AccountModel, customCodeId: String): Outcome<CustomCodeModel> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.APPS)
        locks.withLock(account.id, customCodeId) {
            connection(account.id).deactivateCustomCode(customCodeId).getOrThrow().also { changed() }
        }
    }

    /** The App Store page that redeems [code] for the app. */
    fun redemptionUrl(appId: String, code: String): String = offerCodeRedemptionLink(appId, code)

    private fun changed() = changeCount.update { it + 1 }

    private suspend fun connection(accountId: String): AppStoreConnection = connections.appStore(accountId).getOrThrow()

    companion object {
        /** How many times a custom code can be redeemed: App Store Connect refused 10 and took 500. */
        val REDEMPTIONS = 500..25_000

        private const val BATCH = "batch"
    }
}
