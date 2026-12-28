package one.zerosixteen.stackconnect.feature.appstoreteam

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.providers.appstore.OfferCodeEnvironment
import one.zerosixteen.stackconnect.core.providers.appstore.OfferCustomerEligibility
import one.zerosixteen.stackconnect.core.providers.appstore.OfferDuration
import one.zerosixteen.stackconnect.core.providers.appstore.SubscriptionModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_offer_choose_one
import one.zerosixteen.stackconnect.core.resources.android_offer_code_invalid
import one.zerosixteen.stackconnect.core.resources.android_offer_codes_not_ready
import one.zerosixteen.stackconnect.core.resources.android_offer_date_in_future
import one.zerosixteen.stackconnect.core.resources.android_offer_expiration_limit
import one.zerosixteen.stackconnect.core.resources.android_offer_forbidden
import one.zerosixteen.stackconnect.core.resources.android_offer_not_found
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ExportType
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.CodeForm
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.Deactivation
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.NewBatchViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.NewCustomCodeViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.NewOfferViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.OfferCodesViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.OfferDetailViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.OfferExpiration
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.OfferSource
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.csv
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.offerErrorText
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.toOfferProblem
import org.koin.core.parameter.parametersOf
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OfferCodesTest {
    private val monthly = "sub-$TRAILHEAD-m"
    private val friends = OfferSource(STUDIO, TRAILHEAD, monthly, "oc-$TRAILHEAD-friends")

    private suspend fun Demo.list(appId: String = TRAILHEAD) =
        keep(koin.get<OfferCodesViewModel> { parametersOf(STUDIO, appId) }).also { list -> list.state.until { it.load.hasContent } }

    private suspend fun Demo.detail(source: OfferSource = friends) =
        keep(koin.get<OfferDetailViewModel> { parametersOf(source) }).also { detail -> detail.state.until { it.load.hasContent } }

    private fun Demo.newOffer(subscriptions: List<SubscriptionModel>) =
        keep(koin.get<NewOfferViewModel> { parametersOf(STUDIO, subscriptions) })

    @Test
    fun eachSubscriptionListsItsOffersActiveFirst() = demoTest {
        val state = list().state.value
        assertEquals(listOf(monthly, "sub-$TRAILHEAD-y"), state.subscriptions.map { it.subscription.id })
        val offers = state.subscriptions.first().offers
        assertEquals(listOf("Friends and family", "Launch week"), offers.map { it.name })
        assertFalse(offers.first().isInactive)
        assertTrue(offers.last().isInactive)
        // The custom code (500) and the batch (500) are counted.
        assertEquals(1_000, offers.first().totalCodes)
        assertTrue(state.canCreate)
    }

    @Test
    fun anAppWithoutSubscriptionsHasNothingToOffer() = demoTest {
        val state = list(LEDGER).state.value
        assertTrue(state.subscriptions.isEmpty())
        assertFalse(state.canCreate)
    }

    @Test
    fun aNewOfferNeedsANameAndSomeoneToRedeemIt() = demoTest {
        val form = newOffer(list().subscriptions())
        form.toggle(OfferCustomerEligibility.NEW, isOn = false)
        form.create()
        assertNotNull(form.name.error)
        assertEquals(UiText.of(Res.string.android_offer_choose_one), form.state.value.customersError)
        assertEquals(0, tracker.count(AnalyticsAction.CREATE_OFFER_CODE))
    }

    @Test
    fun aNewOfferIsMadeOnceAndShowsInTheList() = demoTest {
        val list = list()
        val form = newOffer(list.subscriptions())
        form.name.state.edit { replace(0, length, "Hikers club") }
        form.change { it.copy(duration = OfferDuration.SIX_MONTHS, subscriptionId = "sub-$TRAILHEAD-y") }
        form.create()
        form.create()
        form.state.until { it.isDone }
        val yearly = list.state
            .until { state -> state.subscriptions.any { it.offers.any { offer -> offer.name == "Hikers club" } } }
            .subscriptions
            .single { it.subscription.id == "sub-$TRAILHEAD-y" }
        assertEquals(OfferDuration.SIX_MONTHS, yearly.offers.single().duration)
        assertEquals(listOf(OfferCustomerEligibility.NEW), yearly.offers.single().customerEligibilities)
        assertEquals(1, tracker.count(AnalyticsAction.CREATE_OFFER_CODE))
    }

    @Test
    fun customCodesComeBeforeTheBatches() = demoTest {
        val state = detail().state.value
        assertEquals(listOf("HIKERS2027"), state.customCodes.map { it.code.code })
        assertEquals(listOf(500), state.batches.map { it.count })
        assertTrue(state.canAdd)
    }

    @Test
    fun aCustomCodeIsCheckedThenCreated() = demoTest {
        val detail = detail()
        detail.openForm(CodeForm.CUSTOM)
        val form = keep(koin.get<NewCustomCodeViewModel> { parametersOf(STUDIO, friends.offerId) })
        form.code.state.edit { replace(0, length, "TWO WORDS") }
        form.create()
        assertEquals(UiText.of(Res.string.android_offer_code_invalid), form.code.error)

        form.code.state.edit { replace(0, length, "SUMMIT27") }
        form.redemptionLimit.state.edit { replace(0, length, "750") }
        form.setExpires(isOn = true)
        form.create()
        form.state.until { it.isDone }
        detail.closeForm(isCreated = true)
        val code = detail.state
            .until { state -> state.customCodes.any { it.code.code == "SUMMIT27" } }
            .customCodes
            .single { it.code.code == "SUMMIT27" }
        assertEquals(750, code.code.redemptionLimit)
        assertNotNull(code.code.expirationDate)
        assertEquals(1, tracker.count(AnalyticsAction.CREATE_CUSTOM_OFFER_CODE))
    }

    @Test
    fun aCodeThatIsTakenKeepsTheFormOpenWithApplesWords() = demoTest {
        val form = keep(koin.get<NewCustomCodeViewModel> { parametersOf(STUDIO, friends.offerId) })
        form.code.state.edit { replace(0, length, "hikers2027") }
        form.create()
        val error = form.state.until { it.error != null }.error
        assertTrue(error.toString().contains("already in use"))
        assertFalse(form.state.value.isDone)
    }

    @Test
    fun aRedemptionLimitOutsideItsRangeIsNeitherMovedNorSent() = demoTest {
        val form = keep(koin.get<NewCustomCodeViewModel> { parametersOf(STUDIO, friends.offerId) })
        form.code.state.edit { replace(0, length, "TRAILS27") }
        for (typed in listOf("", "0", "10", "499", "25001", "ten")) {
            form.redemptionLimit.state.edit { replace(0, length, typed) }
            assertFalse(form.canCreate, typed)
            form.create()
            assertEquals(typed, form.redemptionLimit.text)
        }
        assertEquals(0, tracker.count(AnalyticsAction.CREATE_CUSTOM_OFFER_CODE))
        for (typed in listOf("500", "25000")) {
            form.redemptionLimit.state.edit { replace(0, length, typed) }
            assertTrue(form.canCreate, typed)
        }
    }

    @Test
    fun aBatchCountIsTypedAndCheckedAgainstTheLimitsOfItsEnvironment() = demoTest {
        val form = keep(koin.get<NewBatchViewModel> { parametersOf(STUDIO, friends.offerId) })
        assertEquals("500", form.count.text)
        assertTrue(form.canCreate)
        form.count.state.edit { replace(0, length, "") }
        assertFalse(form.canCreate)
        form.count.state.edit { replace(0, length, "40") }
        assertFalse(form.canCreate)
        form.choose(OfferCodeEnvironment.SANDBOX)
        // Not moved into the new limits: 40 is fine in the sandbox.
        assertEquals("40", form.count.text)
        assertTrue(form.canCreate)
        form.choose(OfferCodeEnvironment.PRODUCTION)
        assertEquals("40", form.count.text)
        form.create()
        assertEquals(0, tracker.count(AnalyticsAction.CREATE_OFFER_CODE_BATCH))

        form.count.state.edit { replace(0, length, "500") }
        form.create()
        form.state.until { it.isDone }
        assertEquals(1, tracker.count(AnalyticsAction.CREATE_OFFER_CODE_BATCH))
        assertEquals(
            2,
            detail()
                .state.value.batches.size,
        )
    }

    @Test
    fun aNewCodeUpdatesTheCountOfTheOfferHereAndInTheList() = demoTest {
        val list = list()
        val detail = detail()
        assertEquals(
            1_000,
            detail.state.value.offer
                ?.totalCodes,
        )
        detail.openForm(CodeForm.CUSTOM)
        val form = keep(koin.get<NewCustomCodeViewModel> { parametersOf(STUDIO, friends.offerId) })
        form.code.state.edit { replace(0, length, "RIDGE27") }
        form.create()
        form.state.until { it.isDone }
        detail.closeForm(isCreated = true)
        detail.state.until { it.offer?.totalCodes == 1_500 }
        list.state.until { state ->
            state.subscriptions
                .first()
                .offers
                .first()
                .totalCodes == 1_500
        }

        detail.openForm(CodeForm.BATCH)
        val batch = keep(koin.get<NewBatchViewModel> { parametersOf(STUDIO, friends.offerId) })
        batch.create()
        batch.state.until { it.isDone }
        detail.closeForm(isCreated = true)
        detail.state.until { it.offer?.totalCodes == 2_000 }
        list.state.until { state ->
            state.subscriptions
                .first()
                .offers
                .first()
                .totalCodes == 2_000
        }
    }

    @Test
    fun aDeactivationWaitsForAYes() = demoTest {
        val detail = detail()
        val code = detail.state.value.customCodes
            .single()
            .code
        detail.askToDeactivate(Deactivation.Custom(code))
        assertEquals(Deactivation.Custom(code), detail.state.until { it.prompt != null }.prompt)
        detail.closePrompt()
        assertNull(detail.state.until { it.prompt == null }.prompt)
        assertEquals(0, tracker.count(AnalyticsAction.DEACTIVATE_CUSTOM_OFFER_CODE))

        detail.askToDeactivate(Deactivation.Custom(code))
        detail.confirmDeactivation()
        detail.state.until { state ->
            state.customCodes
                .single()
                .code.isInactive
        }
        assertEquals(1, tracker.count(AnalyticsAction.DEACTIVATE_CUSTOM_OFFER_CODE))
    }

    @Test
    fun anInactiveOfferTakesNoMoreCodes() = demoTest {
        val list = list()
        val detail = detail()
        detail.askToDeactivate(Deactivation.Offer)
        detail.confirmDeactivation()
        assertFalse(detail.state.until { it.offer?.isInactive == true }.canAdd)
        list.state.until { state ->
            state.subscriptions
                .first()
                .offers
                .all { it.isInactive }
        }
        assertEquals(1, tracker.count(AnalyticsAction.DEACTIVATE_OFFER_CODE))
    }

    @Test
    fun aBatchIsSharedAsACsvFile() = demoTest {
        val detail = detail()
        detail.shareBatch(
            detail.state.value.batches
                .single(),
        )
        val export = detail.exports.first()
        assertEquals(ExportType.CSV, export.type)
        val lines = export.file.readLines()
        assertEquals("code,redemption_url", lines.first())
        assertEquals(21, lines.size)
        assertTrue(lines.drop(1).all { it.substringBefore(',').length == 12 })
        assertEquals(1, tracker.count(AnalyticsAction.SHARE_OFFER_CODE_BATCH))
    }

    @Test
    fun aBatchWhoseCodesAreNotReadyIsNotShared() = demoTest {
        val form = keep(koin.get<NewBatchViewModel> { parametersOf(STUDIO, friends.offerId) })
        form.create()
        form.state.until { it.isDone }
        val detail = detail()
        val fresh = detail.state
            .until { it.batches.size == 2 }
            .batches
            .first()
        detail.shareBatch(fresh)
        assertEquals(UiText.of(Res.string.android_offer_codes_not_ready), detail.problem.until { it != null }?.text)
        assertNull(withTimeoutOrNull(500) { detail.exports.first() })
        val shared = tracker.events.single {
            it.parameters[AnalyticsParameterKey.ACTION_NAME] ==
                AnalyticsAction.SHARE_OFFER_CODE_BATCH.value.analytics
        }
        assertEquals(AnalyticsResult.FAILURE.value.analytics, shared.parameters[AnalyticsParameterKey.RESULT])
    }

    @Test
    fun theCodesOfAnInactiveOfferAreInactiveToo() = demoTest {
        // Apple still calls the code of this inactive offer active.
        val launch = detail(friends.copy(offerId = "oc-$TRAILHEAD-launch")).state.value
        assertTrue(launch.customCodes.all { it.code.isInactive })

        val detail = detail()
        detail.askToDeactivate(Deactivation.Offer)
        detail.confirmDeactivation()
        val state = detail.state.until { it.offer?.isInactive == true }
        assertTrue(state.customCodes.all { it.code.isInactive })
        assertTrue(state.batches.all { it.isInactive })
        detail.shareBatch(state.batches.single())
        assertNull(withTimeoutOrNull(500) { detail.exports.first() })
        assertEquals(0, tracker.count(AnalyticsAction.SHARE_OFFER_CODE_BATCH))
    }

    @Test
    fun aCustomCodeIsSentInCapitals() = demoTest {
        val detail = detail()
        val form = keep(koin.get<NewCustomCodeViewModel> { parametersOf(STUDIO, friends.offerId) })
        form.code.state.edit { replace(0, length, "amigos2027") }
        form.create()
        form.state.until { it.isDone }
        detail.closeForm(isCreated = true)
        detail.state.until { state -> state.customCodes.any { it.code.code == "AMIGOS2027" } }
    }

    @Test
    fun aCustomCodeStartsWithFiveHundredRedemptions() = demoTest {
        val form = keep(koin.get<NewCustomCodeViewModel> { parametersOf(STUDIO, friends.offerId) })
        assertEquals("500", form.redemptionLimit.text)
        assertEquals(500, form.limitValue)
        assertTrue(form.canCreate)
    }

    @Test
    fun theExpirationDaysEndSixMonthsFromToday() {
        val today = LocalDate.of(2027, 1, 31)
        val days = OfferExpiration.days(today)
        assertEquals(LocalDate.of(2027, 2, 1), days.start)
        assertEquals(LocalDate.of(2027, 7, 31), days.endInclusive)
        assertNull(OfferExpiration.check(days.endInclusive, today))
        assertEquals(UiText.of(Res.string.android_offer_expiration_limit, 6), OfferExpiration.check(LocalDate.of(2027, 8, 1), today))
        assertEquals(UiText.of(Res.string.android_offer_date_in_future), OfferExpiration.check(today, today))
    }

    @Test
    fun aCustomCodeCannotExpireMoreThanSixMonthsAhead() = demoTest {
        val form = keep(koin.get<NewCustomCodeViewModel> { parametersOf(STUDIO, friends.offerId) })
        form.code.state.edit { replace(0, length, "RIDGE27") }
        form.setExpires(isOn = true)
        form.pick(form.expirationDays.endInclusive.plusDays(1))
        form.create()
        assertEquals(UiText.of(Res.string.android_offer_expiration_limit, 6), form.state.value.dateError)
        assertEquals(0, tracker.count(AnalyticsAction.CREATE_CUSTOM_OFFER_CODE))

        form.pick(form.expirationDays.endInclusive)
        form.create()
        assertTrue(form.state.until { it.isDone }.isDone)
    }

    @Test
    fun aCustomCodeMayStillNeverExpire() = demoTest {
        val form = keep(koin.get<NewCustomCodeViewModel> { parametersOf(STUDIO, friends.offerId) })
        form.code.state.edit { replace(0, length, "FOREVER27") }
        form.create()
        assertNull(form.state.until { it.isDone }.expirationDate)
    }

    @Test
    fun aBatchCannotExpireMoreThanSixMonthsAhead() = demoTest {
        val form = keep(koin.get<NewBatchViewModel> { parametersOf(STUDIO, friends.offerId) })
        assertTrue(form.state.value.expirationDate in form.expirationDays)
        form.pick(form.expirationDays.endInclusive.plusDays(1))
        form.create()
        assertEquals(UiText.of(Res.string.android_offer_expiration_limit, 6), form.state.value.dateError)
        assertEquals(0, tracker.count(AnalyticsAction.CREATE_OFFER_CODE_BATCH))

        form.pick(form.expirationDays.endInclusive)
        form.create()
        assertTrue(form.state.until { it.isDone }.isDone)
    }

    @Test
    fun anOfferThatIsGoneSaysSo() = demoTest {
        val gone = keep(koin.get<OfferDetailViewModel> { parametersOf(friends.copy(offerId = "nothing")) })
        assertEquals(
            UiText.of(Res.string.android_offer_not_found),
            gone.state
                .until { it.load.error != null }
                .load.error,
        )
    }

    @Test
    fun withoutTheRightToEditTheAppNothingChanges() = demoTest {
        setRules { it.copy(apps = listOf(AccountPermission.VIEW)) }
        assertFalse(list().state.value.canCreate)
        assertFalse(detail().state.value.canAdd)
    }

    @Test
    fun aKeyWithoutTheRoleIsToldWhichOneItNeeds() {
        val forbidden = AppError.Forbidden("The API key in use does not allow this request")
        assertEquals(UiText.of(Res.string.android_offer_forbidden), offerErrorText(forbidden))
        assertTrue(forbidden.toOfferProblem().asksAdmin)
        assertFalse(AppError.Network().toOfferProblem().asksAdmin)
    }

    @Test
    fun theCsvHasOneCodeALine() {
        assertEquals("code,redemption_url\nA1,https://x.example/a\n", csv(listOf("A1" to "https://x.example/a")))
    }
}
