package one.zerosixteen.stackconnect.feature.appstore.version

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.AvailableBuilds
import one.zerosixteen.stackconnect.core.appstoreui.BuildPickerDialog
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.select_build
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** @param onPicked gets whether the build is another one than [currentId]. */
@Composable
internal fun BuildPicker(
    accountId: String,
    version: AppStoreVersionModel,
    currentId: String?,
    onPicked: (Boolean) -> Unit,
    onClose: () -> Unit,
) = ScreenScope {
    val viewModel = koinViewModel<BuildPickerViewModel> { parametersOf(accountId, version) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    var showsAll by rememberSaveable { mutableStateOf(false) }
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(state.pickedId) { if (state.pickedId != null) onPicked(true) }
    val onPick = { build: BuildModel, from: AnalyticsScreen -> if (build.id == currentId) onPicked(false) else viewModel.pick(build, from) }
    FeatureScreen(viewModel, snackbar) {
        BuildPickerDialog(
            stringResource(Res.string.select_build),
            state,
            currentId,
            isWriting,
            snackbar,
            onPick = { onPick(it, AnalyticsScreen.BUILD_PICKER) },
            onSeeMore = {
                viewModel.tap(AnalyticsButton.SEE_MORE)
                showsAll = true
            },
            onRetry = viewModel::load,
            onClose = {
                viewModel.tap(AnalyticsButton.CANCEL)
                onClose()
            },
        )
        if (showsAll) {
            AvailableBuilds(
                accountId,
                version.appId,
                version.platform ?: AppPlatform.IOS,
                setOfNotNull(currentId),
                isWriting,
                { onPick(it, AnalyticsScreen.AVAILABLE_BUILDS) },
            ) { showsAll = false }
        }
    }
}
