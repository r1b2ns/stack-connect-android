package one.zerosixteen.stackconnect.feature.authenticator

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.analytics.LocalAnalyticsTracker
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackErrorShown
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.navigation.AuthenticatorSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_delete_export_file
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.authenticator
import one.zerosixteen.stackconnect.core.resources.codes_imported
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.security.ProtectedWindow
import one.zerosixteen.stackconnect.feature.authenticator.add.AddCodeFlow
import one.zerosixteen.stackconnect.feature.authenticator.add.AddCodeViewModel
import one.zerosixteen.stackconnect.feature.authenticator.add.AddStep
import one.zerosixteen.stackconnect.feature.authenticator.add.CodeForm
import one.zerosixteen.stackconnect.feature.authenticator.add.FormMode
import one.zerosixteen.stackconnect.feature.authenticator.add.StepScope
import one.zerosixteen.stackconnect.feature.authenticator.detail.CodeDetailScreen
import one.zerosixteen.stackconnect.feature.authenticator.detail.CodeDetailViewModel
import one.zerosixteen.stackconnect.feature.authenticator.imports.ImportSource
import one.zerosixteen.stackconnect.feature.authenticator.intro.AuthenticatorIntro
import one.zerosixteen.stackconnect.feature.authenticator.list.CodesActions
import one.zerosixteen.stackconnect.feature.authenticator.list.CodesScreen
import one.zerosixteen.stackconnect.feature.authenticator.list.CodesViewModel
import one.zerosixteen.stackconnect.feature.authenticator.settings.AuthenticatorSettingsScreen
import one.zerosixteen.stackconnect.feature.authenticator.settings.AuthenticatorSettingsViewModel
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** One code. The list opens it, beside itself on a wide window. */
@Serializable
internal data class AuthenticatorCodeRoute(val codeId: String) : Route

/** The third tab. */
internal class AuthenticatorEntry : FeatureEntry {
    override val roots: Map<TopLevelDestination, @Composable (Navigator) -> Unit> =
        mapOf(TopLevelDestination.AUTHENTICATOR to { navigator -> CodesRoot(navigator) })

    override fun NavGraphBuilder.screens(navigator: Navigator) {
        composable<AuthenticatorCodeRoute> { CodeDetail(it.toRoute<AuthenticatorCodeRoute>().codeId, navigator::back, navigator::back) }
        composable<AuthenticatorSettingsRoute> {
            AuthenticatorSettings(navigator::back) { navigator.open(LinkTarget(TopLevelDestination.SETTINGS)) }
        }
    }
}

@Composable
private fun CodesRoot(navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selectedId, onOpen -> Codes(navigator, onOpen, selectedId) },
            detail = { id, onBack -> key(id) { StepScope { CodeDetail(id, onBack, onDeleted = onBack ?: {}) } } },
        )
    } else {
        Codes(navigator, onOpen = { navigator.open(AuthenticatorCodeRoute(it)) })
    }
}

@Composable
private fun Codes(navigator: Navigator, onOpen: (String) -> Unit, selectedId: String? = null) {
    val viewModel = koinViewModel<CodesViewModel>()
    val adding = koinViewModel<AddCodeViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val live = viewModel.live.collectAsStateWithLifecycle()
    val problem by viewModel.problem.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val tracker = LocalAnalyticsTracker.current
    ProtectedWindow()
    ShowMessages(viewModel.messages, snackbar)
    TrackedScreen(AnalyticsScreen.AUTHENTICATOR) {
        CodesScreen(
            state,
            { live.value },
            CodesActions(
                // Between two steps of the flow no window covers the list for a moment.
                onOpen = { if (adding.state.value.current == null) onOpen(it) },
                onCopy = viewModel::copy,
                onRename = viewModel::rename,
                onDelete = viewModel::delete,
                onMove = viewModel::move,
                onSaveOrder = viewModel::saveOrder,
                onAdd = { adding.open() },
                onScan = { adding.open(AddStep.Scanner()) },
                onEnterKey = { adding.open(AddStep.Form(FormMode.Typed)) },
                onRetry = viewModel::retry,
                onOpenSettings = { navigator.open(AuthenticatorSettingsRoute) },
            ),
            snackbar,
            selectedId = selectedId,
        )
        problem?.let {
            TrackErrorShown(it.toString(), AnalyticsErrorPresentation.INLINE, AnalyticsErrorCategory.STORAGE)
            StackErrorDialog(stringResource(Res.string.authenticator), it.asString(), viewModel::onProblemClosed)
        }
    }
    AddCodeFlow(adding, state.isLocked) { count, source ->
        val imported = UiText.of(Res.plurals.codes_imported, count)
        viewModel.show(if (source == ImportSource.BITWARDEN) UiText.of(Res.string.android_delete_export_file, imported) else imported)
    }
    if (state.showsIntro) {
        TrackedScreen(AnalyticsScreen.AUTHENTICATOR_INTRO) {
            AuthenticatorIntro(
                hasCodes = state.rows.isNotEmpty(),
                onTap = { tracker?.track(AnalyticsEvent.buttonTap(it, AnalyticsScreen.AUTHENTICATOR_INTRO)) },
                onClose = viewModel::onIntroClosed,
                onAddCode = { adding.open() },
            )
        }
    }
}

@Composable
private fun CodeDetail(id: String, onBack: (() -> Unit)?, onDeleted: () -> Unit) {
    val viewModel = koinViewModel<CodeDetailViewModel> { parametersOf(id) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val live = viewModel.live.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    var isEditing by rememberSaveable { mutableStateOf(false) }
    ProtectedWindow()
    ShowMessages(viewModel.messages, snackbar)
    LaunchedEffect(state.isDeleted) { if (state.isDeleted) onDeleted() }
    TrackedScreen(AnalyticsScreen.AUTHENTICATOR_DETAIL) {
        CodeDetailScreen(
            state,
            { live.value },
            snackbar,
            onBack,
            onEdit = { isEditing = true },
            onCopy = viewModel::copy,
            onDelete = viewModel::delete,
            onRetry = viewModel::retry,
        )
    }
    if (isEditing) {
        TrackedScreen(AnalyticsScreen.AUTHENTICATOR_ENTRY) {
            CodeForm(FormMode.Edit(id), onClose = { isEditing = false }, onSaved = { isEditing = false })
        }
    }
}

@Composable
private fun AuthenticatorSettings(onBack: () -> Unit, onSettings: () -> Unit) {
    val tracker = LocalAnalyticsTracker.current
    val viewModel = koinViewModel<AuthenticatorSettingsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    ProtectedWindow()
    TrackedScreen(AnalyticsScreen.AUTHENTICATOR_SETTINGS) {
        AuthenticatorSettingsScreen(state, onBack, viewModel::setHidesCodes, viewModel::setGroupsByLinkedAccount) {
            tracker?.track(AnalyticsEvent.buttonTap(AnalyticsButton.SETTINGS, AnalyticsScreen.AUTHENTICATOR_SETTINGS))
            onSettings()
        }
    }
}

@Composable
private fun ShowMessages(messages: Flow<UiText>, snackbar: StackSnackbarState) {
    LaunchedEffect(messages, snackbar) { messages.collect { launch { snackbar.show(it.resolve()) } } }
}
