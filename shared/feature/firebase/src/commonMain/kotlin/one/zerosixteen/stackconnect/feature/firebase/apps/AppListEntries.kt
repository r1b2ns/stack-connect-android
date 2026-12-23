package one.zerosixteen.stackconnect.feature.firebase.apps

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
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.feature.firebase.FirebaseAppRoute
import one.zerosixteen.stackconnect.feature.firebase.NewFirebaseAppRoute
import one.zerosixteen.stackconnect.feature.firebase.common.failureActions
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The apps of a project, beside the one that is open when the window is wide. */
@Composable
internal fun AppListPanes(accountId: String, projectId: String, navigator: Navigator) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(
            list = { selectedId, onOpen -> AppList(accountId, projectId, navigator, onOpen, selectedId) },
            detail = { id, onBack -> key(id) { ScreenScope { AppDetail(accountId, projectId, id, navigator, onBack) } } },
        )
    } else {
        AppList(accountId, projectId, navigator, onOpen = { navigator.open(FirebaseAppRoute(accountId, projectId, it)) })
    }
}

@Composable
private fun AppList(
    accountId: String,
    projectId: String,
    navigator: Navigator,
    onOpen: (String) -> Unit,
    selectedId: String? = null,
) {
    val viewModel = koinViewModel<AppListViewModel> { parametersOf(accountId, projectId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        AppListScreen(
            state,
            AppListActions(
                onOpen = {
                    viewModel.tap(AnalyticsButton.APP)
                    onOpen(it)
                },
                onAdd = {
                    viewModel.tap(AnalyticsButton.ADD)
                    navigator.open(NewFirebaseAppRoute(accountId, projectId))
                },
                onDelete = viewModel::delete,
                onRefresh = viewModel::refresh,
                failure = failureActions(viewModel, accountId, navigator, onRetry = viewModel::refresh),
            ),
            snackbar,
            selectedId = selectedId,
        )
    }
}
