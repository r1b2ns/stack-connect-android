package one.zerosixteen.stackconnect.feature.code.refs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.flow.filter
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_choose_branch
import one.zerosixteen.stackconnect.core.resources.android_code_release_choose_tag
import one.zerosixteen.stackconnect.core.resources.code_branches_empty
import one.zerosixteen.stackconnect.core.resources.code_branches_search
import one.zerosixteen.stackconnect.core.resources.code_new_tag_from_branch
import one.zerosixteen.stackconnect.core.resources.code_tags_empty
import one.zerosixteen.stackconnect.core.resources.code_tags_search
import one.zerosixteen.stackconnect.core.resources.loading
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.shortSha
import org.jetbrains.compose.resources.stringResource

/** The branch of a form, with the commit it is at. A tap opens every branch. */
@Composable
internal fun BranchField(
    branches: Part<List<RefRow>>,
    selected: RefRow?,
    onSelect: (RefRow) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    StackListRow(
        stringResource(Res.string.code_new_tag_from_branch),
        modifier,
        subtitle = selected?.let { listOfNotNull(it.name, it.sha?.shortSha).joinToString(" · ") }
            ?: stringResource(if (branches.isLoading) Res.string.loading else Res.string.android_choose_branch),
        leading = { StackIcon(StackIcons.GitBranch, contentDescription = null) },
        trailing = { StackIcon(StackIcons.ExpandMore, contentDescription = null) },
        onClick = { isOpen = true },
        enabled = enabled && branches.value != null,
        position = RowPosition(0, 1),
    )
    if (isOpen) {
        BranchPickerDialog(branches.value.orEmpty(), selected?.reference, onSelect = {
            isOpen = false
            onSelect(it)
        }, onDismiss = { isOpen = false })
    }
}

/**
 * Every branch, or every tag, to pick one.
 *
 * @param isNested it opens over another dialog.
 * @param noneText for a choice that can be left out.
 */
@Composable
internal fun BranchPickerDialog(
    rows: List<RefRow>,
    selected: CodeRef?,
    onSelect: (RefRow) -> Unit,
    onDismiss: () -> Unit,
    isNested: Boolean = true,
    isOfTags: Boolean = false,
    noneText: String? = null,
    onNone: () -> Unit = {},
) = StackFormDialog(
    stringResource(if (isOfTags) Res.string.android_code_release_choose_tag else Res.string.android_choose_branch),
    onClose = onDismiss,
    confirmText = null,
    onConfirm = {},
    hasChanges = false,
    isNested = isNested,
) { padding ->
    BranchChoices(rows, selected, onSelect, padding, isOfTags) {
        if (noneText != null) {
            StackRadioRow(noneText, selected == null, onNone, Modifier.padding(bottom = Spacing.m), position = RowPosition(0, 1))
        }
    }
}

/** A search over radio-like rows. The branches can be thousands: the list is lazy. */
@Composable
internal fun BranchChoices(
    rows: List<RefRow>,
    selected: CodeRef?,
    onSelect: (RefRow) -> Unit,
    padding: PaddingValues,
    isOfTags: Boolean = false,
    first: @Composable () -> Unit = {},
) {
    val query = rememberTextFieldState()
    val text = query.text.trim().toString()
    val found = if (text.isEmpty()) rows else rows.filter { it.matches(text) }
    TrackSearch(text, found.size)
    Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
        StackTextField(
            query,
            stringResource(if (isOfTags) Res.string.code_tags_search else Res.string.code_branches_search),
            Modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = Spacing.s),
            maxLines = 1,
            leading = { StackIcon(StackIcons.Search, contentDescription = null) },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        )
        if (found.isEmpty()) {
            if (text.isEmpty()) {
                StackEmptyState(
                    stringResource(if (isOfTags) Res.string.code_tags_empty else Res.string.code_branches_empty),
                    icon = if (isOfTags) StackIcons.Sell else StackIcons.GitBranch,
                )
            } else {
                StackNoResults(text)
            }
        }
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = Spacing.xl)) {
            if (text.isEmpty()) item(key = "first of all") { first() }
            stackGroup(found, key = RefRow::name) { row, position ->
                RefItem(row, row.reference == selected, { onSelect(row) }, position = position)
            }
        }
    }
}
