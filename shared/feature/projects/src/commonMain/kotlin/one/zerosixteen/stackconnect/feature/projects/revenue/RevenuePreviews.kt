package one.zerosixteen.stackconnect.feature.projects.revenue

import androidx.compose.runtime.Composable
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.RevenueEvent
import one.zerosixteen.stackconnect.core.model.RevenueEventKind
import one.zerosixteen.stackconnect.core.model.RevenueEventProvider
import one.zerosixteen.stackconnect.core.sync.data.RevenueRange
import one.zerosixteen.stackconnect.core.sync.data.RevenueSummary
import java.time.ZoneId
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private val now = Instant.fromEpochSeconds(1_796_000_000)

private fun event(index: Int, kind: RevenueEventKind, currency: String = "EUR") = RevenueEvent(
    id = "$index",
    provider = RevenueEventProvider.APP_STORE,
    accountId = "a",
    appId = "1",
    kind = kind,
    productId = "trailhead.pro.monthly",
    price = 1_990,
    currency = currency,
    storefront = "NLD",
    transactionId = "200000000$index",
    isSandbox = index == 5,
    date = now - (index * 14).minutes,
)

private val previewEvents = RevenueSummary.kinds.mapIndexed { index, kind -> event(index, kind) } +
    event(7, RevenueEventKind.PURCHASE, "USD")

private fun summary(provider: RevenueEventProvider) =
    RevenueSummary.of(previewEvents, provider, RevenueRange.SEVEN_DAYS.start(now, ZoneId.of("UTC")), "EUR")

@Composable
private fun PreviewRevenue(state: RevenueUiState) =
    PreviewTheme { RevenueScreen(state, { now }, RevenueActions(), rememberStackSnackbarState()) }

private val previewState = RevenueUiState(
    isLoading = false,
    appName = "Trailhead",
    range = RevenueRange.SEVEN_DAYS,
    summary = summary(RevenueEventProvider.APP_STORE),
)

@StackScreenPreview
@Composable
private fun AppStoreRevenuePreview() = PreviewRevenue(previewState)

@StackScreenPreview
@Composable
private fun FilteredRevenuePreview() = PreviewRevenue(previewState.copy(filter = RevenueEventKind.REFUND))

@StackPreview
@Composable
private fun PlayRevenuePreview() = PreviewRevenue(
    previewState.copy(
        provider = RevenueEventProvider.GOOGLE_PLAY,
        appName = "com.northwindlabs.trailhead",
        summary = summary(RevenueEventProvider.GOOGLE_PLAY),
    ),
)

@StackPreview
@Composable
private fun RevenueAlertsOffPreview() = PreviewRevenue(previewState.copy(gate = RevenueGate.ALERTS_OFF))

@StackPreview
@Composable
private fun RevenueNeedsKeyPreview() = PreviewRevenue(previewState.copy(gate = RevenueGate.NEEDS_API_KEY))
