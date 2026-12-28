package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.NoHandle
import io.github.r1b2ns.stackcore.OfferCodeBatchEnvironment
import io.github.r1b2ns.stackcore.OfferCodeCreate
import io.github.r1b2ns.stackcore.OfferCodeCustomCodeInfo
import io.github.r1b2ns.stackcore.OfferCodeCustomerEligibility
import io.github.r1b2ns.stackcore.OfferCodeDuration
import io.github.r1b2ns.stackcore.OfferCodeInfo
import io.github.r1b2ns.stackcore.OfferCodeMode
import io.github.r1b2ns.stackcore.OfferCodeOfferEligibility
import io.github.r1b2ns.stackcore.OfferCodeOneTimeUseBatchInfo
import io.github.r1b2ns.stackcore.OfferCodes
import io.github.r1b2ns.stackcore.SubscriptionGroupInfo
import io.github.r1b2ns.stackcore.SubscriptionProductInfo
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * The rules of App Store Connect: batches of 500 to 25,000 codes in production, custom codes unique per app and redeemable
 * 500 to 25,000 times, no way back from inactive.
 */
@Suppress("TooManyFunctions")
internal class AscOfferCodes(private val team: FakeStore<AscState>) : OfferCodes(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchSubscriptionGroups(appId: String): List<SubscriptionGroupInfo> = team.use {
        app(appId)
        subscriptionGroups.of(appId)
    }

    override suspend fun fetchSubscriptionTerritories(subscriptionId: String): List<String> = team.use {
        subscription(subscriptionId)
        TERRITORIES
    }

    override suspend fun fetchOfferCodes(subscriptionId: String): List<OfferCodeInfo> = team.use {
        subscription(subscriptionId)
        offerCodes.of(subscriptionId).map { offer -> offer.withCounts(this) }
    }

    override suspend fun createOfferCode(create: OfferCodeCreate): OfferCodeInfo =
        throw FakeErrors.unsupported("A paid offer")

    override suspend fun createFreeOfferCode(
        subscriptionId: String,
        name: String,
        customerEligibilities: List<OfferCodeCustomerEligibility>,
        offerEligibility: OfferCodeOfferEligibility,
        duration: OfferCodeDuration,
    ): OfferCodeInfo = team.use {
        subscription(subscriptionId)
        if (name.isBlank()) throw FakeErrors.conflict("The reference name is required.")
        if (customerEligibilities.isEmpty()) throw FakeErrors.conflict("Choose at least one customer eligibility.")
        if (offerCodes.of(subscriptionId).any { it.name == name }) throw FakeErrors.conflict("An offer named $name already exists.")
        OfferCodeInfo(
            fakeId("oc"),
            name,
            customerEligibilities,
            offerEligibility,
            OfferCodeMode.FreeTrial,
            duration,
            1u,
            true,
            0u,
            0u,
            0u,
        ).also { offerCodes.append(subscriptionId, it) }
    }

    override suspend fun deactivateOfferCode(offerCodeId: String): OfferCodeInfo = team.use {
        offerCodes.change("Offer code $offerCodeId", { it.id == offerCodeId }) { it.copy(active = false) }.withCounts(this)
    }

    override suspend fun fetchOneTimeUseBatches(offerCodeId: String): List<OfferCodeOneTimeUseBatchInfo> = team.use {
        offer(offerCodeId)
        offerBatches.of(offerCodeId)
    }

    override suspend fun createOneTimeUseBatch(
        offerCodeId: String,
        numberOfCodes: UInt,
        expirationDate: String,
        environment: OfferCodeBatchEnvironment?,
    ): OfferCodeOneTimeUseBatchInfo = team.use {
        requireActive(offer(offerCodeId).active)
        val isSandbox = environment == OfferCodeBatchEnvironment.Sandbox
        val sizes = if (isSandbox) 10u..10_000u else 500u..25_000u
        if (numberOfCodes !in sizes) throw FakeErrors.conflict("The number of codes must be between ${sizes.first} and ${sizes.last}.")
        if (expirationDate <= team.now.day) throw FakeErrors.conflict("The expiration date must be in the future.")
        val batch = OfferCodeOneTimeUseBatchInfo(
            fakeId("ob"),
            numberOfCodes,
            team.now.iso,
            expirationDate,
            true,
            environment ?: OfferCodeBatchEnvironment.Production,
        )
        offerBatches.append(offerCodeId, batch)
        // The demo keeps a few: a real batch is read from Apple when it is shared.
        batchCodes[batch.id] = List(minOf(numberOfCodes.toInt(), KEPT_CODES)) { fakeCode(batch.id, it) }
        batch
    }

    override suspend fun fetchOneTimeUseCodeValues(batchId: String): List<String> = team.use {
        val batch = offerBatches.find { it.id == batchId } ?: throw FakeErrors.notFound("Batch $batchId")
        // Apple answers an empty list while it is still making the codes of a new batch.
        val created = batch.createdDate?.let(Instant::parse)
        if (created != null && team.now - created < GENERATION_TIME) emptyList() else batchCodes[batchId].orEmpty()
    }

    override suspend fun deactivateOneTimeUseBatch(batchId: String): OfferCodeOneTimeUseBatchInfo = team.use {
        offerBatches.change("Batch $batchId", { it.id == batchId }) { it.copy(active = false) }
    }

    override suspend fun fetchCustomCodes(offerCodeId: String): List<OfferCodeCustomCodeInfo> = team.use {
        offer(offerCodeId)
        customCodes.of(offerCodeId)
    }

    override suspend fun createCustomCode(
        offerCodeId: String,
        customCode: String,
        numberOfCodes: UInt,
        expirationDate: String?,
    ): OfferCodeCustomCodeInfo = team.use {
        requireActive(offer(offerCodeId).active)
        if (!customCode.matches(CODE_SHAPE)) throw FakeErrors.conflict("A custom code has 1 to 64 letters and digits.")
        if (customCodes.find { it.customCode.equals(customCode, ignoreCase = true) } != null) {
            throw FakeErrors.conflict("The custom code $customCode is already in use.")
        }
        if (numberOfCodes !in REDEMPTIONS) throw FakeErrors.conflict("The given number of codes $numberOfCodes is invalid")
        if (expirationDate != null && expirationDate <= team.now.day) throw FakeErrors.conflict("The expiration date must be in the future.")
        OfferCodeCustomCodeInfo(fakeId("cc"), customCode, numberOfCodes, team.now.iso, expirationDate, true)
            .also { customCodes.append(offerCodeId, it) }
    }

    override suspend fun deactivateCustomCode(customCodeId: String): OfferCodeCustomCodeInfo = team.use {
        customCodes.change("Custom code $customCodeId", { it.id == customCodeId }) { it.copy(active = false) }
    }

    private fun AscState.subscription(id: String): SubscriptionProductInfo = subscriptionGroups.values
        .flatten()
        .flatMap { it.subscriptions }
        .firstOrNull { it.id == id } ?: throw FakeErrors.notFound("Subscription $id")

    private fun AscState.offer(id: String): OfferCodeInfo = offerCodes.find { it.id == id } ?: throw FakeErrors.notFound("Offer code $id")

    private fun requireActive(isActive: Boolean?) {
        if (isActive == false) throw FakeErrors.conflict("The offer is inactive.")
    }

    private companion object {
        const val KEPT_CODES = 50
        val GENERATION_TIME = 1.minutes
        val CODE_SHAPE = Regex("[A-Za-z0-9]{1,64}")
        val REDEMPTIONS = 500u..25_000u
        val TERRITORIES = listOf("USA", "BRA", "PRT", "DEU", "JPN")
    }
}

/** The counts Apple sums over the codes of an offer. */
private fun OfferCodeInfo.withCounts(state: AscState): OfferCodeInfo {
    val batches = state.offerBatches.of(id).filter { it.active != false }
    val custom = state.customCodes
        .of(id)
        .filter { it.active != false }
        .sumOf { it.numberOfCodes ?: 0u }
    val production = batches.filter { it.environment != OfferCodeBatchEnvironment.Sandbox }.sumOf { it.numberOfCodes ?: 0u } + custom
    val sandbox = batches.filter { it.environment == OfferCodeBatchEnvironment.Sandbox }.sumOf { it.numberOfCodes ?: 0u }
    return copy(totalNumberOfCodes = production + sandbox, productionCodeCount = production, sandboxCodeCount = sandbox)
}

/** Twelve letters and digits, like Apple's, made from the batch so that they stay the same. */
internal fun fakeCode(batchId: String, index: Int): String {
    val letters = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    var seed = (batchId.hashCode().toLong() shl 16) xor index.toLong()
    return buildString {
        repeat(CODE_LENGTH) {
            seed = seed * 6_364_136_223_846_793_005L + 1_442_695_040_888_963_407L
            append(letters[((seed ushr 33) % letters.length).toInt()])
        }
    }
}

private const val CODE_LENGTH = 12

/** The subscriptions of the first app of the demo, with an offer for friends that already has a code. */
internal fun AscState.addSubscriptions(appId: String, appName: String) {
    val monthly = SubscriptionProductInfo("sub-$appId-m", "$appName Plus monthly", "plus.monthly", "ONE_MONTH", "APPROVED", 1)
    val yearly = SubscriptionProductInfo("sub-$appId-y", "$appName Plus yearly", "plus.yearly", "ONE_YEAR", "APPROVED", 2)
    subscriptionGroups[appId] = listOf(SubscriptionGroupInfo("grp-$appId", "$appName Plus", listOf(monthly, yearly)))
    val friends = OfferCodeInfo(
        "oc-$appId-friends",
        "Friends and family",
        listOf(OfferCodeCustomerEligibility.New, OfferCodeCustomerEligibility.Expired),
        OfferCodeOfferEligibility.StackWithIntroOffers,
        OfferCodeMode.FreeTrial,
        OfferCodeDuration.ThreeMonths,
        1u,
        true,
        null,
        null,
        null,
    )
    val launch = friends.copy(
        id = "oc-$appId-launch",
        name = "Launch week",
        customerEligibilities = listOf(OfferCodeCustomerEligibility.New),
        offerEligibility = OfferCodeOfferEligibility.ReplaceIntroOffers,
        duration = OfferCodeDuration.OneMonth,
        active = false,
    )
    offerCodes[monthly.id] = listOf(friends, launch)
    // Apple can still call the code of an inactive offer active.
    customCodes[launch.id] = listOf(
        OfferCodeCustomCodeInfo("cc-$appId-launch", "LAUNCH2026", 500u, clock.daysAgo(40.0).iso, null, true),
    )
    customCodes[friends.id] = listOf(
        OfferCodeCustomCodeInfo("cc-$appId-hikers", "HIKERS2027", 500u, clock.daysAgo(12.0).iso, clock.daysFromNow(80.0).day, true),
    )
    val batch = OfferCodeOneTimeUseBatchInfo(
        "ob-$appId-press",
        500u,
        clock.daysAgo(30.0).iso,
        clock.daysFromNow(60.0).day,
        true,
        OfferCodeBatchEnvironment.Production,
    )
    offerBatches[friends.id] = listOf(batch)
    batchCodes[batch.id] = List(KEPT_SEED_CODES) { fakeCode(batch.id, it) }
}

private const val KEPT_SEED_CODES = 20
