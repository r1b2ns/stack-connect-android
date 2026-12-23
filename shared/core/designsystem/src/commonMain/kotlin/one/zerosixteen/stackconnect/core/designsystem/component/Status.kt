package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.icon.textColorOn
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.androidGlyphColor
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.designsystem.theme.monospace
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.new_text_18fd
import one.zerosixteen.stackconnect.core.resources.private_text
import one.zerosixteen.stackconnect.core.resources.remote_config_change_added
import one.zerosixteen.stackconnect.core.resources.remote_config_change_changed
import one.zerosixteen.stackconnect.core.resources.remote_config_change_moved
import one.zerosixteen.stackconnect.core.resources.remote_config_change_removed
import one.zerosixteen.stackconnect.core.resources.remote_config_change_renamed
import one.zerosixteen.stackconnect.core.resources.remote_config_change_reordered
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** What something is right now, in a word and an icon. It is not a chip: a tap does nothing. */
@Composable
fun StackStatusLabel(text: String, tone: StatusTone, modifier: Modifier = Modifier, icon: DrawableResource? = null) {
    val colors = tone.colors
    Surface(modifier, shape = CircleShape, color = colors.container, contentColor = colors.onContainer) {
        Row(
            Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xxs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) StackIcon(icon, contentDescription = null, size = 14.dp.scaledWithText())
            // A long word of large text has more than one line: it is divided where the language divides it.
            Text(text, style = MaterialTheme.typography.labelMedium.copy(hyphens = Hyphens.Auto))
        }
    }
}

/** A neutral word beside a title: a branch, a role, a version. Never clickable. */
@Composable
fun StackTag(text: String, modifier: Modifier = Modifier, icon: DrawableResource? = null, isMonospaced: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier,
        shape = MaterialTheme.shapes.extraSmall,
        color = scheme.surfaceContainerHighest,
        contentColor = scheme.onSurfaceVariant,
    ) {
        Row(
            Modifier.padding(horizontal = 6.dp, vertical = Spacing.xxs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) StackIcon(icon, contentDescription = null, size = 14.dp.scaledWithText())
            Text(text, style = MaterialTheme.typography.labelMedium.let { if (isMonospaced) it.monospace() else it })
        }
    }
}

/** A name in the fixed color of what it names: a store, a kind of work item. */
@Composable
fun StackBrandTag(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.extraSmall, color = color, contentColor = textColorOn(color)) {
        Text(text, Modifier.padding(horizontal = 6.dp, vertical = Spacing.xxs), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun StackNewBadge(modifier: Modifier = Modifier) {
    Badge(modifier, containerColor = MaterialTheme.colorScheme.primary) { Text(stringResource(Res.string.new_text_18fd)) }
}

/** The count of things that wait, at most `999+`. Say what it counts in the description of the item it is on. */
@Composable
fun StackCountBadge(count: Int, modifier: Modifier = Modifier) {
    if (count > 0) Badge(modifier) { Text(if (count > MAX_COUNT) "$MAX_COUNT+" else count.toString()) }
}

private const val MAX_COUNT = 999

/** The mark of a store and how many of its things there are: the summary of accounts and projects. */
@Composable
fun StackCountLabel(count: Int, label: String, modifier: Modifier = Modifier, mark: @Composable () -> Unit) {
    Row(
        modifier.clearAndSetSemantics { contentDescription = "$label, $count" },
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        mark()
        Text(count.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** What a change did to an item. */
enum class ChangeKind { ADDED, CHANGED, REMOVED, MOVED, REORDERED, RENAMED }

@Composable
fun StackChangeLabel(kind: ChangeKind, modifier: Modifier = Modifier) {
    val (text, tone) = when (kind) {
        ChangeKind.ADDED -> Res.string.remote_config_change_added to StatusTone.SUCCESS
        ChangeKind.CHANGED -> Res.string.remote_config_change_changed to StatusTone.WARNING
        ChangeKind.REMOVED -> Res.string.remote_config_change_removed to StatusTone.ERROR
        ChangeKind.MOVED -> Res.string.remote_config_change_moved to StatusTone.INFO
        ChangeKind.REORDERED -> Res.string.remote_config_change_reordered to StatusTone.INFO
        ChangeKind.RENAMED -> Res.string.remote_config_change_renamed to StatusTone.INFO
    }
    StackStatusLabel(stringResource(text), tone, modifier)
}

/** The state under the title of a row: an icon in its color, the words, and a detail such as a version. */
@Composable
fun StackStatusLine(
    text: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
    icon: DrawableResource = StackIcons.CircleFilled,
    detail: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val isDot = icon == StackIcons.CircleFilled
    val line = with(LocalDensity.current) {
        MaterialTheme.typography.bodySmall.lineHeight
            .toDp()
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        // Beside the first line, also when the text has more.
        Box(Modifier.height(line), contentAlignment = Alignment.Center) {
            StackIcon(icon, contentDescription = null, size = (if (isDot) 8.dp else 16.dp).scaledWithText(), tint = tone.colors.color)
        }
        Text(
            if (detail == null) text else "$text ($detail)",
            Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        trailing?.invoke()
    }
}

enum class PlatformGlyph(internal val label: String) {
    APPLE("iOS"),
    MAC("macOS"),
    TV("tvOS"),
    VISION("visionOS"),
    ANDROID("Android"),
}

@Composable
fun StackPlatformIcon(platform: PlatformGlyph, modifier: Modifier = Modifier, isDecorative: Boolean = false, size: Dp = 16.dp) {
    val icon = when (platform) {
        PlatformGlyph.APPLE -> StackIcons.Smartphone
        PlatformGlyph.MAC -> StackIcons.DesktopWindows
        PlatformGlyph.TV -> StackIcons.Tv
        PlatformGlyph.VISION -> StackIcons.HeadMountedDevice
        PlatformGlyph.ANDROID -> StackIcons.BrandAndroid
    }
    StackIcon(
        icon,
        platform.label.takeUnless { isDecorative },
        modifier,
        size.scaledWithText(),
        if (platform == PlatformGlyph.ANDROID) androidGlyphColor else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Heads the rows of one platform. */
@Composable
fun StackPlatformLabel(platform: PlatformGlyph, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        StackPlatformIcon(platform, isDecorative = true)
        Text(platform.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * A title with the small marks that belong to it. They stay on the line of the title, which gets shorter first. With
 * large text they go below when they have no room: beside the title they would break it in the middle of a word.
 */
@Composable
fun StackMarkedTitle(modifier: Modifier = Modifier, title: @Composable (Modifier) -> Unit, marks: @Composable () -> Unit) {
    val space = Arrangement.spacedBy(Spacing.xs)
    if (isLargeText) {
        FlowRow(modifier, space, itemVerticalAlignment = Alignment.CenterVertically) {
            title(Modifier)
            marks()
        }
    } else {
        Row(modifier, space, Alignment.CenterVertically) {
            title(Modifier.weight(1f, fill = false))
            marks()
        }
    }
}

/** The name of a repository and the lock of a private one. */
@Composable
fun StackRepositoryName(name: String, isPrivate: Boolean, modifier: Modifier = Modifier) {
    StackMarkedTitle(modifier, { Text(name, it) }) {
        if (isPrivate) {
            StackIcon(
                StackIcons.Lock,
                stringResource(Res.string.private_text),
                size = Sizes.iconInText.scaledWithText(),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@StackPreview
@Composable
private fun StatusPreview() = PreviewTheme {
    FlowRow(
        Modifier.padding(Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        StackStatusLabel("Live", StatusTone.SUCCESS, icon = StackIcons.CheckCircle)
        StackStatusLabel("In review", StatusTone.INFO, icon = StackIcons.Schedule)
        StackStatusLabel("Expiring", StatusTone.WARNING, icon = StackIcons.Warning)
        StackStatusLabel("Rejected", StatusTone.ERROR, icon = StackIcons.Cancel)
        StackStatusLabel("Merged", StatusTone.MERGED, icon = StackIcons.Merge)
        StackStatusLabel("Skipped", StatusTone.NEUTRAL, icon = StackIcons.Block)
        StackTag("feature/login", icon = StackIcons.GitBranch, isMonospaced = true)
        StackNewBadge()
        StackCountBadge(1200)
        StackStatusLine("Ready for sale", StatusTone.SUCCESS, detail = "3.0.0", trailing = { StackPlatformIcon(PlatformGlyph.ANDROID) })
        StackRepositoryName("northwind/harbor", isPrivate = true)
    }
}
