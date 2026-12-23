package one.zerosixteen.stackconnect.feature.projects.list

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackIntroSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackIntroStage
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepPage
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.an_item_can_be_in_more_than_one_project
import one.zerosixteen.stackconnect.core.resources.android_all_ios_apps
import one.zerosixteen.stackconnect.core.resources.android_app
import one.zerosixteen.stackconnect.core.resources.android_projects_intro_groups
import one.zerosixteen.stackconnect.core.resources.android_projects_intro_screen
import one.zerosixteen.stackconnect.core.resources.client_x
import one.zerosixteen.stackconnect.core.resources.create_first_project
import one.zerosixteen.stackconnect.core.resources.firebase
import one.zerosixteen.stackconnect.core.resources.get_started
import one.zerosixteen.stackconnect.core.resources.group_what_belongs_to_the_same_product
import one.zerosixteen.stackconnect.core.resources.it_links_it_doesnt_copy
import one.zerosixteen.stackconnect.core.resources.keys_stay_on_this_device
import one.zerosixteen.stackconnect.core.resources.mobile_apps_firebase_projects_and
import one.zerosixteen.stackconnect.core.resources.one_screen_per_project
import one.zerosixteen.stackconnect.core.resources.organize_projects_into_groups
import one.zerosixteen.stackconnect.core.resources.repository
import one.zerosixteen.stackconnect.core.resources.team_ios
import one.zerosixteen.stackconnect.core.sync.data.ProjectItemKind
import one.zerosixteen.stackconnect.feature.projects.common.icon
import one.zerosixteen.stackconnect.feature.projects.common.title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What the tab is for, on the first visit. @param hasProjects whether there is one already */
@Composable
internal fun ProjectsIntro(hasProjects: Boolean, onTap: (AnalyticsButton) -> Unit, onClose: () -> Unit, onCreate: () -> Unit) {
    val pager = rememberPagerState { PAGES }
    StackIntroSheet(
        pager,
        finishText = stringResource(if (hasProjects) Res.string.get_started else Res.string.create_first_project),
        onFinish = {
            onTap(if (hasProjects) AnalyticsButton.DONE else AnalyticsButton.CREATE_PROJECT)
            onClose()
            if (!hasProjects) onCreate()
        },
        onSkip = {
            onTap(AnalyticsButton.SKIP)
            onClose()
        },
        onDismiss = onClose,
        onNext = { onTap(AnalyticsButton.CONTINUE) },
    ) { index, isActive -> IntroPage(index, isActive) }
}

private const val PAGES = 4

@Composable
private fun IntroPage(index: Int, isActive: Boolean) {
    val (title, message) = when (index) {
        0 -> Res.string.group_what_belongs_to_the_same_product to Res.string.mobile_apps_firebase_projects_and
        1 -> Res.string.one_screen_per_project to Res.string.android_projects_intro_screen
        2 -> Res.string.it_links_it_doesnt_copy to Res.string.an_item_can_be_in_more_than_one_project
        else -> Res.string.organize_projects_into_groups to Res.string.android_projects_intro_groups
    }
    StackStepPage(stringResource(title), stringResource(message)) {
        StackIntroStage(isActive) { isShown ->
            when (index) {
                0 -> FolderStage(isShown)
                1 -> ScreenStage(isShown)
                2 -> LinksStage(isShown)
                else -> GroupsStage(isShown)
            }
        }
    }
}

@Composable
private fun appearing(isShown: Boolean, delay: Int = 0): Float {
    val progress by animateFloatAsState(if (isShown) 1f else 0f, tween(durationMillis = 400, delayMillis = if (isShown) delay else 0))
    return progress
}

private fun Modifier.rising(progress: Float): Modifier = graphicsLayer {
    alpha = progress
    translationY = (1f - progress) * Spacing.xl.toPx()
}

private val STAGE_WIDTH = Spacing.xxxl * 8

/** One line of a drawing: what a row of the app looks like. */
@Composable
private fun Line(
    text: String,
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit = {},
) = Surface(
    modifier.widthIn(max = STAGE_WIDTH).fillMaxWidth(),
    MaterialTheme.shapes.medium,
    MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    Row(
        Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
        Arrangement.spacedBy(Spacing.m),
        Alignment.CenterVertically,
    ) {
        leading()
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1)
        trailing()
    }
}

/** What belongs together goes into one folder. */
@Composable
private fun FolderStage(isShown: Boolean) = Row(
    Modifier.padding(horizontal = Spacing.l),
    Arrangement.spacedBy(Spacing.m),
    Alignment.CenterVertically,
) {
    val parts = listOf(
        Triple(StackIcons.AppsFilled, TileColors.green, Res.string.android_app),
        Triple(StackIcons.LocalFireDepartmentFilled, TileColors.orange, Res.string.firebase),
        Triple(StackIcons.Code, TileColors.gray, Res.string.repository),
    )
    Column(Modifier.weight(1f), Arrangement.spacedBy(Spacing.s)) {
        parts.forEachIndexed { index, (icon, color, text) ->
            Line(stringResource(text), Modifier.rising(appearing(isShown, index * 200)), { StackIconTile(icon, color) })
        }
    }
    val folder = appearing(isShown, delay = 700)
    StackIcon(StackIcons.ArrowForward, contentDescription = null, Modifier.graphicsLayer { alpha = folder })
    StackIconTile(
        StackIcons.FolderFilled,
        TileColors.orange,
        Modifier.graphicsLayer {
            scaleX = folder
            scaleY = folder
        },
        size = Sizes.iconHero,
    )
}

/** The screen of a project fills in, then one item is pinned. */
@Composable
private fun ScreenStage(isShown: Boolean) = Column(Modifier.padding(horizontal = Spacing.xl), Arrangement.spacedBy(Spacing.s)) {
    val pinned = appearing(isShown, delay = 900)
    SAMPLE_ITEMS.forEachIndexed { index, (kind, name) ->
        Line(
            name,
            Modifier.rising(appearing(isShown, index * 200)),
            { StackIconTile(kind.icon, kind.sampleColor) },
        ) {
            if (index == 0) {
                StackIcon(
                    StackIcons.KeepFilled,
                    contentDescription = null,
                    Modifier.graphicsLayer {
                        scaleX = pinned
                        scaleY = pinned
                    },
                    size = Sizes.iconSmall,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private val SAMPLE_ITEMS = listOf(
    ProjectItemKind.APP_STORE to "Pocket",
    ProjectItemKind.FIREBASE to "pocket-prod",
    ProjectItemKind.CODE to "pocket-android",
)

private val ProjectItemKind.sampleColor
    get() = when (this) {
        ProjectItemKind.APP_STORE -> TileColors.blue
        ProjectItemKind.GOOGLE_PLAY -> TileColors.green
        ProjectItemKind.FIREBASE -> TileColors.orange
        ProjectItemKind.CODE -> TileColors.gray
    }

/** One app in two projects. The keys stay out of it. */
@Composable
private fun LinksStage(isShown: Boolean) = Column(
    Modifier.padding(horizontal = Spacing.l),
    Arrangement.spacedBy(Spacing.l),
    Alignment.CenterHorizontally,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
        Tile("Pocket", Modifier.rising(appearing(isShown)))
        StackIcon(StackIcons.Link, contentDescription = null, Modifier.rising(appearing(isShown, delay = 250)))
        Column(Modifier.weight(1f), Arrangement.spacedBy(Spacing.s)) {
            val projects = listOf(Res.string.client_x to TileColors.purple, Res.string.android_all_ios_apps to TileColors.pink)
            projects.forEachIndexed { index, (text, color) ->
                Line(
                    stringResource(text),
                    Modifier.rising(appearing(isShown, 500 + index * 200)),
                    { StackIconTile(StackIcons.LayersFilled, color) },
                )
            }
        }
    }
    Row(Modifier.rising(appearing(isShown, delay = 1_000)), Arrangement.spacedBy(Spacing.s), Alignment.CenterVertically) {
        StackIcon(StackIcons.LockFilled, contentDescription = null, size = Sizes.iconInText, tint = MaterialTheme.colorScheme.primary)
        Text(
            stringResource(Res.string.keys_stay_on_this_device),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun Tile(name: String, modifier: Modifier = Modifier) =
    Column(modifier, Arrangement.spacedBy(Spacing.xs), Alignment.CenterHorizontally) {
        StackIconTile(StackIcons.AppsFilled, TileColors.blue, size = Sizes.iconHero)
        Text(name, style = MaterialTheme.typography.labelMedium)
    }

/** A project goes from one group to the other. */
@Composable
private fun GroupsStage(isShown: Boolean) {
    val moved = appearing(isShown, delay = 600)
    Row(Modifier.padding(horizontal = Spacing.l), Arrangement.spacedBy(Spacing.m)) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(Spacing.s)) {
            GroupTitle(Res.string.client_x)
            Line("Trailhead", leading = { StackIconTile(StackIcons.LayersFilled, TileColors.green) })
            Box(Modifier.graphicsLayer { alpha = 1f - moved }) { MovingProject() }
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(Spacing.s)) {
            GroupTitle(Res.string.team_ios)
            Box(
                Modifier.graphicsLayer {
                    alpha = moved
                    translationX = (moved - 1f) * Spacing.xxxl.toPx()
                },
            ) { MovingProject() }
        }
    }
}

@Composable
private fun MovingProject() = Line("Pocket", leading = { StackIconTile(StackIcons.BoltFilled, TileColors.purple) })

@Composable
private fun GroupTitle(text: StringResource) =
    Text(stringResource(text), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)

@Composable
private fun PreviewPage(index: Int) = PreviewTheme { IntroPage(index, isActive = true) }

@StackPreview
@Composable
private fun FolderPagePreview() = PreviewPage(0)

@StackPreview
@Composable
private fun ScreenPagePreview() = PreviewPage(1)

@StackPreview
@Composable
private fun LinksPagePreview() = PreviewPage(2)

@StackPreview
@Composable
private fun GroupsPagePreview() = PreviewPage(3)
