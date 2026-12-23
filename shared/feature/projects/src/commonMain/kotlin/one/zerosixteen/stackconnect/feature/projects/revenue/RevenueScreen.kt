package one.zerosixteen.stackconnect.feature.projects.revenue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.appstoreui.asDateTime
import one.zerosixteen.stackconnect.core.appstoreui.countryName
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.catalog.activity
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackBrandTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyableRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackCountTile
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.RevenueColors
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers
import one.zerosixteen.stackconnect.core.model.RevenueEvent
import one.zerosixteen.stackconnect.core.model.RevenueEventKind
import one.zerosixteen.stackconnect.core.model.RevenueEventProvider
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.activity
import one.zerosixteen.stackconnect.core.resources.add_api_key
import one.zerosixteen.stackconnect.core.resources.app_store
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.billing_problem
import one.zerosixteen.stackconnect.core.resources.billing_problems
import one.zerosixteen.stackconnect.core.resources.cancellation
import one.zerosixteen.stackconnect.core.resources.cancellations
import one.zerosixteen.stackconnect.core.resources.country
import one.zerosixteen.stackconnect.core.resources.date
import one.zerosixteen.stackconnect.core.resources.environment
import one.zerosixteen.stackconnect.core.resources.estimate_list_prices_of_the_sales_below
import one.zerosixteen.stackconnect.core.resources.from_the_revenue_alerts_this_iphone
import one.zerosixteen.stackconnect.core.resources.from_the_revenue_alerts_this_iphone_efa4
import one.zerosixteen.stackconnect.core.resources.google_play
import one.zerosixteen.stackconnect.core.resources.last_7_days
import one.zerosixteen.stackconnect.core.resources.needs_an_api_key
import one.zerosixteen.stackconnect.core.resources.new_subscription
import one.zerosixteen.stackconnect.core.resources.new_subscriptions
import one.zerosixteen.stackconnect.core.resources.new_subscriptions_renewals_and_purchases
import one.zerosixteen.stackconnect.core.resources.nothing_in_this_period
import one.zerosixteen.stackconnect.core.resources.order_id
import one.zerosixteen.stackconnect.core.resources.part_of_stackconnect_push_lists_sales
import one.zerosixteen.stackconnect.core.resources.payment_failed
import one.zerosixteen.stackconnect.core.resources.price
import one.zerosixteen.stackconnect.core.resources.product
import one.zerosixteen.stackconnect.core.resources.purchase
import one.zerosixteen.stackconnect.core.resources.purchases
import one.zerosixteen.stackconnect.core.resources.refund
import one.zerosixteen.stackconnect.core.resources.refunds
import one.zerosixteen.stackconnect.core.resources.renewal
import one.zerosixteen.stackconnect.core.resources.renewals
import one.zerosixteen.stackconnect.core.resources.revenue
import one.zerosixteen.stackconnect.core.resources.sales
import one.zerosixteen.stackconnect.core.resources.sales_in_other_currencies_are_not
import one.zerosixteen.stackconnect.core.resources.sandbox
import one.zerosixteen.stackconnect.core.resources.see_sales_as_they_happen
import one.zerosixteen.stackconnect.core.resources.show_all
import one.zerosixteen.stackconnect.core.resources.text_7_days
import one.zerosixteen.stackconnect.core.resources.this_account_signs_in_with_an_apple_id_3f70
import one.zerosixteen.stackconnect.core.resources.today
import one.zerosixteen.stackconnect.core.resources.today_so_far
import one.zerosixteen.stackconnect.core.resources.transaction_id
import one.zerosixteen.stackconnect.core.resources.turn_on_revenue_alerts
import one.zerosixteen.stackconnect.core.resources.turn_on_revenue_alerts_to_list_new
import one.zerosixteen.stackconnect.core.resources.wont_renew
import one.zerosixteen.stackconnect.core.resources.your_apple_id_keeps_working_for
import one.zerosixteen.stackconnect.core.sync.data.Money
import one.zerosixteen.stackconnect.core.sync.data.RevenueRange
import one.zerosixteen.stackconnect.core.sync.data.RevenueSummary
import one.zerosixteen.stackconnect.core.sync.data.RevenueTile
import one.zerosixteen.stackconnect.core.sync.data.amount
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

internal class RevenueActions(
    val onBack: () -> Unit = {},
    val onRange: (RevenueRange) -> Unit = {},
    val onTile: (RevenueEventKind) -> Unit = {},
    val onShowAll: () -> Unit = {},
    val onEvent: (RevenueEvent) -> Unit = {},
    val onCloseEvent: () -> Unit = {},
    val onTurnOnAlerts: () -> Unit = {},
    val onAddKey: () -> Unit = {},
)

@Composable
internal fun RevenueScreen(
    state: RevenueUiState,
    now: () -> Instant,
    actions: RevenueActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
) {
    StackScaffold(
        // Its column is narrower than a list.
        fillsWidth = true,
        topBar = { StackTopAppBar(stringResource(Res.string.revenue), onBack = actions.onBack, scrollBehavior = it) },
        modifier = modifier,
        snackbar = snackbar,
    ) { padding ->
        if (state.isLoading) {
            StackLoading(Modifier.padding(padding))
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = padding.withExtra(bottom = Spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "app") { Content { AppLine(state) } }
                when (state.gate) {
                    RevenueGate.ALERTS_OFF -> item(key = "gate") { AlertsOff(actions.onTurnOnAlerts) }
                    RevenueGate.NEEDS_API_KEY -> item(key = "gate") { NeedsKey(actions.onAddKey) }
                    null -> numbers(state, now, actions)
                }
            }
        }
    }
    state.event?.let { EventSheet(it, actions.onCloseEvent) }
}

private fun LazyListScope.numbers(state: RevenueUiState, now: () -> Instant, actions: RevenueActions) {
    item(key = "range") {
        Content {
            val titles = RevenueRange.entries.associateWith {
                stringResource(if (it == RevenueRange.TODAY) Res.string.today else Res.string.text_7_days)
            }
            StackSegmentedChoice(
                RevenueRange.entries,
                state.range,
                titles::getValue,
                actions.onRange,
                Modifier.padding(vertical = Spacing.l),
            )
        }
    }
    item(key = "headline") { Content { Headline(state) } }
    item(key = "tiles") { Content { Tiles(state, actions.onTile) } }
    item(key = "activity") {
        Content {
            StackSectionHeader(stringResource(state.filter?.plural ?: Res.string.activity)) {
                if (state.filter != null) {
                    StackButton(
                        stringResource(Res.string.show_all),
                        actions.onShowAll,
                        emphasis = ButtonEmphasis.TEXT,
                        size = ButtonSize.EXTRA_SMALL,
                    )
                }
            }
        }
    }
    val rows = state.summary.rows(state.filter)
    if (rows.isEmpty()) item(key = "nothing") { Content { StackPlaceholderRow(stringResource(Res.string.nothing_in_this_period)) } }
    items(rows.size, key = { rows[it].id }, contentType = { "event" }) { index ->
        Content { EventRow(rows[index], state.appName, now, RowPosition(index, rows.size)) { actions.onEvent(rows[index]) } }
    }
    item(key = "footer") { Content { StackSectionFooter(stringResource(state.provider.footer)) } }
}

/** Not wider than a text can be read. */
@Composable
private fun Content(content: @Composable () -> Unit) = CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
    Box(Modifier.widthIn(max = Sizes.maxContentWidth).padding(horizontal = screenMargin())) { content() }
}

@Composable
private fun AppLine(state: RevenueUiState) = FlowRow(
    Modifier.fillMaxWidth(),
    Arrangement.spacedBy(Spacing.s),
    Arrangement.spacedBy(Spacing.xs),
    Alignment.CenterVertically,
) {
    if (state.provider == RevenueEventProvider.GOOGLE_PLAY) {
        StackBrandTag(stringResource(Res.string.google_play), RevenueColors.googlePlay)
    } else {
        StackBrandTag(stringResource(Res.string.app_store), RevenueColors.appStore)
    }
    Text(state.appName, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun AlertsOff(onTurnOn: () -> Unit) = StackEmptyState(
    title = stringResource(Res.string.see_sales_as_they_happen),
    message = stringResource(Res.string.turn_on_revenue_alerts_to_list_new),
    icon = StackIcons.NotificationsFilled,
    actionText = stringResource(Res.string.turn_on_revenue_alerts),
    onAction = onTurnOn,
) { Note(Res.string.part_of_stackconnect_push_lists_sales) }

@Composable
private fun NeedsKey(onAddKey: () -> Unit) = StackEmptyState(
    title = stringResource(Res.string.needs_an_api_key),
    message = stringResource(Res.string.this_account_signs_in_with_an_apple_id_3f70),
    icon = StackIcons.Key,
    actionText = stringResource(Res.string.add_api_key),
    onAction = onAddKey,
) { Note(Res.string.your_apple_id_keeps_working_for) }

@Composable
private fun Note(text: StringResource) = Text(
    stringResource(text),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
)

@Composable
private fun Headline(state: RevenueUiState) = StackCard(Modifier.fillMaxWidth()) {
    val total = state.summary.total
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        stringResource(if (state.range == RevenueRange.TODAY) Res.string.today_so_far else Res.string.last_7_days),
        style = MaterialTheme.typography.titleSmall,
        color = muted,
    )
    Text(
        total?.formatted() ?: pluralStringResource(Res.plurals.sales, state.summary.salesCount, state.summary.salesCount),
        style = MaterialTheme.typography.displaySmall.tabularNumbers(),
    )
    val note = if (total == null) {
        stringResource(Res.string.new_subscriptions_renewals_and_purchases)
    } else {
        listOfNotNull(
            stringResource(Res.string.estimate_list_prices_of_the_sales_below),
            stringResource(Res.string.sales_in_other_currencies_are_not).takeIf { state.summary.leavesOutCurrencies },
        ).joinToString(" ")
    }
    Text(note, style = MaterialTheme.typography.bodySmall, color = muted)
}

/** Two in a row, one with large text. */
@Composable
private fun Tiles(state: RevenueUiState, onTile: (RevenueEventKind) -> Unit) = Column(
    Modifier.padding(top = Spacing.m),
    Arrangement.spacedBy(Spacing.s),
) {
    state.summary.tiles.chunked(if (isLargeText) 1 else 2).forEach { pair ->
        Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(Spacing.s)) {
            pair.forEach { tile ->
                StackCountTile(
                    stringResource(tile.kind.plural),
                    tile.count,
                    isSelected = tile.kind == state.filter,
                    { onTile(tile.kind) },
                    Modifier.weight(1f).fillMaxHeight(),
                    caption = tile.caption(),
                    tone = tile.kind.tone,
                )
            }
        }
    }
}

@Composable
private fun RevenueTile.caption(): String? = when (kind) {
    RevenueEventKind.CANCELLATION -> stringResource(Res.string.wont_renew)
    RevenueEventKind.BILLING_PROBLEM -> stringResource(Res.string.payment_failed)
    else -> amounts.joinToString(" + ") { it.formatted() }.ifEmpty { null }
}

private val RevenueEventKind.tone: StatusTone
    get() = when (this) {
        RevenueEventKind.NEW_SUBSCRIPTION -> StatusTone.SUCCESS
        RevenueEventKind.RENEWAL -> StatusTone.INFO
        RevenueEventKind.PURCHASE -> StatusTone.MERGED
        RevenueEventKind.REFUND -> StatusTone.ERROR
        RevenueEventKind.CANCELLATION, RevenueEventKind.BILLING_PROBLEM -> StatusTone.WARNING
        RevenueEventKind.UNKNOWN -> StatusTone.NEUTRAL
    }

/** Google's alerts carry no price and no country. */
private val RevenueEventProvider.footer: StringResource
    get() = when (this) {
        RevenueEventProvider.APP_STORE -> Res.string.from_the_revenue_alerts_this_iphone
        RevenueEventProvider.GOOGLE_PLAY, RevenueEventProvider.UNKNOWN -> Res.string.from_the_revenue_alerts_this_iphone_efa4
    }

private val RevenueEventKind.plural: StringResource
    get() = when (this) {
        RevenueEventKind.NEW_SUBSCRIPTION -> Res.string.new_subscriptions
        RevenueEventKind.RENEWAL -> Res.string.renewals
        RevenueEventKind.PURCHASE -> Res.string.purchases
        RevenueEventKind.REFUND -> Res.string.refunds
        RevenueEventKind.CANCELLATION -> Res.string.cancellations
        RevenueEventKind.BILLING_PROBLEM -> Res.string.billing_problems
        RevenueEventKind.UNKNOWN -> Res.string.activity
    }

internal val RevenueEventKind.title: StringResource
    get() = when (this) {
        RevenueEventKind.NEW_SUBSCRIPTION -> Res.string.new_subscription
        RevenueEventKind.RENEWAL -> Res.string.renewal
        RevenueEventKind.PURCHASE -> Res.string.purchase
        RevenueEventKind.REFUND -> Res.string.refund
        RevenueEventKind.CANCELLATION -> Res.string.cancellation
        RevenueEventKind.BILLING_PROBLEM -> Res.string.billing_problem
        RevenueEventKind.UNKNOWN -> Res.string.activity
    }

private val RevenueEventKind.mark: Pair<DrawableResource, Color>
    get() = when (this) {
        RevenueEventKind.NEW_SUBSCRIPTION -> StackIcons.Add to RevenueColors.newSubscription
        RevenueEventKind.RENEWAL -> StackIcons.Refresh to RevenueColors.renewal
        RevenueEventKind.PURCHASE -> StackIcons.MonetizationOnFilled to RevenueColors.purchase
        RevenueEventKind.REFUND -> StackIcons.Undo to RevenueColors.refund
        RevenueEventKind.CANCELLATION -> StackIcons.Close to RevenueColors.cancellation
        RevenueEventKind.BILLING_PROBLEM, RevenueEventKind.UNKNOWN -> StackIcons.Error to RevenueColors.billingProblem
    }

@Composable
private fun EventRow(event: RevenueEvent, appName: String, now: () -> Instant, position: RowPosition, onClick: () -> Unit) {
    val (icon, color) = event.kind.mark
    val time = revenueTime(event.date, now()).asString()
    val amount = event.amount
    StackRow(
        action = RowAction.Click(onClick = onClick),
        position = position,
        leading = { StackIconTile(icon, color) },
        trailing = {
            Column(horizontalAlignment = Alignment.End) {
                if (amount != null) {
                    val refund = MaterialTheme.colorScheme.error.takeIf { amount.thousandths < 0 }
                    Text(
                        amount.formatted(),
                        style = MaterialTheme.typography.titleSmall.tabularNumbers(),
                        color = refund ?: MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(time, style = MaterialTheme.typography.bodySmall)
            }
        },
        supporting = { Text(event.subtitle(appName)) },
    ) { Text(stringResource(event.kind.title)) }
}

@Composable
private fun RevenueEvent.subtitle(appName: String): String {
    val country = storefront?.let(::countryName).takeIf { provider == RevenueEventProvider.APP_STORE }
    val what = listOfNotNull(productId, country).ifEmpty { listOf(appName) }
    return (listOfNotNull(stringResource(Res.string.sandbox).takeIf { isSandbox }) + what).joinToString(" · ")
}

/** What is known of one sale. A tap copies a value: the ids go to a support page or a console. */
@Composable
private fun EventSheet(event: RevenueEvent, onClose: () -> Unit) {
    val copy = rememberCopy()
    StackBottomSheet(onClose, title = stringResource(event.kind.title)) {
        val values = eventValues(event)
        values.forEachIndexed { index, (label, value) ->
            StackCopyableRow(label, value, { copy(value) }, position = RowPosition(index, values.size))
        }
    }
}

@Composable
private fun eventValues(event: RevenueEvent): List<Pair<String, String>> {
    val isAppStore = event.provider == RevenueEventProvider.APP_STORE
    return listOf(
        Res.string.product to event.productId,
        Res.string.price to event.price?.takeIf { isAppStore }?.let { Money(it, event.currency ?: return@let null).formatted() },
        Res.string.country to event.storefront?.takeIf { isAppStore }?.let(::countryName),
        Res.string.date to event.date.asDateTime(),
        Res.string.environment to stringResource(Res.string.sandbox).takeIf { event.isSandbox },
        Res.string.transaction_id to event.transactionId,
        Res.string.order_id to event.orderId,
    ).mapNotNull { (label, value) -> value?.ifEmpty { null }?.let { stringResource(label) to it } }
}
