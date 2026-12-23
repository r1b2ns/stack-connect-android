package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.collapsed
import one.zerosixteen.stackconnect.core.resources.expanded
import org.jetbrains.compose.resources.stringResource

/** The title of a block of rows, a heading for TalkBack. [action] is a menu or a small button of the section. */
@Composable
fun StackSectionHeader(title: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = LocalGroupMargin.current ?: screenMargin())
            .heightIn(min = if (action == null) 0.dp else Sizes.minTarget)
            .padding(top = Spacing.l, bottom = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        if (action != null) CompositionLocalProvider(LocalItemName provides title, content = action)
    }
}

@Composable
fun StackSectionFooter(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.fillMaxWidth().padding(horizontal = LocalGroupMargin.current ?: screenMargin(), vertical = Spacing.s),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The header of a section that opens and closes, with its count. */
@Composable
fun StackCollapsibleHeader(
    title: String,
    count: Int,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val stateText = stringResource(if (isExpanded) Res.string.expanded else Res.string.collapsed)
    val angle by animateFloatAsState(if (isExpanded) 180f else 0f, MaterialTheme.motionScheme.fastSpatialSpec())
    Row(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onToggle)
            .heightIn(min = Sizes.minTarget)
            .padding(horizontal = screenMargin(), vertical = Spacing.s)
            .semantics(mergeDescendants = true) {
                heading()
                stateDescription = stateText
            },
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text(
            count.toString(),
            style = MaterialTheme.typography.labelMedium.tabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        StackIcon(
            StackIcons.ExpandMore,
            contentDescription = null,
            modifier = Modifier.rotate(angle),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Opens and closes the rarely needed part of a form. */
@Composable
fun StackDisclosure(title: String, isExpanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val stateText = stringResource(if (isExpanded) Res.string.expanded else Res.string.collapsed)
    val angle by animateFloatAsState(if (isExpanded) 180f else 0f, MaterialTheme.motionScheme.fastSpatialSpec())
    Row(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onToggle)
            .heightIn(min = Sizes.minTarget)
            .padding(vertical = Spacing.s)
            .semantics(mergeDescendants = true) { stateDescription = stateText },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        StackIcon(StackIcons.ExpandMore, contentDescription = null, modifier = Modifier.rotate(angle))
    }
}

/** Rows drawn as one block. [row] passes its position to the row. */
fun <T> LazyListScope.stackGroup(
    items: List<T>,
    key: ((T) -> Any)? = null,
    row: @Composable (item: T, position: RowPosition) -> Unit,
) {
    items(count = items.size, key = key?.let { { index -> it(items[index]) } }) { index ->
        row(items[index], RowPosition(index, items.size))
    }
}

/** The connector between two rules that must both apply. */
@Composable
fun StackLogicConnector(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f))
        StackTag(text, Modifier.padding(horizontal = Spacing.s))
        HorizontalDivider(Modifier.weight(1f))
    }
}
