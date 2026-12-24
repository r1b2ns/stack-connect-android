package one.zerosixteen.stackconnect.feature.googleplay.list

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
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
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.errors.PlayCaller
import one.zerosixteen.stackconnect.core.providers.errors.PlayOperation
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.add
import one.zerosixteen.stackconnect.core.resources.add_app
import one.zerosixteen.stackconnect.core.resources.android_play_enter_package
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.com_example_app
import one.zerosixteen.stackconnect.core.resources.enter_the_android_package_name_e_g_com
import one.zerosixteen.stackconnect.core.resources.enter_the_android_package_name_e_g_com_1a28
import one.zerosixteen.stackconnect.core.resources.enter_the_android_package_name_e_g_com_b3f3
import one.zerosixteen.stackconnect.core.resources.google_play_found_no_app_with_this
import one.zerosixteen.stackconnect.core.resources.package_name
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.feature.googleplay.common.InlineFailure
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayAccess
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayFailure
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayViewModel
import one.zerosixteen.stackconnect.feature.googleplay.sections.EditReads
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Immutable
internal data class AddAppState(
    val hint: UiText? = null,
    val fieldError: UiText? = null,
    val failure: PlayFailure? = null,
    val isDone: Boolean = false,
)

/** Adds an app Google does not list to this account, once it is known that the account can read it. */
internal class AddAppViewModel(
    accountId: String,
    private val apps: PlayAppRepository,
    private val connections: AccountConnections,
    private val reads: EditReads,
    access: PlayAccess,
    tracker: AnalyticsTracker,
) : PlayViewModel(accountId, access, tracker, AnalyticsScreen.ADD_GOOGLE_PLAY_APP) {
    private val current = MutableStateFlow(AddAppState())
    val state: StateFlow<AddAppState> = current.asStateFlow()
    override val isFinished: Boolean get() = current.value.isDone

    init {
        viewModelScope.launch {
            val hint = access.accounts.find(accountId)?.let { hint(access.caller.of(it)) }
            current.update { it.copy(hint = hint) }
        }
    }

    private fun hint(caller: PlayCaller): UiText = when (caller) {
        PlayCaller.ServiceAccount -> UiText.of(Res.string.enter_the_android_package_name_e_g_com_b3f3)

        is PlayCaller.GoogleLogin -> caller.email?.let { UiText.of(Res.string.enter_the_android_package_name_e_g_com, it) }
            ?: UiText.of(Res.string.enter_the_android_package_name_e_g_com_1a28)
    }

    fun add(typed: String) {
        tap(AnalyticsButton.ADD)
        val packageName = typed.trim()
        val fieldError = UiText.of(Res.string.android_play_enter_package).takeIf { packageName.isEmpty() }
        current.update { it.copy(fieldError = fieldError, failure = null) }
        if (fieldError != null) return
        write(
            AnalyticsAction.ADD_GOOGLE_PLAY_APP,
            onFailure = { error ->
                viewModelScope.launch {
                    val failure = explain(error, PlayOperation.GENERAL)
                    current.update { it.copy(failure = failure) }
                }
            },
            change = { withAccount { account -> check(account, packageName) } },
        ) { current.update { it.copy(isDone = true) } }
    }

    private suspend fun check(account: AccountModel, packageName: String): Outcome<Unit> {
        val known = apps.observeApps(accountId).first().firstOrNull { it.packageName == packageName }
        return when {
            // It is in the list already: hidden or not, it only has to show.
            known != null -> Outcome.Success(Unit).also { apps.setArchived(accountId, packageName, false) }

            !account.allowsApp(packageName) -> Outcome.Failure(AppError.Refused(AppError.Refused.Reason.NOT_ALLOWED_BY_ACCOUNT))

            else -> readOnce(packageName)
        }
    }

    /** Google knows the app and lets this account read it. */
    private suspend fun readOnce(packageName: String): Outcome<Unit> {
        val details = when (val connection = connections.play(accountId)) {
            is Outcome.Success -> reads.run { connection.value.details(packageName) }
            is Outcome.Failure -> connection
        }
        return when (details) {
            is Outcome.Success -> apps.addApp(accountId, packageName, title = null)
            is Outcome.Failure -> details
        }
    }
}

@Composable
internal fun AddApp(accountId: String, onClose: () -> Unit) = ScreenScope {
    val viewModel = koinViewModel<AddAppViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isChecking by viewModel.isWriting.collectAsStateWithLifecycle()
    val name = rememberTextFieldState()
    LaunchedEffect(state.isDone) { if (state.isDone) onClose() }
    TrackedScreen(viewModel.screen) {
        AddAppForm(state, name, isChecking, { viewModel.add(name.text.toString()) }, viewModel::tap) {
            viewModel.tap(AnalyticsButton.CANCEL)
            onClose()
        }
    }
}

@Composable
private fun AddAppForm(
    state: AddAppState,
    name: TextFieldState,
    isChecking: Boolean,
    onAdd: () -> Unit,
    onTap: (AnalyticsButton) -> Unit,
    onClose: () -> Unit,
) = StackFormDialog(
    stringResource(Res.string.add_app),
    onClose,
    stringResource(Res.string.add),
    onAdd,
    hasChanges = name.text.isNotEmpty() && !state.isDone,
    isSaving = isChecking,
) { padding ->
    StackFormColumn(padding) {
        state.failure?.let { InlineFailure(it, onTap = onTap) }
        StackTextField(
            name,
            stringResource(Res.string.package_name),
            supportingText = state.hint?.asString(),
            errorText = state.fieldError?.asString()?.takeIf { name.text.isBlank() },
            placeholder = stringResource(Res.string.com_example_app),
            enabled = !isChecking,
            isMonospaced = true,
            keyboardOptions = KeyboardOptions(
                KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
            onImeAction = onAdd,
        )
    }
}

@StackScreenPreview
@Composable
private fun AddAppPreview() = PreviewTheme {
    AddAppForm(
        AddAppState(
            UiText.of(Res.string.enter_the_android_package_name_e_g_com_b3f3),
            failure = PlayFailure(UiText.of(Res.string.google_play_found_no_app_with_this)),
        ),
        TextFieldState("com.northwind.trail"),
        false,
        {},
        {},
        {},
    )
}
