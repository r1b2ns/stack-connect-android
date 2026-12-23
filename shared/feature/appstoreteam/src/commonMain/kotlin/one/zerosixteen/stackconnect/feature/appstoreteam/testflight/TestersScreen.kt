package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.catalog.BuildStates
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAvatar
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.BetaTesterModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.initials
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.add_tester
import one.zerosixteen.stackconnect.core.resources.android_add_testers_hint
import one.zerosixteen.stackconnect.core.resources.no_testers
import one.zerosixteen.stackconnect.core.resources.remove
import one.zerosixteen.stackconnect.core.resources.remove_from_this_group
import one.zerosixteen.stackconnect.core.resources.remove_tester
import one.zerosixteen.stackconnect.core.resources.resend
import one.zerosixteen.stackconnect.core.resources.search_testers
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.testers
import one.zerosixteen.stackconnect.core.resources.testers_0674
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ActionRow
import one.zerosixteen.stackconnect.feature.appstoreteam.common.FabSpace
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadedList
import one.zerosixteen.stackconnect.feature.appstoreteam.common.initialsOf
import one.zerosixteen.stackconnect.feature.appstoreteam.common.refreshMenu
import one.zerosixteen.stackconnect.feature.appstoreteam.users.remove
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun Testers(accountId: String, appId: String, groupId: String, onBack: () -> Unit) {
    val viewModel = koinViewModel<TestersViewModel> { parametersOf(accountId, appId, groupId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    FeatureScreen(viewModel, snackbar) {
        TestersScreen(
            state,
            snackbar,
            onBack,
            onAdd = viewModel::openAdd,
            onRemove = viewModel::askToRemove,
            onResend = viewModel::resend,
            onRefresh = viewModel::refresh,
        )
        state.prompt?.let { tester ->
            StackConfirmDialog(
                title = stringResource(Res.string.remove_tester),
                message = stringResource(Res.string.remove_from_this_group, tester.displayName),
                confirmText = stringResource(Res.string.remove),
                onConfirm = viewModel::confirmRemoval,
                onDismiss = viewModel::closePrompt,
                isDestructive = true,
            )
        }
        if (state.adds) {
            ScreenScope {
                if (state.group?.isInternalGroup == true) {
                    Members(accountId, groupId, viewModel::closeAdd)
                } else {
                    AddTester(accountId, groupId, viewModel::closeAdd)
                }
            }
        }
    }
}

@Composable
internal fun TestersScreen(
    state: TestersState,
    snackbar: StackSnackbarState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onRemove: (BetaTesterModel) -> Unit,
    onResend: (BetaTesterModel) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.testers_0674),
            subtitle = state.group?.name,
            onBack = onBack,
            menu = refreshMenu(onRefresh),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = stringResource(Res.string.syncing).takeIf { state.busyId != null },
    floatingActionButton = { if (state.canAdd) StackFab(stringResource(Res.string.add_tester), StackIcons.Add, onAdd) },
) { padding ->
    LoadedList(
        state.load,
        padding,
        onRefresh,
        empty = if (state.testers.isEmpty()) ({ NoTesters(it) }) else null,
        bottomSpace = FabSpace,
    ) {
        item(key = "search") { TesterSearch(state.testers) }
        item(key = "count") { StackSectionHeader(pluralStringResource(Res.plurals.testers, state.testers.size, state.testers.size)) }
        stackGroup(state.testers, key = { it.id }) { tester, position ->
            val remove = StackAction(stringResource(Res.string.remove), StackIcons.Delete, isDestructive = true) { onRemove(tester) }
            val resend = StackAction(stringResource(Res.string.resend), StackIcons.Send) { onResend(tester) }
            val isBusy = tester.id == state.busyId
            val menu = listOfNotNull(resend.takeIf { state.canResend && tester.state == INVITED }, remove.takeIf { state.canRemove })
            ActionRow(
                actions = if (isBusy) emptyList() else menu,
                swipe = remove,
                action = RowAction.None,
                position = position,
                name = tester.displayName,
                isBusy = isBusy,
                leading = { StackAvatar(tester.initials) },
                supporting = { TesterFacts(tester) },
            ) { Text(tester.displayName) }
        }
    }
}

private const val INVITED = "INVITED"

private val BetaTesterModel.initials: String get() = initialsOf(firstName, lastName, email)

@Composable
private fun TesterFacts(tester: BetaTesterModel) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
    tester.email?.takeIf { it != tester.displayName }?.let { Text(it) }
    StatusLabelLine(BuildStates.tester(tester.state))
}

@Composable
private fun NoTesters(modifier: Modifier) = StackEmptyState(
    stringResource(Res.string.no_testers),
    modifier,
    stringResource(Res.string.android_add_testers_hint),
    StackIcons.Group,
)

@Composable
private fun TesterSearch(testers: List<BetaTesterModel>) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_testers)) {
        val text = query.text.trim().toString()
        val found = StackSearch.filter(testers, text) { listOf(it.displayName, it.email) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = { it.id }) { tester ->
                    StackRow(leading = { StackAvatar(tester.initials) }, supporting = { TesterFacts(tester) }) { Text(tester.displayName) }
                }
            }
        }
    }
}

@StackScreenPreview
@Composable
private fun TestersPreview() = PreviewTheme {
    TestersScreen(
        TestersState(
            LoadState(hasContent = true),
            previewGroups[1],
            listOf(
                BetaTesterModel("1", "Ana", "Souza", "ana@example.com", state = "INSTALLED"),
                BetaTesterModel("2", null, null, "leo@example.com", state = "INVITED"),
                BetaTesterModel("3", "Mia", "Chen", "mia@example.com", state = "REVOKED"),
            ),
            canAdd = true,
            canRemove = true,
            canResend = true,
        ),
        rememberStackSnackbarState(),
        {},
        {},
        {},
        {},
        {},
    )
}

@StackScreenPreview
@Composable
private fun NoTestersPreview() = PreviewTheme {
    TestersScreen(
        TestersState(LoadState(hasContent = true), previewGroups[1], canAdd = true),
        rememberStackSnackbarState(),
        {},
        {},
        {},
        {},
        {},
    )
}
