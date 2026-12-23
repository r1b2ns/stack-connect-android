package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAvatar
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.theme.DiffColors
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.TintPair
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.designsystem.theme.monospace
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.kind
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.hide
import one.zerosixteen.stackconnect.core.resources.hide_item_action_show
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** Where a row is in its block. Rows with a position are drawn as one block of rounded containers. */
@Immutable
data class RowPosition(val index: Int, val count: Int) {
    internal val isLast: Boolean get() = index == count - 1
}

/** The side margin of blocks of rows. `null`: the margin of the screen. A card or a dialog has its own: 0. */
val LocalGroupMargin = compositionLocalOf<Dp?> { null }

/** The color behind rows without a position. Unspecified: the surface of the screen. A sheet shows through them. */
val LocalRowContainer = compositionLocalOf { Color.Unspecified }

/** What a tap on a row does. */
sealed interface RowAction {
    data object None : RowAction

    /** @param isSelected `null` in a list where nothing is ever selected. */
    data class Click(val isSelected: Boolean? = null, val onClick: () -> Unit) : RowAction

    data class Toggle(val isChecked: Boolean, val role: Role, val onChange: (Boolean) -> Unit) : RowAction

    data class Choose(val isSelected: Boolean, val onClick: () -> Unit) : RowAction
}

/**
 * The row every other row is made of. It is one stop for TalkBack.
 *
 * @param position set when the row belongs to a block, see [RowPosition].
 * @param badge a word or a button with one, at the end of the row. With large text it goes below: beside the title it
 * would leave no room for it.
 * @param name what the buttons of the row are about, see [LocalItemName]. Rows with a plain title set it on their own.
 */
@Composable
fun StackRow(
    modifier: Modifier = Modifier,
    action: RowAction = RowAction.None,
    position: RowPosition? = null,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    overline: (@Composable () -> Unit)? = null,
    supporting: (@Composable () -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    badge: (@Composable () -> Unit)? = null,
    name: String? = null,
    title: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = if (position == null) {
        val container = LocalRowContainer.current.takeOrElse { scheme.surface }
        ListItemDefaults.colors(containerColor = container, disabledContainerColor = container)
    } else {
        // A row that is off stays part of its group.
        ListItemDefaults.segmentedColors(
            containerColor = scheme.surfaceContainerLow,
            disabledContainerColor = scheme.surfaceContainerLow,
        )
    }
    val isBadgeBelow = badge != null && isLargeText
    val end = named(name, if (isBadgeBelow) listOf(trailing) else listOf(badge, trailing)) { parts ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            parts.forEach { it() }
        }
    }
    val supportingParts = if (isBadgeBelow) listOf(supporting, badge) else listOf(supporting)
    val below = named(name, supportingParts) { parts ->
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { parts.forEach { it() } }
    }?.let { lines -> (@Composable { FreshBaselines(lines) }) }
    val shapes = if (position == null) ListItemDefaults.shapes() else ListItemDefaults.segmentedShapes(position.index, position.count)
    val placed = if (position == null) {
        modifier
    } else {
        modifier
            .padding(horizontal = LocalGroupMargin.current ?: screenMargin())
            .padding(bottom = if (position.isLast) 0.dp else ListItemDefaults.SegmentedGap)
    }
    val filled = placed.fillMaxWidth().swipeActions(LocalSwipeActions.current)
    when (action) {
        RowAction.None -> ListItem(
            modifier = filled.semantics(mergeDescendants = true) { },
            enabled = enabled,
            leadingContent = leading,
            trailingContent = end,
            overlineContent = overline,
            supportingContent = below,
            shapes = shapes,
            colors = colors,
            content = title,
        )

        is RowAction.Click -> if (action.isSelected != null) {
            ListItem(
                selected = action.isSelected,
                onClick = action.onClick,
                modifier = filled,
                enabled = enabled,
                leadingContent = leading,
                trailingContent = end,
                overlineContent = overline,
                supportingContent = below,
                onLongClick = onLongClick,
                onLongClickLabel = onLongClickLabel,
                shapes = shapes,
                colors = colors,
                content = title,
            )
        } else {
            ListItem(
                onClick = action.onClick,
                modifier = filled,
                enabled = enabled,
                leadingContent = leading,
                trailingContent = end,
                overlineContent = overline,
                supportingContent = below,
                onLongClick = onLongClick,
                onLongClickLabel = onLongClickLabel,
                shapes = shapes,
                colors = colors,
                content = title,
            )
        }

        is RowAction.Choose -> ListItem(
            selected = action.isSelected,
            onClick = action.onClick,
            modifier = filled.semantics { role = Role.RadioButton },
            enabled = enabled,
            leadingContent = leading,
            trailingContent = end,
            overlineContent = overline,
            supportingContent = below,
            shapes = shapes,
            colors = colors,
            content = title,
        )

        is RowAction.Toggle -> ListItem(
            checked = action.isChecked,
            onCheckedChange = action.onChange,
            modifier = filled.semantics { role = action.role },
            enabled = enabled,
            leadingContent = leading,
            trailingContent = end,
            overlineContent = overline,
            supportingContent = below,
            // A switch or a checkbox shows its state on its own: the row keeps its shape in the block and its color.
            shapes = shapes.copy(selectedShape = shapes.shape),
            colors = colors.copy(
                selectedContainerColor = colors.containerColor,
                selectedContentColor = colors.contentColor,
                selectedLeadingContentColor = colors.leadingContentColor,
                selectedTrailingContentColor = colors.trailingContentColor,
                selectedOverlineContentColor = colors.overlineContentColor,
                selectedSupportingContentColor = colors.supportingContentColor,
            ),
            content = title,
        )
    }
}

/**
 * Compose keeps the last baseline of a column whose last line went away. A row would take it for a line that is still
 * there and stay as high as with three lines.
 */
@Composable
private fun FreshBaselines(content: @Composable () -> Unit) = Layout(content) { measurables, constraints ->
    val placeables = measurables.map { it.measure(constraints) }
    val height = placeables.maxOfOrNull { it.height } ?: 0
    val first = placeables.firstOrNull()?.get(FirstBaseline) ?: AlignmentLine.Unspecified
    val last = placeables.firstOrNull()?.get(LastBaseline) ?: AlignmentLine.Unspecified
    layout(
        placeables.maxOfOrNull { it.width } ?: 0,
        height,
        if (last > height) mapOf(LastBaseline to first) else emptyMap(),
    ) { placeables.forEach { it.placeRelative(0, 0) } }
}

/** The parts of a slot that are there, `null` when none is. */
private fun named(
    name: String?,
    parts: List<(@Composable () -> Unit)?>,
    several: @Composable (List<@Composable () -> Unit>) -> Unit,
): (@Composable () -> Unit)? {
    val present = parts.filterNotNull()
    if (present.isEmpty()) return null
    return { CompositionLocalProvider(LocalItemName provides name) { if (present.size == 1) present.first()() else several(present) } }
}

/**
 * A row of a list: `{leading} {title / subtitle} {value} {trailing}`. No chevron: on Android a row that opens
 * something looks like any other. With large text [value] moves under the title.
 */
@Composable
fun StackListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    overline: String? = null,
    value: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    isSelected: Boolean? = null,
    isNew: Boolean = false,
    enabled: Boolean = true,
    position: RowPosition? = null,
    badge: (@Composable () -> Unit)? = null,
) {
    val isValueBelow = value != null && isLargeText
    StackRow(
        modifier = modifier,
        action = if (onClick == null) RowAction.None else RowAction.Click(isSelected, onClick),
        position = position,
        enabled = enabled,
        leading = leading,
        trailing = when {
            trailing == null && (value == null || isValueBelow) -> null

            else -> (
                {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (value != null && !isValueBelow) {
                            Text(
                                value,
                                Modifier.widthIn(
                                    max = if (currentWidthClass() ==
                                        WidthClass.COMPACT
                                    ) {
                                        MAX_VALUE_WIDTH
                                    } else {
                                        MAX_VALUE_WIDTH * 2
                                    },
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.End,
                            )
                        }
                        trailing?.invoke()
                    }
                }
            )
        },
        overline = overline?.let { { Text(it) } },
        supporting = if (subtitle == null && !isValueBelow) {
            null
        } else {
            (
                {
                    Column {
                        if (subtitle != null) Text(subtitle)
                        if (isValueBelow) Text(value.orEmpty())
                    }
                }
            )
        },
        onLongClick = onLongClick,
        badge = badge,
        name = title,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f, fill = false))
            if (isNew) StackNewBadge()
        }
    }
}

private val MAX_VALUE_WIDTH = 160.dp

/**
 * Two or more buttons at the end of a row. Material makes the target of a button there smaller, because the padding of
 * the row adds to it: that only holds for a button alone.
 */
@Composable
fun StackRowButtons(content: @Composable RowScope.() -> Unit) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Sizes.minTarget) {
        Row(verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

/**
 * What a button is about, when several on the screen do the same. TalkBack reads it after the label of the button: "Pin,
 * Harbor". See https://developer.android.com/guide/topics/ui/accessibility/principles#unique-descriptions
 */
val LocalItemName = compositionLocalOf<String?> { null }

/** The whole row turns the switch. It works at once: there is no Save. */
@Composable
fun StackToggleRow(
    title: String,
    isOn: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    position: RowPosition? = null,
    state: SaveState = SaveState.Idle,
) {
    StackRow(
        modifier = modifier,
        action = RowAction.Toggle(isOn, Role.Switch, onChange),
        position = position,
        enabled = enabled && state !is SaveState.Saving,
        leading = leading,
        trailing = {
            if (state is SaveState.Saving) StackProgress(state.label) else Switch(isOn, onCheckedChange = null, enabled = enabled)
        },
        supporting = supportingWith(subtitle, state),
    ) { Text(title) }
}

/** Where a row that saves as it changes is. After a failure the row shows the old value again. */
sealed interface SaveState {
    data object Idle : SaveState

    data class Saving(val label: String) : SaveState

    data class Failed(val message: String) : SaveState
}

private fun supportingWith(subtitle: String?, state: SaveState): (@Composable () -> Unit)? {
    if (subtitle == null && state !is SaveState.Failed) return null
    return {
        Column {
            if (subtitle != null) Text(subtitle)
            if (state is SaveState.Failed) {
                Text(
                    state.message,
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

/** One option of a list where exactly one is chosen. Put the options in a parent with `Modifier.selectableGroup()`. */
@Composable
fun StackRadioRow(
    title: String,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    position: RowPosition? = null,
) {
    StackRow(
        modifier = modifier,
        action = RowAction.Choose(isSelected, onSelect),
        position = position,
        enabled = enabled,
        leading = { RadioButton(isSelected, onClick = null, enabled = enabled) },
        trailing = trailing,
        supporting = subtitle?.let { { Text(it) } },
    ) { Text(title) }
}

/** One item of a list where several can be chosen. [note] replaces the box when the item cannot be, and says why. */
@Composable
fun StackCheckRow(
    title: String,
    isChecked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    note: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    position: RowPosition? = null,
) {
    StackRow(
        modifier = modifier,
        action = if (note == null) RowAction.Toggle(isChecked, Role.Checkbox, onChange) else RowAction.None,
        position = position,
        enabled = enabled,
        leading = {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.l), verticalAlignment = Alignment.CenterVertically) {
                if (note == null) Checkbox(isChecked, onCheckedChange = null, enabled = enabled)
                leading?.invoke()
            }
        },
        trailing = trailing,
        badge = if (note != null && trailing == null) ({ Text(note, style = MaterialTheme.typography.bodySmall) }) else null,
        supporting = subtitle?.let { { Text(it) } },
    ) { Text(title) }
}

/** The state of one line of a checklist. */
enum class CheckMark { DONE, ATTENTION, BLOCKING, UNKNOWN }

/** @param markLabel the state in words, for TalkBack. */
@Composable
fun StackChecklistRow(
    title: String,
    mark: CheckMark?,
    markLabel: String?,
    modifier: Modifier = Modifier,
    detail: String? = null,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    position: RowPosition? = null,
) {
    val (icon, tone) = when (mark) {
        CheckMark.DONE -> StackIcons.CheckCircleFilled to StatusTone.SUCCESS
        CheckMark.ATTENTION -> StackIcons.WarningFilled to StatusTone.WARNING
        CheckMark.BLOCKING -> StackIcons.CancelFilled to StatusTone.ERROR
        CheckMark.UNKNOWN, null -> StackIcons.Help to StatusTone.NEUTRAL
    }
    StackListRow(
        title = title,
        modifier = modifier,
        subtitle = detail,
        value = value,
        // A line without a mark keeps its place, so the titles stay in one column.
        leading = { if (mark == null) Spacer(Modifier.size(Sizes.icon)) else StackIcon(icon, markLabel, tint = tone.colors.color) },
        onClick = onClick,
        position = position,
    )
}

/** A line to know before or after an action. Errors use [StackInlineError]. */
@Composable
fun StackNoticeRow(
    text: String,
    modifier: Modifier = Modifier,
    icon: DrawableResource = StackIcons.Info,
    tone: StatusTone = StatusTone.NEUTRAL,
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.m).semantics(mergeDescendants = true) { },
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        StackIcon(icon, contentDescription = null, size = Sizes.iconSmall.scaledWithText(), tint = tone.colors.color)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun StackNumberedStepRow(
    number: Int,
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    accessory: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().padding(vertical = Spacing.s), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Box(
            Modifier.size(28.dp.scaledWithText()).background(scheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(number.toString(), style = MaterialTheme.typography.labelLarge, color = scheme.onPrimaryContainer) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            accessory?.invoke()
        }
    }
}

/** The row of an empty section: what is missing and the one thing to do about it. */
@Composable
fun StackPlaceholderRow(message: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        action?.invoke()
    }
}

/** A value the service manages itself, where a field would be. */
@Composable
fun StackManagedValueRow(title: String, reason: String, modifier: Modifier = Modifier, position: RowPosition? = null) {
    StackListRow(
        title = title,
        modifier = modifier,
        subtitle = reason,
        trailing = { StackIcon(StackIcons.Lock, contentDescription = null, size = Sizes.iconSmall) },
        position = position,
    )
}

/** A fact the user may want to paste somewhere. */
@Composable
fun StackCopyableRow(
    label: String,
    value: String,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    isMonospaced: Boolean = false,
    position: RowPosition? = null,
) {
    StackRow(
        modifier = modifier,
        position = position,
        trailing = { StackCopyButton(onCopy) },
        overline = { Text(label) },
        name = label,
    ) { Text(value, style = MaterialTheme.typography.bodyLarge.let { if (isMonospaced) it.monospace() else it }) }
}

/** A secret, drawn as dots until the caller gives it in [revealedValue]: before that it never reaches the screen. */
@Composable
fun StackSecretRow(
    label: String,
    revealedValue: String?,
    onToggleReveal: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    isBusy: Boolean = false,
    position: RowPosition? = null,
) {
    val isRevealed = revealedValue != null
    StackRow(
        modifier = modifier,
        position = position,
        trailing = {
            StackRowButtons {
                if (isBusy) {
                    Box(Modifier.size(Sizes.minTarget), contentAlignment = Alignment.Center) { StackProgress(label) }
                } else {
                    StackIconButton(
                        if (isRevealed) StackIcons.VisibilityOff else StackIcons.Visibility,
                        stringResource(if (isRevealed) Res.string.hide else Res.string.hide_item_action_show),
                        onToggleReveal,
                    )
                }
                StackCopyButton(onCopy, enabled = !isBusy)
            }
        },
        overline = { Text(label) },
        name = label,
    ) {
        if (revealedValue == null) {
            Text(MASK, Modifier.clearAndSetSemantics { })
        } else {
            Text(revealedValue, style = MaterialTheme.typography.bodyMedium.monospace())
        }
    }
}

private const val MASK = "••••••••••••"

/** One side of a change. The label says which one: the color only helps. */
@Immutable
data class ChangeSide(val label: String, val value: String, val kind: Kind) {
    enum class Kind { BEFORE, AFTER, NEUTRAL }
}

@Composable
fun StackValueChange(sides: List<ChangeSide>, modifier: Modifier = Modifier) {
    val diff = DiffColors.current
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).semantics(mergeDescendants = true) { }) {
        sides.forEach { side ->
            val colors = when (side.kind) {
                ChangeSide.Kind.BEFORE -> diff.removed
                ChangeSide.Kind.AFTER -> diff.added
                ChangeSide.Kind.NEUTRAL -> TintPair(scheme.onSurface, scheme.surfaceContainerHighest)
            }
            FlowRow(
                Modifier.fillMaxWidth().background(colors.background).padding(horizontal = Spacing.m, vertical = Spacing.s),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                Text(side.label, style = MaterialTheme.typography.labelMedium, color = colors.text)
                Text(side.value, style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
            }
        }
    }
}

/** A person, with their role or state at the end. */
@Composable
fun StackPersonRow(
    name: String,
    initials: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    imageUrl: String? = null,
    badge: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    isSelected: Boolean? = null,
    position: RowPosition? = null,
) {
    StackListRow(
        title = name,
        modifier = modifier,
        subtitle = subtitle,
        leading = { StackAvatar(initials, imageUrl = imageUrl) },
        badge = badge,
        onClick = onClick,
        isSelected = isSelected,
        position = position,
    )
}

@Composable
fun StackPersonHeader(
    name: String,
    initials: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    imageUrl: String? = null,
    badge: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = Spacing.l).semantics(mergeDescendants = true) { },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        StackAvatar(initials, size = 72.dp, imageUrl = imageUrl)
        Text(name, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        badge?.invoke()
    }
}

/** Something to buy with one tap. Only the button reacts. [price] comes from the store, `null` while unknown. */
@Composable
fun StackTipRow(
    emoji: String,
    title: String,
    subtitle: String,
    price: String?,
    onBuy: () -> Unit,
    modifier: Modifier = Modifier,
    isPurchasing: Boolean = false,
    enabled: Boolean = true,
    position: RowPosition? = null,
) {
    StackListRow(
        title = title,
        modifier = modifier,
        subtitle = subtitle,
        leading = { Text(emoji, Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.headlineSmall) },
        badge = price?.let {
            { StackButton(it, onBuy, emphasis = ButtonEmphasis.TONAL, enabled = enabled, isBusy = isPurchasing) }
        },
        position = position,
    )
}

@StackPreview
@Composable
private fun RowsPreview() = PreviewTheme {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = Spacing.l), Arrangement.spacedBy(Spacing.l)) {
        Column {
            StackListRow("Northwind", subtitle = "Admin", value = "12 apps", onClick = {}, position = RowPosition(0, 3))
            StackToggleRow("Group by account", isOn = true, onChange = {}, position = RowPosition(1, 3))
            StackCopyableRow("Bundle ID", "com.northwind.harbor", onCopy = {}, isMonospaced = true, position = RowPosition(2, 3))
        }
        Column(Modifier.selectableGroup()) {
            StackRadioRow("Automatic", isSelected = true, onSelect = {}, subtitle = "As soon as it is approved")
            StackRadioRow("Manual", isSelected = false, onSelect = {})
        }
        StackCheckRow("Harbor", isChecked = true, onChange = {}, subtitle = "com.northwind.harbor")
        StackChecklistRow("Screenshots", CheckMark.ATTENTION, "Needs attention", detail = "Two sizes are missing")
        StackSecretRow("API key", revealedValue = null, onToggleReveal = {}, onCopy = {})
        StackPersonRow("Alex Morgan", "AM", subtitle = "alex@example.com")
        StackNumberedStepRow(1, "Open the console", detail = "Users and access, then Keys")
        StackValueChange(
            listOf(ChangeSide("Before", "false", ChangeSide.Kind.BEFORE), ChangeSide("After", "true", ChangeSide.Kind.AFTER)),
            Modifier.padding(horizontal = Spacing.l),
        )
    }
}
