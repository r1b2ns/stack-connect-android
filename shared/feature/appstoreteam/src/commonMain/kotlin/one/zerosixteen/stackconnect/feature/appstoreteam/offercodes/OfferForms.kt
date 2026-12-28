package one.zerosixteen.stackconnect.feature.appstoreteam.offercodes

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.appstoreui.formatted
import one.zerosixteen.stackconnect.core.providers.appstore.NewFreeOffer
import one.zerosixteen.stackconnect.core.providers.appstore.OfferCodeEnvironment
import one.zerosixteen.stackconnect.core.providers.appstore.OfferCustomerEligibility
import one.zerosixteen.stackconnect.core.providers.appstore.OfferDuration
import one.zerosixteen.stackconnect.core.providers.appstore.OfferIntroEligibility
import one.zerosixteen.stackconnect.core.providers.appstore.SubscriptionModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_offer_batch_limit
import one.zerosixteen.stackconnect.core.resources.android_offer_choose_one
import one.zerosixteen.stackconnect.core.resources.android_offer_code_invalid
import one.zerosixteen.stackconnect.core.resources.android_offer_date_in_future
import one.zerosixteen.stackconnect.core.resources.android_offer_expiration_limit
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreOfferCodeRepository
import one.zerosixteen.stackconnect.feature.appstoreteam.common.checkFilled
import one.zerosixteen.stackconnect.feature.appstoreteam.common.explanation
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.time.Clock
import kotlin.time.toJavaInstant

// The three forms of offer codes. Each stays open with Apple's words when the service refuses it.

@Immutable
data class NewOfferState(
    val subscriptionId: String? = null,
    val duration: OfferDuration = OfferDuration.ONE_MONTH,
    val customers: Set<OfferCustomerEligibility> = setOf(OfferCustomerEligibility.NEW),
    val intro: OfferIntroEligibility = OfferIntroEligibility.STACK_WITH_INTRO_OFFERS,
    val customersError: UiText? = null,
    val error: UiText? = null,
    val isDone: Boolean = false,
)

/** A free offer for one of [subscriptions], the first unless another is chosen. */
class NewOfferViewModel(
    private val accountId: String,
    val subscriptions: List<SubscriptionModel>,
    private val dependencies: OfferCodeDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.OFFER_CODE_CREATE) {
    private val current = MutableStateFlow(NewOfferState(subscriptionId = subscriptions.firstOrNull()?.id))
    val state: StateFlow<NewOfferState> = current.asStateFlow()
    override val isFinished: Boolean get() = current.value.isDone
    val name = DraftField()

    fun change(change: (NewOfferState) -> NewOfferState) = current.update(change)

    fun toggle(customer: OfferCustomerEligibility, isOn: Boolean) = current.update {
        it.copy(customers = if (isOn) it.customers + customer else it.customers - customer, customersError = null)
    }

    fun create() {
        tap(AnalyticsButton.CREATE)
        val form = current.value
        val subscriptionId = form.subscriptionId ?: return
        val customersError = UiText.of(Res.string.android_offer_choose_one).takeIf { form.customers.isEmpty() }
        current.update { it.copy(customersError = customersError, error = null) }
        if (!name.checkFilled() || customersError != null) return
        val offer = NewFreeOffer(
            subscriptionId,
            name.text.trim(),
            customerChoices.filter { it in form.customers },
            form.intro,
            form.duration,
        )
        write(
            AnalyticsAction.CREATE_OFFER_CODE,
            mapOf(
                AnalyticsParameterKey.KIND to form.duration.raw
                    .lowercase()
                    .analytics,
            ),
            onFailure = { error -> current.update { it.copy(error = error.toOfferProblem().explanation) } },
            change = { dependencies.access.withAccount(accountId) { dependencies.offerCodes.createFreeOffer(it, offer) } },
        ) { current.update { it.copy(isDone = true) } }
    }
}

@Immutable
data class NewCustomCodeState(
    /** `null` for a code that never expires. */
    val expirationDate: LocalDate? = null,
    val dateError: UiText? = null,
    val error: UiText? = null,
    val isDone: Boolean = false,
)

/** One code chosen by hand that many people can redeem, up to its limit: anyone who has it can use it. */
class NewCustomCodeViewModel(
    private val accountId: String,
    private val offerId: String,
    private val dependencies: OfferCodeDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.OFFER_CODE_CUSTOM_CODE_CREATE) {
    private val current = MutableStateFlow(NewCustomCodeState())
    val state: StateFlow<NewCustomCodeState> = current.asStateFlow()
    override val isFinished: Boolean get() = current.value.isDone
    val code = DraftField()

    /** Typed, never moved into the range in silence: out of it, Create is off and the field says why. */
    val redemptionLimit = DraftField(DEFAULT_REDEMPTIONS.toString())

    /** The limit, `null` while it is empty or outside [REDEMPTIONS]. */
    val limitValue: Int? get() = redemptionLimit.text
        .trim()
        .toIntOrNull()
        ?.takeIf { it in REDEMPTIONS }

    val canCreate: Boolean get() = limitValue != null

    /** The days the picker offers, see [OfferExpiration]. */
    val expirationDays: ClosedRange<LocalDate> = OfferExpiration.days(today())

    /** Turning it on starts a month from today. */
    fun setExpires(isOn: Boolean) = current.update {
        it.copy(expirationDate = if (isOn) today().plusMonths(1) else null, dateError = null)
    }

    fun pick(date: LocalDate) = current.update { it.copy(expirationDate = date, dateError = null) }

    fun create() {
        tap(AnalyticsButton.CREATE)
        val form = current.value
        val limit = limitValue ?: return
        // Like iOS, and the same on every device: no dotted capital I in Turkish.
        val text = code.text.trim().uppercase()
        if (code.checkFilled() && !text.matches(CUSTOM_CODE)) code.error = UiText.of(Res.string.android_offer_code_invalid)
        val dateError = form.expirationDate?.let { OfferExpiration.check(it, today()) }
        current.update { it.copy(dateError = dateError, error = null) }
        if (code.error != null || dateError != null) return
        write(
            AnalyticsAction.CREATE_CUSTOM_OFFER_CODE,
            mapOf(AnalyticsParameterKey.ENABLED to (form.expirationDate != null).analytics),
            onFailure = { error -> current.update { it.copy(error = error.toOfferProblem().explanation) } },
            change = {
                dependencies.access.withAccount(accountId) {
                    dependencies.offerCodes.createCustomCode(it, offerId, text, limit, form.expirationDate)
                }
            },
        ) { current.update { it.copy(isDone = true) } }
    }

    private fun today(): LocalDate = dependencies.clock.today()

    companion object {
        /** What App Store Connect takes: it refused 10 ("The given number of codes 10 is invalid") and took 500. */
        val REDEMPTIONS = AppStoreOfferCodeRepository.REDEMPTIONS

        /** The smallest limit Apple takes, as on iOS. */
        val DEFAULT_REDEMPTIONS = REDEMPTIONS.first
        private val CUSTOM_CODE = Regex("[A-Za-z0-9]{1,64}")
    }
}

@Immutable
data class NewBatchState(
    val expirationDate: LocalDate,
    val environment: OfferCodeEnvironment = OfferCodeEnvironment.PRODUCTION,
    val dateError: UiText? = null,
    val error: UiText? = null,
    val isDone: Boolean = false,
) {
    /** "From 500 to 25,000 codes." */
    val limit: UiText
        get() = environment.batchSizes.let {
            UiText.of(Res.string.android_offer_batch_limit, it.first.formatted(), it.last.formatted())
        }
}

/** One-time codes, in the batch sizes Apple allows (decision D8). */
class NewBatchViewModel(
    private val accountId: String,
    private val offerId: String,
    private val dependencies: OfferCodeDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.OFFER_CODE_BATCH_CREATE) {
    private val current = MutableStateFlow(NewBatchState(dependencies.clock.today().plusMonths(1)))
    val state: StateFlow<NewBatchState> = current.asStateFlow()
    override val isFinished: Boolean get() = current.value.isDone

    /** Typed, never moved into the limits in silence: out of them, Generate is off and the field says why. */
    val count = DraftField(
        OfferCodeEnvironment.PRODUCTION.batchSizes.first
            .toString(),
    )

    /** The count, `null` while it is empty or outside the limits of the environment. */
    val countValue: Int? get() = count.text
        .trim()
        .toIntOrNull()
        ?.takeIf { it in current.value.environment.batchSizes }

    val canCreate: Boolean get() = countValue != null

    /** The days the picker offers, see [OfferExpiration]. */
    val expirationDays: ClosedRange<LocalDate> = OfferExpiration.days(dependencies.clock.today())

    /** The typed count stays as it is: the new limits may refuse it. */
    fun choose(environment: OfferCodeEnvironment) = current.update { it.copy(environment = environment) }

    fun pick(date: LocalDate) = current.update { it.copy(expirationDate = date, dateError = null) }

    fun create() {
        tap(AnalyticsButton.CREATE)
        val form = current.value
        val count = countValue ?: return
        val dateError = OfferExpiration.check(form.expirationDate, dependencies.clock.today())
        current.update { it.copy(dateError = dateError, error = null) }
        if (dateError != null) return
        write(
            AnalyticsAction.CREATE_OFFER_CODE_BATCH,
            mapOf(
                AnalyticsParameterKey.KIND to form.environment.raw
                    .lowercase()
                    .analytics,
            ),
            onFailure = { error -> current.update { it.copy(error = error.toOfferProblem().explanation) } },
            change = {
                dependencies.access.withAccount(accountId) {
                    dependencies.offerCodes.createBatch(it, offerId, count, form.expirationDate, form.environment)
                }
            },
        ) { current.update { it.copy(isDone = true) } }
    }
}

/** Apple takes an expiration from tomorrow to [MONTHS] months after the code is made, for custom codes and batches alike. */
internal object OfferExpiration {
    const val MONTHS = 6

    fun days(today: LocalDate): ClosedRange<LocalDate> = today.plusDays(1)..today.plusMonths(MONTHS.toLong())

    /** Why [date] is refused, `null` when Apple takes it. */
    fun check(date: LocalDate, today: LocalDate): UiText? = when {
        !date.isAfter(today) -> UiText.of(Res.string.android_offer_date_in_future)
        date !in days(today) -> UiText.of(Res.string.android_offer_expiration_limit, MONTHS)
        else -> null
    }
}

/** Apple's days are in UTC. */
internal fun Clock.today(): LocalDate = now().toJavaInstant().atZone(ZoneOffset.UTC).toLocalDate()

/** Material's date picker counts the midnight of a day in UTC. */
internal fun LocalDate.toPickerMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun pickerDay(millis: Long): LocalDate = java.time.Instant
    .ofEpochMilli(millis)
    .atZone(ZoneOffset.UTC)
    .toLocalDate()
