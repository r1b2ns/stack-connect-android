package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.FilterField
import one.zerosixteen.stackconnect.core.catalog.UserRoles
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgressBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAvatar
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.files.KeepScreenOn
import one.zerosixteen.stackconnect.core.files.rememberFilePicker
import one.zerosixteen.stackconnect.core.model.TeamMemberModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.add_tester
import one.zerosixteen.stackconnect.core.resources.already_in_group
import one.zerosixteen.stackconnect.core.resources.android_import_running
import one.zerosixteen.stackconnect.core.resources.android_keep_importing
import one.zerosixteen.stackconnect.core.resources.android_remove_row
import one.zerosixteen.stackconnect.core.resources.android_rows_skipped
import one.zerosixteen.stackconnect.core.resources.android_stop
import one.zerosixteen.stackconnect.core.resources.android_stop_import
import one.zerosixteen.stackconnect.core.resources.android_stop_import_text
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.csv_columns_expected_in_order_name
import one.zerosixteen.stackconnect.core.resources.email_required
import one.zerosixteen.stackconnect.core.resources.first_name
import one.zerosixteen.stackconnect.core.resources.found_row_s
import one.zerosixteen.stackconnect.core.resources.import_csv
import one.zerosixteen.stackconnect.core.resources.import_testers
import one.zerosixteen.stackconnect.core.resources.invite
import one.zerosixteen.stackconnect.core.resources.last_name
import one.zerosixteen.stackconnect.core.resources.new_text
import one.zerosixteen.stackconnect.core.resources.no_app_store_connect_team_members_found
import one.zerosixteen.stackconnect.core.resources.no_team_members
import one.zerosixteen.stackconnect.core.resources.no_valid_rows
import one.zerosixteen.stackconnect.core.resources.search_by_name_email_or_role
import one.zerosixteen.stackconnect.core.resources.select_testers
import one.zerosixteen.stackconnect.core.resources.selected_f384
import one.zerosixteen.stackconnect.core.resources.the_selected_file_does_not_contain_any
import one.zerosixteen.stackconnect.feature.appstoreteam.common.PersonField
import one.zerosixteen.stackconnect.feature.appstoreteam.common.initialsOf
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** @param onClose gets what to tell, `null` when nothing was sent. */
@Composable
internal fun AddTester(accountId: String, groupId: String, onClose: (UiText?) -> Unit) {
    val viewModel = koinViewModel<AddTesterViewModel> { parametersOf(accountId, groupId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSending by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val scope = rememberCoroutineScope()
    val pick = rememberFilePicker { file -> scope.launch { viewModel.open(file.read(CSV_LIMIT)) } }
    LaunchedEffect(state.result) { state.result?.let(onClose) }
    FeatureScreen(viewModel, snackbar) {
        AddTesterDialog(
            state,
            viewModel.email,
            viewModel.firstName,
            viewModel.lastName,
            isSending,
            onInvite = viewModel::invite,
            onImport = {
                viewModel.tap(AnalyticsButton.IMPORT_FILE)
                pick()
            },
            onClose = {
                viewModel.tap(AnalyticsButton.CANCEL)
                onClose(null)
            },
        )
        state.import?.let { import ->
            TrackedScreen(AnalyticsScreen.CSV_TESTER_IMPORT) {
                ImportDialog(
                    import,
                    state.error,
                    onDrop = viewModel::drop,
                    onStart = viewModel::startImport,
                    onStop = viewModel::stopImport,
                    onClose = viewModel::closeImport,
                )
            }
        }
    }
}

private const val CSV_LIMIT = 2 * 1024 * 1024

@Composable
internal fun AddTesterDialog(
    state: AddTesterState,
    email: DraftField,
    firstName: DraftField,
    lastName: DraftField,
    isSending: Boolean,
    onInvite: () -> Unit,
    onImport: () -> Unit,
    onClose: () -> Unit,
) = StackFormDialog(
    stringResource(Res.string.add_tester),
    onClose,
    stringResource(Res.string.invite),
    onInvite,
    hasChanges = listOf(email, firstName, lastName).any { it.isChanged },
    isSaving = isSending,
) { padding ->
    StackFormColumn(padding) {
        state.error?.takeIf { state.import == null }?.let { StackInlineError(it.asString()) }
        PersonField(email, Res.string.email_required, isSending, KeyboardType.Email, ContentType.EmailAddress)
        PersonField(firstName, Res.string.first_name, isSending)
        PersonField(lastName, Res.string.last_name, isSending, imeAction = ImeAction.Done)
        StackButton(
            stringResource(Res.string.import_csv),
            onImport,
            Modifier.padding(top = Spacing.s),
            ButtonEmphasis.TONAL,
            icon = StackIcons.UploadFile,
            enabled = !isSending,
        )
        StackSectionFooter(stringResource(Res.string.csv_columns_expected_in_order_name))
    }
}

/** Who is in the file. Closing it while it invites asks first. */
@Composable
internal fun ImportDialog(
    import: TesterImport,
    error: UiText?,
    onDrop: (TesterRow) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onClose: () -> Unit,
) {
    var asksToStop by remember { mutableStateOf(false) }
    val done = import.done
    if (done != null) KeepScreenOn()
    StackFormDialog(
        stringResource(Res.string.import_testers),
        { if (done == null) onClose() else asksToStop = true },
        stringResource(Res.string.invite).takeIf { import.new.isNotEmpty() },
        onStart,
        hasChanges = false,
        isSaving = done != null,
        isNested = true,
    ) { padding ->
        if (import.rows.isEmpty()) {
            StackEmptyState(
                stringResource(Res.string.no_valid_rows),
                Modifier.padding(padding),
                stringResource(Res.string.the_selected_file_does_not_contain_any),
                StackIcons.Description,
            )
            return@StackFormDialog
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
            error?.let { item(key = "error") { StackInlineError(it.asString(), Modifier.padding(horizontal = screenMargin())) } }
            if (done != null) item(key = "progress") { ImportProgress(done, import.new.size) }
            item(key = "count") {
                val found = stringResource(Res.string.found_row_s, import.rows.size)
                StackSectionHeader("$found · ${stringResource(Res.string.new_text, import.new.size)}")
            }
            stackGroup(
                import.rows,
                key = { it.key },
            ) { row, position -> ImportRow(row, position, row.key in import.known, done == null, onDrop) }
            if (import.new.size < import.rows.size) {
                item(key = "note") { StackSectionFooter(stringResource(Res.string.android_rows_skipped)) }
            }
        }
    }
    if (asksToStop && done != null) {
        StackConfirmDialog(
            title = stringResource(Res.string.android_stop_import),
            message = stringResource(Res.string.android_stop_import_text),
            confirmText = stringResource(Res.string.android_stop),
            onConfirm = {
                asksToStop = false
                onStop()
            },
            onDismiss = { asksToStop = false },
            dismissText = stringResource(Res.string.android_keep_importing),
        )
    }
}

@Composable
private fun ImportProgress(done: Int, total: Int) = Column(Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s)) {
    Text(
        stringResource(Res.string.android_import_running, minOf(done + 1, total), total),
        Modifier.padding(bottom = Spacing.s).semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium,
    )
    StackProgressBar(done / total.coerceAtLeast(1).toFloat())
}

@Composable
private fun ImportRow(row: TesterRow, position: RowPosition, isKnown: Boolean, canDrop: Boolean, onDrop: (TesterRow) -> Unit) = StackRow(
    position = position,
    enabled = !isKnown,
    leading = { StackAvatar(initialsOf(row.firstName, row.lastName, row.email)) },
    trailing = {
        StackIconButton(
            StackIcons.Close,
            stringResource(Res.string.android_remove_row, row.displayName),
            { onDrop(row) },
            enabled = canDrop,
        )
    },
    supporting = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            if (row.email != row.displayName) Text(row.email)
            if (isKnown) Text(stringResource(Res.string.already_in_group))
        }
    },
    name = row.displayName,
) { Text(row.displayName) }

/** @param onClose gets what to tell, `null` when nothing was sent. */
@Composable
internal fun Members(accountId: String, groupId: String, onClose: (UiText?) -> Unit) {
    val viewModel = koinViewModel<MembersViewModel> { parametersOf(accountId, groupId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSending by viewModel.isWriting.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(state.result) { state.result?.let(onClose) }
    FeatureScreen(viewModel, snackbar) {
        MembersDialog(state, isSending, viewModel::toggle, viewModel::invite, viewModel::load) {
            viewModel.tap(AnalyticsButton.CANCEL)
            onClose(null)
        }
    }
}

@Composable
internal fun MembersDialog(
    state: MembersState,
    isSending: Boolean,
    onToggle: (String) -> Unit,
    onInvite: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) = StackFormDialog(
    stringResource(Res.string.select_testers),
    onClose,
    stringResource(Res.string.invite).takeIf { state.members.any { !it.isInGroup } },
    onInvite,
    hasChanges = state.selected.isNotEmpty(),
    isSaving = isSending,
) { padding ->
    when {
        state.isLoading -> StackLoading(Modifier.padding(padding))

        state.error != null -> StackErrorState(state.error.asString(), Modifier.padding(padding), onRetry)

        state.members.isEmpty() -> StackEmptyState(
            stringResource(Res.string.no_team_members),
            Modifier.padding(padding),
            stringResource(Res.string.no_app_store_connect_team_members_found),
            StackIcons.Group,
        )

        else -> MemberList(state, isSending, padding, onToggle)
    }
}

@Composable
private fun MemberList(state: MembersState, isSending: Boolean, padding: PaddingValues, onToggle: (String) -> Unit) {
    val query = rememberTextFieldState()
    val text = query.text.trim().toString()
    val rows = state.members.map { row -> row to row.member.roles.map { UserRoles.name(it).asString() } }
    val found = StackSearch.filter(rows, text) { (row, roles) -> listOf(row.member.displayName, row.member.username) + roles }
    TrackSearch(text, found.size)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
        item(key = "search") {
            FilterField(
                query,
                stringResource(Res.string.search_by_name_email_or_role),
                Modifier.fillMaxWidth().padding(horizontal = screenMargin()),
            )
        }
        item(key = "count") { StackSectionFooter(stringResource(Res.string.selected_f384, state.selected.size)) }
        state.failure?.let { item(key = "failure") { StackInlineError(it.asString(), Modifier.padding(horizontal = screenMargin())) } }
        if (found.isEmpty()) item(key = "none") { StackNoResults(text) }
        stackGroup(found, key = { (row, _) -> row.member.id }) { (row, roles), position ->
            StackCheckRow(
                row.member.displayName,
                row.member.id in state.selected,
                { onToggle(row.member.id) },
                subtitle = listOfNotNull(row.member.username, roles.joinToString(", ").ifEmpty { null }).joinToString("\n"),
                note = stringResource(Res.string.already_in_group).takeIf { row.isInGroup },
                enabled = !isSending && !row.isInGroup,
                position = position,
            )
        }
    }
}

// Previews

@StackScreenPreview
@Composable
private fun AddTesterPreview() = PreviewTheme {
    AddTesterDialog(AddTesterState(), DraftField("ana@example.com"), DraftField(), DraftField(), isSending = false, {}, {}, {})
}

@StackScreenPreview
@Composable
private fun ImportPreview() = PreviewTheme {
    val rows = listOf(
        TesterRow("Ana", "Souza", "ana@example.com"),
        TesterRow("Leo", "Park", "leo@example.com"),
        TesterRow("", "", "mia@example.com"),
    )
    ImportDialog(TesterImport(rows, setOf("leo@example.com"), done = 1), null, {}, {}, {}, {})
}

@StackScreenPreview
@Composable
private fun MembersPreview() = PreviewTheme {
    MembersDialog(
        MembersState(
            isLoading = false,
            members = listOf(
                MemberRow(TeamMemberModel("1", "Ana", "Souza", "ana@northwind.example", listOf("ADMIN")), isInGroup = true),
                MemberRow(
                    TeamMemberModel("2", "Leo", "Park", "leo@northwind.example", listOf("DEVELOPER", "MARKETING")),
                    isInGroup = false,
                ),
            ),
            selected = setOf("2"),
        ),
        isSending = false,
        {},
        {},
        {},
        {},
    )
}
