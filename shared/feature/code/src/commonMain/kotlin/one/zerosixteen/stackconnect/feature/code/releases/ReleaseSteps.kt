package one.zerosixteen.stackconnect.feature.code.releases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.markdown.StackMarkdownEditor
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeTagNameIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_code_release_choose_tag
import one.zerosixteen.stackconnect.core.resources.code_new_release_badge_draft
import one.zerosixteen.stackconnect.core.resources.code_new_release_badge_latest
import one.zerosixteen.stackconnect.core.resources.code_new_release_badge_upcoming
import one.zerosixteen.stackconnect.core.resources.code_new_release_compare_with
import one.zerosixteen.stackconnect.core.resources.code_new_release_compare_with_none
import one.zerosixteen.stackconnect.core.resources.code_new_release_date
import one.zerosixteen.stackconnect.core.resources.code_new_release_date_now
import one.zerosixteen.stackconnect.core.resources.code_new_release_existing_empty
import one.zerosixteen.stackconnect.core.resources.code_new_release_existing_footer
import one.zerosixteen.stackconnect.core.resources.code_new_release_generate_again
import one.zerosixteen.stackconnect.core.resources.code_new_release_generate_footer_github
import one.zerosixteen.stackconnect.core.resources.code_new_release_generate_footer_gitlab
import one.zerosixteen.stackconnect.core.resources.code_new_release_generate_github
import one.zerosixteen.stackconnect.core.resources.code_new_release_generate_gitlab
import one.zerosixteen.stackconnect.core.resources.code_new_release_links
import one.zerosixteen.stackconnect.core.resources.code_new_release_milestones
import one.zerosixteen.stackconnect.core.resources.code_new_release_notes
import one.zerosixteen.stackconnect.core.resources.code_new_release_notes_accessibility
import one.zerosixteen.stackconnect.core.resources.code_new_release_prerelease
import one.zerosixteen.stackconnect.core.resources.code_new_release_review_footer_draft
import one.zerosixteen.stackconnect.core.resources.code_new_release_review_footer_github
import one.zerosixteen.stackconnect.core.resources.code_new_release_review_footer_gitlab
import one.zerosixteen.stackconnect.core.resources.code_new_release_review_new_tag
import one.zerosixteen.stackconnect.core.resources.code_new_release_review_none
import one.zerosixteen.stackconnect.core.resources.code_new_release_review_notes_empty
import one.zerosixteen.stackconnect.core.resources.code_new_release_review_notes_line
import one.zerosixteen.stackconnect.core.resources.code_new_release_review_notes_lines
import one.zerosixteen.stackconnect.core.resources.code_new_release_review_source
import one.zerosixteen.stackconnect.core.resources.code_new_release_review_tag_commit
import one.zerosixteen.stackconnect.core.resources.code_new_release_tag
import one.zerosixteen.stackconnect.core.resources.code_new_release_tag_existing
import one.zerosixteen.stackconnect.core.resources.code_new_release_tag_footer_github
import one.zerosixteen.stackconnect.core.resources.code_new_release_tag_footer_github_no_version
import one.zerosixteen.stackconnect.core.resources.code_new_release_tag_footer_gitlab
import one.zerosixteen.stackconnect.core.resources.code_new_release_tag_message
import one.zerosixteen.stackconnect.core.resources.code_new_release_tag_new
import one.zerosixteen.stackconnect.core.resources.code_new_release_title_field
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.ProblemRow
import one.zerosixteen.stackconnect.feature.code.common.ago
import one.zerosixteen.stackconnect.feature.code.common.asDateTime
import one.zerosixteen.stackconnect.feature.code.common.shortSha
import one.zerosixteen.stackconnect.feature.code.list.host
import one.zerosixteen.stackconnect.feature.code.refs.BranchField
import one.zerosixteen.stackconnect.feature.code.refs.BranchPickerDialog
import one.zerosixteen.stackconnect.feature.code.refs.RefRow
import one.zerosixteen.stackconnect.feature.code.refs.TagBlocked
import one.zerosixteen.stackconnect.feature.code.refs.TagNameField
import one.zerosixteen.stackconnect.feature.code.review.notes
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun TagStep(state: NewReleaseState, fields: NewReleaseFields, actions: NewReleaseActions) {
    state.loadProblem?.let { ProblemRow(it, onRetry = actions.onReload) }
    val newTag = stringResource(Res.string.code_new_release_tag_new)
    val existingTag = stringResource(Res.string.code_new_release_tag_existing)
    StackSegmentedChoice(TagMode.entries, state.mode, { if (it == TagMode.NEW) newTag else existingTag }, actions.onMode)
    if (state.mode == TagMode.NEW) NewTagFields(state, fields, actions) else ExistingTag(state, actions.onTag)
}

@Composable
private fun NewTagFields(state: NewReleaseState, fields: NewReleaseFields, actions: NewReleaseActions) {
    TagNameField(
        fields.name,
        state.suggestions,
        state.nameIssue.takeIf { state.showsProblems || it != CodeTagNameIssue.EMPTY },
        isEnabled = true,
        actions.onSuggest,
    )
    BranchField(state.branches, state.branch, actions.onBranch)
    if (state.host == CodeHostKind.GITLAB) {
        StackTextField(
            fields.message,
            stringResource(Res.string.code_new_release_tag_message),
            maxLines = 4,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
    }
    val latest = state.suggestions.latest
    StackSectionFooter(
        when {
            state.host == CodeHostKind.GITLAB -> stringResource(Res.string.code_new_release_tag_footer_gitlab)
            latest == null -> stringResource(Res.string.code_new_release_tag_footer_github_no_version)
            else -> stringResource(Res.string.code_new_release_tag_footer_github, latest)
        },
    )
}

@Composable
private fun ExistingTag(state: NewReleaseState, onSelect: (RefRow) -> Unit) = Column {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    when {
        state.tag != null || state.freeTags.isNotEmpty() -> {
            TagRow(stringResource(Res.string.code_new_release_tag), state.tag, isEnabled = state.freeTags.isNotEmpty()) { isOpen = true }
            if (state.showsProblems && state.tag == null) StackInlineError(stringResource(Res.string.android_code_release_choose_tag))
            StackSectionFooter(stringResource(Res.string.code_new_release_existing_footer))
        }

        state.tags.isLoading -> {
            StackLoading(Modifier.fillMaxWidth().padding(Spacing.l))
        }

        else -> {
            StackPlaceholderRow(stringResource(Res.string.code_new_release_existing_empty))
        }
    }
    if (isOpen) {
        BranchPickerDialog(state.freeTags, state.tag?.reference, onSelect = {
            isOpen = false
            onSelect(it)
        }, onDismiss = { isOpen = false }, isOfTags = true)
    }
}

/** The tag of a form. A tap opens all of them. */
@Composable
private fun TagRow(label: String, tag: RefRow?, isEnabled: Boolean, none: String? = null, onOpen: () -> Unit) = StackListRow(
    label,
    subtitle = tag?.let { listOfNotNull(it.name, it.date?.ago()).joinToString(" · ") }
        ?: none ?: stringResource(Res.string.android_code_release_choose_tag),
    leading = { StackIcon(StackIcons.Sell, contentDescription = null) },
    trailing = { StackIcon(StackIcons.ExpandMore, contentDescription = null) },
    onClick = onOpen,
    enabled = isEnabled,
    position = RowPosition(0, 1),
)

@Composable
internal fun NotesStep(state: NewReleaseState, fields: NewReleaseFields, actions: NewReleaseActions) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val isGitLab = state.host == CodeHostKind.GITLAB
    val none = stringResource(Res.string.code_new_release_compare_with_none)
    StackTextField(
        fields.title,
        stringResource(Res.string.code_new_release_title_field),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
    )
    Column {
        TagRow(
            stringResource(Res.string.code_new_release_compare_with),
            state.previous,
            state.otherTags.isNotEmpty(),
            none,
        ) { isOpen = true }
        StackButton(
            stringResource(
                when {
                    state.hasGenerated -> Res.string.code_new_release_generate_again
                    isGitLab -> Res.string.code_new_release_generate_gitlab
                    else -> Res.string.code_new_release_generate_github
                },
            ),
            actions.onGenerate,
            Modifier.padding(top = Spacing.m),
            emphasis = ButtonEmphasis.TONAL,
            icon = StackIcons.AutoAwesome,
            enabled = !state.isReadOnly,
            isBusy = state.isGenerating,
        )
        StackSectionFooter(
            stringResource(
                if (isGitLab) Res.string.code_new_release_generate_footer_gitlab else Res.string.code_new_release_generate_footer_github,
            ),
        )
    }
    StackMarkdownEditor(fields.notes, stringResource(Res.string.code_new_release_notes_accessibility))
    if (isOpen) {
        BranchPickerDialog(
            state.otherTags,
            state.previous?.reference,
            onSelect = {
                isOpen = false
                actions.onPrevious(it)
            },
            onDismiss = { isOpen = false },
            isOfTags = true,
            noneText = none,
            onNone = {
                isOpen = false
                actions.onPrevious(null)
            },
        )
    }
}

@Composable
internal fun ReviewStep(state: NewReleaseState, fields: NewReleaseFields) {
    val extras = state.extras
    val isGitLab = state.host == CodeHostKind.GITLAB
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(state.path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            fields.title.text
                .trim()
                .ifEmpty { state.tagName }
                .toString(),
            style = MaterialTheme.typography.titleLarge,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (isGitLab) {
                if (extras.isScheduled) StackStatusLabel(stringResource(Res.string.code_new_release_badge_upcoming), StatusTone.INFO)
            } else {
                if (extras.isDraft) StackStatusLabel(stringResource(Res.string.code_new_release_badge_draft), StatusTone.NEUTRAL)
                if (extras.isPrerelease) StackStatusLabel(stringResource(Res.string.code_new_release_prerelease), StatusTone.WARNING)
                if (extras.isLatest) StackStatusLabel(stringResource(Res.string.code_new_release_badge_latest), StatusTone.SUCCESS)
            }
        }
    }
    if (state.isBlocked) TagBlocked(state.host)
    val rows = facts(state, fields.notes.text.toString())
    Column {
        rows.forEachIndexed { index, (label, value) ->
            StackListRow(value, overline = label, position = RowPosition(index, rows.size))
        }
    }
    StackSectionFooter(
        stringResource(
            when {
                isGitLab -> Res.string.code_new_release_review_footer_gitlab
                extras.isDraft -> Res.string.code_new_release_review_footer_draft
                else -> Res.string.code_new_release_review_footer_github
            },
        ),
    )
}

/** What will be published, a line each. */
@Composable
private fun facts(state: NewReleaseState, notes: String): List<Pair<String, String>> {
    val extras = state.extras
    val isNew = state.mode == TagMode.NEW
    val lines = notes.lines().count { it.isNotBlank() }
    val none = stringResource(Res.string.code_new_release_review_none)
    val tag = stringResource(Res.string.code_new_release_tag) to
        if (isNew) stringResource(Res.string.code_new_release_review_new_tag, state.tagName) else state.tagName
    val source = stringResource(Res.string.code_new_release_review_source) to
        if (isNew) {
            state.branch?.let { branch -> branch.name + branch.sha?.let { " (${it.shortSha})" }.orEmpty() }.orEmpty()
        } else {
            stringResource(Res.string.code_new_release_review_tag_commit)
        }
    val text = stringResource(Res.string.code_new_release_notes) to when (lines) {
        0 -> stringResource(Res.string.code_new_release_review_notes_empty)
        1 -> stringResource(Res.string.code_new_release_review_notes_line)
        else -> stringResource(Res.string.code_new_release_review_notes_lines, lines.toString())
    }
    if (state.host != CodeHostKind.GITLAB) return listOf(tag, source, text)
    val date = if (extras.isScheduled) extras.date.asDateTime() else stringResource(Res.string.code_new_release_date_now)
    return listOf(
        tag,
        source,
        text,
        stringResource(Res.string.code_new_release_date) to date,
        stringResource(Res.string.code_new_release_milestones) to extras.chosenMilestones.joinToString().ifEmpty { none },
        stringResource(Res.string.code_new_release_links) to extras.links.size.toString(),
    )
}
