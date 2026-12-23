package one.zerosixteen.stackconnect.feature.firebase.projects

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.navigation.AccountSettingsRoute
import one.zerosixteen.stackconnect.core.navigation.FirebaseProjectRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.feature.firebase.common.failureActions
import one.zerosixteen.stackconnect.feature.firebase.project.ProjectDetail
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The projects of an account, beside the one that is open when the window is wide. */
@Composable
internal fun ProjectListPanes(accountId: String, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selectedId, onOpen -> ProjectList(accountId, navigator, onOpen, selectedId) },
            detail = { id, onBack -> key(id) { ScreenScope { ProjectDetail(accountId, id, navigator, onBack) } } },
        )
    } else {
        ProjectList(accountId, navigator, onOpen = { navigator.open(FirebaseProjectRoute(accountId, it)) })
    }
}

@Composable
private fun ProjectList(accountId: String, navigator: Navigator, onOpen: (String) -> Unit, selectedId: String? = null) {
    val viewModel = koinViewModel<ProjectListViewModel> { parametersOf(accountId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        ProjectListScreen(
            state,
            ProjectListActions(
                onOpen = {
                    viewModel.tap(AnalyticsButton.PROJECT)
                    onOpen(it)
                },
                onOpenSettings = {
                    viewModel.tap(AnalyticsButton.ACCOUNT_SETTINGS)
                    navigator.open(AccountSettingsRoute(accountId))
                },
                onRefresh = viewModel::refresh,
                failure = failureActions(viewModel, accountId, navigator, onRetry = viewModel::refresh),
            ),
            snackbar,
            selectedId = selectedId,
        )
    }
}
