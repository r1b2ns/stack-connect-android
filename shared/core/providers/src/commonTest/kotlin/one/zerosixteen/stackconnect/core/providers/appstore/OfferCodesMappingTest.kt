package one.zerosixteen.stackconnect.core.providers.appstore

import io.github.r1b2ns.stackcore.NoHandle
import io.github.r1b2ns.stackcore.OfferCodeBatchEnvironment
import io.github.r1b2ns.stackcore.OfferCodeCustomerEligibility
import io.github.r1b2ns.stackcore.OfferCodeDuration
import io.github.r1b2ns.stackcore.OfferCodeInfo
import io.github.r1b2ns.stackcore.OfferCodeMode
import io.github.r1b2ns.stackcore.OfferCodeOfferEligibility
import io.github.r1b2ns.stackcore.OfferCodeOneTimeUseBatchInfo
import io.github.r1b2ns.stackcore.OfferCodes
import io.github.r1b2ns.stackcore.SubscriptionGroupInfo
import io.github.r1b2ns.stackcore.SubscriptionProductInfo
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.providers.CoreConnectionDependencies
import one.zerosixteen.stackconnect.core.providers.CoreConnectionFactory
import one.zerosixteen.stackconnect.core.providers.ScriptedConnector
import one.zerosixteen.stackconnect.core.providers.ScriptedProvider
import one.zerosixteen.stackconnect.core.providers.google.GoogleAccessTokens
import one.zerosixteen.stackconnect.core.rustcore.AppleSessionStore
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Offer codes need the capability of the core, and their records become the models of the app. */
class OfferCodesMappingTest {
    private val sent = mutableListOf<String>()

    private val offerCodes = object : OfferCodes(NoHandle) {
        override fun close() = Unit

        override suspend fun fetchSubscriptionGroups(appId: String) = listOf(
            SubscriptionGroupInfo(
                "g1",
                "Plus",
                listOf(SubscriptionProductInfo("s1", "Plus monthly", "plus.monthly", "ONE_MONTH", null, 1)),
            ),
        )

        override suspend fun fetchOfferCodes(subscriptionId: String) = listOf(
            OfferCodeInfo(
                "o1",
                "Friends",
                listOf(OfferCodeCustomerEligibility.New, OfferCodeCustomerEligibility.Unknown("LAPSED")),
                OfferCodeOfferEligibility.ReplaceIntroOffers,
                OfferCodeMode.FreeTrial,
                OfferCodeDuration.ThreeMonths,
                1u,
                false,
                30u,
                25u,
                5u,
            ),
        )

        override suspend fun createOneTimeUseBatch(
            offerCodeId: String,
            numberOfCodes: UInt,
            expirationDate: String,
            environment: OfferCodeBatchEnvironment?,
        ): OfferCodeOneTimeUseBatchInfo {
            sent +=
                "$offerCodeId $numberOfCodes $expirationDate ${if (environment == OfferCodeBatchEnvironment.Sandbox) "sandbox" else "other"}"
            return OfferCodeOneTimeUseBatchInfo("b1", numberOfCodes, "2026-12-28T10:00:00Z", expirationDate, true, environment)
        }
    }

    private val noGoogle = object : GoogleAccessTokens {
        override suspend fun accessToken(loginId: String): String = error("Not used")

        override suspend fun invalidate(loginId: String) = Unit
    }

    private fun TestScope.connection(hasCapability: Boolean): AppStoreConnection {
        val provider = ScriptedProvider().also { if (hasCapability) it.offerCodes = offerCodes }
        val dependencies = CoreConnectionDependencies(
            ScriptedConnector(provider),
            FakeConnectivity(),
            AppleSessionStore(FakeSecretStore()),
            AppleSessionStatus(FakePreferenceStore()),
            noGoogle,
            StandardTestDispatcher(testScheduler),
        )
        return CoreConnectionFactory(dependencies).appStore(AppleCredentials("issuer", "KEY1234567", "PEM"))
    }

    @Test
    fun withoutTheCapabilityOfferCodesAreUnsupported() = runTest {
        assertIs<AppError.Unsupported>(connection(hasCapability = false).subscriptionGroups("app").errorOrNull())
    }

    @Test
    fun groupsAndOffersBecomeModels() = runTest {
        val connection = connection(hasCapability = true)
        val group = connection.subscriptionGroups("app").getOrThrow().single()
        assertEquals(SubscriptionModel("s1", "Plus monthly", "plus.monthly", "ONE_MONTH", null), group.subscriptions.single())
        val offer = connection.offerCodes("s1").getOrThrow().single()
        assertEquals(listOf(OfferCustomerEligibility.NEW, OfferCustomerEligibility.UNKNOWN), offer.customerEligibilities)
        assertEquals(OfferIntroEligibility.REPLACE_INTRO_OFFERS, offer.introEligibility)
        assertEquals(OfferDuration.THREE_MONTHS, offer.duration)
        assertEquals(true, offer.isInactive)
        assertEquals(30, offer.totalCodes)
    }

    @Test
    fun aBatchIsSentWithItsDayAndEnvironment() = runTest {
        val batch = connection(hasCapability = true)
            .createOneTimeUseBatch("o1", 500, LocalDate.of(2027, 1, 31), OfferCodeEnvironment.SANDBOX)
            .getOrThrow()
        assertEquals(listOf("o1 500 2027-01-31 sandbox"), sent)
        assertEquals(LocalDate.of(2027, 1, 31), batch.expirationDate)
        assertEquals(OfferCodeEnvironment.SANDBOX, batch.environment)
    }
}
