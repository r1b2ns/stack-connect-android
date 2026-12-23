package one.zerosixteen.stackconnect.feature.authenticator.add

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackErrorShown
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIssuerTile
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.already_added
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.authenticator
import one.zerosixteen.stackconnect.core.resources.codes_found
import one.zerosixteen.stackconnect.core.resources.import_codes
import one.zerosixteen.stackconnect.core.resources.import_from_bitwarden
import one.zerosixteen.stackconnect.core.resources.import_from_google_authenticator
import one.zerosixteen.stackconnect.core.resources.imported_codes_go_to_other_services_link
import one.zerosixteen.stackconnect.core.resources.no_codes_can_be_imported
import one.zerosixteen.stackconnect.core.resources.select_all
import one.zerosixteen.stackconnect.core.resources.select_none
import one.zerosixteen.stackconnect.core.resources.skipped
import one.zerosixteen.stackconnect.core.resources.unnamed_code
import one.zerosixteen.stackconnect.core.security.ProtectedWindow
import one.zerosixteen.stackconnect.feature.authenticator.imports.ImportSource
import one.zerosixteen.stackconnect.feature.authenticator.imports.SkippedEntry
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal class ImportPreviewActions(
    val onClose: () -> Unit = {},
    val onToggle: (Int) -> Unit = {},
    val onToggleAll: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onProblemClosed: () -> Unit = {},
)

@Composable
internal fun ImportPreviewScreen(source: ImportSource, state: ImportPreviewState, actions: ImportPreviewActions, isNested: Boolean) {
    StackFormDialog(
        stringResource(
            when (source) {
                ImportSource.GOOGLE_AUTHENTICATOR -> Res.string.import_from_google_authenticator
                ImportSource.BITWARDEN -> Res.string.import_from_bitwarden
            },
        ),
        actions.onClose,
        confirmText = null,
        onConfirm = {},
        hasChanges = false,
        isNested = isNested,
        bottomBar = {
            if (state.rows.isNotEmpty()) {
                StackFlowActions(
                    pluralStringResource(Res.plurals.import_codes, state.selected.size, state.selected.size),
                    actions.onSave,
                    isPrimaryBusy = state.isSaving,
                    isPrimaryEnabled = state.selected.isNotEmpty(),
                )
            }
        },
    ) { padding ->
        ProtectedWindow()
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))
            else -> FoundCodes(state, actions, padding)
        }
        state.problem?.let {
            TrackErrorShown(it.toString(), AnalyticsErrorPresentation.INLINE, AnalyticsErrorCategory.STORAGE)
            StackErrorDialog(stringResource(Res.string.authenticator), it.asString(), actions.onProblemClosed)
        }
    }
}

@Composable
private fun FoundCodes(state: ImportPreviewState, actions: ImportPreviewActions, padding: PaddingValues) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item { FoundHeader(state, actions.onToggleAll) }
        if (state.selectable.isEmpty()) item { StackPlaceholderRow(stringResource(Res.string.no_codes_can_be_imported)) }
        stackGroup(state.rows.withIndex().toList()) { (index, row), position ->
            StackCheckRow(
                row.name.ifEmpty { stringResource(Res.string.unnamed_code) },
                index in state.selected,
                { actions.onToggle(index) },
                subtitle = row.detail,
                note = if (row.isAdded) stringResource(Res.string.already_added) else null,
                leading = { StackIssuerTile(row.name, size = Spacing.xxl) },
                enabled = !row.isAdded && !state.isSaving,
                position = position,
            )
        }
        if (state.rows.isNotEmpty()) item { StackSectionFooter(stringResource(Res.string.imported_codes_go_to_other_services_link)) }
        if (state.skipped.isNotEmpty()) {
            item { StackSectionHeader(stringResource(Res.string.skipped)) }
            stackGroup(state.skipped) { entry, position ->
                StackListRow(
                    entry.name.ifEmpty { stringResource(Res.string.unnamed_code) },
                    subtitle = entry.reason.text.asString(),
                    position = position,
                )
            }
        }
    }
}

@Composable
private fun FoundHeader(state: ImportPreviewState, onToggleAll: () -> Unit) {
    val toggle: (@Composable () -> Unit)? = if (state.selectable.size > 1) {
        {
            StackButton(
                stringResource(if (state.isEverythingSelected) Res.string.select_none else Res.string.select_all),
                onToggleAll,
                emphasis = ButtonEmphasis.TEXT,
                enabled = !state.isSaving,
            )
        }
    } else {
        null
    }
    StackSectionHeader(stringResource(Res.string.codes_found), action = toggle)
}

@Composable
private fun PreviewImport(state: ImportPreviewState) =
    PreviewTheme { ImportPreviewScreen(ImportSource.BITWARDEN, state, ImportPreviewActions(), isNested = true) }

@StackScreenPreview
@Composable
private fun ImportPreviewPreview() = PreviewImport(
    ImportPreviewState(
        isLoading = false,
        rows = listOf(
            ImportRow("Northwind ID", "dana@northwind.example", isAdded = true),
            ImportRow("Repovale", "dana-whitfield", isAdded = false),
            ImportRow("Basalt Cloud", "", isAdded = false),
        ),
        selected = setOf(1),
        skipped = listOf(
            SkippedEntry("Kestrel Console", SkippedEntry.Reason.CounterBased),
            SkippedEntry("", SkippedEntry.Reason.NoValidKey),
        ),
    ),
)

@StackScreenPreview
@Composable
private fun NothingToImportPreview() = PreviewImport(
    ImportPreviewState(isLoading = false, skipped = listOf(SkippedEntry("Kestrel Console", SkippedEntry.Reason.Algorithm("MD5")))),
)
