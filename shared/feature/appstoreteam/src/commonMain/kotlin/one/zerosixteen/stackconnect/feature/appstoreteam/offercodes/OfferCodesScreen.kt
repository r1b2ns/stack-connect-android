package one.zerosixteen.stackconnect.feature.appstoreteam.offercodes

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.providers.appstore.OfferCodeModel
import one.zerosixteen.stackconnect.core.providers.appstore.OfferCustomerEligibility
import one.zerosixteen.stackconnect.core.providers.appstore.OfferDuration
import one.zerosixteen.stackconnect.core.providers.appstore.OfferIntroEligibility
import one.zerosixteen.stackconnect.core.providers.appstore.OfferMode
import one.zerosixteen.stackconnect.core.providers.appstore.SubscriptionModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_offer_codes
import one.zerosixteen.stackconnect.core.resources.android_offer_new
import one.zerosixteen.stackconnect.core.resources.android_offer_none_for_subscription
import one.zerosixteen.stackconnect.core.resources.android_offer_none_message
import one.zerosixteen.stackconnect.core.resources.android_offer_none_title
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.inactive
import one.zerosixteen.stackconnect.feature.appstoreteam.OfferCodeRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.common.FabSpace
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadedList
import one.zerosixteen.stackconnect.feature.appstoreteam.common.refreshMenu
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun OfferCodes(accountId: String, appId: String, navigator: Navigator) {
    val viewModel = koinViewModel<OfferCodesViewModel> { parametersOf(accountId, appId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        OfferCodesScreen(
            state,
            OfferCodesActions(
                onBack = navigator::back,
                onRefresh = viewModel::refresh,
                onCreate = viewModel::openNewOffer,
                onOpen = { subscription, offer ->
                    viewModel.open()
                    navigator.open(OfferCodeRoute(accountId, appId, subscription.id, offer.id))
                },
            ),
            snackbar,
        )
        if (state.creates) ScreenScope { NewOffer(accountId, viewModel.subscriptions(), viewModel::closeNewOffer) }
    }
}

internal class OfferCodesActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onCreate: () -> Unit = {},
    val onOpen: (SubscriptionModel, OfferCodeModel) -> Unit = { _, _ -> },
)

@Composable
internal fun OfferCodesScreen(
    state: OfferCodesState,
    actions: OfferCodesActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.android_offer_codes),
            subtitle = state.appName,
            onBack = actions.onBack,
            menu = refreshMenu(actions.onRefresh),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    floatingActionButton = {
        if (state.canCreate) StackFab(stringResource(Res.string.android_offer_new), StackIcons.Add, actions.onCreate)
    },
) { padding ->
    LoadedList(
        state.load,
        padding,
        actions.onRefresh,
        empty = if (state.subscriptions.isEmpty()) {
            { inner ->
                StackEmptyState(
                    stringResource(Res.string.android_offer_none_title),
                    inner,
                    message = stringResource(Res.string.android_offer_none_message),
                    icon = StackIcons.RedeemFilled,
                )
            }
        } else {
            null
        },
        bottomSpace = FabSpace,
    ) {
        state.subscriptions.forEach { section ->
            val subscription = section.subscription
            item(key = "header-${subscription.id}") {
                StackSectionHeader(listOfNotNull(section.groupName, subscription.name ?: subscription.productId).joinToString(" · "))
            }
            if (section.offers.isEmpty()) {
                item(
                    key = "none-${subscription.id}",
                ) { StackPlaceholderRow(stringResource(Res.string.android_offer_none_for_subscription)) }
            }
            stackGroup(section.offers, key = { "${subscription.id}/${it.id}" }) { offer, position ->
                StackRow(
                    action = RowAction.Click { actions.onOpen(subscription, offer) },
                    position = position,
                    leading = { StackIcon(StackIcons.RedeemFilled, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    supporting = { OfferFacts(offer) },
                    badge = if (offer.isInactive) {
                        { StackStatusLabel(stringResource(Res.string.inactive), StatusTone.NEUTRAL) }
                    } else {
                        null
                    },
                ) { Text(offer.name ?: MISSING) }
            }
        }
    }
}

/** The free period and who can redeem, then the codes Apple counted. */
@Composable
internal fun OfferFacts(offer: OfferCodeModel) = Column {
    val benefit = listOfNotNull(offer.benefit?.asString()) + offer.customers.map { it.asString() }
    Text(benefit.joinToString(" · ").ifEmpty { MISSING })
    offer.codeCount?.let { Text(it.asString()) }
}

internal val previewOffers = listOf(
    OfferCodeModel(
        "o1",
        "Friends and family",
        listOf(OfferCustomerEligibility.NEW, OfferCustomerEligibility.EXPIRED),
        OfferIntroEligibility.STACK_WITH_INTRO_OFFERS,
        OfferMode.FREE_TRIAL,
        OfferDuration.THREE_MONTHS,
        1,
        isActive = true,
        totalCodes = 525,
        productionCodes = 525,
        sandboxCodes = 0,
    ),
    OfferCodeModel(
        "o2",
        "Launch week",
        listOf(OfferCustomerEligibility.NEW),
        OfferIntroEligibility.REPLACE_INTRO_OFFERS,
        OfferMode.FREE_TRIAL,
        OfferDuration.ONE_MONTH,
        1,
        isActive = false,
        totalCodes = 0,
        productionCodes = 0,
        sandboxCodes = 0,
    ),
)

private val previewSubscriptions = listOf(
    SubscriptionOffers(
        "Trailhead Plus",
        SubscriptionModel("s1", "Trailhead Plus monthly", "plus.monthly", "ONE_MONTH", null),
        previewOffers,
    ),
    SubscriptionOffers("Trailhead Plus", SubscriptionModel("s2", "Trailhead Plus yearly", "plus.yearly", "ONE_YEAR", null), emptyList()),
)

@StackScreenPreview
@Composable
private fun OfferCodesPreview() = PreviewTheme {
    OfferCodesScreen(
        OfferCodesState(LoadState(hasContent = true), "Trailhead", previewSubscriptions, canEdit = true),
        OfferCodesActions(),
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun NoSubscriptionsPreview() = PreviewTheme {
    OfferCodesScreen(OfferCodesState(LoadState(hasContent = true), "Ledger"), OfferCodesActions(), rememberStackSnackbarState())
}
