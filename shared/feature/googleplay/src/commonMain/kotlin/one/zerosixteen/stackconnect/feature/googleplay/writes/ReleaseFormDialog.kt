package one.zerosixteen.stackconnect.feature.googleplay.writes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.appstoreui.ChoiceError
import one.zerosixteen.stackconnect.core.appstoreui.FilterField
import one.zerosixteen.stackconnect.core.appstoreui.languageName
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.LocalGroupMargin
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackDropdownField
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.GooglePlayBundleModel
import one.zerosixteen.stackconnect.core.model.supportsStagedRollout
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.a_draft_stays_on_the_track_without_being
import one.zerosixteen.stackconnect.core.resources.all_countries
import one.zerosixteen.stackconnect.core.resources.all_users
import one.zerosixteen.stackconnect.core.resources.android_play_pick_bundle
import one.zerosixteen.stackconnect.core.resources.android_play_sha
import one.zerosixteen.stackconnect.core.resources.android_too_long
import one.zerosixteen.stackconnect.core.resources.app_bundle
import one.zerosixteen.stackconnect.core.resources.app_bundles
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.choose_an_uploaded_bundle
import one.zerosixteen.stackconnect.core.resources.copied_from
import one.zerosixteen.stackconnect.core.resources.country_targeting
import one.zerosixteen.stackconnect.core.resources.default_text
import one.zerosixteen.stackconnect.core.resources.draft_f409
import one.zerosixteen.stackconnect.core.resources.google_play_doesnt_share_a_bundles
import one.zerosixteen.stackconnect.core.resources.in_app_update_priority
import one.zerosixteen.stackconnect.core.resources.internal_testing_b791
import one.zerosixteen.stackconnect.core.resources.live_at
import one.zerosixteen.stackconnect.core.resources.live_cee3
import one.zerosixteen.stackconnect.core.resources.missing
import one.zerosixteen.stackconnect.core.resources.new_release
import one.zerosixteen.stackconnect.core.resources.next
import one.zerosixteen.stackconnect.core.resources.no_bundles_uploaded
import one.zerosixteen.stackconnect.core.resources.of_5
import one.zerosixteen.stackconnect.core.resources.of_users
import one.zerosixteen.stackconnect.core.resources.open_testing
import one.zerosixteen.stackconnect.core.resources.pick_a_bundle_that_was_already_uploaded
import one.zerosixteen.stackconnect.core.resources.production
import one.zerosixteen.stackconnect.core.resources.promote_from
import one.zerosixteen.stackconnect.core.resources.promote_release
import one.zerosixteen.stackconnect.core.resources.release
import one.zerosixteen.stackconnect.core.resources.release_name
import one.zerosixteen.stackconnect.core.resources.release_notes
import one.zerosixteen.stackconnect.core.resources.rollout_b143
import one.zerosixteen.stackconnect.core.resources.save_as_draft
import one.zerosixteen.stackconnect.core.resources.search_by_version_code
import one.zerosixteen.stackconnect.core.resources.source
import one.zerosixteen.stackconnect.core.resources.staged_rollout
import one.zerosixteen.stackconnect.core.resources.text_0_default
import one.zerosixteen.stackconnect.core.resources.track
import one.zerosixteen.stackconnect.core.resources.version_code_isnt_higher_than_already
import one.zerosixteen.stackconnect.feature.googleplay.common.FailureState
import one.zerosixteen.stackconnect.feature.googleplay.common.percentText
import one.zerosixteen.stackconnect.feature.googleplay.common.releaseTitle
import one.zerosixteen.stackconnect.feature.googleplay.common.versionCodes
import org.jetbrains.compose.resources.stringResource

internal class ReleaseFormActions(
    val onTrack: (String) -> Unit = {},
    val onChange: (NewReleaseForm) -> Unit = {},
    val onOpenBundles: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onClose: () -> Unit = {},
)

/** A release made from an uploaded bundle, or copied to another track. */
@Composable
internal fun ReleaseFormDialog(
    state: ReleaseWriteState,
    name: TextFieldState,
    isPromotion: Boolean,
    hasChanges: Boolean,
    actions: ReleaseFormActions,
) = StackFormDialog(
    stringResource(if (isPromotion) Res.string.promote_release else Res.string.new_release),
    actions.onClose,
    stringResource(Res.string.next),
    actions.onNext,
    hasChanges,
) { padding ->
    CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
        StackFormColumn(padding) {
            Tracks(state, actions.onTrack)
            if (isPromotion) PromotionSource(state) else BundleSource(state, actions.onOpenBundles)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
                StackSectionHeader(stringResource(Res.string.release))
                StackTextField(
                    name,
                    stringResource(Res.string.release_name),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                )
                StackDropdownField(
                    stringResource(Res.string.in_app_update_priority),
                    priorities,
                    state.form.priority,
                    priorityTexts()::getValue,
                    { actions.onChange(state.form.copy(priority = it)) },
                )
            }
            Notes(state.notes)
            Rollout(state.form, actions.onChange)
        }
    }
}

private val priorities = (0..5).toList()

@Composable
private fun priorityTexts(): Map<Int, String> =
    priorities.associateWith { if (it == 0) stringResource(Res.string.text_0_default) else stringResource(Res.string.of_5, it) }

@Composable
private fun Tracks(state: ReleaseWriteState, onTrack: (String) -> Unit) = Column(Modifier.selectableGroup()) {
    StackSectionHeader(stringResource(Res.string.track))
    state.tracks.forEachIndexed { index, choice ->
        StackRadioRow(
            choice.title.asString(),
            choice.track == state.form.track,
            { onTrack(choice.track) },
            subtitle = choice.hint.asString(),
            position = RowPosition(index, state.tracks.size),
        )
    }
}

@Composable
private fun PromotionSource(state: ReleaseWriteState) = Column {
    StackSectionHeader(stringResource(Res.string.source))
    StackListRow(
        stringResource(Res.string.promote_from),
        subtitle = state.promotedFrom?.asString().orEmpty() + (state.release?.let { " · ${it.releaseTitle.asString()}" }.orEmpty()),
        position = RowPosition(0, 2),
    )
    StackListRow(
        stringResource(Res.string.app_bundle),
        subtitle = versionCodes(state.form.versionCodes).asString(),
        position = RowPosition(1, 2),
    )
    state.versionProblem?.let { ChoiceError(it) }
}

@Composable
private fun BundleSource(state: ReleaseWriteState, onOpen: () -> Unit) = Column {
    StackSectionHeader(stringResource(Res.string.source))
    val codes = state.form.versionCodes
    StackListRow(
        stringResource(Res.string.app_bundle),
        subtitle = if (codes.isEmpty()) stringResource(Res.string.choose_an_uploaded_bundle) else versionCodes(codes).asString(),
        trailing = { StackIcon(StackIcons.UnfoldMore, contentDescription = null) },
        onClick = onOpen,
        position = RowPosition(0, 1),
    )
    val problem = state.versionProblem ?: UiText.of(Res.string.android_play_pick_bundle).takeIf { state.isBundleMissing }
    problem?.let { ChoiceError(it) }
    StackSectionFooter(stringResource(Res.string.pick_a_bundle_that_was_already_uploaded))
}

@Composable
private fun Notes(notes: List<NoteField>) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
    StackSectionHeader(stringResource(Res.string.release_notes))
    notes.forEach { note ->
        StackTextField(
            note.state,
            languageName(note.language),
            supportingText = note.tag(),
            errorText = stringResource(Res.string.android_too_long, MAX_NOTES).takeIf { note.isTooLong },
            limit = MAX_NOTES,
            minLines = 3,
            maxLines = 8,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
    }
}

@Composable
private fun NoteField.tag(): String = listOfNotNull(
    stringResource(Res.string.default_text).takeIf { isDefault },
    if (text.isBlank()) stringResource(Res.string.missing) else copiedFrom?.let { stringResource(Res.string.copied_from, it.asString()) },
).joinToString(" · ")

@Composable
private fun Rollout(form: NewReleaseForm, onChange: (NewReleaseForm) -> Unit) = Column {
    StackSectionHeader(stringResource(Res.string.rollout_b143))
    StackToggleRow(
        stringResource(Res.string.save_as_draft),
        form.isDraft,
        { onChange(form.copy(isDraft = it)) },
        position = RowPosition(0, 2),
    )
    StackListRow(
        stringResource(Res.string.country_targeting),
        value = stringResource(Res.string.all_countries),
        position = RowPosition(1, 2),
    )
    if (form.kind.supportsStagedRollout && !form.isDraft) {
        val everyone = stringResource(Res.string.all_users)
        val texts = NewReleaseForm.percentOptions.associateWith {
            if (it == NewReleaseForm.percentOptions.last()) everyone else stringResource(Res.string.of_users, percentText(it / 100.0))
        }
        StackDropdownField(
            stringResource(Res.string.staged_rollout),
            NewReleaseForm.percentOptions,
            form.percent,
            texts::getValue,
            { onChange(form.copy(percent = it)) },
            Modifier.padding(top = Spacing.l),
        )
    }
    StackSectionFooter(stringResource(Res.string.a_draft_stays_on_the_track_without_being))
}

/** The bundles on Google Play. A tap picks one and goes back to the form. */
@Composable
internal fun BundlePicker(
    state: BundlesState,
    selected: String?,
    onPick: (GooglePlayBundleModel) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) = StackFormDialog(
    stringResource(Res.string.app_bundles),
    onClose,
    confirmText = null,
    onConfirm = {},
    hasChanges = false,
    isNested = true,
) { padding ->
    val bundles = state.bundles
    when {
        state.failure != null -> FailureState(state.failure, onRetry, Modifier.padding(padding))

        bundles == null -> StackLoading(Modifier.padding(padding))

        bundles.isEmpty() -> StackEmptyState(
            stringResource(Res.string.no_bundles_uploaded),
            Modifier.padding(padding),
            icon = StackIcons.Package2,
        )

        else -> BundleRows(bundles, selected, padding, onPick)
    }
}

@Composable
private fun BundleRows(
    bundles: List<GooglePlayBundleModel>,
    selected: String?,
    padding: PaddingValues,
    onPick: (GooglePlayBundleModel) -> Unit,
) {
    val query = rememberTextFieldState()
    val typed = query.text.trim().toString()
    val found = StackSearch.filter(bundles, typed) { listOf(it.versionCode, it.sha256.orEmpty()) }
    TrackSearch(typed, found.size)
    LazyColumn(Modifier.fillMaxSize().selectableGroup(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
        item(key = "search") {
            FilterField(
                query,
                stringResource(Res.string.search_by_version_code),
                Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
            )
        }
        if (found.isEmpty()) item(key = "none") { StackNoResults(typed) }
        stackGroup(found, key = GooglePlayBundleModel::versionCode) { bundle, position ->
            StackRadioRow(
                versionCodes(listOf(bundle.versionCode)).asString(),
                bundle.versionCode == selected,
                { onPick(bundle) },
                subtitle = bundle.sha256?.let { stringResource(Res.string.android_play_sha, "${it.take(SHA_LENGTH)}…") },
                position = position,
            )
        }
        item(key = "footer") { StackSectionFooter(stringResource(Res.string.google_play_doesnt_share_a_bundles)) }
    }
}

private const val SHA_LENGTH = 12

private val previewForm = ReleaseWriteState(
    isReady = true,
    track = "production",
    form = NewReleaseForm("production", listOf("4200")),
    tracks = listOf(
        TrackChoice("production", UiText.of(Res.string.production), UiText.of(Res.string.live_at, "4.2.0", "20%")),
        TrackChoice("beta", UiText.of(Res.string.open_testing), UiText.of(Res.string.live_cee3, "4.3.0-beta2")),
        TrackChoice("internal", UiText.of(Res.string.internal_testing_b791), UiText.of(Res.string.draft_f409, "4.3.0")),
    ),
    versionProblem = UiText.of(Res.string.version_code_isnt_higher_than_already, "4200", "4210", UiText.of(Res.string.production)),
    notes = listOf(
        NoteField("en-US", "Plan a hike with friends.", UiText.Plain("4.2.0"), isDefault = true),
        NoteField("de-DE", "", null, isDefault = false),
    ),
)

@StackScreenPreview
@Composable
private fun NewReleasePreview() = PreviewTheme {
    ReleaseFormDialog(previewForm, TextFieldState("4.3.0"), isPromotion = false, hasChanges = true, ReleaseFormActions())
}

@StackScreenPreview
@Composable
private fun PromotePreview() = PreviewTheme {
    ReleaseFormDialog(
        previewForm.copy(release = previewRollout, promotedFrom = UiText.of(Res.string.internal_testing_b791)),
        TextFieldState("4.3.0"),
        isPromotion = true,
        hasChanges = false,
        ReleaseFormActions(),
    )
}

@StackScreenPreview
@Composable
private fun BundlePickerPreview() = PreviewTheme {
    BundlePicker(
        BundlesState(listOf(GooglePlayBundleModel("4306", "1a2b3c4d5e6f7a8b9c0d"), GooglePlayBundleModel("4305"))),
        "4306",
        {},
        {},
        {},
    )
}
