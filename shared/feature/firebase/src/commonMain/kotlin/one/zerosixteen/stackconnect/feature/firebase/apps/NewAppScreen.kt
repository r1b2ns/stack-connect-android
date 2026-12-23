package one.zerosixteen.stackconnect.feature.firebase.apps

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberGuardedClose
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsText
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.FirebaseAppPlatform
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_firebase_android_devices
import one.zerosixteen.stackconnect.core.resources.android_firebase_bundle_id_missing
import one.zerosixteen.stackconnect.core.resources.android_firebase_ios_devices
import one.zerosixteen.stackconnect.core.resources.android_firebase_web_application
import one.zerosixteen.stackconnect.core.resources.android_step_of
import one.zerosixteen.stackconnect.core.resources.app_details
import one.zerosixteen.stackconnect.core.resources.app_store_id_optional
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.bundle_id
import one.zerosixteen.stackconnect.core.resources.choose_the_platform_for_your_new_app
import one.zerosixteen.stackconnect.core.resources.create
import one.zerosixteen.stackconnect.core.resources.enter_an_optional_display_name_for_your
import one.zerosixteen.stackconnect.core.resources.new_app
import one.zerosixteen.stackconnect.core.resources.next
import one.zerosixteen.stackconnect.core.resources.nickname_optional
import one.zerosixteen.stackconnect.core.resources.package_name
import one.zerosixteen.stackconnect.core.resources.select_platform
import one.zerosixteen.stackconnect.core.resources.the_bundle_id_must_match_your_xcode
import one.zerosixteen.stackconnect.core.resources.the_package_name_must_match_your_android
import one.zerosixteen.stackconnect.feature.firebase.common.PlatformTile
import one.zerosixteen.stackconnect.feature.firebase.common.title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun NewApp(accountId: String, projectId: String, onClose: () -> Unit) {
    val viewModel = koinViewModel<NewAppViewModel> { parametersOf(accountId, projectId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepsText(viewModel.identifier, viewModel.nickname, viewModel.appStoreId)
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(state.isSent) { if (state.isSent) onClose() }
    val close = rememberGuardedClose(viewModel.hasChanges) {
        viewModel.tap(AnalyticsButton.CANCEL)
        onClose()
    }
    FeatureScreen(viewModel, snackbar) {
        NewAppScreen(
            state,
            NewAppFields(viewModel.identifier, viewModel.nickname, viewModel.appStoreId),
            NewAppActions(viewModel::pick, viewModel::next, viewModel::previous, viewModel::create, close),
            snackbar,
            isWriting,
        )
    }
}

internal class NewAppFields(
    val identifier: TextFieldState = TextFieldState(),
    val nickname: TextFieldState = TextFieldState(),
    val appStoreId: TextFieldState = TextFieldState(),
)

internal class NewAppActions(
    val onPick: (FirebaseAppPlatform) -> Unit = {},
    val onNext: () -> Unit = {},
    val onPrevious: () -> Unit = {},
    val onCreate: () -> Unit = {},
    val onClose: () -> Unit = {},
)

@Composable
internal fun NewAppScreen(
    state: NewAppState,
    fields: NewAppFields,
    actions: NewAppActions,
    snackbar: StackSnackbarState,
    isWriting: Boolean,
    modifier: Modifier = Modifier,
) {
    val back = if (state.isEnteringDetails) actions.onPrevious else actions.onClose
    StackBackHandler { if (!isWriting) back() }
    StackScaffold(
        topBar = {
            StackTopAppBar(
                stringResource(Res.string.new_app),
                onBack = { if (!isWriting) back() },
                isClose = !state.isEnteringDetails,
                scrollBehavior = it,
            )
        },
        modifier = modifier,
        snackbar = snackbar,
        bottomBar = {
            StackActionBar {
                StackButton(
                    stringResource(if (state.isEnteringDetails) Res.string.create else Res.string.next),
                    if (state.isEnteringDetails) actions.onCreate else actions.onNext,
                    Modifier.weight(1f),
                    isBusy = isWriting,
                )
            }
        },
    ) { padding ->
        StackFormColumn(padding) {
            val step = if (state.isEnteringDetails) 2 else 1
            val name = stringResource(if (state.isEnteringDetails) Res.string.app_details else Res.string.select_platform)
            StackStepProgress(step, 2, stringResource(Res.string.android_step_of, step, 2, name))
            if (state.isEnteringDetails) {
                AppFields(state, fields, isWriting, actions.onCreate)
            } else {
                PlatformChoice(state.platform, actions.onPick)
            }
        }
    }
}

@Composable
private fun PlatformChoice(selected: FirebaseAppPlatform, onPick: (FirebaseAppPlatform) -> Unit) = Column(Modifier.selectableGroup()) {
    val options = listOf(
        FirebaseAppPlatform.IOS to Res.string.android_firebase_ios_devices,
        FirebaseAppPlatform.ANDROID to Res.string.android_firebase_android_devices,
        FirebaseAppPlatform.WEB to Res.string.android_firebase_web_application,
    )
    options.forEachIndexed { index, (platform, message) ->
        StackRadioRow(
            platform.title.asString(),
            platform == selected,
            { onPick(platform) },
            subtitle = stringResource(message),
            trailing = { PlatformTile(platform) },
            position = RowPosition(index, options.size),
        )
    }
    StackSectionFooter(stringResource(Res.string.choose_the_platform_for_your_new_app))
}

@Composable
private fun AppFields(state: NewAppState, fields: NewAppFields, isWriting: Boolean, onCreate: () -> Unit) {
    val isIos = state.platform == FirebaseAppPlatform.IOS
    val isWeb = state.platform == FirebaseAppPlatform.WEB
    if (!isWeb) {
        StackTextField(
            fields.identifier,
            stringResource(if (isIos) Res.string.bundle_id else Res.string.package_name),
            supportingText = stringResource(
                if (isIos) Res.string.the_bundle_id_must_match_your_xcode else Res.string.the_package_name_must_match_your_android,
            ),
            errorText = state.identifierError?.takeIf { fields.identifier.text.isBlank() }?.asString(),
            enabled = !isWriting,
            isMonospaced = true,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
        )
    }
    StackTextField(
        fields.nickname,
        stringResource(Res.string.nickname_optional),
        supportingText = if (isWeb) stringResource(Res.string.enter_an_optional_display_name_for_your) else null,
        enabled = !isWriting,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, imeAction = if (isIos) ImeAction.Next else ImeAction.Done),
        onImeAction = if (isIos) null else onCreate,
    )
    if (isIos) {
        StackTextField(
            fields.appStoreId,
            stringResource(Res.string.app_store_id_optional),
            enabled = !isWriting,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            onImeAction = onCreate,
        )
    }
}

@Composable
private fun PreviewNewApp(state: NewAppState) =
    PreviewTheme { NewAppScreen(state, NewAppFields(), NewAppActions(), rememberStackSnackbarState(), isWriting = false) }

@StackScreenPreview
@Composable
private fun PickPlatformPreview() = PreviewNewApp(NewAppState())

@StackScreenPreview
@Composable
private fun NewIosAppPreview() =
    PreviewNewApp(NewAppState(isEnteringDetails = true, identifierError = UiText.of(Res.string.android_firebase_bundle_id_missing)))

@StackScreenPreview
@Composable
private fun NewWebAppPreview() = PreviewNewApp(NewAppState(FirebaseAppPlatform.WEB, isEnteringDetails = true))
