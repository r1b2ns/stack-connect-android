package one.zerosixteen.stackconnect.feature.googleplay.users

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChipFlow
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsText
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.GooglePlayGrantModel
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.core.providers.errors.PlayOperation
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermissionCatalog
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermissionLevel
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayPermissionPreset
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayUserInvite
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.access_expiry
import one.zerosixteen.stackconnect.core.resources.add_app
import one.zerosixteen.stackconnect.core.resources.app_access
import one.zerosixteen.stackconnect.core.resources.app_permissions_apply_to_one_app_only_a
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.email
import one.zerosixteen.stackconnect.core.resources.enter_a_valid_e_mail_address
import one.zerosixteen.stackconnect.core.resources.google_emails_the_invitation_the_user
import one.zerosixteen.stackconnect.core.resources.invitation_sent_to
import one.zerosixteen.stackconnect.core.resources.invite_user
import one.zerosixteen.stackconnect.core.resources.must_be_a_google_account_google_play
import one.zerosixteen.stackconnect.core.resources.presets_only_pre_fill_the_toggles_below
import one.zerosixteen.stackconnect.core.resources.role_preset
import one.zerosixteen.stackconnect.core.resources.send
import one.zerosixteen.stackconnect.core.resources.this_person_already_has_access_to_this
import one.zerosixteen.stackconnect.core.resources.turn_on_an_account_permission_or_add_an
import one.zerosixteen.stackconnect.feature.googleplay.common.InlineFailure
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayFailure
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayViewModel
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Instant

@Immutable
internal data class InviteState(
    val expiration: Instant? = null,
    val permissions: List<String> = emptyList(),
    /** The switches are being set by hand, also when they match a preset. */
    val isCustom: Boolean = false,
    val grants: List<GooglePlayGrantModel> = emptyList(),
    val apps: List<GrantApp> = emptyList(),
    /** Not for an account that was shared for some apps only. */
    val canSetAccount: Boolean = true,
    val emailError: UiText? = null,
    val isAccessMissing: Boolean = false,
    val failure: PlayFailure? = null,
    /** Sent: what to say. */
    val done: UiText? = null,
) {
    val preset: PlayPermissionPreset get() = if (isCustom) PlayPermissionPreset.CUSTOM else PlayPermissionPreset.matching(permissions)
    val freeApps: List<GrantApp> get() = apps.filter { app -> grants.none { it.packageName == app.packageName } }
}

/** `something@domain.tld`, without spaces. */
internal fun isEmail(text: String): Boolean = Regex("""[^\s@]+@[^\s@]+\.[^\s@.]+""").matches(text)

internal class InviteViewModel(accountId: String, private val dependencies: UsersDependencies, tracker: AnalyticsTracker) :
    PlayViewModel(accountId, dependencies.access, tracker, AnalyticsScreen.GOOGLE_PLAY_INVITE_USER) {
    private val current = MutableStateFlow(InviteState())
    val state: StateFlow<InviteState> = current.asStateFlow()
    val email = TextFieldState()
    val now: Instant get() = dependencies.clock.now()

    val hasChanges: Boolean
        get() = current.value.run { email.text.isNotEmpty() || expiration != null || permissions.isNotEmpty() || grants.isNotEmpty() }

    init {
        viewModelScope.launch {
            val account = access.accounts.find(accountId) ?: return@launch
            val rights = access.caller.usersAccess(account)
            val apps = dependencies.apps
                .observeApps(accountId)
                .first()
                .filter { rights.allowsApp(it.packageName) }
            current.update { state ->
                state.copy(apps = apps.map { it.toGrantApp() }, canSetAccount = rights.canInviteWithAccountPermissions)
            }
        }
    }

    fun setExpiration(day: Instant?) {
        tap(AnalyticsButton.ACCESS_EXPIRY)
        current.update { it.copy(expiration = day) }
    }

    fun setPermissions(values: List<String>) = current.update { it.copy(permissions = values, isCustom = false, isAccessMissing = false) }

    fun choose(preset: PlayPermissionPreset) {
        tap(AnalyticsButton.PRESET)
        current.update {
            it.copy(
                permissions = preset.accountPermissions ?: it.permissions,
                isCustom = preset == PlayPermissionPreset.CUSTOM,
                isAccessMissing = false,
            )
        }
    }

    fun setGrant(grant: GooglePlayGrantModel) = current.update { state ->
        state.copy(grants = state.grants.filterNot { it.packageName == grant.packageName } + grant, isAccessMissing = false)
    }

    fun removeGrant(grant: GooglePlayGrantModel) = current.update { it.copy(grants = it.grants - grant) }

    fun send() {
        tap(AnalyticsButton.SEND)
        val address = email.text.trim().toString()
        val state = current.value
        val isAccessMissing = state.permissions.isEmpty() && state.grants.isEmpty()
        val isValid = isEmail(address)
        current.update {
            it.copy(
                emailError = UiText.of(Res.string.enter_a_valid_e_mail_address).takeIf { !isValid },
                isAccessMissing = isAccessMissing,
                failure = null,
            )
        }
        if (!isValid || isAccessMissing) return
        val permissions = PlayPermissionCatalog.normalized(state.permissions, PlayPermissionLevel.ACCOUNT)
        write(
            AnalyticsAction.INVITE_USER,
            onFailure = { error ->
                viewModelScope.launch {
                    val failure = if (error is AppError.Validation && error.field == ALREADY_LISTED) {
                        PlayFailure(UiText.of(Res.string.this_person_already_has_access_to_this))
                    } else {
                        explain(error, PlayOperation.INVITE_USER)
                    }
                    current.update { it.copy(failure = failure) }
                }
            },
            change = {
                if (isKnown(address)) {
                    Outcome.Failure(AppError.Validation(ALREADY_LISTED))
                } else {
                    val invite = PlayUserInvite(address, permissions, state.grants, state.expiration)
                    withAccount { dependencies.writer.invite(it, invite) }
                }
            },
        ) { current.update { it.copy(done = UiText.of(Res.string.invitation_sent_to, address)) } }
    }

    private suspend fun isKnown(address: String) = dependencies.users
        .observe(accountId)
        .first()
        ?.users
        .orEmpty()
        .any { it.matches(address) }

    private companion object {
        const val ALREADY_LISTED = "email"
    }
}

@Composable
internal fun Invite(accountId: String, onDone: (UiText) -> Unit, onClose: () -> Unit) = ScreenScope {
    val viewModel = koinViewModel<InviteViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepsText(viewModel.email)
    val isSending by viewModel.isWriting.collectAsStateWithLifecycle()
    var grant by remember { mutableStateOf<GrantRequest?>(null) }
    LaunchedEffect(state.done) {
        state.done?.let {
            onClose()
            onDone(it)
        }
    }
    TrackedScreen(viewModel.screen) {
        InviteForm(
            state,
            viewModel.email,
            viewModel.now,
            isSending,
            viewModel.hasChanges && state.done == null,
            InviteActions(
                viewModel::setExpiration,
                viewModel::choose,
                viewModel::setPermissions,
                onOpenGrant = {
                    viewModel.tap(AnalyticsButton.ADD)
                    grant = GrantRequest(it)
                },
                onRemoveGrant = viewModel::removeGrant,
                onSend = viewModel::send,
                onTap = viewModel::tap,
                onClose = {
                    viewModel.tap(AnalyticsButton.CANCEL)
                    onClose()
                },
            ),
        )
    }
    grant?.let { request ->
        GrantDialog(
            request,
            state.freeApps,
            state.apps,
            state.permissions,
            {
                viewModel.setGrant(it)
                grant = null
            },
            onRemove = null,
            { viewModel.tap(it, AnalyticsScreen.GOOGLE_PLAY_APP_PERMISSIONS) },
            { grant = null },
        )
    }
}

internal class InviteActions(
    val onExpiration: (Instant?) -> Unit = {},
    val onPreset: (PlayPermissionPreset) -> Unit = {},
    val onPermissions: (List<String>) -> Unit = {},
    val onOpenGrant: (GooglePlayGrantModel?) -> Unit = {},
    val onRemoveGrant: (GooglePlayGrantModel) -> Unit = {},
    val onSend: () -> Unit = {},
    val onTap: (AnalyticsButton) -> Unit = {},
    val onClose: () -> Unit = {},
)

@Composable
internal fun InviteForm(
    state: InviteState,
    email: TextFieldState,
    now: Instant,
    isSending: Boolean,
    hasChanges: Boolean,
    actions: InviteActions,
) = StackFormDialog(
    stringResource(Res.string.invite_user),
    actions.onClose,
    stringResource(Res.string.send),
    actions.onSend,
    hasChanges,
    isSaving = isSending,
) { padding ->
    CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
        StackFormColumn(padding) {
            state.failure?.let { InlineFailure(it, onTap = actions.onTap) }
            if (state.isAccessMissing) StackInlineError(stringResource(Res.string.turn_on_an_account_permission_or_add_an))
            StackTextField(
                email,
                stringResource(Res.string.email),
                supportingText = stringResource(Res.string.must_be_a_google_account_google_play),
                errorText = state.emailError?.asString()?.takeIf { !isEmail(email.text.trim().toString()) },
                enabled = !isSending,
                keyboardOptions = KeyboardOptions(
                    KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done,
                ),
            )
            Column {
                StackSectionHeader(stringResource(Res.string.access_expiry))
                ExpiryRows(state.expiration, now, actions.onExpiration, !isSending)
            }
            if (state.canSetAccount) {
                Column {
                    StackSectionHeader(stringResource(Res.string.role_preset))
                    val titles = PlayPermissionPreset.entries.associateWith { it.title.asString() }
                    StackFilterChipFlow(PlayPermissionPreset.entries, { it == state.preset }, titles::getValue, actions.onPreset)
                    StackSectionFooter(stringResource(Res.string.presets_only_pre_fill_the_toggles_below))
                }
                AccountPermissions(state.permissions, actions.onPermissions, !isSending)
            }
            Column {
                StackSectionHeader(stringResource(Res.string.app_access, state.grants.size)) {
                    StackButton(
                        stringResource(Res.string.add_app),
                        { actions.onOpenGrant(null) },
                        emphasis = ButtonEmphasis.TEXT,
                        icon = StackIcons.Add,
                        enabled = !isSending,
                    )
                }
                GrantRows(state.grants, state.apps, actions.onOpenGrant, actions.onRemoveGrant)
                StackSectionFooter(stringResource(Res.string.app_permissions_apply_to_one_app_only_a))
            }
            StackNoticeRow(stringResource(Res.string.google_emails_the_invitation_the_user))
        }
    }
}

@StackScreenPreview
@Composable
private fun InvitePreview() = PreviewTheme {
    InviteForm(
        InviteState(
            permissions = PlayPermissionPreset.SUPPORT.accountPermissions.orEmpty(),
            grants = listOf(GooglePlayGrantModel("com.northwind.trailhead", listOf("CAN_MANAGE_TRACK_APKS"))),
            apps = previewGrantApps,
            emailError = UiText.of(Res.string.enter_a_valid_e_mail_address),
            isAccessMissing = true,
        ),
        TextFieldState("kai@"),
        Instant.fromEpochSeconds(1_770_000_000),
        isSending = false,
        hasChanges = true,
        InviteActions(),
    )
}
