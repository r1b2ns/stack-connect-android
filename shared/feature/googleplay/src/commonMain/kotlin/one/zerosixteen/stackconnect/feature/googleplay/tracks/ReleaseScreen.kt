package one.zerosixteen.stackconnect.feature.googleplay.tracks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.KeepsDrafts
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.languageName
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.shortTitle
import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackDropdownField
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChipFlow
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.rememberGuardedClose
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.model.GooglePlayCountryTargetingModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseAction
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.rolloutFraction
import one.zerosixteen.stackconnect.core.navigation.GooglePlayReleaseRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.all_countries
import one.zerosixteen.stackconnect.core.resources.all_users
import one.zerosixteen.stackconnect.core.resources.android_play_one_country
import one.zerosixteen.stackconnect.core.resources.android_play_priority_hint
import one.zerosixteen.stackconnect.core.resources.android_play_release_gone
import one.zerosixteen.stackconnect.core.resources.android_too_long
import one.zerosixteen.stackconnect.core.resources.app_bundle
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.content
import one.zerosixteen.stackconnect.core.resources.countries
import one.zerosixteen.stackconnect.core.resources.countries_rest_of_world
import one.zerosixteen.stackconnect.core.resources.country_targeting
import one.zerosixteen.stackconnect.core.resources.country_targeting_applies_only_while_the
import one.zerosixteen.stackconnect.core.resources.discard
import one.zerosixteen.stackconnect.core.resources.in_app_update_priority
import one.zerosixteen.stackconnect.core.resources.languages_characters_each
import one.zerosixteen.stackconnect.core.resources.no_release_notes
import one.zerosixteen.stackconnect.core.resources.not_rolled_out_yet
import one.zerosixteen.stackconnect.core.resources.not_set
import one.zerosixteen.stackconnect.core.resources.of_5
import one.zerosixteen.stackconnect.core.resources.only_in_play_console
import one.zerosixteen.stackconnect.core.resources.open_play_console
import one.zerosixteen.stackconnect.core.resources.promote_to_another_track
import one.zerosixteen.stackconnect.core.resources.rejection_reasons_and_review_history
import one.zerosixteen.stackconnect.core.resources.release_name
import one.zerosixteen.stackconnect.core.resources.release_notes
import one.zerosixteen.stackconnect.core.resources.review_status
import one.zerosixteen.stackconnect.core.resources.rollout_b143
import one.zerosixteen.stackconnect.core.resources.staged_rollout
import one.zerosixteen.stackconnect.core.resources.status
import one.zerosixteen.stackconnect.core.resources.text_1_language_characters
import one.zerosixteen.stackconnect.core.resources.this_release_changed_on_google_play
import one.zerosixteen.stackconnect.feature.googleplay.common.EditBar
import one.zerosixteen.stackconnect.feature.googleplay.common.PLAY_CONSOLE
import one.zerosixteen.stackconnect.feature.googleplay.common.RolloutProgress
import one.zerosixteen.stackconnect.feature.googleplay.common.button
import one.zerosixteen.stackconnect.feature.googleplay.common.icon
import one.zerosixteen.stackconnect.feature.googleplay.common.releaseTitle
import one.zerosixteen.stackconnect.feature.googleplay.common.rememberPageOpener
import one.zerosixteen.stackconnect.feature.googleplay.common.versionCodes
import one.zerosixteen.stackconnect.feature.googleplay.writes.MAX_NOTES
import one.zerosixteen.stackconnect.feature.googleplay.writes.ReleaseWrites
import one.zerosixteen.stackconnect.feature.googleplay.writes.WriteRequest
import one.zerosixteen.stackconnect.feature.googleplay.writes.previewRollout
import one.zerosixteen.stackconnect.feature.googleplay.writes.rememberReleaseWriteHost
import one.zerosixteen.stackconnect.feature.googleplay.writes.request
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun Release(route: GooglePlayReleaseRoute, navigator: Navigator) {
    val viewModel = koinViewModel<ReleaseViewModel> { parametersOf(route) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepsDrafts(viewModel.name)
    state.notes.forEach { key(it.language) { KeepsDrafts(it.field) } }
    val snackbar = rememberStackSnackbarState()
    val writes = rememberReleaseWriteHost()
    val openPage = rememberPageOpener(snackbar)
    val back = rememberGuardedClose(viewModel.hasChanges, navigator::back)
    FeatureScreen(viewModel, snackbar) {
        ReleaseScreen(
            state,
            ReleaseEdits(viewModel.name, viewModel.priority, viewModel.savedPriority, viewModel.hasChanges) { viewModel.priority = it },
            snackbar,
            ReleaseActions(
                back,
                onAction = { row, action ->
                    viewModel.tap(action.button)
                    writes.open(action.request(row.track, row.release))
                },
                onRollout = { row ->
                    viewModel.tap(AnalyticsButton.STAGED_ROLLOUT)
                    writes.open(WriteRequest.Rollout(row.track, row.release.versionCodes))
                },
                onDiscard = viewModel::discard,
                onSave = { writes.open(viewModel.changes()) },
                onOpenConsole = {
                    viewModel.tap(AnalyticsButton.OPEN_PLAY_CONSOLE)
                    openPage(PLAY_CONSOLE)
                },
                onTap = viewModel::tap,
            ),
        )
        ReleaseWrites(route.accountId, route.packageName, writes, viewModel::announce)
    }
}

/** What can be typed or chosen. */
internal class ReleaseEdits(
    val name: DraftField,
    val priority: Int?,
    val savedPriority: Int?,
    val hasChanges: Boolean,
    val onPriority: (Int?) -> Unit,
)

internal class ReleaseActions(
    val onBack: () -> Unit = {},
    val onAction: (ReleaseRow, GooglePlayReleaseAction) -> Unit = { _, _ -> },
    val onRollout: (ReleaseRow) -> Unit = {},
    val onDiscard: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onOpenConsole: () -> Unit = {},
    val onTap: (AnalyticsButton) -> Unit = {},
)

@Composable
internal fun ReleaseScreen(state: ReleaseState, edits: ReleaseEdits, snackbar: StackSnackbarState, actions: ReleaseActions) {
    val row = state.row
    StackScaffold(
        topBar = { behavior ->
            StackLargeTopAppBar(
                row
                    ?.release
                    ?.releaseTitle
                    ?.asString()
                    .orEmpty(),
                behavior,
                subtitle = row?.kind?.title?.asString(),
                onBack = actions.onBack,
            )
        },
        kind = ScreenKind.TOP_LEVEL,
        snackbar = snackbar,
        bottomBar = {
            if (edits.hasChanges) {
                EditBar(actions.onDiscard, actions.onSave)
            } else if (row != null) {
                RolloutBar(row, actions.onAction)
            }
        },
    ) { padding ->
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))
            row == null -> StackErrorState(stringResource(Res.string.this_release_changed_on_google_play), Modifier.padding(padding))
            else -> ReleaseSections(state, row, edits, actions, padding)
        }
    }
}

@Composable
private fun ReleaseSections(state: ReleaseState, row: ReleaseRow, edits: ReleaseEdits, actions: ReleaseActions, padding: PaddingValues) =
    CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
        StackFormColumn(padding) {
            if (state.isGone) StackMessageCard(stringResource(Res.string.android_play_release_gone), tone = StatusTone.WARNING)
            Summary(row)
            Content(state, edits)
            if (state.notes.isNotEmpty()) Notes(state.notes, state.canEdit, actions.onTap)
            Rollout(row, actions)
            if (GooglePlayReleaseAction.PROMOTE in row.actions) {
                StackButton(
                    stringResource(Res.string.promote_to_another_track),
                    { actions.onAction(row, GooglePlayReleaseAction.PROMOTE) },
                    Modifier.fillMaxWidth(),
                    emphasis = ButtonEmphasis.TONAL,
                    icon = GooglePlayReleaseAction.PROMOTE.icon,
                )
            }
            Column {
                StackSectionHeader(stringResource(Res.string.only_in_play_console))
                StackListRow(
                    stringResource(Res.string.open_play_console),
                    trailing = { StackIcon(StackIcons.OpenInNew, contentDescription = null) },
                    onClick = actions.onOpenConsole,
                    position = RowPosition(0, 1),
                )
                StackSectionFooter(stringResource(Res.string.rejection_reasons_and_review_history))
            }
        }
    }

@Composable
private fun Summary(row: ReleaseRow) = Column {
    val status = row.release.status.label
    StackRow(
        position = RowPosition(0, 2),
        trailing = { StackStatusLabel(status.text.asString(), status.tone) },
        supporting = row.lifecycle?.let { { Text(stringResource(Res.string.review_status, it.label.text.asString())) } },
    ) { Text(stringResource(Res.string.status)) }
    StackListRow(
        stringResource(Res.string.app_bundle),
        subtitle = versionCodes(row.release.versionCodes).asString(),
        position = RowPosition(1, 2),
    )
}

@Composable
private fun Content(state: ReleaseState, edits: ReleaseEdits) = Column {
    StackSectionHeader(stringResource(Res.string.content))
    val texts = priorityTexts()
    if (state.canEdit) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
            StackTextField(
                edits.name.state,
                stringResource(Res.string.release_name),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            // A value that is set can be changed, not removed: "Not set" would send nothing.
            StackDropdownField(
                stringResource(Res.string.in_app_update_priority),
                if (edits.savedPriority == null) texts.keys.toList() else texts.keys.filterNotNull(),
                edits.priority,
                texts::getValue,
                edits.onPriority,
                supportingText = stringResource(Res.string.android_play_priority_hint).takeIf { edits.savedPriority != null },
            )
            // The chips and the counters say the rest.
            if (state.notes.isEmpty()) {
                Text(
                    notesSummary(state.notes),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    } else {
        StackListRow(
            stringResource(Res.string.release_name),
            subtitle = edits.name.saved.ifBlank { MISSING },
            position = RowPosition(0, 3),
        )
        StackListRow(stringResource(Res.string.release_notes), subtitle = notesSummary(state.notes), position = RowPosition(1, 3))
        StackListRow(
            stringResource(Res.string.in_app_update_priority),
            subtitle = texts[edits.savedPriority],
            position = RowPosition(2, 3),
        )
    }
}

private const val HIGHEST_PRIORITY = 5

@Composable
private fun priorityTexts(): Map<Int?, String> = (listOf<Int?>(null) + (0..HIGHEST_PRIORITY)).associateWith {
    if (it == null) stringResource(Res.string.not_set) else stringResource(Res.string.of_5, it)
}

@Composable
private fun notesSummary(notes: List<NoteDraft>): String {
    val longest = notes.maxOfOrNull { it.field.text.length } ?: 0
    return when (notes.size) {
        0 -> stringResource(Res.string.no_release_notes)
        1 -> stringResource(Res.string.text_1_language_characters, longest)
        else -> stringResource(Res.string.languages_characters_each, notes.size, longest)
    }
}

/** One language at a time: with several the page would never end. */
@Composable
private fun Notes(notes: List<NoteDraft>, canEdit: Boolean, onTap: (AnalyticsButton) -> Unit) = Column {
    var language by rememberSaveable { mutableStateOf(notes.first().language) }
    val note = notes.firstOrNull { it.language == language } ?: notes.first()
    StackSectionHeader(stringResource(Res.string.release_notes))
    if (notes.size > 1) {
        StackFilterChipFlow(
            notes,
            isSelected = { it == note },
            text = { languageName(it.language) },
            onClick = { language = it.language },
            Modifier.padding(bottom = Spacing.s),
        )
    }
    key(note) {
        if (canEdit) {
            StackTextField(
                note.field.state,
                languageName(note.language),
                errorText = stringResource(Res.string.android_too_long, MAX_NOTES).takeIf { note.field.text.length > MAX_NOTES },
                limit = MAX_NOTES,
                minLines = 4,
                maxLines = 12,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
            )
        } else {
            val copy = rememberCopy()
            StackRow(
                position = RowPosition(0, 1),
                overline = { Text(languageName(note.language)) },
                trailing = {
                    StackCopyButton({
                        onTap(AnalyticsButton.COPY)
                        copy(note.field.saved)
                    })
                },
            ) { SelectionContainer { Text(note.field.saved) } }
        }
    }
}

@Composable
private fun Rollout(row: ReleaseRow, actions: ReleaseActions) = Column {
    val release = row.release
    StackSectionHeader(stringResource(Res.string.rollout_b143))
    StackRow(
        action = if (row.canChangeRollout) RowAction.Click { actions.onRollout(row) } else RowAction.None,
        position = RowPosition(0, 2),
        supporting = {
            if (release.rolloutFraction != null) {
                RolloutProgress(release)
            } else {
                Text(
                    when (release.status) {
                        GooglePlayReleaseStatus.COMPLETED -> stringResource(Res.string.all_users)
                        GooglePlayReleaseStatus.DRAFT -> stringResource(Res.string.not_rolled_out_yet)
                        else -> MISSING
                    },
                )
            }
        },
    ) { Text(stringResource(Res.string.staged_rollout)) }
    StackListRow(
        stringResource(Res.string.country_targeting),
        subtitle = countries(release.countryTargeting),
        position = RowPosition(1, 2),
    )
    StackSectionFooter(stringResource(Res.string.country_targeting_applies_only_while_the))
}

@Composable
private fun countries(targeting: GooglePlayCountryTargetingModel?): String {
    val count = targeting?.countries?.size ?: 0
    return when {
        count == 0 -> stringResource(Res.string.all_countries)
        targeting?.includeRestOfWorld == true -> stringResource(Res.string.countries_rest_of_world, count)
        count == 1 -> stringResource(Res.string.android_play_one_country)
        else -> stringResource(Res.string.countries, count)
    }
}

/** Halting and going on share a line, unless the text is too large for it. */
@Composable
private fun RolloutBar(row: ReleaseRow, onAction: (ReleaseRow, GooglePlayReleaseAction) -> Unit) {
    val shown = row.actions - GooglePlayReleaseAction.PROMOTE
    if (shown.isEmpty()) return
    val pair = (shown - GooglePlayReleaseAction.RELEASE_TO_ALL).sortedByDescending { it == GooglePlayReleaseAction.HALT }
    StackActionBar {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (isLargeText) {
                pair.forEach { ActionButton(row, it, onAction, Modifier.fillMaxWidth(), isShort = false) }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    pair.forEach { ActionButton(row, it, onAction, Modifier.weight(1f), isShort = pair.size > 1) }
                }
            }
            if (GooglePlayReleaseAction.RELEASE_TO_ALL in shown) {
                ActionButton(row, GooglePlayReleaseAction.RELEASE_TO_ALL, onAction, Modifier.fillMaxWidth(), isShort = false)
            }
        }
    }
}

@Composable
private fun ActionButton(
    row: ReleaseRow,
    action: GooglePlayReleaseAction,
    onAction: (ReleaseRow, GooglePlayReleaseAction) -> Unit,
    modifier: Modifier,
    isShort: Boolean,
) = StackButton(
    (if (isShort) action.shortTitle else action.title).asString(),
    { onAction(row, action) },
    modifier,
    emphasis = when (action) {
        GooglePlayReleaseAction.HALT -> ButtonEmphasis.OUTLINED
        GooglePlayReleaseAction.RELEASE_TO_ALL -> ButtonEmphasis.TONAL
        else -> ButtonEmphasis.FILLED
    },
    icon = action.icon,
)

// Previews

private val previewRow = ReleaseRow(
    "production",
    previewRollout,
    GooglePlayReleaseLifecycleState.Published,
    listOf(GooglePlayReleaseAction.INCREASE_ROLLOUT, GooglePlayReleaseAction.HALT, GooglePlayReleaseAction.RELEASE_TO_ALL),
)

private val previewNotes = listOf(NoteDraft("en-US", "Plan a hike with friends."), NoteDraft("de-DE", "Plane Touren mit Freunden."))

@Composable
private fun PreviewRelease(state: ReleaseState, hasChanges: Boolean = false) = PreviewTheme {
    ReleaseScreen(
        state,
        ReleaseEdits(DraftField("4.2.0 (4210)"), 3, 3, hasChanges) {},
        rememberStackSnackbarState(),
        ReleaseActions(),
    )
}

@StackScreenPreview
@Composable
private fun ReleasePreview() = PreviewRelease(ReleaseState(false, previewRow, canEdit = true, notes = previewNotes))

@StackScreenPreview
@Composable
private fun EditedReleasePreview() = PreviewRelease(
    ReleaseState(false, previewRow, canEdit = true, notes = previewNotes),
    hasChanges = true,
)

@StackScreenPreview
@Composable
private fun GoneReleasePreview() =
    PreviewRelease(ReleaseState(false, previewRow.copy(actions = emptyList()), isGone = true, notes = previewNotes))
