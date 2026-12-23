package one.zerosixteen.stackconnect.feature.accounts.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.r1b2ns.stackcore.AppleTrustedPhone
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCodeField
import one.zerosixteen.stackconnect.core.designsystem.component.StackExternalLink
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackNumberedStepRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSecretField
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTrustCard
import one.zerosixteen.stackconnect.core.designsystem.component.TrustFact
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.accounts_with_a_security_key_as_their
import one.zerosixteen.stackconnect.core.resources.action_needed
import one.zerosixteen.stackconnect.core.resources.android_source_code
import one.zerosixteen.stackconnect.core.resources.apple_id
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.didnt_get_a_code_on_your_devices_pick_a
import one.zerosixteen.stackconnect.core.resources.how_your_password_is_used
import one.zerosixteen.stackconnect.core.resources.its_then_kept_in_this_devices_keychain
import one.zerosixteen.stackconnect.core.resources.never_in_logs_analytics_or_crash_reports
import one.zerosixteen.stackconnect.core.resources.never_synced_through_icloud_or_sent_to_a
import one.zerosixteen.stackconnect.core.resources.never_to_the_developer_or_anyone_else
import one.zerosixteen.stackconnect.core.resources.only_on_this_screen_stackconnect_has_no
import one.zerosixteen.stackconnect.core.resources.open_appleid_apple_com
import one.zerosixteen.stackconnect.core.resources.open_source_and_auditable
import one.zerosixteen.stackconnect.core.resources.password
import one.zerosixteen.stackconnect.core.resources.phone_call
import one.zerosixteen.stackconnect.core.resources.privacy_policy
import one.zerosixteen.stackconnect.core.resources.save_password_is_off_this_saved_password
import one.zerosixteen.stackconnect.core.resources.save_password_on_this_device
import one.zerosixteen.stackconnect.core.resources.saved_only_if_you_choose_and_only_in
import one.zerosixteen.stackconnect.core.resources.saved_only_if_you_turn_on_save_password
import one.zerosixteen.stackconnect.core.resources.send_sms_instead
import one.zerosixteen.stackconnect.core.resources.sent_only_to_apple_over_an_encrypted
import one.zerosixteen.stackconnect.core.resources.sent_only_to_apple_to_sign_you_in
import one.zerosixteen.stackconnect.core.resources.sign_in_again_with_the_same_apple_id_its
import one.zerosixteen.stackconnect.core.resources.signed_in_with_the_password_saved_on
import one.zerosixteen.stackconnect.core.resources.stackconnect_sends_your_password_only_to
import one.zerosixteen.stackconnect.core.resources.text_message
import one.zerosixteen.stackconnect.core.resources.this_apple_id_needs_your_attention
import one.zerosixteen.stackconnect.core.resources.two_factor_codes_arent_saved_at_all
import one.zerosixteen.stackconnect.core.resources.use_a_different_password
import one.zerosixteen.stackconnect.core.resources.use_the_apple_id_you_sign_in_to_app
import one.zerosixteen.stackconnect.core.resources.using_the_password_saved_on_this_device
import one.zerosixteen.stackconnect.core.resources.verification_code_3ee7
import one.zerosixteen.stackconnect.core.resources.you_type_it_on_this_device
import one.zerosixteen.stackconnect.core.resources.youll_only_need_the_verification_code
import one.zerosixteen.stackconnect.feature.accounts.guide.PRIVACY_POLICY_URL
import one.zerosixteen.stackconnect.feature.accounts.guide.SOURCE_CODE_URL
import one.zerosixteen.stackconnect.feature.accounts.platform.rememberSystemActions
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ColumnScope.AppleIdForm(state: WizardState, connector: AppleIdConnector, viewModel: WizardViewModel) {
    val apple by connector.state.collectAsStateWithLifecycle()
    LaunchedEffect(connector) { snapshotFlow { connector.email.text.toString() }.drop(1).collect { viewModel.onAppleIdTyped() } }
    AppleIdFields(
        state,
        apple,
        connector.email,
        connector.password,
        AppleIdActions(viewModel::next, viewModel::setSavesPassword, viewModel::useAnotherPassword, viewModel::tap),
    )
}

internal class AppleIdActions(
    val onSignIn: () -> Unit = {},
    val onSavesPassword: (Boolean) -> Unit = {},
    val onUseAnotherPassword: () -> Unit = {},
    val onTap: (AnalyticsButton) -> Unit = {},
)

@Composable
internal fun ColumnScope.AppleIdFields(
    state: WizardState,
    apple: AppleIdState,
    email: TextFieldState,
    password: TextFieldState,
    actions: AppleIdActions,
) {
    if (apple.needsAttention) AttentionCard(actions)
    StackTextField(
        email,
        stringResource(Res.string.apple_id),
        Modifier.focusedWhenRefused(state, WizardField.APPLE_ID).semantics { contentType = ContentType.Username },
        supportingText = stringResource(
            if (state.isReconnect) Res.string.sign_in_again_with_the_same_apple_id_its else Res.string.use_the_apple_id_you_sign_in_to_app,
        ),
        errorText = state.errorOf(WizardField.APPLE_ID)?.asString(),
        enabled = !state.isWorking,
        readOnly = apple.isEmailFixed,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, KeyboardType.Email, ImeAction.Next),
    )
    if (apple.usesSavedPassword) {
        SavedPassword(apple, state, actions)
    } else {
        StackSecretField(
            password,
            stringResource(Res.string.password),
            Modifier.focusedWhenRefused(state, WizardField.APPLE_PASSWORD).semantics { contentType = ContentType.Password },
            errorText = state.errorOf(WizardField.APPLE_PASSWORD)?.asString(),
            enabled = !state.isWorking,
            imeAction = ImeAction.Go,
            onImeAction = actions.onSignIn,
        )
        StackToggleRow(
            stringResource(Res.string.save_password_on_this_device),
            apple.savesPassword,
            actions.onSavesPassword,
            subtitle = stringResource(Res.string.youll_only_need_the_verification_code),
            enabled = !state.isWorking,
        )
    }
    if (!state.offersGuide) StackSectionFooter(stringResource(Res.string.stackconnect_sends_your_password_only_to))
    StackSectionFooter(stringResource(Res.string.accounts_with_a_security_key_as_their))
    if (state.offersGuide) PasswordTrust(actions.onTap)
}

@Composable
private fun SavedPassword(apple: AppleIdState, state: WizardState, actions: AppleIdActions) = Column {
    StackListRow(
        stringResource(Res.string.using_the_password_saved_on_this_device),
        subtitle = stringResource(Res.string.save_password_is_off_this_saved_password).takeIf { !apple.savesPassword },
        leading = { StackIcon(StackIcons.Key, contentDescription = null) },
    )
    StackButton(
        stringResource(Res.string.use_a_different_password),
        actions.onUseAnotherPassword,
        emphasis = ButtonEmphasis.TEXT,
        enabled = !state.isWorking,
    )
}

@Composable
private fun AttentionCard(actions: AppleIdActions) {
    val system = rememberSystemActions()
    StackMessageCard(
        stringResource(Res.string.this_apple_id_needs_your_attention),
        title = stringResource(Res.string.action_needed),
        tone = StatusTone.WARNING,
        actions = {
            StackExternalLink(
                stringResource(Res.string.open_appleid_apple_com),
                onOpen = {
                    actions.onTap(AnalyticsButton.OPEN_APPLE_ID_WEBSITE)
                    system.openLink("https://appleid.apple.com")
                },
            )
        },
    )
}

@Composable
private fun PasswordTrust(onTap: (AnalyticsButton) -> Unit) {
    var showsMore by rememberSaveable { mutableStateOf(false) }
    StackTrustCard(
        listOf(
            TrustFact(StackIcons.LockFilled, stringResource(Res.string.saved_only_if_you_choose_and_only_in)),
            TrustFact(StackIcons.CloudFilled, stringResource(Res.string.never_synced_through_icloud_or_sent_to_a)),
            TrustFact(StackIcons.Key, stringResource(Res.string.sent_only_to_apple_to_sign_you_in)),
            TrustFact(StackIcons.Code, stringResource(Res.string.open_source_and_auditable)),
        ),
        footer = {
            StackButton(
                stringResource(Res.string.how_your_password_is_used),
                onClick = {
                    onTap(AnalyticsButton.HOW_PASSWORD_IS_USED)
                    showsMore = true
                },
                emphasis = ButtonEmphasis.TEXT,
            )
        },
    )
    if (showsMore) PasswordUsage { showsMore = false }
}

@Composable
internal fun PasswordUsage(onDismiss: () -> Unit) {
    val system = rememberSystemActions()
    StackBottomSheet(onDismiss, title = stringResource(Res.string.how_your_password_is_used)) {
        TrackedScreen(AnalyticsScreen.APPLE_PASSWORD_USAGE) {
            Column(Modifier.padding(horizontal = screenMargin()).padding(bottom = Spacing.l)) {
                val steps = listOf(
                    Res.string.you_type_it_on_this_device to Res.string.only_on_this_screen_stackconnect_has_no,
                    Res.string.sent_only_to_apple_over_an_encrypted to Res.string.never_to_the_developer_or_anyone_else,
                    Res.string.saved_only_if_you_turn_on_save_password to Res.string.its_then_kept_in_this_devices_keychain,
                    Res.string.never_in_logs_analytics_or_crash_reports to Res.string.two_factor_codes_arent_saved_at_all,
                )
                steps.forEachIndexed { index, (title, detail) ->
                    StackNumberedStepRow(index + 1, stringResource(title), detail = stringResource(detail))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    StackExternalLink(stringResource(Res.string.android_source_code), { system.openLink(SOURCE_CODE_URL) })
                    StackExternalLink(stringResource(Res.string.privacy_policy), { system.openLink(PRIVACY_POLICY_URL) })
                }
            }
        }
    }
}

@Composable
internal fun ColumnScope.CodeStep(state: WizardState, viewModel: WizardViewModel) {
    val connector = viewModel.connector as? AppleIdConnector ?: return
    val apple by connector.state.collectAsStateWithLifecycle()
    val request = apple.code ?: return
    // The last digit sends it.
    LaunchedEffect(connector, request.length) {
        snapshotFlow { connector.code.text.length }.filter { it == request.length }.collect { viewModel.next() }
    }
    CodeFields(state, apple, request, connector.code, viewModel::useAnotherPassword, viewModel::sendCodeTo)
}

@Suppress("LongParameterList")
@Composable
internal fun ColumnScope.CodeFields(
    state: WizardState,
    apple: AppleIdState,
    request: CodeRequest,
    code: TextFieldState,
    onUseAnotherPassword: () -> Unit,
    onSendTo: (AppleTrustedPhone) -> Unit,
) {
    val focus = remember { FocusRequester() }
    val canType = request.canEnter && !state.isWorking
    // Also after a code that was refused: while it was checked the field was off, and lost the focus.
    LaunchedEffect(canType) { if (canType) focus.requestFocus() }
    Text(request.notice.asString(), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    StackCodeField(
        code,
        request.length,
        stringResource(Res.string.verification_code_3ee7),
        Modifier.focusRequester(focus).semantics { contentType = ContentType.SmsOtpCode },
        errorText = state.errorOf(WizardField.CODE)?.asString(),
        enabled = canType,
    )
    if (request.phones.isNotEmpty()) {
        Column {
            StackSectionHeader(stringResource(Res.string.send_sms_instead))
            request.phones.forEachIndexed { index, phone ->
                StackRadioRow(
                    phone.maskedNumber,
                    phone.id == request.phoneId,
                    { onSendTo(phone) },
                    subtitle = stringResource(if (phone.mode == VOICE) Res.string.phone_call else Res.string.text_message),
                    enabled = !state.isWorking,
                    position = RowPosition(index, request.phones.size),
                )
            }
            StackSectionFooter(stringResource(Res.string.didnt_get_a_code_on_your_devices_pick_a))
        }
    }
    if (apple.usesSavedPassword) {
        Column {
            StackSectionFooter(stringResource(Res.string.signed_in_with_the_password_saved_on))
            StackButton(
                stringResource(Res.string.use_a_different_password),
                onUseAnotherPassword,
                emphasis = ButtonEmphasis.TEXT,
                enabled = !state.isWorking,
            )
        }
    }
}

/** How the core calls a phone that gets a call instead of a message. */
private const val VOICE = "voice"
