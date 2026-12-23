package one.zerosixteen.stackconnect.feature.authenticator.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackBackHandler
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCountdownRing
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFab
import one.zerosixteen.stackconnect.core.designsystem.component.StackFieldsDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackOneTimeCode
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgressRing
import one.zerosixteen.stackconnect.core.designsystem.component.StackReorderHandle
import one.zerosixteen.stackconnect.core.designsystem.component.StackReorderState
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackReorderState
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.stackReorderItem
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIssuerTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers
import one.zerosixteen.stackconnect.core.navigation.OnTabReselected
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.account
import one.zerosixteen.stackconnect.core.resources.add_code
import one.zerosixteen.stackconnect.core.resources.add_the_two_factor_codes_you_use_to_sign
import one.zerosixteen.stackconnect.core.resources.android_more_options
import one.zerosixteen.stackconnect.core.resources.android_move_item
import one.zerosixteen.stackconnect.core.resources.android_reorder_codes
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.authenticator
import one.zerosixteen.stackconnect.core.resources.authenticator_settings
import one.zerosixteen.stackconnect.core.resources.copy_code
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delete_code
import one.zerosixteen.stackconnect.core.resources.delete_this_code
import one.zerosixteen.stackconnect.core.resources.details
import one.zerosixteen.stackconnect.core.resources.enter_setup_key
import one.zerosixteen.stackconnect.core.resources.linked_to_your_accounts
import one.zerosixteen.stackconnect.core.resources.new_codes_in_s
import one.zerosixteen.stackconnect.core.resources.no_codes_yet
import one.zerosixteen.stackconnect.core.resources.now_widget_move_down
import one.zerosixteen.stackconnect.core.resources.now_widget_move_up
import one.zerosixteen.stackconnect.core.resources.other_services
import one.zerosixteen.stackconnect.core.resources.rename
import one.zerosixteen.stackconnect.core.resources.rename_code
import one.zerosixteen.stackconnect.core.resources.required
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.scan_qr_code
import one.zerosixteen.stackconnect.core.resources.search_codes
import one.zerosixteen.stackconnect.core.resources.service
import one.zerosixteen.stackconnect.core.resources.you_wont_be_able_to_sign_in_to_with_this
import one.zerosixteen.stackconnect.core.resources.your_codes_couldnt_be_read_from_the
import one.zerosixteen.stackconnect.feature.authenticator.otp.Countdown
import one.zerosixteen.stackconnect.feature.authenticator.otp.LiveCode
import one.zerosixteen.stackconnect.feature.authenticator.otp.live
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** What the list can do. The codes of this second come on their own, so that only they are drawn again. */
internal class CodesActions(
    val onOpen: (String) -> Unit = {},
    val onCopy: (String) -> Unit = {},
    val onRename: (id: String, service: String, account: String) -> Unit = { _, _, _ -> },
    val onDelete: (String) -> Unit = {},
    val onMove: (from: String, to: String) -> Unit = { _, _ -> },
    val onSaveOrder: () -> Unit = {},
    val onAdd: () -> Unit = {},
    val onScan: () -> Unit = {},
    val onEnterKey: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
)

/** @param selectedId the code open in the pane beside the list. */
@Composable
internal fun CodesScreen(
    state: CodesState,
    live: () -> LiveCodes,
    actions: CodesActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
) {
    val list = rememberLazyListState()
    var isReordering by rememberSaveable { mutableStateOf(false) }
    var renamedId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletedId by rememberSaveable { mutableStateOf<String?>(null) }
    val showsReordering = isReordering && state.rows.size > 1 && !state.isLocked
    val showsRows = state.rows.isNotEmpty()

    OnTabReselected { list.animateScrollToItem(0) }
    StackBackHandler(isEnabled = showsReordering) { isReordering = false }
    StackScaffold(
        topBar = { behavior ->
            if (showsReordering) {
                StackTopAppBar(
                    stringResource(Res.string.android_reorder_codes),
                    onBack = { isReordering = false },
                    scrollBehavior = behavior,
                )
            } else {
                StackLargeTopAppBar(
                    stringResource(Res.string.authenticator),
                    behavior,
                    menu = listOf(
                        listOfNotNull(
                            StackAction(stringResource(Res.string.android_reorder_codes), StackIcons.SwapVert) { isReordering = true }
                                .takeIf { state.rows.size > 1 && !state.isLocked },
                            StackAction(
                                stringResource(Res.string.authenticator_settings),
                                StackIcons.Settings,
                                onClick = actions.onOpenSettings,
                            ),
                        ),
                    ),
                )
            }
        },
        modifier = modifier,
        kind = if (showsReordering) ScreenKind.DETAIL else ScreenKind.TOP_LEVEL,
        snackbar = snackbar,
        floatingActionButton = {
            // An empty list has its own buttons for it.
            if (showsRows && !showsReordering && !state.isLocked) {
                StackFab(
                    stringResource(Res.string.add_code),
                    StackIcons.Add,
                    actions.onAdd,
                    isExtended = !list.canScrollBackward || list.lastScrolledBackward,
                )
            }
        },
    ) { padding ->
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))

            state.cannotRead != null -> StackErrorState(state.cannotRead.asString(), Modifier.padding(padding), actions.onRetry)

            !showsRows -> NoCodes(actions, Modifier.padding(padding))

            else -> CodeList(
                state,
                live,
                actions,
                RowOptions(selectedId, showsReordering, onRename = { renamedId = it }, onDelete = { deletedId = it }),
                list,
                padding,
            )
        }
    }
    state.rows.firstOrNull { it.id == renamedId }?.let { row ->
        RenameDialog(
            row,
            onSave = { service, account ->
                renamedId = null
                actions.onRename(row.id, service, account)
            },
            onDismiss = { renamedId = null },
        )
    }
    state.rows.firstOrNull { it.id == deletedId }?.let { row ->
        DeleteCodeDialog(
            row.name,
            onDelete = {
                deletedId = null
                actions.onDelete(row.id)
            },
            onDismiss = { deletedId = null },
        )
    }
}

@Composable
private fun NoCodes(actions: CodesActions, modifier: Modifier) {
    StackEmptyState(
        title = stringResource(Res.string.no_codes_yet),
        modifier = modifier,
        message = stringResource(Res.string.add_the_two_factor_codes_you_use_to_sign),
        icon = StackIcons.ShieldLock,
        actionText = stringResource(Res.string.scan_qr_code),
        onAction = actions.onScan,
    ) {
        StackButton(stringResource(Res.string.enter_setup_key), actions.onEnterKey, emphasis = ButtonEmphasis.TEXT)
    }
}

private class RowOptions(
    val selectedId: String?,
    val isReordering: Boolean,
    val onRename: (String) -> Unit,
    val onDelete: (String) -> Unit,
)

@Composable
private fun CodeList(
    state: CodesState,
    live: () -> LiveCodes,
    actions: CodesActions,
    options: RowOptions,
    list: LazyListState,
    padding: PaddingValues,
) {
    val haptics = LocalHapticFeedback.current
    val reorder = rememberStackReorderState(
        list,
        canMove = { from, to -> from is String && to is String && state.canSwap(from, to) },
        onMove = { from, to ->
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            actions.onMove(from as String, to as String)
        },
        onDrop = actions.onSaveOrder,
    )
    LazyColumn(Modifier.fillMaxSize(), list, padding.withExtra(bottom = ROOM_FOR_BUTTON)) {
        if (!options.isReordering) {
            item(key = "search", contentType = "search") { CodeSearch(state, live, actions, options) }
        }
        item(key = "countdown", contentType = "countdown") { SharedCountdown(live) }
        val sections = listOf(
            Res.string.linked_to_your_accounts to state.linked,
            Res.string.other_services to state.others,
        ).filter { it.second.isNotEmpty() }
        sections.forEach { (title, rows) ->
            if (state.isGrouped) item(key = title.key, contentType = "header") { StackSectionHeader(stringResource(title)) }
            stackGroup(rows, key = CodeRow::id) { row, position ->
                CodeListRow(
                    row,
                    live,
                    actions,
                    options,
                    Modifier.stackReorderItem(reorder, row.id),
                    position,
                    handle = if (options.isReordering) ({ MoveHandle(reorder, row, state, actions) }) else null,
                )
            }
        }
    }
}

@Composable
private fun MoveHandle(reorder: StackReorderState, row: CodeRow, state: CodesState, actions: CodesActions) {
    fun step(label: String, icon: DrawableResource, step: Int): StackAction {
        val target = state.neighbour(row.id, step)
        return StackAction(label, icon, isEnabled = target != null) {
            if (target != null) {
                actions.onMove(row.id, target)
                actions.onSaveOrder()
            }
        }
    }
    StackReorderHandle(
        reorder,
        row.id,
        stringResource(Res.string.android_move_item, row.name),
        listOf(
            step(stringResource(Res.string.now_widget_move_up), StackIcons.ArrowUpward, -1),
            step(stringResource(Res.string.now_widget_move_down), StackIcons.ArrowDownward, 1),
        ),
    )
}

@Composable
private fun CodeSearch(state: CodesState, live: () -> LiveCodes, actions: CodesActions, options: RowOptions) {
    val query = rememberTextFieldState()
    StackSearchBar(query, stringResource(Res.string.search_codes)) { close ->
        val text = query.text.toString()
        val found = StackSearch.filter(state.rows, text) { listOf(it.service, it.account, it.linkedName) }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                stackGroup(found, key = CodeRow::id) { row, _ ->
                    CodeListRow(
                        row,
                        live,
                        CodesActions(
                            onOpen = {
                                close()
                                actions.onOpen(it)
                            },
                            onCopy = actions.onCopy,
                        ),
                        options,
                    )
                }
            }
        }
    }
}

/** When most codes change. A code with another period has its own ring. */
@Composable
private fun SharedCountdown(live: () -> LiveCodes) {
    val shared = live().shared ?: return
    val color = if (shared.isEnding) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        // Not a live region: TalkBack would count along.
        Modifier.fillMaxWidth().padding(horizontal = screenMargin()).padding(top = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StackProgressRing(shared.progress, shared.isEnding)
        Text(
            stringResource(Res.string.new_codes_in_s, shared.secondsLeft),
            style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
            color = color,
        )
    }
}

@Composable
private fun CodeListRow(
    row: CodeRow,
    live: () -> LiveCodes,
    actions: CodesActions,
    options: RowOptions,
    modifier: Modifier = Modifier,
    position: RowPosition? = null,
    handle: (@Composable () -> Unit)? = null,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val code = live().codes[row.id]
    Box(modifier) {
        StackRow(
            action = if (options.isReordering) {
                RowAction.None
            } else {
                RowAction.Click(options.selectedId?.let { it == row.id }) { actions.onOpen(row.id) }
            },
            position = position,
            name = row.name,
            leading = { StackIssuerTile(row.name) },
            trailing = handle ?: {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (code != null && row.period != live().shared?.period) {
                        code.countdown.run { StackCountdownRing(progress, secondsLeft, isEnding) }
                    }
                    StackCopyButton({ actions.onCopy(row.id) }, label = stringResource(Res.string.copy_code))
                }
            },
            supporting = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    row.detail?.let { Text(it) }
                    row.linkedName?.let { StackTag(it, icon = StackIcons.Link) }
                    if (code != null) StackOneTimeCode(code.text, isEnding = code.countdown.isEnding, isHidden = code.isHidden)
                }
            },
            onLongClick = { isMenuOpen = true },
            onLongClickLabel = stringResource(Res.string.android_more_options),
        ) { Text(row.name) }
        // Under the text of the row, not at the edge of the window.
        Box(Modifier.align(Alignment.BottomStart).padding(start = screenMargin() + Spacing.l)) {
            StackMenu(
                isMenuOpen,
                onDismiss = { isMenuOpen = false },
                listOf(
                    listOf(
                        StackAction(stringResource(Res.string.copy_code), StackIcons.ContentCopy) { actions.onCopy(row.id) },
                        StackAction(stringResource(Res.string.details), StackIcons.Info) { actions.onOpen(row.id) },
                        StackAction(stringResource(Res.string.rename), StackIcons.Edit) { options.onRename(row.id) },
                    ),
                    listOf(
                        StackAction(
                            stringResource(Res.string.delete),
                            StackIcons.Delete,
                            isDestructive = true,
                        ) { options.onDelete(row.id) },
                    ),
                ),
            )
        }
    }
}

@Composable
private fun RenameDialog(row: CodeRow, onSave: (service: String, account: String) -> Unit, onDismiss: () -> Unit) {
    val service = rememberTextFieldState(row.service)
    val account = rememberTextFieldState(row.account)
    var isMissing by rememberSaveable { mutableStateOf(false) }
    val required = stringResource(Res.string.required)
    val save = {
        isMissing = service.text.isBlank()
        if (!isMissing) onSave(service.text.toString(), account.text.toString())
    }
    StackFieldsDialog(stringResource(Res.string.rename_code), stringResource(Res.string.save), save, onDismiss) {
        StackTextField(
            service,
            stringResource(Res.string.service),
            errorText = required.takeIf { isMissing && service.text.isBlank() },
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )
        StackTextField(
            account,
            stringResource(Res.string.account),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
            onImeAction = save,
        )
    }
}

@Composable
internal fun DeleteCodeDialog(name: String, onDelete: () -> Unit, onDismiss: () -> Unit) = StackConfirmDialog(
    title = stringResource(Res.string.delete_this_code),
    message = stringResource(Res.string.you_wont_be_able_to_sign_in_to_with_this, name),
    confirmText = stringResource(Res.string.delete_code),
    onConfirm = onDelete,
    onDismiss = onDismiss,
    isDestructive = true,
)

/** The last row can scroll out from under the floating button. */
private val ROOM_FOR_BUTTON = Spacing.xxxl * 2

// Previews

internal val previewRows = listOf(
    CodeRow("1", "Northwind ID", "dana@northwind.example", "Northwind Studio", 30),
    CodeRow("2", "Repovale", "dana-whitfield", null, 30),
    CodeRow("3", "Basalt Cloud", "ops@northwind.example", null, 60),
)

internal val previewLive = LiveCodes(
    mapOf(
        "1" to LiveCode("123456", isHidden = false, Countdown(21, 30)),
        "2" to LiveCode("987654", isHidden = false, Countdown(21, 30)),
        "3" to LiveCode("12345678", isHidden = false, Countdown(4, 60)),
    ),
    Countdown(21, 30),
)

@Composable
private fun PreviewCodes(state: CodesState, live: LiveCodes = previewLive) =
    PreviewTheme { CodesScreen(state, { live }, CodesActions(), rememberStackSnackbarState()) }

@StackScreenPreview
@Composable
private fun CodesPreview() = PreviewCodes(CodesState(isLoading = false, rows = previewRows))

@StackScreenPreview
@Composable
private fun HiddenCodesPreview() = PreviewCodes(
    CodesState(isLoading = false, rows = previewRows, isGrouped = false),
    LiveCodes(previewLive.codes.mapValues { it.value.copy(isHidden = true, countdown = Countdown(3, 30)) }, Countdown(3, 30)),
)

@StackScreenPreview
@Composable
private fun NoCodesPreview() = PreviewCodes(CodesState(isLoading = false))

@StackScreenPreview
@Composable
private fun LoadingCodesPreview() = PreviewCodes(CodesState())

@StackScreenPreview
@Composable
private fun UnreadableCodesPreview() =
    PreviewCodes(CodesState(isLoading = false, cannotRead = UiText.of(Res.string.your_codes_couldnt_be_read_from_the)))

@StackScreenPreview
@Composable
private fun RenameCodePreview() = PreviewTheme { RenameDialog(previewRows[0], { _, _ -> }, {}) }
