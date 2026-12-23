package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.dismiss
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/**
 * The card of feeds and dashboards. Either the whole card opens something ([onClick]) or it holds buttons, never
 * both.
 */
@Composable
fun StackCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    icon: DrawableResource? = null,
    onClick: (() -> Unit)? = null,
    accessory: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = CardDefaults.outlinedCardColors(containerColor = scheme.surfaceContainerLow)
    val border = BorderStroke(1.dp, scheme.outlineVariant)
    val body: @Composable ColumnScope.() -> Unit = {
        CompositionLocalProvider(LocalGroupMargin provides 0.dp, LocalRowContainer provides Color.Transparent) {
            Column(Modifier.fillMaxWidth().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                if (title != null) CardHeader(title, subtitle, icon, accessory)
                content()
            }
        }
    }
    if (onClick == null) {
        OutlinedCard(modifier.fillMaxWidth(), colors = colors, border = border, content = body)
    } else {
        OutlinedCard(onClick, modifier.fillMaxWidth(), colors = colors, border = border, content = body)
    }
}

@Composable
private fun CardHeader(title: String, subtitle: String?, icon: DrawableResource?, accessory: (@Composable () -> Unit)?) {
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) StackIcon(icon, contentDescription = null, size = Sizes.iconSmall.scaledWithText(), tint = variant)
        Column(Modifier.weight(1f)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = variant)
        }
        if (accessory != null) CompositionLocalProvider(LocalItemName provides title, content = accessory)
    }
}

/** A block with its title above and a note below, for screens that put cards side by side. */
@Composable
fun StackCardSection(
    modifier: Modifier = Modifier,
    title: String? = null,
    footer: String? = null,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    CompositionLocalProvider(LocalGroupMargin provides 0.dp) {
        Column(modifier.fillMaxWidth()) {
            if (title != null) StackSectionHeader(title, action = action)
            content()
            if (footer != null) StackSectionFooter(footer)
        }
    }
}

/** A number that matters, with what it is above and how it changed below. [onClick] opens where it comes from. */
@Composable
fun StackKpiTile(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    footnote: String? = null,
    tone: StatusTone? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)
    val content: @Composable ColumnScope.() -> Unit = { KpiContent(title, value, footnote, tone) }
    if (onClick == null) {
        Card(modifier.semantics(mergeDescendants = true) { }, colors = colors, content = content)
    } else {
        Card(onClick, modifier, colors = colors, content = content)
    }
}

@Composable
private fun KpiContent(title: String, value: String, footnote: String?, tone: StatusTone?) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        Text(title, style = MaterialTheme.typography.labelMedium.copy(hyphens = Hyphens.Auto), color = scheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.titleLargeEmphasized.tabularNumbers(),
            color = tone?.colors?.color ?: scheme.onSurface,
        )
        // The line stays empty without a footnote, so the numbers of a row are on one line.
        Text(footnote.orEmpty(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
    }
}

@Immutable
data class Kpi(
    val title: String,
    val value: String,
    val footnote: String? = null,
    val tone: StatusTone? = null,
    val onClick: (() -> Unit)? = null,
)

/** Tiles of one height side by side, one under the other with large text. */
@Composable
fun StackKpiRow(items: List<Kpi>, modifier: Modifier = Modifier) {
    if (isLargeText) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            items.forEach { StackKpiTile(it.title, it.value, Modifier.fillMaxWidth(), it.footnote, it.tone, it.onClick) }
        }
    } else {
        Row(modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            items.forEach { StackKpiTile(it.title, it.value, Modifier.weight(1f).fillMaxHeight(), it.footnote, it.tone, it.onClick) }
        }
    }
}

/**
 * Something to know about, with its ways out in [actions]. It stays while it is true, or until [onDismiss].
 * [tone] says how serious it is; the icon says it without color.
 */
@Composable
fun StackMessageCard(
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    tone: StatusTone = StatusTone.NEUTRAL,
    icon: DrawableResource = tone.defaultIcon,
    onDismiss: (() -> Unit)? = null,
    actions: (@Composable FlowRowScope.() -> Unit)? = null,
) {
    val colors = tone.colors
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.container, contentColor = colors.onContainer),
    ) {
        Row(
            Modifier.padding(start = Spacing.l, top = if (onDismiss == null) Spacing.l else Spacing.xs, bottom = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            StackIcon(
                icon,
                contentDescription = null,
                modifier = Modifier.padding(top = if (onDismiss == null) 0.dp else Spacing.m),
                size = Sizes.icon.scaledWithText(),
            )
            Column(Modifier.weight(1f).padding(top = if (onDismiss == null) 0.dp else Spacing.m, bottom = Spacing.m, end = Spacing.l)) {
                if (title != null) Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                Text(message, style = MaterialTheme.typography.bodyMedium)
                if (actions != null) {
                    FlowRow(Modifier.padding(top = Spacing.s), horizontalArrangement = Arrangement.spacedBy(Spacing.s), content = actions)
                }
            }
            if (onDismiss != null) StackIconButton(StackIcons.Close, stringResource(Res.string.dismiss), onDismiss)
        }
    }
}

val StatusTone.defaultIcon: DrawableResource
    get() = when (this) {
        StatusTone.SUCCESS -> StackIcons.CheckCircle
        StatusTone.WARNING -> StackIcons.Warning
        StatusTone.ERROR -> StackIcons.Error
        StatusTone.INFO, StatusTone.NEUTRAL -> StackIcons.Info
        StatusTone.MERGED -> StackIcons.Merge
    }

/** What the app is doing on its own right now. */
@Composable
fun StackActivityCard(text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        colors = CardDefaults.cardColors(scheme.secondaryContainer, scheme.onSecondaryContainer),
    ) {
        Row(Modifier.padding(Spacing.l), Arrangement.spacedBy(Spacing.m), Alignment.CenterVertically) {
            CircularProgressIndicator(
                Modifier.size(Sizes.icon),
                LocalContentColor.current,
                strokeWidth = 3.dp,
                trackColor = Color.Transparent,
            )
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** One fact about how something sensitive is handled. */
@Immutable
data class TrustFact(val icon: DrawableResource, val text: String, val title: String? = null)

@Composable
fun StackTrustCard(
    facts: List<TrustFact>,
    modifier: Modifier = Modifier,
    title: String? = null,
    footer: (@Composable () -> Unit)? = null,
) {
    StackCard(modifier, title = title) {
        facts.forEach { fact ->
            Row(Modifier.semantics(mergeDescendants = true) { }, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                StackIcon(fact.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    if (fact.title != null) Text(fact.title, style = MaterialTheme.typography.titleSmall)
                    Text(fact.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        footer?.invoke()
    }
}

/**
 * One way to go on. Every option looks the same: none is recommended.
 *
 * @param isSelected `null` when a tap goes on at once, else the card is a radio button.
 */
@Composable
fun StackOptionCard(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    fact: String? = null,
    isSelected: Boolean? = null,
    leading: (@Composable () -> Unit)? = null,
    tag: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val picked = isSelected == true
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().then(
            if (isSelected == null) {
                Modifier
            } else {
                Modifier.semantics {
                    role = Role.RadioButton
                    selected = isSelected
                }
            },
        ),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (picked) scheme.secondaryContainer else scheme.surfaceContainerLow,
            contentColor = if (picked) scheme.onSecondaryContainer else scheme.onSurface,
        ),
        border = BorderStroke(if (picked) 2.dp else 1.dp, if (picked) scheme.primary else scheme.outlineVariant),
    ) {
        Row(Modifier.padding(Spacing.l), Arrangement.spacedBy(Spacing.l), Alignment.CenterVertically) {
            leading?.invoke()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                val secondary = if (picked) scheme.onSecondaryContainer else scheme.onSurfaceVariant
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    if (tag != null) StackTag(tag)
                }
                if (message != null) Text(message, style = MaterialTheme.typography.bodyMedium, color = secondary)
                if (fact != null) Text(fact, style = MaterialTheme.typography.bodySmall, color = secondary)
            }
            if (isSelected != null) RadioButton(isSelected, onClick = null)
        }
    }
}

/** A suggestion, not content yet: a dashed outline and one thing to do. */
@Composable
fun StackSuggestionCard(
    title: String,
    message: String,
    actionText: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    icon: DrawableResource = StackIcons.Lightbulb,
) {
    val scheme = MaterialTheme.colorScheme
    val outline = scheme.outline
    val corner = 12.dp
    Column(
        modifier
            .fillMaxWidth()
            .drawBehind {
                val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                drawRoundRect(outline, cornerRadius = CornerRadius(corner.toPx()), style = Stroke(1.dp.toPx(), pathEffect = dash))
            }.padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            StackIcon(icon, contentDescription = null, tint = scheme.primary)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(message, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
        StackButton(actionText, onAction, emphasis = ButtonEmphasis.OUTLINED)
    }
}

/** A count that filters what is below it. */
@Composable
fun StackCountTile(
    label: String,
    count: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = null,
    tone: StatusTone = StatusTone.NEUTRAL,
) {
    val scheme = MaterialTheme.colorScheme
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.semantics { selected = isSelected },
        colors = CardDefaults.outlinedCardColors(containerColor = scheme.surfaceContainerLow),
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) scheme.primary else scheme.outlineVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(Spacing.m)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                StackIcon(
                    if (isSelected) StackIcons.Check else StackIcons.CircleFilled,
                    contentDescription = null,
                    size = if (isSelected) 16.dp else 8.dp,
                    tint = tone.colors.color,
                )
                Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            }
            Text(count.toString(), style = MaterialTheme.typography.titleLargeEmphasized.tabularNumbers())
            if (caption != null) Text(caption, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

/** How a notification of the app will look: icon, app, time, title, text and actions, as Android draws one. */
@Composable
fun StackNotificationPreview(
    title: String,
    text: String,
    time: String,
    modifier: Modifier = Modifier,
    actions: List<String> = emptyList(),
) {
    val scheme = MaterialTheme.colorScheme
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = scheme.surfaceContainerHigh) {
        Row(
            Modifier.padding(Spacing.l).semantics(mergeDescendants = true) { },
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Box(Modifier.size(Sizes.icon).background(scheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                StackIcon(StackIcons.LayersFilled, contentDescription = null, size = 16.dp, tint = scheme.onPrimary)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text("StackConnect · $time", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                if (actions.isNotEmpty()) {
                    FlowRow(Modifier.padding(top = Spacing.s), horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                        actions.forEach { Text(it, style = MaterialTheme.typography.labelLarge, color = scheme.primary) }
                    }
                }
            }
        }
    }
}

@StackPreview
@Composable
private fun CardsPreview() = PreviewTheme {
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        StackCard(title = "Crash-free users", subtitle = "Last 7 days", icon = StackIcons.TrendingUp) { Text("99.7%") }
        StackKpiRow(listOf(Kpi("Downloads", "1,204", "+8%"), Kpi("Crashes", "3", tone = StatusTone.ERROR)))
        StackMessageCard(
            "Export it again with a password.",
            title = "This backup is not protected",
            tone = StatusTone.WARNING,
            actions = { StackButton("Set a password", onClick = {}, emphasis = ButtonEmphasis.OUTLINED) },
        )
        StackMessageCard("Two builds expire this week.", tone = StatusTone.INFO, onDismiss = {})
        StackOptionCard("API key", onClick = {}, message = "A key file of your team", isSelected = true)
        StackSuggestionCard("Three apps without a project", "Group them to follow them together.", "Create project", onAction = {})
        StackNotificationPreview("Build failed", "ios-release #42 failed in Test", "now", actions = listOf("Open", "Restart"))
    }
}
