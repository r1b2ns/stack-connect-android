package one.zerosixteen.stackconnect.feature.push.project

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.firebase_projects_have_no_push
import one.zerosixteen.stackconnect.core.resources.none_of_this_projects_items_can_send
import one.zerosixteen.stackconnect.core.resources.of_on
import one.zerosixteen.stackconnect.core.resources.push
import one.zerosixteen.stackconnect.core.resources.push_isnt_configured_in_this_build_of
import one.zerosixteen.stackconnect.core.resources.turn_on_push_notifications_for_the_apps
import one.zerosixteen.stackconnect.feature.push.common.ConditionCard
import one.zerosixteen.stackconnect.feature.push.common.NotificationsOffCard
import org.jetbrains.compose.resources.stringResource

/** The alerts of the items of one project, by provider. */
@Composable
internal fun ProjectPushScreen(
    state: ProjectPushState,
    onProvider: (ProviderType) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(Res.string.push),
            subtitle = state.name.ifEmpty { null },
            onBack = onBack,
            scrollBehavior = it,
        )
    },
    modifier = modifier,
) { padding ->
    val providers = state.providers
    when {
        providers == null -> StackSkeletonRows(Modifier.padding(padding), count = 3)

        providers.isEmpty() -> StackEmptyState(
            stringResource(Res.string.push),
            Modifier.padding(padding),
            message = stringResource(Res.string.none_of_this_projects_items_can_send),
            icon = StackIcons.NotificationsOff,
        )

        else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = Spacing.xl)) {
            if (!state.areNotificationsAllowed) item(key = "notifications") { NotificationsOffCard(onOpenSettings) }
            item(key = "intro") { StackSectionFooter(stringResource(Res.string.turn_on_push_notifications_for_the_apps, state.name)) }
            if (!state.isConfigured) {
                item(key = "notConfigured") {
                    ConditionCard(stringResource(Res.string.push_isnt_configured_in_this_build_of), button = null, onButton = {})
                }
            }
            stackGroup(providers, key = { it.provider.raw }) { row, position ->
                StackListRow(
                    row.provider.style.name,
                    value = stringResource(Res.string.of_on, row.onCount, row.total),
                    leading = { StackProviderTile(row.provider) },
                    onClick = { onProvider(row.provider) },
                    position = position,
                )
            }
            if (state.hasFirebase) item(key = "firebase") { StackSectionFooter(stringResource(Res.string.firebase_projects_have_no_push)) }
        }
    }
}

@Composable
private fun PreviewProject(state: ProjectPushState) = PreviewTheme { ProjectPushScreen(state, {}, {}, {}) }

@StackScreenPreview
@Composable
private fun ProjectPushPreview() = PreviewProject(
    ProjectPushState(
        "Trailhead",
        listOf(ProjectProvider(ProviderType.APPLE, 1, 1), ProjectProvider(ProviderType.GITHUB, 1, 3)),
        hasFirebase = true,
        areNotificationsAllowed = false,
    ),
)

@StackScreenPreview
@Composable
private fun EmptyProjectPushPreview() = PreviewProject(ProjectPushState("Trailhead", emptyList()))
