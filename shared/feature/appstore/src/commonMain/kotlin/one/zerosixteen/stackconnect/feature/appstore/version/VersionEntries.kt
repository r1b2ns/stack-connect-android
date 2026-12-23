package one.zerosixteen.stackconnect.feature.appstore.version

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.KeepsDrafts
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsForm
import one.zerosixteen.stackconnect.core.model.AppStoreLocalizationModel
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.SubmissionsRoute
import one.zerosixteen.stackconnect.feature.appstore.ScreenshotsRoute
import one.zerosixteen.stackconnect.feature.appstore.submit.VersionAction
import one.zerosixteen.stackconnect.feature.appstore.submit.VersionPrompts
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** @param onBack `null` when the version is beside the list. */
@Composable
internal fun VersionDetail(accountId: String, appId: String, versionId: String, navigator: Navigator, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<VersionDetailViewModel> { parametersOf(accountId, appId, versionId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()

    val sheet by viewModel.sheet.collectAsStateWithLifecycle()
    KeepsDrafts(viewModel.form.version, viewModel.form.copyright)
    viewModel.form.languages.forEach { key(it.id) { KeepsDrafts(it.keywords, it.supportUrl, it.marketingUrl) } }
    KeepsForm(viewModel, sheet, sheetTexts, isReady = state.texts.isNotEmpty(), viewModel::reopen)

    fun openScreenshots(localization: AppStoreLocalizationModel) =
        navigator.open(ScreenshotsRoute(accountId, appId, versionId, localization.id))
    FeatureScreen(viewModel, snackbar) {
        VersionDetailScreen(
            state,
            viewModel.form,
            VersionDetailActions(
                onBack = onBack,
                onRefresh = viewModel::refresh,
                onAct = viewModel::ask,
                onOpenBuild = viewModel::openBuild,
                onOpenScreenshots = { viewModel.openScreenshots()?.let(::openScreenshots) },
                onOpenText = viewModel::openText,
                onSaveMetadata = viewModel::saveMetadata,
                onOpenReviewContact = viewModel::openReviewContact,
                onOpenRelease = viewModel::openRelease,
                onOpenPhasedRelease = viewModel::openPhasedRelease,
            ),
            snackbar,
            isActing = isWriting,
        )
        Sheets(viewModel, accountId, state, isWriting, ::openScreenshots)
        VersionPrompts(viewModel) { navigator.open(SubmissionsRoute(accountId, appId)) }
    }
}

@Composable
private fun Sheets(
    viewModel: VersionDetailViewModel,
    accountId: String,
    state: VersionDetailState,
    isWriting: Boolean,
    onOpenScreenshots: (AppStoreLocalizationModel) -> Unit,
) {
    val sheet by viewModel.sheet.collectAsStateWithLifecycle()

    fun close(from: AnalyticsScreen, button: AnalyticsButton = AnalyticsButton.CANCEL) {
        viewModel.tap(button, from)
        viewModel.closeSheet()
    }
    when (val open = sheet) {
        null -> Unit

        is VersionSheet.Languages -> TrackedScreen(AnalyticsScreen.LOCALIZATION_PICKER) {
            LanguageSheet(
                stringResource(open.target.title),
                state.texts,
                { if (viewModel.onLanguagePicked(open.target, it)) onOpenScreenshots(it) },
            ) { close(AnalyticsScreen.LOCALIZATION_PICKER) }
        }

        is VersionSheet.Text -> TrackedScreen(open.editor.text.screen) {
            TextEditorDialog(open.editor, isWriting, { viewModel.saveText(open.editor) }, viewModel::closeSheet)
        }

        is VersionSheet.Release -> TrackedScreen(AnalyticsScreen.VERSION_RELEASE) {
            ReleaseSheet(open.options, isWriting, viewModel::choose, viewModel::choose, viewModel::saveRelease) {
                close(AnalyticsScreen.VERSION_RELEASE)
            }
        }

        VersionSheet.Phased -> TrackedScreen(AnalyticsScreen.PHASED_RELEASE) {
            PhasedReleaseSheet(
                state,
                isWriting,
                onUse = viewModel::usePhasedRelease,
                onPause = { isPaused ->
                    state.version?.let { viewModel.ask(if (isPaused) VersionAction.PAUSE else VersionAction.RESUME, it) }
                },
            ) { close(AnalyticsScreen.PHASED_RELEASE, AnalyticsButton.DONE) }
        }

        VersionSheet.Build -> state.version?.let { version ->
            BuildPicker(accountId, version, state.build?.id, viewModel::onBuildPicked, viewModel::closeSheet)
        }

        VersionSheet.ReviewContact -> ReviewContact(
            accountId,
            state.version?.id ?: return,
            viewModel::onReviewContactSaved,
            viewModel::closeSheet,
        )
    }
}
