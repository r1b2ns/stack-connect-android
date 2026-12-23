package one.zerosixteen.stackconnect.feature.code.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackExternalLink
import one.zerosixteen.stackconnect.core.designsystem.component.StackFilterChip
import one.zerosixteen.stackconnect.core.designsystem.component.StackTag
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryExtras
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostCapability
import one.zerosixteen.stackconnect.core.providers.codehosts.capabilities
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.providers.codehosts.namespace
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_actions_add_to_project
import one.zerosixteen.stackconnect.core.resources.code_actions_fork
import one.zerosixteen.stackconnect.core.resources.code_actions_in_project
import one.zerosixteen.stackconnect.core.resources.code_actions_star
import one.zerosixteen.stackconnect.core.resources.code_actions_starred
import one.zerosixteen.stackconnect.core.resources.code_actions_watch
import one.zerosixteen.stackconnect.core.resources.code_actions_watch_note_github
import one.zerosixteen.stackconnect.core.resources.code_actions_watch_note_gitlab
import one.zerosixteen.stackconnect.core.resources.code_actions_watching
import one.zerosixteen.stackconnect.core.resources.code_home_forked_from
import one.zerosixteen.stackconnect.core.resources.code_home_forked_from_hint
import one.zerosixteen.stackconnect.core.resources.code_home_forks
import one.zerosixteen.stackconnect.core.resources.code_home_license
import one.zerosixteen.stackconnect.core.resources.code_home_stars
import one.zerosixteen.stackconnect.core.resources.code_home_website
import one.zerosixteen.stackconnect.feature.code.common.compact
import one.zerosixteen.stackconnect.feature.code.common.label
import one.zerosixteen.stackconnect.feature.code.history.summary
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** Whose it is, what it is for, and what the user does with it. The name is the title of the screen. */
@Composable
internal fun HomeHeader(repository: CodeRepository, state: RepositoryHomeState, actions: RepositoryHomeActions) = Column(
    Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
    verticalArrangement = Arrangement.spacedBy(Spacing.m),
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        StackProviderTile(state.host.providerType, size = Sizes.icon)
        Text(
            repository.namespace.ifEmpty { state.host.displayName },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        StackTag(stringResource(repository.visibility.label))
    }
    val extras = state.extras
    extras?.forkedFrom?.let { ForkedFrom(it, state.isOpeningParent, actions.onOpenParent) }
    repository.summary?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
    if (extras != null) Facts(extras, actions.onOpenWebsite)
    Marks(state, actions)
    if (extras?.isWatching == true) {
        Text(
            stringResource(
                if (state.host ==
                    CodeHostKind.GITLAB
                ) {
                    Res.string.code_actions_watch_note_gitlab
                } else {
                    Res.string.code_actions_watch_note_github
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ForkedFrom(parent: String, isOpening: Boolean, onOpen: () -> Unit) {
    val hint = stringResource(Res.string.code_home_forked_from_hint)
    StackButton(
        stringResource(Res.string.code_home_forked_from, parent),
        onOpen,
        Modifier.semantics { onClick(hint, action = null) },
        emphasis = ButtonEmphasis.TEXT,
        size = ButtonSize.EXTRA_SMALL,
        icon = StackIcons.GitFork,
        isBusy = isOpening,
    )
}

@Composable
private fun Facts(extras: CodeRepositoryExtras, onOpenWebsite: (String) -> Unit) = Column {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        extras.stars?.let { Fact(StackIcons.Star, stringResource(Res.string.code_home_stars, it.compact())) }
        extras.forks?.let { Fact(StackIcons.GitFork, stringResource(Res.string.code_home_forks, it.compact())) }
        extras.license?.let {
            val description = stringResource(Res.string.code_home_license, it)
            Fact(StackIcons.AccountBalance, it, Modifier.clearAndSetSemantics { contentDescription = description })
        }
    }
    extras.website?.let { website ->
        val shown = website.substringAfter("://").removePrefix("www.").trimEnd('/')
        val description = stringResource(Res.string.code_home_website, shown)
        StackExternalLink(shown, { onOpenWebsite(website) }, Modifier.semantics { contentDescription = description })
    }
}

@Composable
private fun Fact(icon: DrawableResource, text: String, modifier: Modifier = Modifier) = Row(
    modifier,
    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
) {
    StackIcon(icon, contentDescription = null, size = Sizes.iconInText.scaledWithText(), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Marks(state: RepositoryHomeState, actions: RepositoryHomeActions) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    val extras = state.extras
    if (extras != null && CodeHostCapability.STARRING in state.host.capabilities) {
        val isStarred = extras.isStarred == true
        StackFilterChip(
            stringResource(if (isStarred) Res.string.code_actions_starred else Res.string.code_actions_star),
            isStarred,
            actions.onToggleStar,
        )
    }
    if (extras != null && CodeHostCapability.WATCHING in state.host.capabilities) {
        val isWatching = extras.isWatching == true
        StackFilterChip(
            stringResource(if (isWatching) Res.string.code_actions_watching else Res.string.code_actions_watch),
            isWatching,
            actions.onToggleWatch,
        )
    }
    StackButton(
        stringResource(if (state.isInProject) Res.string.code_actions_in_project else Res.string.code_actions_add_to_project),
        actions.onAddToProject,
        emphasis = ButtonEmphasis.OUTLINED,
        size = ButtonSize.EXTRA_SMALL,
        icon = if (state.isInProject) StackIcons.Check else StackIcons.Add,
    )
    StackButton(
        stringResource(Res.string.code_actions_fork),
        actions.onFork,
        emphasis = ButtonEmphasis.OUTLINED,
        size = ButtonSize.EXTRA_SMALL,
        icon = StackIcons.GitFork,
    )
}
