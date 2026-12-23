@file:OptIn(ExperimentalMaterial3Api::class)

package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.contentColorOn
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin

/** One of two to four short options, as connected buttons. The selected one has another shape, a color and a check. */
@Composable
fun <T> StackSegmentedChoice(
    options: List<T>,
    selected: T,
    text: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // With large text the labels would be cut: the same choice as a list.
    if (isLargeText) {
        Column(modifier.fillMaxWidth().selectableGroup()) {
            options.forEach { StackRadioRow(text(it), it == selected, onSelect = { onSelect(it) }, enabled = enabled) }
        }
        return
    }
    // The buttons are as tall as the one whose text needs two lines.
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
        Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = option == selected
            ToggleButton(
                checked = isSelected,
                onCheckedChange = { onSelect(option) },
                modifier = Modifier.weight(1f).fillMaxHeight().semantics { role = Role.RadioButton },
                enabled = enabled,
                icon = if (isSelected) ({ StackIcon(StackIcons.Check, contentDescription = null, size = Sizes.iconSmall) }) else null,
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) { Text(text(option), textAlign = TextAlign.Center) }
        }
    }
}

/** Filters what is below. All the chips of a row are single choice, or all are not. */
@Composable
fun StackFilterChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FilterChip(
        selected = isSelected,
        onClick = onClick,
        label = { Text(text) },
        modifier = modifier,
        enabled = enabled,
        leadingIcon = if (isSelected) ({ StackIcon(StackIcons.Check, contentDescription = null, size = 18.dp) }) else null,
    )
}

/** One filter of several, on a line that scrolls. Beside another pane its cut end fades: there no window edge explains it. */
@Composable
fun <T> StackFilterChips(
    options: List<T>,
    selected: T,
    text: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    val isBesideAPane = currentWidthClass() != WidthClass.COMPACT
    LazyRow(
        modifier.fillMaxWidth().then(if (isBesideAPane) Modifier.fadingEnd(list) else Modifier).selectableGroup(),
        list,
        contentPadding = PaddingValues(horizontal = screenMargin()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        items(options.size) { index ->
            StackFilterChip(
                text(options[index]),
                options[index] == selected,
                onClick = { onSelect(options[index]) },
                Modifier.semantics { role = Role.RadioButton },
            )
        }
    }
}

private fun Modifier.fadingEnd(list: LazyListState): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (list.canScrollForward) {
            val isLtr = layoutDirection == LayoutDirection.Ltr
            val from = if (isLtr) size.width else 0f
            val to = if (isLtr) size.width - FADE.toPx() else FADE.toPx()
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), from, to), blendMode = BlendMode.DstIn)
        }
    }

private val FADE = 32.dp

/** The same on as many lines as it takes, for a form. */
@Composable
fun <T> StackFilterChipFlow(
    options: List<T>,
    isSelected: (T) -> Boolean,
    text: (T) -> String,
    onClick: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        options.forEach { StackFilterChip(text(it), isSelected(it), onClick = { onClick(it) }) }
    }
}

/**
 * Labels on at most [maxLines] lines, then `+3` for the rest. TalkBack reads all of them.
 */
@Composable
fun StackTagFlow(tags: List<String>, modifier: Modifier = Modifier, maxLines: Int = 2) {
    SubcomposeLayout(modifier.clearAndSetSemantics { contentDescription = tags.joinToString() }) { constraints ->
        val gap = 6.dp.roundToPx()
        val loose = Constraints(maxWidth = constraints.maxWidth)
        val items = subcompose("tags") { tags.forEach { StackTag(it) } }.map { it.measure(loose) }

        fun arrange(sizes: List<IntSize>): List<IntOffset> {
            var x = 0
            var y = 0
            var rowHeight = 0
            return sizes.map { size ->
                if (x > 0 && x + size.width > constraints.maxWidth) {
                    x = 0
                    y += rowHeight + gap
                    rowHeight = 0
                }
                IntOffset(x, y).also {
                    x += size.width + gap
                    rowHeight = maxOf(rowHeight, size.height)
                }
            }
        }

        fun fits(positions: List<IntOffset>) = positions.map { it.y }.distinct().size <= maxLines

        val sizes = items.map { IntSize(it.width, it.height) }
        var shown = items
        if (!fits(arrange(sizes))) {
            for (count in items.size - 1 downTo 0) {
                val more = subcompose("more$count") { StackTag("+${items.size - count}") }.first().measure(loose)
                shown = items.take(count) + more
                if (fits(arrange(shown.map { IntSize(it.width, it.height) }))) break
            }
        }
        val positions = arrange(shown.map { IntSize(it.width, it.height) })
        val height = shown.zip(positions).maxOfOrNull { (item, at) -> at.y + item.height } ?: 0
        layout(constraints.maxWidth, height) { shown.zip(positions).forEach { (item, at) -> item.placeRelative(at) } }
    }
}

/** A color of a project or a condition. */
@Composable
fun <T> StackColorPicker(
    options: List<T>,
    selected: T?,
    color: (T) -> Color,
    name: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(modifier.selectableGroup()) {
        options.forEach { option ->
            val isSelected = option == selected
            val label = name(option)
            Box(
                Modifier
                    .size(Sizes.minTarget)
                    .clip(CircleShape)
                    .selectable(isSelected, role = Role.RadioButton) { onSelect(option) }
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .then(if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                        .padding(if (isSelected) Spacing.xs else 0.dp)
                        .background(color(option), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        StackIcon(
                            StackIcons.Check,
                            contentDescription = null,
                            size = 20.dp,
                            tint = contentColorOn(color(option)),
                        )
                    }
                }
            }
        }
    }
}

/** Views of one screen, swiped or tapped. More than four scroll. */
@Composable
fun StackTabs(titles: List<String>, pager: PagerState, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val tabs = @Composable {
        titles.forEachIndexed { index, title ->
            Tab(
                selected = pager.currentPage == index,
                onClick = { scope.launch { pager.animateScrollToPage(index) } },
                text = { Text(title) },
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (titles.size > MAX_FIXED_TABS || isLargeText) {
        PrimaryScrollableTabRow(pager.currentPage, modifier.fillMaxWidth(), edgePadding = screenMargin(), tabs = tabs)
    } else {
        PrimaryTabRow(pager.currentPage, modifier.fillMaxWidth(), tabs = tabs)
    }
}

private const val MAX_FIXED_TABS = 4

@StackPreview
@Composable
private fun ChoicesPreview() = PreviewTheme {
    Column(Modifier.padding(vertical = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
        StackSegmentedChoice(listOf("Day", "Week", "Month"), "Week", { it }, onSelect = {}, Modifier.padding(horizontal = Spacing.l))
        StackFilterChips(listOf("All", "Failed", "Running", "Mine"), "Failed", { it }, onSelect = {})
        StackTagFlow(List(12) { "label $it" }, Modifier.padding(horizontal = Spacing.l))
        StackColorPicker(listOf(TileColors.blue, TileColors.green, TileColors.orange), TileColors.green, { it }, { "Color" }, onSelect = {})
        StackTabs(listOf("Overview", "Files", "Checks"), rememberPagerState { 3 })
    }
}
