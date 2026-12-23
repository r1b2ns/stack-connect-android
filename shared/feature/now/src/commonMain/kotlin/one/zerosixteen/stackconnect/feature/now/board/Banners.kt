package one.zerosixteen.stackconnect.feature.now.board

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.platform.LocalUriHandler
import io.github.r1b2ns.stackcore.AppleCodeDelivery
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.appstoreui.rememberTextSharer
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackActivityCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.now.needsSignIn
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignIn
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignInState
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionReferences
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.accounts_need_you_to_sign_in_again
import one.zerosixteen.stackconnect.core.resources.action_needed_app_store_connect
import one.zerosixteen.stackconnect.core.resources.action_required_app_store_connect
import one.zerosixteen.stackconnect.core.resources.apple_needs_a_code_to_confirm_its_you
import one.zerosixteen.stackconnect.core.resources.apple_reported_pending_or_updated
import one.zerosixteen.stackconnect.core.resources.apple_sent_a_code_to_your_devices
import one.zerosixteen.stackconnect.core.resources.apple_sent_a_code_to_your_phone
import one.zerosixteen.stackconnect.core.resources.confirm_your_apple_account
import one.zerosixteen.stackconnect.core.resources.enter_code
import one.zerosixteen.stackconnect.core.resources.hi_the_app_store_connect_team_has_e8b2
import one.zerosixteen.stackconnect.core.resources.needs_you_to_sign_in_again
import one.zerosixteen.stackconnect.core.resources.reconnecting_apple_id
import one.zerosixteen.stackconnect.core.resources.reconnecting_apple_ids
import one.zerosixteen.stackconnect.core.resources.review_agreements
import one.zerosixteen.stackconnect.core.resources.share_with_account_holder
import one.zerosixteen.stackconnect.core.resources.sign_in_again
import one.zerosixteen.stackconnect.core.resources.sign_ins_expired_or_were_revoked_choose
import one.zerosixteen.stackconnect.core.resources.the_sign_in_expired_or_was_revoked_sign
import one.zerosixteen.stackconnect.core.sync.data.AccountAttention
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What is above the widgets: what the app is doing by itself, and what needs the user before anything else works. */
@Immutable
internal data class Banners(
    /** The Apple IDs the app is signing in again with their saved passwords. */
    val reconnecting: List<String> = emptyList(),
    /** Apple waits for a code of this sign-in. */
    val code: WaitingCode? = null,
    val signIns: List<AccountModel> = emptyList(),
    val agreements: List<AccountModel> = emptyList(),
) {
    @Immutable
    data class WaitingCode(val accountId: String, val appleId: String, val source: Source) {
        enum class Source { DEVICES, PHONE, UNKNOWN }
    }
}

/** Where the banners come from. One for the app: a banner the user closed stays closed until the app starts again. */
internal class BannerSource(
    private val accounts: AccountRepository,
    private val attention: AccountAttention,
    private val automatic: AppleAutoSignIn,
    private val references: AppleSessionReferences,
    private val flags: FeatureFlags,
) {
    private val closedSignIns = MutableStateFlow<Set<String>>(emptySet())
    private val closedAgreements = MutableStateFlow<Set<String>>(emptySet())

    val banners: Flow<Banners> = combine(
        accounts.accounts,
        attention.issues,
        combine(automatic.states, flags.changes) { states, _ ->
            states.takeIf { flags.isEnabled(FeatureFlag.APPLE_ID_SIGN_IN) }.orEmpty()
        },
        closedSignIns,
        closedAgreements,
    ) { accounts, issues, appleIds, signInsClosed, agreementsClosed ->
        val code = code(accounts, appleIds)
        // Who signed in and is signed out again is told again.
        closedSignIns.update { closed ->
            closed.filterTo(mutableSetOf()) { id -> accounts.any { it.id == id && it.needsSignIn(issues[id]) } }
        }
        val signedOut = accounts.filter { it.needsSignIn(issues[it.id]) && it.id != code?.accountId }
        Banners(
            reconnecting = appleIds.filterValues { it is AppleAutoSignInState.Reconnecting }.keys.sorted(),
            code = code,
            // Closed until another one expires.
            signIns = if (signInsClosed.containsAll(signedOut.map { it.id })) emptyList() else signedOut,
            agreements = accounts.filter { issues[it.id] == AccountIssue.PENDING_AGREEMENTS && it.id !in agreementsClosed },
        )
    }.distinctUntilChanged()

    /** The app signed in again by itself, and the user may name it. */
    val reconnected: Flow<String> = automatic.renewed.filter { flags.isEnabled(FeatureFlag.APPLE_ID_SIGN_IN) }

    private suspend fun code(accounts: List<AccountModel>, states: Map<String, AppleAutoSignInState>): Banners.WaitingCode? {
        val (appleId, state) = states.entries.firstOrNull { it.value is AppleAutoSignInState.AwaitingCode } ?: return null
        val account = references.accountsUsing(appleId, accounts.map { it.id }).firstOrNull() ?: return null
        val source = when ((state as AppleAutoSignInState.AwaitingCode).challenge.delivery) {
            is AppleCodeDelivery.TrustedDevices -> Banners.WaitingCode.Source.DEVICES
            is AppleCodeDelivery.Phone -> Banners.WaitingCode.Source.PHONE
            is AppleCodeDelivery.NotSent -> Banners.WaitingCode.Source.UNKNOWN
        }
        return Banners.WaitingCode(account, appleId, source)
    }

    fun closeSignIns(accountIds: List<String>) = closedSignIns.update { it + accountIds }

    fun closeAgreements(accountId: String) = closedAgreements.update { it + accountId }
}

internal class BannerActions(
    val onSignIn: (AccountModel) -> Unit = {},
    val onChooseSignIn: () -> Unit = {},
    val onCloseSignIns: () -> Unit = {},
    val onEnterCode: (Banners.WaitingCode) -> Unit = {},
    val onReviewAgreements: () -> Unit = {},
    val onShareAgreements: () -> Unit = {},
    val onCloseAgreements: (AccountModel) -> Unit = {},
)

/** The banners in their order, for a column of the caller. */
@Composable
internal fun BannerItems(banners: Banners, actions: BannerActions) {
    when (banners.reconnecting.size) {
        0 -> Unit
        1 -> StackActivityCard(stringResource(Res.string.reconnecting_apple_id, banners.reconnecting.single()))
        else -> StackActivityCard(stringResource(Res.string.reconnecting_apple_ids, banners.reconnecting.size))
    }
    if (banners.signIns.isNotEmpty()) SignInBanner(banners.signIns, actions)
    banners.code?.let { CodeBanner(it, actions) }
    banners.agreements.forEach { AgreementsBanner(it, actions) }
}

@Composable
private fun SignInBanner(accounts: List<AccountModel>, actions: BannerActions) {
    val only = accounts.singleOrNull()
    val count = accounts.size
    StackMessageCard(
        message = if (only == null) {
            pluralStringResource(Res.plurals.sign_ins_expired_or_were_revoked_choose, count, count)
        } else {
            stringResource(Res.string.the_sign_in_expired_or_was_revoked_sign)
        },
        title = if (only == null) {
            pluralStringResource(Res.plurals.accounts_need_you_to_sign_in_again, count, count)
        } else {
            stringResource(Res.string.needs_you_to_sign_in_again, only.name)
        },
        tone = StatusTone.WARNING,
        icon = StackIcons.PersonAlert,
        onDismiss = actions.onCloseSignIns,
        actions = {
            StackButton(
                stringResource(Res.string.sign_in_again),
                { if (only == null) actions.onChooseSignIn() else actions.onSignIn(only) },
                emphasis = ButtonEmphasis.FILLED,
            )
        },
    )
}

@Composable
private fun CodeBanner(code: Banners.WaitingCode, actions: BannerActions) = StackMessageCard(
    message = stringResource(
        when (code.source) {
            Banners.WaitingCode.Source.DEVICES -> Res.string.apple_sent_a_code_to_your_devices
            Banners.WaitingCode.Source.PHONE -> Res.string.apple_sent_a_code_to_your_phone
            Banners.WaitingCode.Source.UNKNOWN -> Res.string.apple_needs_a_code_to_confirm_its_you
        },
    ),
    title = stringResource(Res.string.confirm_your_apple_account),
    tone = StatusTone.WARNING,
    icon = StackIcons.ShieldLock,
    actions = { StackButton(stringResource(Res.string.enter_code), { actions.onEnterCode(code) }) },
)

@Composable
private fun AgreementsBanner(account: AccountModel, actions: BannerActions) {
    val browser = LocalUriHandler.current
    val share = rememberTextSharer()
    val subject = stringResource(Res.string.action_needed_app_store_connect)
    val text = stringResource(Res.string.hi_the_app_store_connect_team_has_e8b2, account.name, AGREEMENTS_PAGE)
    StackMessageCard(
        message = stringResource(Res.string.apple_reported_pending_or_updated, account.name),
        title = stringResource(Res.string.action_required_app_store_connect),
        tone = StatusTone.WARNING,
        onDismiss = { actions.onCloseAgreements(account) },
        actions = {
            StackButton(
                stringResource(Res.string.review_agreements),
                {
                    actions.onReviewAgreements()
                    browser.openUri(AGREEMENTS_PAGE)
                },
                icon = StackIcons.OpenInNew,
            )
            StackButton(
                stringResource(Res.string.share_with_account_holder),
                {
                    actions.onShareAgreements()
                    share(text, subject)
                },
                emphasis = ButtonEmphasis.TEXT,
            )
        },
    )
}

private const val AGREEMENTS_PAGE = "https://appstoreconnect.apple.com/agreements"

/** Several accounts at once: which one first. */
@Composable
internal fun SignInChooser(accounts: List<AccountModel>, onPick: (AccountModel) -> Unit, onDismiss: () -> Unit) =
    StackBottomSheet(onDismiss, title = stringResource(Res.string.sign_in_again)) {
        accounts.forEachIndexed { index, account ->
            StackListRow(
                account.name,
                subtitle = account.providerType.style.name,
                leading = { StackProviderTile(account.providerType) },
                onClick = { onPick(account) },
                position = RowPosition(index, accounts.size),
            )
        }
    }
