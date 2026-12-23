package one.zerosixteen.stackconnect.feature.appstore.version

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.asDateTime
import one.zerosixteen.stackconnect.core.appstoreui.glyph
import one.zerosixteen.stackconnect.core.appstoreui.languageName
import one.zerosixteen.stackconnect.core.appstoreui.rememberCopy
import one.zerosixteen.stackconnect.core.catalog.ReleaseType
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackActionBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackDropdownField
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlatformLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberGuardedClose
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.displayVersion
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.app_review_information
import one.zerosixteen.stackconnect.core.resources.app_store_version_release
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.build
import one.zerosixteen.stackconnect.core.resources.copyright
import one.zerosixteen.stackconnect.core.resources.day_of_7
import one.zerosixteen.stackconnect.core.resources.empty_c6c0
import one.zerosixteen.stackconnect.core.resources.keywords
import one.zerosixteen.stackconnect.core.resources.language
import one.zerosixteen.stackconnect.core.resources.marketing_url
import one.zerosixteen.stackconnect.core.resources.metadata
import one.zerosixteen.stackconnect.core.resources.no_build_selected
import one.zerosixteen.stackconnect.core.resources.phased_release
import one.zerosixteen.stackconnect.core.resources.preview_and_screenshots
import one.zerosixteen.stackconnect.core.resources.refresh
import one.zerosixteen.stackconnect.core.resources.release
import one.zerosixteen.stackconnect.core.resources.release_update_to_all_users_immediately
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.something_went_wrong_try_again
import one.zerosixteen.stackconnect.core.resources.store_text
import one.zerosixteen.stackconnect.core.resources.support_url
import one.zerosixteen.stackconnect.core.resources.syncing
import one.zerosixteen.stackconnect.core.resources.the_item_wasnt_found_it_may_have_been
import one.zerosixteen.stackconnect.core.resources.version
import one.zerosixteen.stackconnect.feature.appstore.common.StateLine
import one.zerosixteen.stackconnect.feature.appstore.submit.VersionAction
import one.zerosixteen.stackconnect.feature.appstore.submit.icon
import one.zerosixteen.stackconnect.feature.appstore.submit.title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

internal class VersionDetailActions(
    val onBack: (() -> Unit)? = {},
    val onRefresh: () -> Unit = {},
    val onAct: (VersionAction, AppStoreVersionModel) -> Unit = { _, _ -> },
    val onOpenBuild: () -> Unit = {},
    val onOpenScreenshots: () -> Unit = {},
    val onOpenText: (VersionText) -> Unit = {},
    val onSaveMetadata: () -> Unit = {},
    val onOpenReviewContact: () -> Unit = {},
    val onOpenRelease: () -> Unit = {},
    val onOpenPhasedRelease: () -> Unit = {},
)

@Composable
internal fun VersionDetailScreen(
    state: VersionDetailState,
    form: MetadataForm,
    actions: VersionDetailActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    isActing: Boolean = false,
) = BoxWithConstraints(modifier) {
    val isWide = maxWidth >= TWO_COLUMNS
    val onBack = actions.onBack?.let { rememberGuardedClose(form.hasChanges, it) }
    StackScaffold(
        fillsWidth = true,
        topBar = {
            StackTopAppBar(
                state.name ?: stringResource(Res.string.version),
                onBack = onBack,
                menu = listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = actions.onRefresh))),
                scrollBehavior = it,
            )
        },
        modifier = Modifier.mainShortcut(state, isActing, actions),
        snackbar = snackbar,
        syncLabel = stringResource(Res.string.syncing).takeIf { state.isRefreshing || isActing },
        bottomBar = {
            if (state.actions.isNotEmpty() && !isWide) StackActionBar { ActionButtons(state, isActing, actions) }
        },
    ) { padding ->
        when {
            state.isLoading -> StackSkeletonRows(Modifier.padding(padding))

            state.loadError != null -> StackErrorState(state.loadError.asString(), Modifier.padding(padding), onRetry = actions.onRefresh)

            state.isGone -> StackErrorState(stringResource(Res.string.the_item_wasnt_found_it_may_have_been), Modifier.padding(padding))

            else -> StackPullToRefresh(state.isRefreshing, actions.onRefresh) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(padding)
                        .imePadding()
                        .padding(bottom = Spacing.xl),
                ) {
                    Header(state, isWide, isActing, actions)
                    if (isWide) {
                        Row {
                            Column(Modifier.weight(1f)) { Sections(state, actions) }
                            Column(Modifier.weight(1f)) { MetadataSection(state, form, isActing, actions.onSaveMetadata) }
                        }
                    } else {
                        ContentSections(state, actions)
                        MetadataSection(state, form, isActing, actions.onSaveMetadata)
                        ReleaseSection(state, actions)
                    }
                }
            }
        }
    }
}

/** Ctrl+Enter runs the action that stands out. */
private fun Modifier.mainShortcut(
    state: VersionDetailState,
    isActing: Boolean,
    actions: VersionDetailActions,
) = onPreviewKeyEvent { event ->
    val main = state.actions.lastOrNull()
    val isShortcut = event.type == KeyEventType.KeyDown && event.isCtrlPressed && event.key == Key.Enter
    if (!isShortcut || isActing) return@onPreviewKeyEvent false
    if (main == null || state.version == null) return@onPreviewKeyEvent false
    actions.onAct(main, state.version)
    true
}

@Composable
private fun Header(state: VersionDetailState, isWide: Boolean, isActing: Boolean, actions: VersionDetailActions) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = Spacing.m),
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        state.version?.platform?.let { StackPlatformLabel(it.glyph) }
        state.status?.let { StackStatusLabel(it.text.asString(), it.tone) }
        if (isWide && state.actions.isNotEmpty()) {
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) { ActionButtons(state, isActing, actions) }
        }
    }
    if (state.showsPhasedRelease) state.phased?.let { PhasedReleaseCard(it, actions.onOpenPhasedRelease) }
}

/** The main action is filled, a release that can be paused too: red is for the question that follows. */
@Composable
private fun ActionButtons(state: VersionDetailState, isActing: Boolean, actions: VersionDetailActions) {
    val version = state.version ?: return
    state.actions.forEachIndexed { index, action ->
        val isMain = index == state.actions.lastIndex && !action.isDestructive
        StackButton(
            stringResource(action.title),
            { actions.onAct(action, version) },
            emphasis = if (isMain) ButtonEmphasis.FILLED else ButtonEmphasis.OUTLINED,
            icon = action.icon.takeIf { isMain },
            enabled = !isActing,
            isBusy = isActing && isMain,
        )
    }
}

@Composable
private fun Sections(state: VersionDetailState, actions: VersionDetailActions) {
    ContentSections(state, actions)
    ReleaseSection(state, actions)
}

@Composable
private fun ContentSections(state: VersionDetailState, actions: VersionDetailActions) {
    StackListRow(
        stringResource(Res.string.build),
        subtitle = state.build?.displayVersion ?: stringResource(Res.string.no_build_selected),
        leading = { StackIcon(StackIcons.BuildFilled, contentDescription = null) },
        onClick = actions.onOpenBuild,
        position = RowPosition(0, 2),
    )
    StackListRow(
        stringResource(Res.string.preview_and_screenshots),
        leading = { StackIcon(StackIcons.Image, contentDescription = null) },
        onClick = actions.onOpenScreenshots,
        position = RowPosition(1, 2),
    )
    StackSectionHeader(stringResource(Res.string.store_text))
    VersionText.entries.forEachIndexed { index, text ->
        StackListRow(
            stringResource(text.title),
            subtitle = state.texts
                .firstOrNull()
                ?.let { text.of(it) }
                .preview() ?: stringResource(Res.string.empty_c6c0),
            leading = { StackIcon(text.icon, contentDescription = null) },
            onClick = { actions.onOpenText(text) },
            position = RowPosition(index, VersionText.entries.size),
        )
    }
}

private val VersionText.icon: DrawableResource
    get() = when (this) {
        VersionText.PROMOTIONAL -> StackIcons.StarFilled
        VersionText.DESCRIPTION -> StackIcons.DescriptionFilled
        VersionText.WHATS_NEW -> StackIcons.AutoAwesome
    }

/** The beginning of a text, on one line. */
private fun String?.preview(): String? {
    val line = orEmpty()
        .trim()
        .lineSequence()
        .firstOrNull()
        ?.ifEmpty { null } ?: return null
    return if (line.length > PREVIEW) line.take(PREVIEW).trimEnd() + "…" else line
}

@Composable
private fun MetadataSection(state: VersionDetailState, form: MetadataForm, isSaving: Boolean, onSave: () -> Unit) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    // A mistake in a language nobody looks at would keep the changes from being saved without a reason.
    val wrong = form.languages.firstOrNull { it.hasError }?.id
    LaunchedEffect(wrong) { if (wrong != null) selectedId = wrong }
    val selected = form.languages.firstOrNull { it.id == selectedId } ?: form.languages.firstOrNull()
    val copy = rememberCopy()
    StackSectionHeader(stringResource(Res.string.metadata))
    Column(
        Modifier.padding(horizontal = screenMargin()).widthIn(max = Sizes.maxContentWidth),
        verticalArrangement = Arrangement.spacedBy(Spacing.betweenFields),
    ) {
        if (form.languages.size > 1 && selected != null) {
            val locales = state.texts.associate { it.id to it.locale }
            StackDropdownField(
                stringResource(Res.string.language),
                form.languages,
                selected,
                { languageName(locales[it.id]) },
                { selectedId = it.id },
            )
        }
        val isEnabled = state.isEditable && !isSaving
        val fields = listOfNotNull(
            selected?.let { MetadataField(Res.string.keywords, it.keywords, KeyboardType.Text, LanguageDraft.KEYWORDS_LIMIT) },
            selected?.let { MetadataField(Res.string.support_url, it.supportUrl, KeyboardType.Uri) },
            selected?.let { MetadataField(Res.string.marketing_url, it.marketingUrl, KeyboardType.Uri) },
            MetadataField(Res.string.version, form.version, KeyboardType.Decimal),
            MetadataField(Res.string.copyright, form.copyright, KeyboardType.Text, isSentence = true),
        )
        fields.forEach { field ->
            key(field.title, selected?.id) {
                StackTextField(
                    field.draft.state,
                    stringResource(field.title),
                    errorText = field.draft.error?.asString(),
                    limit = field.limit,
                    enabled = isEnabled || !state.isEditable,
                    readOnly = !state.isEditable,
                    trailing = { StackCopyButton({ copy(field.draft.text) }) },
                    keyboardOptions = KeyboardOptions(
                        if (field.isSentence) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
                        autoCorrectEnabled = field.isSentence,
                        keyboardType = field.keyboard,
                        imeAction = if (field == fields.last()) ImeAction.Done else ImeAction.Next,
                    ),
                )
            }
        }
        form.failure?.let { StackInlineError(it.asString()) }
        if (state.isEditable) {
            StackButton(
                stringResource(Res.string.save),
                onSave,
                emphasis = ButtonEmphasis.TONAL,
                enabled = form.hasChanges && !isSaving,
                isBusy = isSaving && form.hasChanges,
            )
        }
    }
}

private class MetadataField(
    val title: StringResource,
    val draft: DraftField,
    val keyboard: KeyboardType,
    val limit: Int? = null,
    val isSentence: Boolean = false,
)

@Composable
private fun ReleaseSection(state: VersionDetailState, actions: VersionDetailActions) {
    StackSectionHeader(stringResource(Res.string.release))
    StackListRow(
        stringResource(Res.string.app_review_information),
        leading = { StackIcon(StackIcons.VerifiedUser, contentDescription = null) },
        onClick = actions.onOpenReviewContact,
        position = RowPosition(0, 3),
    )
    StackListRow(
        stringResource(Res.string.app_store_version_release),
        subtitle = listOfNotNull(state.release.subtitle.asString(), state.releaseDate?.asDateTime()).joinToString(" · "),
        leading = { StackIcon(StackIcons.ArrowUpward, contentDescription = null) },
        onClick = actions.onOpenRelease,
        position = RowPosition(1, 3),
    )
    StackListRow(
        stringResource(Res.string.phased_release),
        subtitle = phasedSubtitle(state.phased),
        leading = { StackIcon(StackIcons.BarChartFilled, contentDescription = null) },
        onClick = actions.onOpenPhasedRelease,
        position = RowPosition(2, 3),
    )
}

@Composable
private fun phasedSubtitle(phased: PhasedReleaseModel?): String {
    val state = phased?.state?.label?.text ?: return stringResource(Res.string.release_update_to_all_users_immediately)
    val day = phased.currentDayNumber?.takeIf { phased.state != PhasedReleaseStatus.COMPLETE }
    return if (day == null) state.asString() else "${state.asString()} · ${stringResource(Res.string.day_of_7, day)}"
}

/** Of the pane, not of the window. */
private val TWO_COLUMNS = 640.dp
private const val PREVIEW = 90

// Previews

internal val previewTexts = AppStoreLocalizationModel(
    "en",
    "en-US",
    description = "Plan a hike, follow it offline and share it with your friends.",
    keywords = "hike,trail,map,offline",
    promotionalText = null,
    supportUrl = "https://example.com/support",
    marketingUrl = "https://example.com",
    whatsNew = "Offline maps for every region.",
)

internal fun previewVersionDetail(
    state: AppStoreState,
    phased: PhasedReleaseModel? = null,
    isEditable: Boolean = false,
): VersionDetailState {
    val version =
        AppStoreVersionModel("1", AppPlatform.IOS, state, versionString = "4.3.0", copyright = "2026 Northwind Labs", appId = "1")
    val label = state.label
    return VersionDetailState(
        isLoading = false,
        version = version,
        status = StateLine(label.text, label.tone),
        build = BuildModel("b", "345", "4.3.0"),
        texts = listOf(previewTexts, previewTexts.copy(id = "pt", locale = "pt-BR")),
        phased = phased,
        actions = when (state) {
            AppStoreState.PENDING_DEVELOPER_RELEASE -> listOf(VersionAction.REJECT, VersionAction.RELEASE)
            AppStoreState.READY_FOR_SALE -> listOf(VersionAction.PAUSE, VersionAction.RELEASE_TO_ALL)
            else -> listOf(VersionAction.SUBMIT)
        },
        isEditable = isEditable,
    )
}

@Composable
private fun PreviewVersion(state: VersionDetailState, change: MetadataForm.() -> Unit = {}) = PreviewTheme {
    val form = remember {
        MetadataForm().apply {
            load(state.texts)
            state.version?.let(::load)
            change()
        }
    }
    VersionDetailScreen(state, form, VersionDetailActions(), rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun EditableVersionPreview() =
    PreviewVersion(
        previewVersionDetail(AppStoreState.PREPARE_FOR_SUBMISSION, isEditable = true),
    ) { copyright.state.edit { append(" Ltd") } }

@StackScreenPreview
@Composable
private fun ScheduledVersionPreview() = PreviewVersion(
    previewVersionDetail(AppStoreState.PREPARE_FOR_SUBMISSION, isEditable = true).let { state ->
        val date = Instant.parse("2026-01-10T15:00:00Z")
        state.copy(version = state.version?.copy(releaseType = ReleaseType.SCHEDULED.raw, earliestReleaseDate = date))
    },
)

@StackScreenPreview
@Composable
private fun PendingVersionPreview() = PreviewVersion(previewVersionDetail(AppStoreState.PENDING_DEVELOPER_RELEASE))

@StackScreenPreview
@Composable
private fun PhasedVersionPreview() = PreviewVersion(
    previewVersionDetail(AppStoreState.READY_FOR_SALE, PhasedReleaseModel("p", PhasedReleaseStatus.ACTIVE, currentDayNumber = 3)),
)

@StackScreenPreview
@Composable
private fun VersionErrorPreview() =
    PreviewVersion(VersionDetailState(isLoading = false, loadError = UiText.of(Res.string.something_went_wrong_try_again)))
