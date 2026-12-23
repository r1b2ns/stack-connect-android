package one.zerosixteen.stackconnect.feature.billing.tips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.billing.StoreError
import one.zerosixteen.stackconnect.core.billing.StoreOneTimeProduct
import one.zerosixteen.stackconnect.core.billing.StorePrice
import one.zerosixteen.stackconnect.core.billing.Tip
import one.zerosixteen.stackconnect.core.billing.TipOffer
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_billing_offline
import one.zerosixteen.stackconnect.core.resources.android_billing_plans_no_store
import one.zerosixteen.stackconnect.core.resources.android_billing_send_tip
import one.zerosixteen.stackconnect.core.resources.enjoying_stackconnect
import one.zerosixteen.stackconnect.core.resources.purchase_failed
import one.zerosixteen.stackconnect.core.resources.purchase_pending
import one.zerosixteen.stackconnect.core.resources.purchases_arent_allowed_on_this_device
import one.zerosixteen.stackconnect.core.resources.retry_9420
import one.zerosixteen.stackconnect.core.resources.stackconnect_is_and_will_stay_free_and
import one.zerosixteen.stackconnect.core.resources.support_sheet_tip_jar_done
import one.zerosixteen.stackconnect.core.resources.support_the_project
import one.zerosixteen.stackconnect.core.resources.thank_you
import one.zerosixteen.stackconnect.core.resources.the_purchase_couldnt_be_completed_please
import one.zerosixteen.stackconnect.core.resources.this_tip_isnt_available_right_now_please
import one.zerosixteen.stackconnect.core.resources.tips_arent_available_right_now_please
import one.zerosixteen.stackconnect.core.resources.tips_cant_be_loaded_right_now_check_your
import one.zerosixteen.stackconnect.core.resources.tips_not_available
import one.zerosixteen.stackconnect.core.resources.tips_unavailable
import one.zerosixteen.stackconnect.core.resources.your_support_means_a_lot_and_helps_keep
import one.zerosixteen.stackconnect.core.resources.your_tip_is_waiting_for_approval_it_will
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

internal class TipJarActions(
    val onBack: () -> Unit = {},
    val onBuy: (TipOffer) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onErrorSeen: () -> Unit = {},
    val onThanksSeen: () -> Unit = {},
)

/**
 * @param source what opened it, `null` for the settings
 * @param isCover over a sheet: it closes with a cross
 * @param onBack whether a tip was given
 */
@Composable
internal fun TipJarPage(source: String?, isCover: Boolean, onBack: (hasTipped: Boolean) -> Unit) {
    val viewModel = koinViewModel<TipJarViewModel>(key = "tips.$source") { parametersOf(TipSource(source)) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val details = source?.let { mapOf(AnalyticsParameterKey.SOURCE to it.analytics) }.orEmpty()
    TrackedScreen(AnalyticsScreen.TIP_JAR, details) {
        TipJarScreen(
            state,
            TipJarActions(
                onBack = { onBack(viewModel.state.value.hasTipped) },
                onBuy = viewModel::onBuy,
                onRetry = viewModel::onRetry,
                onErrorSeen = viewModel::onErrorSeen,
                onThanksSeen = viewModel::onThanksSeen,
            ),
            isCover = isCover,
        )
    }
}

/** Koin takes no `null` as a parameter. */
internal class TipSource(val value: String?)

@Composable
internal fun TipJarScreen(state: TipJarState, actions: TipJarActions, modifier: Modifier = Modifier, isCover: Boolean = false) {
    StackScaffold(
        topBar = {
            StackTopAppBar(stringResource(Res.string.support_the_project), onBack = actions.onBack, scrollBehavior = it, isClose = isCover)
        },
        modifier = modifier,
    ) { padding ->
        when (val shelf = state.shelf) {
            TipShelf.Loading -> StackLoading(Modifier.padding(padding))

            TipShelf.Empty -> StackEmptyState(
                stringResource(Res.string.tips_not_available),
                Modifier.padding(padding),
                stringResource(Res.string.tips_arent_available_right_now_please),
                StackIcons.FavoriteFilled,
            )

            is TipShelf.Failed -> StackEmptyState(
                stringResource(Res.string.tips_unavailable),
                Modifier.padding(padding),
                stringResource(
                    if (shelf.error == StoreError.NOT_ALLOWED) {
                        Res.string.android_billing_plans_no_store
                    } else {
                        Res.string.tips_cant_be_loaded_right_now_check_your
                    },
                ),
                StackIcons.FavoriteFilled,
                stringResource(Res.string.retry_9420),
                actions.onRetry,
            )

            is TipShelf.Tips -> Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .widthIn(max = Sizes.maxContentWidth)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = Spacing.l),
                    verticalArrangement = Arrangement.spacedBy(Spacing.l),
                ) { Shelf(shelf.tips, state, actions.onBuy) }
            }
        }
    }
    state.error?.let {
        StackErrorDialog(stringResource(Res.string.purchase_failed), stringResource(it.tipText), actions.onErrorSeen)
    }
    if (state.isThanking) Thanks(actions.onThanksSeen)
}

private val StoreError.tipText: StringResource
    get() = when (this) {
        StoreError.NOT_ON_SALE -> Res.string.this_tip_isnt_available_right_now_please
        StoreError.NOT_ALLOWED -> Res.string.purchases_arent_allowed_on_this_device
        StoreError.NETWORK -> Res.string.android_billing_offline
        StoreError.ALREADY_OWNED, StoreError.OTHER -> Res.string.the_purchase_couldnt_be_completed_please
    }

@Composable
private fun Shelf(tips: List<TipOffer>, state: TipJarState, onBuy: (TipOffer) -> Unit) {
    val margin = Modifier.padding(horizontal = screenMargin())
    StackIconTile(StackIcons.FavoriteFilled, TileColors.pink, margin, Sizes.iconHero)
    StackStepHeader(
        stringResource(Res.string.enjoying_stackconnect),
        margin,
        message = stringResource(Res.string.stackconnect_is_and_will_stay_free_and),
    )
    if (state.isPending) {
        StackMessageCard(
            stringResource(Res.string.your_tip_is_waiting_for_approval_it_will),
            margin.semantics { liveRegion = LiveRegionMode.Polite },
            title = stringResource(Res.string.purchase_pending),
            tone = StatusTone.INFO,
        )
    }
    Column {
        tips.forEachIndexed { index, offer ->
            StackListRow(
                offer.product.name,
                subtitle = offer.product.description.takeIf { it.isNotBlank() },
                leading = {
                    Text(offer.tip.emoji, Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.headlineMedium)
                },
                trailing = { PriceButton(offer, state.buying, onBuy) },
                position = RowPosition(index, tips.size),
            )
        }
    }
}

/** The price is the button, as the store sells it. */
@Composable
private fun PriceButton(offer: TipOffer, buying: Tip?, onBuy: (TipOffer) -> Unit) {
    val label = stringResource(Res.string.android_billing_send_tip, offer.product.name, offer.product.price.text)
    StackButton(
        offer.product.price.text,
        { onBuy(offer) },
        Modifier.semantics { contentDescription = label },
        emphasis = ButtonEmphasis.TONAL,
        enabled = buying == null,
        isBusy = buying == offer.tip,
    )
}

@Composable
private fun Thanks(onDone: () -> Unit) = StackBottomSheet(onDone, opensFully = true) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = screenMargin()).padding(top = Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        StackIconTile(StackIcons.FavoriteFilled, TileColors.pink, size = Sizes.iconHero)
        StackStepHeader(stringResource(Res.string.thank_you), message = stringResource(Res.string.your_support_means_a_lot_and_helps_keep))
    }
    StackFlowActions(stringResource(Res.string.support_sheet_tip_jar_done), onDone)
}

private val previewTips = listOf(Tip.COFFEE to "$0.99", Tip.SNACK to "$4.99", Tip.LUNCH to "$9.99").map { (tip, price) ->
    TipOffer(
        tip,
        StoreOneTimeProduct(
            tip.productId,
            tip.name.lowercase().replaceFirstChar(Char::uppercase),
            "Buy the developer something.",
            StorePrice(price, 0, "USD"),
            offerToken = null,
        ),
    )
}

@Composable
private fun PreviewTips(state: TipJarState) = PreviewTheme { TipJarScreen(state, TipJarActions()) }

@StackScreenPreview
@Composable
private fun TipsPreview() = PreviewTips(TipJarState(TipShelf.Tips(previewTips)))

@StackScreenPreview
@Composable
private fun PendingPreview() = PreviewTips(TipJarState(TipShelf.Tips(previewTips), isPending = true))

@StackScreenPreview
@Composable
private fun BuyingPreview() = PreviewTips(TipJarState(TipShelf.Tips(previewTips), buying = Tip.SNACK))

@StackScreenPreview
@Composable
private fun EmptyPreview() = PreviewTips(TipJarState(TipShelf.Empty))

@StackScreenPreview
@Composable
private fun FailedPreview() = PreviewTips(TipJarState(TipShelf.Failed(StoreError.NETWORK)))
