package one.zerosixteen.stackconnect.feature.billing.tips

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.billing.StoreAnswer
import one.zerosixteen.stackconnect.core.billing.StoreError
import one.zerosixteen.stackconnect.core.billing.StoreOutcome
import one.zerosixteen.stackconnect.core.billing.Tip
import one.zerosixteen.stackconnect.core.billing.TipJar
import one.zerosixteen.stackconnect.core.billing.TipOffer
import one.zerosixteen.stackconnect.feature.billing.common.category

@Immutable
internal sealed interface TipShelf {
    data object Loading : TipShelf

    /** The cheapest first; never empty. */
    data class Tips(val tips: List<TipOffer>) : TipShelf

    /** Nothing is on sale: not set up in the store, or switched off. */
    data object Empty : TipShelf

    data class Failed(val error: StoreError) : TipShelf
}

@Immutable
internal data class TipJarState(
    val shelf: TipShelf = TipShelf.Loading,
    val buying: Tip? = null,
    val isPending: Boolean = false,
    val error: StoreError? = null,
    val isThanking: Boolean = false,
    /** At least one tip was given here. */
    val hasTipped: Boolean = false,
)

/** @param source what opened it when that is not the settings, for analytics */
internal class TipJarViewModel(
    private val source: String?,
    private val jar: TipJar,
    private val analytics: AnalyticsTracker,
) : ViewModel() {
    private val current = MutableStateFlow(TipJarState())
    private var loading: Job? = null
    val state: StateFlow<TipJarState> = current.asStateFlow()

    init {
        // Also when the switch turns while the screen is open.
        viewModelScope.launch { jar.isOpen.collect { load() } }
        viewModelScope.launch { jar.isPending.collect { isPending -> current.update { it.copy(isPending = isPending) } } }
    }

    private fun load() {
        loading?.cancel()
        current.update { it.copy(shelf = TipShelf.Loading) }
        loading = viewModelScope.launch {
            val shelf = when (val answer = jar.tips()) {
                is StoreAnswer.Failed -> TipShelf.Failed(answer.error)
                is StoreAnswer.Found -> if (answer.value.isEmpty()) TipShelf.Empty else TipShelf.Tips(answer.value)
            }
            if (shelf is TipShelf.Failed) trackError(AnalyticsErrorPresentation.FULL_SCREEN, shelf.error)
            current.update { it.copy(shelf = shelf) }
        }
    }

    fun onRetry() {
        tap(AnalyticsButton.TRY_AGAIN)
        load()
    }

    fun onBuy(offer: TipOffer) {
        if (current.value.buying != null) return
        val details = mapOf(AnalyticsParameterKey.PRODUCT_ID to offer.tip.productId.analytics) + sourceDetails
        tap(AnalyticsButton.PURCHASE_TIP, details)
        current.update { it.copy(buying = offer.tip, error = null) }
        viewModelScope.launch {
            val outcome = jar.buy(offer)
            val error = (outcome as? StoreOutcome.Failed)?.error
            val category = error?.let { mapOf(AnalyticsParameterKey.ERROR_CATEGORY to it.category.value.analytics) }.orEmpty()
            analytics.track(
                AnalyticsEvent.action(AnalyticsAction.PURCHASE_TIP, outcome.result, AnalyticsScreen.TIP_JAR, details + category),
            )
            if (error != null) trackError(AnalyticsErrorPresentation.INLINE, error)
            val isPaid = outcome is StoreOutcome.Bought
            current.update { it.copy(buying = null, error = error, isThanking = isPaid, hasTipped = it.hasTipped || isPaid) }
        }
    }

    fun onErrorSeen() {
        tap(AnalyticsButton.OK)
        current.update { it.copy(error = null) }
    }

    fun onThanksSeen() = current.update { it.copy(isThanking = false) }

    private val StoreOutcome.result: AnalyticsResult
        get() = when (this) {
            is StoreOutcome.Bought -> AnalyticsResult.SUCCESS
            StoreOutcome.Pending -> AnalyticsResult.PENDING
            StoreOutcome.Canceled -> AnalyticsResult.CANCELLED
            is StoreOutcome.Failed -> AnalyticsResult.FAILURE
        }

    private val sourceDetails: Map<String, AnalyticsValue>
        get() = source?.let { mapOf(AnalyticsParameterKey.SOURCE to it.analytics) }.orEmpty()

    private fun tap(button: AnalyticsButton, details: Map<String, AnalyticsValue> = emptyMap()) =
        analytics.track(AnalyticsEvent.buttonTap(button, AnalyticsScreen.TIP_JAR, details))

    private fun trackError(presentation: AnalyticsErrorPresentation, error: StoreError) =
        analytics.track(AnalyticsEvent.errorShown(presentation, error.category, AnalyticsScreen.TIP_JAR, sourceDetails))
}
