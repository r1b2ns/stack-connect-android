package one.zerosixteen.stackconnect.feature.appstoreteam.offercodes

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.StoreAccess
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.appstore.OfferCodeModel
import one.zerosixteen.stackconnect.core.providers.appstore.SubscriptionModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_offer_created
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreOfferCodeRepository
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ListViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import kotlin.time.Clock

class OfferCodeDependencies(
    val access: StoreAccess,
    val offerCodes: AppStoreOfferCodeRepository,
    val exporter: OfferCodeExporter,
    val clock: Clock,
)

/** One subscription and its offers, under the name of its group. */
@Immutable
data class SubscriptionOffers(val groupName: String?, val subscription: SubscriptionModel, val offers: List<OfferCodeModel>)

@Immutable
data class OfferCodesState(
    val load: LoadState = LoadState(),
    val appName: String? = null,
    val subscriptions: List<SubscriptionOffers> = emptyList(),
    val canEdit: Boolean = false,
    val creates: Boolean = false,
) {
    /** The form needs a subscription to choose. */
    val canCreate: Boolean get() = canEdit && subscriptions.isNotEmpty()
}

/** The offers of every subscription of an app. */
class OfferCodesViewModel(
    private val accountId: String,
    private val appId: String,
    private val dependencies: OfferCodeDependencies,
    tracker: AnalyticsTracker,
) : ListViewModel(tracker, AnalyticsScreen.OFFER_CODES) {
    private val content = MutableStateFlow<List<SubscriptionOffers>?>(null)
    private val creates = MutableStateFlow(false)

    val state: StateFlow<OfferCodesState> = combine(
        loading,
        content,
        creates,
        dependencies.access.account(accountId),
        dependencies.access.app(accountId, appId),
    ) { load, content, creates, account, app ->
        OfferCodesState(
            load = load.copy(hasContent = content != null),
            appName = app?.name,
            subscriptions = content.orEmpty(),
            canEdit = account?.canEdit(AccountRuleResource.APPS) == true,
            creates = creates,
        )
    }.stateIn(viewModelScope, whileShown, OfferCodesState())

    init {
        load()
        // A change made on the detail shows here too.
        viewModelScope.launch {
            dependencies.offerCodes.changes
                .drop(1)
                .collect { load() }
        }
    }

    override suspend fun read(): Outcome<*> = outcomeOf {
        val groups = dependencies.offerCodes.groups(accountId, appId).getOrThrow()
        val subscriptions = coroutineScope {
            groups
                .flatMap { group -> group.subscriptions.map { group.name to it } }
                .map { (groupName, subscription) ->
                    async {
                        val offers = dependencies.offerCodes.offers(accountId, subscription.id).getOrThrow()
                        SubscriptionOffers(groupName, subscription, offers)
                    }
                }.awaitAll()
        }
        content.value = subscriptions
    }

    override suspend fun hasRows(): Boolean = content.value != null

    override fun errorText(error: AppError): UiText = offerErrorText(error)

    fun openNewOffer() {
        tap(AnalyticsButton.NEW_OFFER)
        creates.value = true
    }

    fun closeNewOffer(isCreated: Boolean) {
        creates.value = false
        if (isCreated) tell(Res.string.android_offer_created)
    }

    fun open() = tap(AnalyticsButton.OFFER_CODE_ITEM)

    /** For the form: what can get an offer. */
    internal fun subscriptions(): List<SubscriptionModel> = content.value.orEmpty().map { it.subscription }
}
