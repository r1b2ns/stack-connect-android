package one.zerosixteen.stackconnect.feature.code.releases

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChipFlow
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeReleaseLink
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_new_release_date_footer
import one.zerosixteen.stackconnect.core.resources.code_new_release_date_header
import one.zerosixteen.stackconnect.core.resources.code_new_release_date_now
import one.zerosixteen.stackconnect.core.resources.code_new_release_date_schedule
import one.zerosixteen.stackconnect.core.resources.code_new_release_draft
import one.zerosixteen.stackconnect.core.resources.code_new_release_files
import one.zerosixteen.stackconnect.core.resources.code_new_release_files_footer
import one.zerosixteen.stackconnect.core.resources.code_new_release_files_github
import one.zerosixteen.stackconnect.core.resources.code_new_release_gitlab_info
import one.zerosixteen.stackconnect.core.resources.code_new_release_latest
import one.zerosixteen.stackconnect.core.resources.code_new_release_link_remove
import one.zerosixteen.stackconnect.core.resources.code_new_release_links
import one.zerosixteen.stackconnect.core.resources.code_new_release_links_add
import one.zerosixteen.stackconnect.core.resources.code_new_release_links_footer
import one.zerosixteen.stackconnect.core.resources.code_new_release_milestones
import one.zerosixteen.stackconnect.core.resources.code_new_release_milestones_empty
import one.zerosixteen.stackconnect.core.resources.code_new_release_prerelease
import one.zerosixteen.stackconnect.core.resources.code_new_release_publishing
import one.zerosixteen.stackconnect.core.resources.code_new_release_publishing_footer
import one.zerosixteen.stackconnect.feature.code.list.host
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

@Immutable
internal class ReleaseExtrasActions(
    val onDraft: (Boolean) -> Unit,
    val onPrerelease: (Boolean) -> Unit,
    val onLatest: (Boolean) -> Unit,
    val onAttach: (String) -> Unit,
    val onScheduled: (Boolean) -> Unit,
    val onDate: (Instant) -> Unit,
    val onMilestone: (String) -> Unit,
    val onAddLink: (CodeReleaseLink) -> Unit,
    val onRemoveLink: (CodeReleaseLink) -> Unit,
)

@Composable
internal fun OptionsStep(state: NewReleaseState, actions: ReleaseExtrasActions) {
    if (state.host == CodeHostKind.GITLAB) GitLabOptions(state.extras, actions) else GitHubOptions(state.extras, state.webUrl, actions)
}

@Composable
private fun GitHubOptions(extras: ReleaseExtras, webUrl: String?, actions: ReleaseExtrasActions) {
    Column {
        StackSectionHeader(stringResource(Res.string.code_new_release_publishing))
        StackToggleRow(stringResource(Res.string.code_new_release_draft), extras.isDraft, actions.onDraft, position = RowPosition(0, 3))
        StackToggleRow(
            stringResource(Res.string.code_new_release_prerelease),
            extras.isPrerelease,
            actions.onPrerelease,
            position = RowPosition(1, 3),
        )
        StackToggleRow(
            stringResource(Res.string.code_new_release_latest),
            extras.isLatest,
            actions.onLatest,
            enabled = !extras.isDraft && !extras.isPrerelease,
            position = RowPosition(2, 3),
        )
        StackSectionFooter(stringResource(Res.string.code_new_release_publishing_footer))
    }
    if (webUrl != null) {
        Column {
            StackSectionHeader(stringResource(Res.string.code_new_release_files))
            StackListRow(
                stringResource(Res.string.code_new_release_files_github),
                trailing = { StackIcon(StackIcons.OpenInNew, contentDescription = null) },
                onClick = { actions.onAttach(webUrl) },
                position = RowPosition(0, 1),
            )
            StackSectionFooter(stringResource(Res.string.code_new_release_files_footer))
        }
    }
}

@Composable
private fun GitLabOptions(extras: ReleaseExtras, actions: ReleaseExtrasActions) {
    val now = stringResource(Res.string.code_new_release_date_now)
    val later = stringResource(Res.string.code_new_release_date_schedule)
    Column {
        StackSectionHeader(stringResource(Res.string.code_new_release_date_header))
        StackSegmentedChoice(
            listOf(false, true),
            extras.isScheduled,
            { if (it) later else now },
            actions.onScheduled,
            Modifier.padding(bottom = Spacing.s),
        )
        if (extras.isScheduled) {
            ReleaseDateField(extras.date, extras.isDateInPast, actions.onDate)
            StackSectionFooter(stringResource(Res.string.code_new_release_date_footer))
        }
    }
    Column {
        StackSectionHeader(stringResource(Res.string.code_new_release_milestones))
        if (extras.milestones.isEmpty()) {
            StackPlaceholderRow(stringResource(Res.string.code_new_release_milestones_empty))
        } else {
            StackFilterChipFlow(extras.milestones, { it in extras.chosenMilestones }, { it }, actions.onMilestone)
        }
    }
    Links(extras.links, actions)
    StackNoticeRow(stringResource(Res.string.code_new_release_gitlab_info))
}

@Composable
private fun Links(links: List<CodeReleaseLink>, actions: ReleaseExtrasActions) = Column {
    var isAdding by rememberSaveable { mutableStateOf(false) }
    StackSectionHeader(stringResource(Res.string.code_new_release_links))
    links.forEachIndexed { index, link ->
        StackListRow(
            link.name,
            subtitle = stringResource(link.kind.title),
            trailing = {
                StackIconButton(StackIcons.Delete, stringResource(Res.string.code_new_release_link_remove), { actions.onRemoveLink(link) })
            },
            position = RowPosition(index, links.size),
        )
    }
    StackButton(
        stringResource(Res.string.code_new_release_links_add),
        { isAdding = true },
        Modifier.padding(vertical = Spacing.s),
        emphasis = ButtonEmphasis.TONAL,
        icon = StackIcons.Add,
    )
    StackSectionFooter(stringResource(Res.string.code_new_release_links_footer))
    if (isAdding) {
        ReleaseLinkSheet(onAdd = {
            isAdding = false
            actions.onAddLink(it)
        }, onDismiss = { isAdding = false })
    }
}
