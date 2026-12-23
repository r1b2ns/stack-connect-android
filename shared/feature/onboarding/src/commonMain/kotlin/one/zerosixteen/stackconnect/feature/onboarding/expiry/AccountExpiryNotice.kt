package one.zerosixteen.stackconnect.feature.onboarding.expiry

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.LaunchNotice
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NoticeLevel
import one.zerosixteen.stackconnect.core.navigation.NoticeTrigger
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.account_expired
import one.zerosixteen.stackconnect.core.resources.account_expiring_soon
import one.zerosixteen.stackconnect.core.resources.account_expiry_sheet_expired_step2_body
import one.zerosixteen.stackconnect.core.resources.account_expiry_sheet_expired_step2_title
import one.zerosixteen.stackconnect.core.resources.account_expiry_sheet_expiring_soon_step2_body
import one.zerosixteen.stackconnect.core.resources.account_expiry_sheet_expiring_soon_step2_title
import one.zerosixteen.stackconnect.core.resources.account_expiry_sheet_step1_eyebrow
import one.zerosixteen.stackconnect.core.resources.account_expiry_sheet_step2_eyebrow
import one.zerosixteen.stackconnect.core.resources.continue_text
import one.zerosixteen.stackconnect.core.resources.re_import_file
import one.zerosixteen.stackconnect.core.resources.the_account_has_expired_re_import_its
import one.zerosixteen.stackconnect.core.resources.the_account_will_expire_on_request_a_new
import one.zerosixteen.stackconnect.feature.onboarding.common.SheetStep
import one.zerosixteen.stackconnect.feature.onboarding.common.TwoStepSheet
import one.zerosixteen.stackconnect.feature.onboarding.common.asDateAndTime
import one.zerosixteen.stackconnect.feature.onboarding.flow.color
import one.zerosixteen.stackconnect.feature.onboarding.flow.title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Instant

internal class AccountExpiryNotice(private val expiry: AccountExpiry) : LaunchNotice {
    override val id = "accountExpiry"
    override val level = NoticeLevel.REQUIRED
    override val trigger = NoticeTrigger.ANY_TIME
    override val changes: Flow<Unit> = expiry.changes

    override suspend fun isDue(): Boolean = expiry.next() != null

    @Composable
    override fun Content(navigator: Navigator, onEnd: () -> Unit) {
        val viewModel = koinViewModel<AccountExpiryViewModel>()
        val state by viewModel.state.collectAsStateWithLifecycle()
        val end by rememberUpdatedState(onEnd)
        val currentNavigator by rememberUpdatedState(navigator)
        LaunchedEffect(state.outcome) {
            when (val outcome = state.outcome ?: return@LaunchedEffect) {
                is ExpiryOutcome.Reimport -> {
                    end()
                    currentNavigator.open(ConnectAccountRoute.reconnect(outcome.accountId, ConnectSource.OTHER))
                }

                ExpiryOutcome.Closed -> {
                    end()
                }
            }
        }
        val account = state.account ?: return
        AccountExpirySheet(account, viewModel::onContinue, viewModel::onReimport, viewModel::onNotNow)
    }
}

internal sealed interface ExpiryOutcome {
    data class Reimport(val accountId: String) : ExpiryOutcome

    data object Closed : ExpiryOutcome
}

@Immutable
internal data class AccountExpiryUiState(val account: ExpiringAccount? = null, val outcome: ExpiryOutcome? = null)

internal class AccountExpiryViewModel(private val expiry: AccountExpiry, private val analytics: AnalyticsTracker) : ViewModel() {
    private val current = MutableStateFlow(AccountExpiryUiState())
    val state: StateFlow<AccountExpiryUiState> = current.asStateFlow()

    init {
        viewModelScope.launch {
            val account = expiry.next()
            if (account == null) {
                current.value = AccountExpiryUiState(outcome = ExpiryOutcome.Closed)
            } else {
                current.value = AccountExpiryUiState(account)
                expiry.markShown(account)
            }
        }
    }

    fun onContinue() = tap(AnalyticsButton.CONTINUE, step = 1)

    fun onReimport() = end(AnalyticsButton.REIMPORT, "reimport_opened") { ExpiryOutcome.Reimport(it.id) }

    fun onNotNow() = end(AnalyticsButton.NOT_NOW, "not_now") { ExpiryOutcome.Closed }

    private fun end(button: AnalyticsButton, value: String, outcome: (ExpiringAccount) -> ExpiryOutcome) {
        val account = current.value.account ?: return
        tap(button, step = 2)
        val details = mapOf(
            AnalyticsParameterKey.KIND to account.kind.value.analytics,
            AnalyticsParameterKey.OUTCOME to value.analytics,
        )
        analytics.track(
            AnalyticsEvent.action(AnalyticsAction.ACCOUNT_EXPIRY_OUTCOME, null, AnalyticsScreen.ACCOUNT_EXPIRY_SHEET, details),
        )
        current.value = AccountExpiryUiState(outcome = outcome(account))
    }

    private fun tap(button: AnalyticsButton, step: Int) {
        val account = current.value.account ?: return
        analytics.track(AnalyticsEvent.buttonTap(button, AnalyticsScreen.ACCOUNT_EXPIRY_SHEET, account.kind.details(step)))
    }
}

private fun ExpiryKind.details(step: Int): Map<String, AnalyticsValue> =
    mapOf(AnalyticsParameterKey.KIND to value.analytics, AnalyticsParameterKey.STEP to step.analytics)

@Composable
internal fun AccountExpirySheet(
    account: ExpiringAccount,
    onContinue: () -> Unit,
    onReimport: () -> Unit,
    onNotNow: () -> Unit,
) {
    val hasExpired = account.kind == ExpiryKind.EXPIRED
    TwoStepSheet(
        icon = if (hasExpired) StackIcons.HourglassEmpty else StackIcons.ScheduleFilled,
        color = if (hasExpired) TileColors.red else TileColors.orange,
        first = SheetStep(
            eyebrow = stringResource(Res.string.account_expiry_sheet_step1_eyebrow),
            title = stringResource(if (hasExpired) Res.string.account_expired else Res.string.account_expiring_soon),
            message = if (hasExpired) {
                stringResource(Res.string.the_account_has_expired_re_import_its, account.name)
            } else {
                stringResource(Res.string.the_account_will_expire_on_request_a_new, account.name, account.date.asDateAndTime())
            },
            primary = stringResource(Res.string.continue_text),
        ),
        second = SheetStep(
            eyebrow = stringResource(Res.string.account_expiry_sheet_step2_eyebrow),
            title = stringResource(
                if (hasExpired) {
                    Res.string.account_expiry_sheet_expired_step2_title
                } else {
                    Res.string.account_expiry_sheet_expiring_soon_step2_title
                },
            ),
            message = stringResource(
                if (hasExpired) {
                    Res.string.account_expiry_sheet_expired_step2_body
                } else {
                    Res.string.account_expiry_sheet_expiring_soon_step2_body
                },
            ),
            primary = stringResource(Res.string.re_import_file),
        ),
        onContinue = onContinue,
        onPrimary = onReimport,
        onNotNow = onNotNow,
        onStep = { step -> key(step) { TrackedScreen(AnalyticsScreen.ACCOUNT_EXPIRY_SHEET, account.kind.details(step)) { } } },
    )
}

@StackPreview
@Composable
private fun AccountExpirySheetPreview() = PreviewTheme {
    val account = ExpiringAccount("a1", "Northwind Labs", ExpiryKind.EXPIRED, Instant.parse("2026-01-15T12:00:00Z"))
    AccountExpirySheet(account, onContinue = {}, onReimport = {}, onNotNow = {})
}
