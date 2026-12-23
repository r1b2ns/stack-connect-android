package one.zerosixteen.stackconnect.feature.firebase.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.code.DiffRows
import one.zerosixteen.stackconnect.core.designsystem.code.StackDiffPreview
import one.zerosixteen.stackconnect.core.designsystem.code.StackLineCounts
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ChangeKind
import one.zerosixteen.stackconnect.core.designsystem.component.ChangeSide
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackChangeLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.component.StackValueChange
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.conditions
import one.zerosixteen.stackconnect.core.resources.remote_config_change_formatting_only
import one.zerosixteen.stackconnect.core.resources.remote_config_count_groups
import one.zerosixteen.stackconnect.core.resources.remote_config_count_parameters
import one.zerosixteen.stackconnect.core.resources.remote_config_field_after
import one.zerosixteen.stackconnect.core.resources.remote_config_field_before
import one.zerosixteen.stackconnect.core.resources.remote_config_order_affects
import one.zerosixteen.stackconnect.core.resources.remote_config_order_note
import one.zerosixteen.stackconnect.core.resources.remote_config_value_view_full
import one.zerosixteen.stackconnect.core.resources.remote_config_value_view_full_diff
import one.zerosixteen.stackconnect.core.resources.remote_config_value_view_originals
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Everything that changed in one thing. */
@Composable
internal fun ChangeCardView(card: ChangeCard, onOpenValue: (ValueKey) -> Unit, modifier: Modifier = Modifier) = StackCard(modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        CardTitle(card)
        val note = listOfNotNull(card.facts?.asString(), card.description)
        if (note.isNotEmpty()) {
            Text(
                note.joinToString("\n"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        card.parts.forEach { ChangePartView(it, onOpenValue) }
        card.order?.let { OrderView(it) }
    }
}

@Composable
private fun CardTitle(card: ChangeCard) = Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(
        card.title.asString(),
        Modifier.weight(1f).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
    ChangeBadge(card.kind)
}

@Composable
internal fun ChangeBadge(kind: ChangeKind?) = if (kind == null) {
    StackStatusLabel(stringResource(Res.string.remote_config_change_formatting_only), StatusTone.NEUTRAL)
} else {
    StackChangeLabel(kind)
}

@Composable
private fun ChangePartView(
    part: ChangePart,
    onOpenValue: (ValueKey) -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
    val title = part.title?.asString()
    if (title != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            if (part is ChangePart.Lines) StackLineCounts(part.rows.additions, part.rows.deletions)
        }
    }
    val more = when (part) {
        is ChangePart.Sides -> {
            SidesView(part.sides)
            part.key?.let { it to Res.string.remote_config_value_view_full }
        }

        is ChangePart.Lines -> {
            StackDiffPreview(part.rows)
            part.key to Res.string.remote_config_value_view_full_diff
        }

        is ChangePart.Originals -> {
            Text(part.note.asString(), style = MaterialTheme.typography.bodyMedium)
            part.key to Res.string.remote_config_value_view_originals
        }
    }
    more?.let { (key, text) -> StackButton(stringResource(text), { onOpenValue(key) }, emphasis = ButtonEmphasis.TEXT) }
}

/** One above the other, or side by side where there is room. */
@Composable
private fun SidesView(sides: List<Side>) = BoxWithConstraints {
    val shown = sides.map { ChangeSide(it.label.asString(), it.value.asString(), it.kind) }
    if (shown.size > 1 && maxWidth >= SIDE_BY_SIDE) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            shown.forEach { StackValueChange(listOf(it), Modifier.weight(1f)) }
        }
    } else {
        StackValueChange(shown)
    }
}

@Composable
private fun OrderView(order: OrderChange) {
    if (order.after.size <= MAX_ORDER) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            OrderList(stringResource(Res.string.remote_config_field_before), order.before, order.moved, Modifier.weight(1f))
            OrderList(stringResource(Res.string.remote_config_field_after), order.after, order.moved, Modifier.weight(1f))
        }
    } else {
        Text(order.sentences.map { it.asString() }.joinToString("\n"), style = MaterialTheme.typography.bodyMedium)
    }
    val affected = order.affected.takeIf { it.isNotEmpty() }?.let { names ->
        stringResource(
            Res.string.remote_config_order_affects,
            names.take(MAX_AFFECTED).joinToString(", ") + if (names.size > MAX_AFFECTED) ", …" else "",
        )
    }
    Text(
        listOfNotNull(stringResource(Res.string.remote_config_order_note), affected).joinToString(" "),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun OrderList(title: String, names: List<String>, moved: Set<String>, modifier: Modifier) = Column(modifier) {
    Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
    names.forEachIndexed { index, name ->
        Text(
            "${index + 1}. $name",
            fontWeight = if (name in moved) FontWeight.Bold else null,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** "6 parameters · 1 condition · 1 group" */
@Composable
internal fun changeCount(parameters: Int, conditions: Int, groups: Int): String = listOfNotNull(
    if (parameters > 0) pluralStringResource(Res.plurals.remote_config_count_parameters, parameters, parameters) else null,
    if (conditions > 0) pluralStringResource(Res.plurals.conditions, conditions, conditions) else null,
    if (groups > 0) pluralStringResource(Res.plurals.remote_config_count_groups, groups, groups) else null,
).joinToString(" · ")

private val SIDE_BY_SIDE = 480.dp
private const val MAX_ORDER = 12
private const val MAX_AFFECTED = 5
