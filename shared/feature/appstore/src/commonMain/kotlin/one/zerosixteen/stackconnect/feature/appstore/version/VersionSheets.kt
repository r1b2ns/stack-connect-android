package one.zerosixteen.stackconnect.feature.appstore.version

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import one.zerosixteen.stackconnect.core.catalog.ReleaseType
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackDateDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTimeDialog
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.AppStoreLocalizationModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_date_in_past
import one.zerosixteen.stackconnect.core.resources.android_release_time
import one.zerosixteen.stackconnect.core.resources.android_saved_date_unknown
import one.zerosixteen.stackconnect.core.resources.app_store_version_release
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.cancel
import one.zerosixteen.stackconnect.core.resources.empty_c6c0
import one.zerosixteen.stackconnect.core.resources.release_date
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.search_languages
import one.zerosixteen.stackconnect.feature.appstore.common.FilterField
import one.zerosixteen.stackconnect.feature.appstore.common.asDate
import one.zerosixteen.stackconnect.feature.appstore.common.asTime
import one.zerosixteen.stackconnect.feature.appstore.common.languageName
import org.jetbrains.compose.resources.stringResource
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

@Composable
internal fun LanguageSheet(
    title: String,
    texts: List<AppStoreLocalizationModel>,
    onPick: (AppStoreLocalizationModel) -> Unit,
    onClose: () -> Unit,
) = StackBottomSheet(onClose, title = title) {
    val query = rememberTextFieldState()
    val named = remember(texts) { texts.map { it to languageName(it.locale) }.sortedBy { (_, name) -> name } }
    if (texts.size > SEARCHABLE) {
        FilterField(query, stringResource(Res.string.search_languages), Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s))
    }
    val text = query.text.trim().toString()
    val found = StackSearch.filter(named, text) { (localization, name) -> listOf(name, localization.locale) }
    TrackSearch(text, found.size)
    if (found.isEmpty()) StackNoResults(text)
    found.forEach { (localization, name) ->
        StackListRow(name, subtitle = localization.locale.takeIf { it != name }, onClick = { onPick(localization) })
    }
}

@Composable
internal fun TextEditorDialog(editor: TextEditor, isSaving: Boolean, onSave: () -> Unit, onClose: () -> Unit) = StackFormDialog(
    stringResource(editor.text.title),
    onClose,
    stringResource(Res.string.save).takeIf { !editor.isReadOnly },
    onSave,
    hasChanges = !editor.isReadOnly && editor.field.isChanged,
    isSaving = isSaving,
) { padding ->
    StackFormColumn(padding) {
        Text(
            languageName(editor.localization.locale),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        editor.failure?.let { StackInlineError(it.asString()) }
        if (editor.isReadOnly) {
            SelectionContainer {
                Text(editor.field.text.ifBlank { stringResource(Res.string.empty_c6c0) }, style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            StackTextField(
                editor.field.state,
                stringResource(editor.text.title),
                errorText = editor.field.error?.asString(),
                limit = editor.text.limit,
                enabled = !isSaving,
                minLines = 8,
                maxLines = Int.MAX_VALUE,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
        }
    }
}

@Composable
internal fun ReleaseSheet(
    options: ReleaseOptions,
    isSaving: Boolean,
    onChooseType: (ReleaseType) -> Unit,
    onChooseDate: (Instant) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
) = StackBottomSheet(onClose, title = stringResource(Res.string.app_store_version_release)) {
    Column(Modifier.selectableGroup()) {
        ReleaseType.entries.forEach { type ->
            StackRadioRow(type.title.asString(), type == options.type, { onChooseType(type) }, enabled = !isSaving)
        }
    }
    if (options.type == ReleaseType.SCHEDULED) ReleaseDate(options, isSaving, onChooseDate)
    options.failure?.let { StackInlineError(it.asString(), Modifier.padding(horizontal = Spacing.l)) }
    StackFlowActions(
        stringResource(Res.string.save),
        onSave,
        Modifier.padding(horizontal = Spacing.l).padding(top = Spacing.l),
        isPrimaryBusy = isSaving,
        secondaryText = stringResource(Res.string.cancel),
        onSecondary = onClose,
    )
}

private enum class DatePart { DAY, TIME }

/** The day, then the time, both in the zone of the device. */
@Composable
private fun ReleaseDate(options: ReleaseOptions, isSaving: Boolean, onChoose: (Instant) -> Unit) {
    var open by remember { mutableStateOf<DatePart?>(null) }
    val zone = ZoneId.systemDefault()
    val local = options.date.toJavaInstant().atZone(zone)
    StackListRow(
        stringResource(Res.string.release_date),
        value = options.date.asDate(),
        leading = { StackIcon(StackIcons.Event, contentDescription = null) },
        onClick = { open = DatePart.DAY },
        enabled = !isSaving,
    )
    StackListRow(
        stringResource(Res.string.android_release_time),
        value = options.date.asTime(),
        leading = { StackIcon(StackIcons.Schedule, contentDescription = null) },
        onClick = { open = DatePart.TIME },
        enabled = !isSaving,
    )
    Text(
        stringResource(if (options.isDateInPast) Res.string.android_date_in_past else Res.string.android_saved_date_unknown),
        Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s).semantics { liveRegion = LiveRegionMode.Polite },
        color = if (options.isDateInPast) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
    when (open) {
        DatePart.DAY -> StackDateDialog(
            local
                .toLocalDate()
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli(),
            onPick = { millis ->
                val day = java.time.Instant
                    .ofEpochMilli(millis)
                    .atZone(ZoneOffset.UTC)
                    .toLocalDate()
                onChoose(
                    day
                        .atTime(local.toLocalTime())
                        .atZone(zone)
                        .toInstant()
                        .toKotlinInstant(),
                )
                open = DatePart.TIME
            },
            onDismiss = { open = null },
        )

        DatePart.TIME -> StackTimeDialog(
            stringResource(Res.string.android_release_time),
            local.hour,
            local.minute,
            onPick = { hour, minute ->
                onChoose(
                    local
                        .withHour(hour)
                        .withMinute(minute)
                        .toInstant()
                        .toKotlinInstant(),
                )
                open = null
            },
            onDismiss = { open = null },
        )

        null -> Unit
    }
}

private const val SEARCHABLE = 8

@StackScreenPreview
@Composable
private fun LanguageSheetPreview() = PreviewTheme {
    LanguageSheet("Description", listOf(previewTexts, previewTexts.copy(id = "pt", locale = "pt-BR")), {}, {})
}

@StackScreenPreview
@Composable
private fun TextEditorPreview() = PreviewTheme {
    TextEditorDialog(TextEditor(VersionText.DESCRIPTION, previewTexts, isReadOnly = false), isSaving = false, {}, {})
}

@StackScreenPreview
@Composable
private fun ReadOnlyTextPreview() = PreviewTheme {
    TextEditorDialog(TextEditor(VersionText.WHATS_NEW, previewTexts, isReadOnly = true), isSaving = false, {}, {})
}

@StackScreenPreview
@Composable
private fun ReleaseSheetPreview() = PreviewTheme {
    val options = ReleaseOptions(ReleaseType.SCHEDULED, Instant.parse("2026-01-10T15:00:00Z"), isDateInPast = true)
    ReleaseSheet(options, isSaving = false, {}, {}, {}, {})
}
