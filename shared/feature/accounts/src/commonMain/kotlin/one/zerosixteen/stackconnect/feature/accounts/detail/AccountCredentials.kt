package one.zerosixteen.stackconnect.feature.accounts.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyableRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSecretRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostCredentials
import one.zerosixteen.stackconnect.core.model.FirebaseCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.isIndividualKey
import one.zerosixteen.stackconnect.core.providers.google.ServiceAccountUse
import one.zerosixteen.stackconnect.core.providers.google.keyOrNull
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.access_token
import one.zerosixteen.stackconnect.core.resources.android_screen_lock_required
import one.zerosixteen.stackconnect.core.resources.android_secret_values_footer
import one.zerosixteen.stackconnect.core.resources.apple_id
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.client_email
import one.zerosixteen.stackconnect.core.resources.copied_clears_in_2_minutes
import one.zerosixteen.stackconnect.core.resources.credentials
import one.zerosixteen.stackconnect.core.resources.individual_key
import one.zerosixteen.stackconnect.core.resources.instance
import one.zerosixteen.stackconnect.core.resources.issuer_id
import one.zerosixteen.stackconnect.core.resources.key_id
import one.zerosixteen.stackconnect.core.resources.key_type
import one.zerosixteen.stackconnect.core.resources.no_credentials_were_found_in_the
import one.zerosixteen.stackconnect.core.resources.open_settings
import one.zerosixteen.stackconnect.core.resources.organization
import one.zerosixteen.stackconnect.core.resources.private_key
import one.zerosixteen.stackconnect.core.resources.project_id
import one.zerosixteen.stackconnect.core.resources.service_account_key
import one.zerosixteen.stackconnect.core.resources.set_a_device_passcode_in_the_settings
import one.zerosixteen.stackconnect.core.resources.show_the_saved_credentials_of_this
import one.zerosixteen.stackconnect.core.resources.team
import one.zerosixteen.stackconnect.core.resources.team_key
import one.zerosixteen.stackconnect.core.resources.the_keychain_cant_be_read_right_now
import one.zerosixteen.stackconnect.core.resources.the_saved_credentials_couldnt_be_read
import one.zerosixteen.stackconnect.core.resources.this_account_signs_in_with_a_google
import one.zerosixteen.stackconnect.core.resources.this_account_signs_in_with_an_apple_id
import one.zerosixteen.stackconnect.core.resources.this_account_was_imported_from_a_shared
import one.zerosixteen.stackconnect.core.resources.try_again
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.security.AppLock
import one.zerosixteen.stackconnect.core.security.ProtectedWindow
import one.zerosixteen.stackconnect.core.security.SecretAccess
import one.zerosixteen.stackconnect.core.security.SecretClipboard
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.credentials
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** A stored value. [kind] goes to analytics. */
internal enum class CredentialField(val title: StringResource, val kind: String, val isSecret: Boolean = false) {
    KEY_TYPE(Res.string.key_type, "key_type"),
    ISSUER_ID(Res.string.issuer_id, "issuer_id"),
    KEY_ID(Res.string.key_id, "key_id"),
    PRIVATE_KEY(Res.string.private_key, "private_key", isSecret = true),
    APPLE_ID(Res.string.apple_id, "apple_id"),
    TEAM(Res.string.team, "team"),
    INSTANCE(Res.string.instance, "instance"),
    ORGANIZATION(Res.string.organization, "organization"),
    ACCESS_TOKEN(Res.string.access_token, "access_token", isSecret = true),
    CLIENT_EMAIL(Res.string.client_email, "client_email"),
    PROJECT_ID(Res.string.project_id, "project_id"),
    SERVICE_ACCOUNT_KEY(Res.string.service_account_key, "service_account_key", isSecret = true),
}

/** @param value of a secret only while it shows, so that a hidden one is nowhere in the state */
@Immutable
internal data class CredentialRow(val field: CredentialField, val value: UiText?, val isCopyable: Boolean = true)

@Immutable
internal data class AccountCredentialsState(
    val isLoading: Boolean = true,
    val rows: List<CredentialRow> = emptyList(),
    val notice: UiText? = null,
    val error: UiText? = null,
    val asksForScreenLock: Boolean = false,
) {
    val hasSecrets: Boolean get() = rows.any { it.field.isSecret }
}

/** What an account signs in with. Showing or copying a secret asks for the owner of the device, once for as long as the screen shows. */
internal class AccountCredentialsViewModel(
    private val accountId: String,
    private val accounts: AccountRepository,
    private val lock: AppLock,
    private val clipboard: SecretClipboard,
    private val analytics: AnalyticsTracker,
) : ViewModel() {
    /** The secrets stay in here until they are shown. */
    private class Stored(val rows: List<CredentialRow>, val secrets: Map<CredentialField, String>, val notice: UiText? = null)

    private var stored: Stored? = null
    private var isUnlocked = false
    private val revealed = MutableStateFlow<Set<CredentialField>>(emptySet())
    private val current = MutableStateFlow(AccountCredentialsState())
    val state: StateFlow<AccountCredentialsState> = current.asStateFlow()

    private val shown = Channel<UiText>(Channel.BUFFERED)
    val messages: Flow<UiText> = shown.receiveAsFlow()

    init {
        load()
        viewModelScope.launch { revealed.collect { show() } }
    }

    fun retry() {
        tap(AnalyticsButton.TRY_AGAIN, null)
        load()
    }

    private fun load() {
        current.value = AccountCredentialsState()
        viewModelScope.launch {
            val account = accounts.find(accountId)
            when (val read = account?.let { read(it) } ?: SecretRead.Missing) {
                is SecretRead.Found -> {
                    stored = read.value
                    show()
                }

                SecretRead.Missing -> {
                    fail(Res.string.no_credentials_were_found_in_the)
                }

                is SecretRead.Unreadable -> {
                    fail(
                        if (read.reason == SecretRead.Reason.LOCKED) {
                            Res.string.the_keychain_cant_be_read_right_now
                        } else {
                            Res.string.the_saved_credentials_couldnt_be_read
                        },
                    )
                }
            }
        }
    }

    private fun fail(text: StringResource) {
        current.value = AccountCredentialsState(isLoading = false, error = UiText.of(text))
    }

    private fun show() {
        val all = stored ?: return
        val visible = revealed.value
        current.update { state ->
            state.copy(
                isLoading = false,
                rows = all.rows.map { row ->
                    row.copy(
                        value = if (row.field in
                            visible
                        ) {
                            UiText.Plain(all.secrets.getValue(row.field))
                        } else {
                            row.value
                        },
                    )
                },
                notice = all.notice,
            )
        }
    }

    private suspend fun read(account: AccountModel): SecretRead<Stored> {
        val shared = UiText.of(Res.string.this_account_was_imported_from_a_shared).takeIf { account.origin == AccountOrigin.IMPORTED }
        return when (account.providerType) {
            ProviderType.APPLE -> {
                accounts.credentials<AppleCredentials>(account.id).into { it.appStore(shared) }
            }

            ProviderType.GOOGLE_PLAY -> {
                accounts.credentials<GooglePlayCredentials>(account.id).into { google(it.googleLoginId, it.serviceAccountJson, shared) }
            }

            ProviderType.FIREBASE -> {
                accounts.credentials<FirebaseCredentials>(account.id).into { google(it.googleLoginId, it.serviceAccountJson, shared) }
            }

            ProviderType.UNKNOWN -> {
                SecretRead.Missing
            }

            else -> {
                accounts.credentials<CodeHostCredentials>(account.id).into { it.codeHost(shared) }
            }
        }
    }

    private fun AppleCredentials.appStore(shared: UiText?): Stored = webSession?.let { session ->
        Stored(
            listOf(plain(CredentialField.APPLE_ID, session.appleId), plain(CredentialField.TEAM, session.teamName)),
            emptyMap(),
            UiText.of(Res.string.this_account_signs_in_with_an_apple_id),
        )
    } ?: stored(
        listOfNotNull(
            CredentialRow(
                CredentialField.KEY_TYPE,
                UiText.of(if (isIndividualKey) Res.string.individual_key else Res.string.team_key),
                isCopyable = false,
            ),
            plain(CredentialField.ISSUER_ID, issuerId).takeIf { !isIndividualKey },
            plain(CredentialField.KEY_ID, privateKeyId),
        ),
        CredentialField.PRIVATE_KEY to privateKey,
        shared,
    )

    private fun google(loginId: String?, json: String, shared: UiText?): Stored {
        if (loginId != null) return Stored(emptyList(), emptyMap(), UiText.of(Res.string.this_account_signs_in_with_a_google))
        val key = ServiceAccountUse.FIREBASE.check(json).keyOrNull ?: ServiceAccountUse.GOOGLE_PLAY.check(json).keyOrNull
        val rows = listOfNotNull(
            key?.clientEmail?.let { plain(CredentialField.CLIENT_EMAIL, it) },
            key?.projectId?.let { plain(CredentialField.PROJECT_ID, it) },
        )
        return stored(rows, CredentialField.SERVICE_ACCOUNT_KEY to json, shared)
    }

    private fun CodeHostCredentials.codeHost(shared: UiText?): Stored = stored(
        listOfNotNull(
            instanceUrl?.let { plain(CredentialField.INSTANCE, it) },
            organization?.let { plain(CredentialField.ORGANIZATION, it) },
        ),
        CredentialField.ACCESS_TOKEN to token,
        shared,
    )

    /** Who shared an account did not share its key. */
    private fun stored(rows: List<CredentialRow>, secret: Pair<CredentialField, String>, shared: UiText?): Stored =
        if (shared != null) Stored(rows, emptyMap(), shared) else Stored(rows + CredentialRow(secret.first, value = null), mapOf(secret))

    private fun plain(field: CredentialField, value: String) = CredentialRow(field, UiText.Plain(value))

    private inline fun <T> SecretRead<T>.into(transform: (T) -> Stored): SecretRead<Stored> = when (this) {
        is SecretRead.Found -> SecretRead.Found(transform(value))
        SecretRead.Missing -> SecretRead.Missing
        is SecretRead.Unreadable -> this
    }

    fun toggle(field: CredentialField) {
        if (field in revealed.value) {
            revealed.update { it - field }
            return
        }
        tap(AnalyticsButton.REVEAL_SECRET, field)
        viewModelScope.launch { if (unlock()) revealed.update { it + field } }
    }

    fun copy(field: CredentialField) {
        tap(if (field.isSecret) AnalyticsButton.COPY_SECRET else AnalyticsButton.COPY, field)
        viewModelScope.launch {
            val value = if (field.isSecret) {
                stored?.secrets?.get(field)?.takeIf { unlock() }
            } else {
                (stored?.rows?.firstOrNull { it.field == field }?.value as? UiText.Plain)?.value
            } ?: return@launch
            clipboard.copy(value, SecretClipboard.CREDENTIAL_LIFETIME)
            if (!clipboard.confirmsCopies) shown.trySend(UiText.of(Res.string.copied_clears_in_2_minutes))
        }
    }

    private suspend fun unlock(): Boolean {
        if (isUnlocked) return true
        when (lock.requestSecretAccess(UiText.of(Res.string.show_the_saved_credentials_of_this))) {
            SecretAccess.GRANTED -> isUnlocked = true
            SecretAccess.DENIED -> Unit
            SecretAccess.NO_SCREEN_LOCK -> current.update { it.copy(asksForScreenLock = true) }
        }
        return isUnlocked
    }

    /** The app leaves the screen. The prompt that asks for the owner can do that too, and is no reason to hide anything. */
    fun onStop() {
        if (lock.isPrompting) return
        isUnlocked = false
        revealed.value = emptySet()
    }

    fun onScreenLockAsked(opensSettings: Boolean) {
        current.update { it.copy(asksForScreenLock = false) }
        if (opensSettings) lock.openScreenLockSettings()
    }

    private fun tap(button: AnalyticsButton, field: CredentialField?) = analytics.track(
        AnalyticsEvent.buttonTap(
            button,
            AnalyticsScreen.ACCOUNT_CREDENTIALS,
            field?.let { mapOf(AnalyticsParameterKey.KIND to it.kind.analytics) }.orEmpty(),
        ),
    )
}

internal class AccountCredentialsActions(
    val onBack: () -> Unit = {},
    val onToggle: (CredentialField) -> Unit = {},
    val onCopy: (CredentialField) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onScreenLockAsked: (opensSettings: Boolean) -> Unit = {},
)

@Composable
internal fun AccountCredentialsScreen(state: AccountCredentialsState, actions: AccountCredentialsActions, snackbar: StackSnackbarState) {
    ProtectedWindow()
    StackScaffold(
        topBar = { StackTopAppBar(stringResource(Res.string.credentials), onBack = actions.onBack, scrollBehavior = it) },
        snackbar = snackbar,
    ) { padding ->
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))

            state.error != null -> StackEmptyState(
                stringResource(Res.string.credentials),
                Modifier.padding(padding),
                state.error.asString(),
                StackIcons.Key,
                stringResource(Res.string.try_again),
                actions.onRetry,
            )

            else -> StackFormColumn(padding) {
                state.notice?.let { StackMessageCard(it.asString()) }
                Column {
                    state.rows.forEachIndexed { index, row -> Credential(row, RowPosition(index, state.rows.size), actions) }
                    if (state.hasSecrets) StackSectionFooter(stringResource(Res.string.android_secret_values_footer))
                }
            }
        }
    }
    if (state.asksForScreenLock) {
        StackConfirmDialog(
            title = stringResource(Res.string.android_screen_lock_required),
            message = stringResource(Res.string.set_a_device_passcode_in_the_settings),
            confirmText = stringResource(Res.string.open_settings),
            onConfirm = { actions.onScreenLockAsked(true) },
            onDismiss = { actions.onScreenLockAsked(false) },
        )
    }
}

@Composable
private fun Credential(row: CredentialRow, position: RowPosition, actions: AccountCredentialsActions) {
    val title = stringResource(row.field.title)
    val value = row.value?.asString()
    when {
        row.field.isSecret -> {
            StackSecretRow(title, value, { actions.onToggle(row.field) }, { actions.onCopy(row.field) }, position = position)
        }

        row.isCopyable -> {
            StackCopyableRow(title, value.orEmpty(), { actions.onCopy(row.field) }, isMonospaced = true, position = position)
        }

        else -> {
            StackListRow(title, value = value, position = position)
        }
    }
}

@StackScreenPreview
@Composable
private fun CredentialsPreview() = PreviewTheme {
    AccountCredentialsScreen(
        AccountCredentialsState(
            isLoading = false,
            rows = listOf(
                CredentialRow(CredentialField.KEY_TYPE, UiText.of(Res.string.team_key), isCopyable = false),
                CredentialRow(CredentialField.ISSUER_ID, UiText.Plain("00000000-0000-4000-8000-000000000000")),
                CredentialRow(CredentialField.KEY_ID, UiText.Plain("ABCDE12345")),
                CredentialRow(CredentialField.PRIVATE_KEY, value = null),
            ),
        ),
        AccountCredentialsActions(),
        rememberStackSnackbarState(),
    )
}
