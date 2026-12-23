package one.zerosixteen.stackconnect.feature.code.merge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsText
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.feature.code.common.CodeScreen
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.ScreenScope
import one.zerosixteen.stackconnect.feature.code.common.updateToken
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** @param onMerged the pull request is done with: back to the list. */
@Composable
internal fun Merge(target: RepositoryRef, number: Int, navigator: Navigator, onClose: () -> Unit, onMerged: () -> Unit) = ScreenScope {
    val viewModel = koinViewModel<MergeViewModel> { parametersOf(target, number) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepsText(viewModel.title, viewModel.body, viewModel.bypassReason)
    val snackbar = rememberStackSnackbarState()
    CodeScreen(viewModel, snackbar, navigator) {
        MergeScreen(
            state,
            MergeFields(viewModel.title, viewModel.body, viewModel.bypassReason),
            MergeActions(
                onClose = onClose,
                onLeave = onMerged,
                onMethod = viewModel::setMethod,
                onBypass = viewModel::setBypasses,
                onDeleteBranch = viewModel::setDeletesBranch,
                onCheck = viewModel::checkReason,
                onMerge = viewModel::merge,
                onReload = viewModel::reload,
                onDismissHeadChanged = viewModel::dismissHeadChanged,
                onRetry = viewModel::reload,
                onUpdateToken = { navigator.updateToken(target.accountId) },
            ),
            snackbar,
        )
    }
}
