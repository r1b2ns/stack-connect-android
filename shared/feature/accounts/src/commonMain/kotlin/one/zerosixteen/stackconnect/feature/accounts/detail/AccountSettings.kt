package one.zerosixteen.stackconnect.feature.accounts.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackDropdownField
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFieldsDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNameDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AccountRules
import one.zerosixteen.stackconnect.core.model.GooglePlayDeveloperId
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.full
import one.zerosixteen.stackconnect.core.model.get
import one.zerosixteen.stackconnect.core.model.isAppleIdSession
import one.zerosixteen.stackconnect.core.model.isExpired
import one.zerosixteen.stackconnect.core.providers.canBeExported
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.account
import one.zerosixteen.stackconnect.core.resources.account_name
import one.zerosixteen.stackconnect.core.resources.account_settings
import one.zerosixteen.stackconnect.core.resources.android_account_gone
import one.zerosixteen.stackconnect.core.resources.android_account_not_saved
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.created
import one.zerosixteen.stackconnect.core.resources.developer_id
import one.zerosixteen.stackconnect.core.resources.edit_name
import one.zerosixteen.stackconnect.core.resources.enter_a_new_name_for_this_account
import one.zerosixteen.stackconnect.core.resources.expiration_date
import one.zerosixteen.stackconnect.core.resources.name
import one.zerosixteen.stackconnect.core.resources.not_set
import one.zerosixteen.stackconnect.core.resources.origin
import one.zerosixteen.stackconnect.core.resources.permissions_abcc
import one.zerosixteen.stackconnect.core.resources.provider
import one.zerosixteen.stackconnect.core.resources.role
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.saved
import one.zerosixteen.stackconnect.core.resources.the_developer_id_couldnt_be_saved_try
import one.zerosixteen.stackconnect.core.resources.the_developer_id_must_be_the_number_from
import one.zerosixteen.stackconnect.core.resources.the_number_in_play_console_settings
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.feature.accounts.ui.asDateAndTime
import one.zerosixteen.stackconnect.feature.accounts.ui.hasRole
import one.zerosixteen.stackconnect.feature.accounts.ui.summary
import one.zerosixteen.stackconnect.feature.accounts.ui.title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Instant

@Immutable
internal data class AccountSettingsState(
    val isLoading: Boolean = true,
    val account: AccountModel? = null,
    val isExpired: Boolean = false,
    /** What the user can change is open. */
    val editor: Editor? = null,
    val editorError: UiText? = null,
) {
    enum class Editor { NAME, DEVELOPER_ID }

    val exportDenial: UiText? get() = account?.let(AccountDetailViewModel::exportDenial)

    /** The accounts that can never be shared do not mention it, but one with an Apple ID says what to do instead. */
    val showsExport: Boolean get() = account != null && (account.canBeExported || account.isAppleIdSession)
}

internal class AccountSettingsViewModel(
    accountId: String,
    private val accounts: AccountRepository,
    private val analytics: AnalyticsTracker,
    clock: Clock,
) : ViewModel() {
    private data class Editing(val editor: AccountSettingsState.Editor? = null, val error: UiText? = null)

    private val editing = MutableStateFlow(Editing())
    private val shown = Channel<UiText>(Channel.BUFFERED)
    val messages: Flow<UiText> = shown.receiveAsFlow()

    val state: StateFlow<AccountSettingsState> = combine(accounts.observe(accountId), editing) { account, now ->
        AccountSettingsState(isLoading = false, account, account?.isExpired(clock.now()) == true, now.editor, now.error)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AccountSettingsState())

    fun edit(editor: AccountSettingsState.Editor) {
        tap(if (editor == AccountSettingsState.Editor.NAME) AnalyticsButton.EDIT_NAME else AnalyticsButton.EDIT_DEVELOPER_ID)
        editing.value = Editing(editor)
    }

    fun onEditorClosed() {
        tap(AnalyticsButton.CANCEL)
        editing.value = Editing()
    }

    fun rename(name: String) {
        tap(AnalyticsButton.SAVE)
        editing.value = Editing()
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) save(UiText.of(Res.string.android_account_not_saved)) { it.copy(name = trimmed) }
    }

    /** The dialog stays open with what is wrong. */
    fun setDeveloperId(text: String) {
        tap(AnalyticsButton.SAVE_DEVELOPER_ID)
        if (GooglePlayDeveloperId.isAcceptable(text)) {
            editing.value = Editing()
            save(UiText.of(Res.string.the_developer_id_couldnt_be_saved_try)) {
                it.copy(googlePlayDeveloperId = GooglePlayDeveloperId.normalized(text))
            }
        } else {
            editing.update { it.copy(error = UiText.of(Res.string.the_developer_id_must_be_the_number_from)) }
        }
    }

    fun setRole(role: AccountRole) {
        if (state.value.account?.role != role) save(UiText.of(Res.string.android_account_not_saved)) { it.copy(role = role) }
    }

    /** What the sync changed meanwhile stays. */
    private fun save(failure: UiText, change: (AccountModel) -> AccountModel) {
        val id = state.value.account?.id ?: return
        viewModelScope.launch {
            val current = accounts.find(id) ?: return@launch
            val isSaved = accounts.update(change(current)) is Outcome.Success
            val result = if (isSaved) AnalyticsResult.SUCCESS else AnalyticsResult.FAILURE
            analytics.track(AnalyticsEvent.action(AnalyticsAction.SAVE_ACCOUNT, result, AnalyticsScreen.ACCOUNT_SETTINGS))
            shown.trySend(if (isSaved) UiText.of(Res.string.saved) else failure)
        }
    }

    private fun tap(button: AnalyticsButton) = analytics.track(AnalyticsEvent.buttonTap(button, AnalyticsScreen.ACCOUNT_SETTINGS))
}

internal class AccountSettingsActions(
    val onBack: () -> Unit = {},
    val onEdit: (AccountSettingsState.Editor) -> Unit = {},
    val onEditorClosed: () -> Unit = {},
    val onRename: (String) -> Unit = {},
    val onDeveloperId: (String) -> Unit = {},
    val onRole: (AccountRole) -> Unit = {},
    val onExport: () -> Unit = {},
)

@Composable
internal fun AccountSettingsScreen(state: AccountSettingsState, actions: AccountSettingsActions, snackbar: StackSnackbarState) {
    val account = state.account
    StackScaffold(
        topBar = { StackTopAppBar(stringResource(Res.string.account_settings), onBack = actions.onBack, scrollBehavior = it) },
        snackbar = snackbar,
    ) { padding ->
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))

            account == null -> StackErrorState(stringResource(Res.string.android_account_gone), Modifier.padding(padding))

            else -> StackFormColumn(padding) {
                General(account, state.isExpired, actions)
                Permissions(account)
                if (state.showsExport) ExportRow(state.exportDenial, actions.onExport, RowPosition(0, 1))
            }
        }
    }
    when (state.editor.takeIf { account != null }) {
        AccountSettingsState.Editor.NAME -> StackNameDialog(
            title = stringResource(Res.string.edit_name),
            label = stringResource(Res.string.account_name),
            initialName = account?.name.orEmpty(),
            onSave = actions.onRename,
            onDismiss = actions.onEditorClosed,
            message = stringResource(Res.string.enter_a_new_name_for_this_account),
        )

        AccountSettingsState.Editor.DEVELOPER_ID -> DeveloperIdDialog(account?.googlePlayDeveloperId.orEmpty(), state.editorError, actions)

        null -> Unit
    }
}

@Composable
private fun General(account: AccountModel, isExpired: Boolean, actions: AccountSettingsActions) = Column {
    StackSectionHeader(stringResource(Res.string.account))
    val isPlay = account.providerType == ProviderType.GOOGLE_PLAY
    val facts = listOfNotNull(
        Res.string.provider to account.providerType.style.name,
        Res.string.origin to account.origin.title.asString(),
        Res.string.created to account.createdAt.asDateAndTime(),
    )
    val total = facts.size + 1 + (if (isPlay) 1 else 0) + (if (account.expirationDate != null) 1 else 0)
    var index = 0
    EditableRow(Res.string.name, account.name, RowPosition(index++, total)) { actions.onEdit(AccountSettingsState.Editor.NAME) }
    if (isPlay) {
        val id = account.googlePlayDeveloperId ?: stringResource(Res.string.not_set)
        EditableRow(Res.string.developer_id, id, RowPosition(index++, total)) { actions.onEdit(AccountSettingsState.Editor.DEVELOPER_ID) }
    }
    facts.forEach { (title, value) -> StackListRow(stringResource(title), value = value, position = RowPosition(index++, total)) }
    account.expirationDate?.let { date ->
        StackListRow(
            stringResource(Res.string.expiration_date),
            value = date.asDateAndTime().takeIf { !isExpired },
            badge = if (isExpired) {
                { StackStatusLabel(date.asDateAndTime(), StatusTone.ERROR, icon = StackIcons.WarningFilled) }
            } else {
                null
            },
            position = RowPosition(index, total),
        )
    }
    if (account.providerType.hasRole) {
        val names = AccountRole.entries.associateWith { it.title.asString() }
        StackDropdownField(
            stringResource(Res.string.role),
            AccountRole.entries,
            account.role,
            names::getValue,
            actions.onRole,
            Modifier.padding(top = Spacing.betweenFields),
        )
    }
}

@Composable
private fun EditableRow(title: StringResource, value: String, position: RowPosition, onEdit: () -> Unit) = StackListRow(
    stringResource(title),
    subtitle = value,
    trailing = { StackIcon(StackIcons.Edit, contentDescription = null, size = Sizes.iconSmall) },
    onClick = onEdit,
    position = position,
)

@Composable
private fun Permissions(account: AccountModel) {
    val resources = AccountRuleResource.of(account.providerType)
    if (resources.isEmpty()) return
    Column {
        StackSectionHeader(stringResource(Res.string.permissions_abcc))
        resources.forEachIndexed { index, resource ->
            StackListRow(
                resource.title().asString(),
                subtitle = account.rules[resource].summary(),
                position = RowPosition(index, resources.size),
            )
        }
    }
}

@Composable
private fun DeveloperIdDialog(current: String, error: UiText?, actions: AccountSettingsActions) {
    val field = rememberTextFieldState(current)
    val save = { actions.onDeveloperId(field.text.toString()) }
    StackFieldsDialog(stringResource(Res.string.developer_id), stringResource(Res.string.save), save, actions.onEditorClosed) {
        StackTextField(
            field,
            stringResource(Res.string.developer_id),
            supportingText = stringResource(Res.string.the_number_in_play_console_settings),
            errorText = error?.asString(),
            // The whole address of the Play Console works too.
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
            onImeAction = save,
        )
    }
}

@StackScreenPreview
@Composable
private fun SettingsPreview() = PreviewTheme {
    val account = AccountModel(
        "a",
        "Northwind Studio",
        ProviderType.APPLE,
        Instant.fromEpochSeconds(1_780_000_000),
        AccountRules.full,
        AccountOrigin.IMPORTED,
        AccountRole.ADMIN,
        Instant.fromEpochSeconds(1_781_000_000),
    )
    AccountSettingsScreen(
        AccountSettingsState(isLoading = false, account, isExpired = true),
        AccountSettingsActions(),
        rememberStackSnackbarState(),
    )
}
