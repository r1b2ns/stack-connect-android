@file:OptIn(ExperimentalMaterial3Api::class)

package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_more_options
import one.zerosixteen.stackconnect.core.resources.copy
import one.zerosixteen.stackconnect.core.resources.loading
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** How much a button stands out. One [FILLED] per screen, for the final action of a flow. */
enum class ButtonEmphasis { FILLED, TONAL, OUTLINED, TEXT }

enum class ButtonSize(internal val height: Dp) {
    /** Small actions inside content, where iOS has a chip that does something. */
    EXTRA_SMALL(32.dp),
    SMALL(40.dp),

    /** The full-width action at the bottom of a flow. */
    MEDIUM(56.dp),
}

/**
 * What TalkBack says instead of [shown]. It is on the text itself: a description on the button around it would be read
 * together with the text.
 */
internal fun Modifier.spokenAs(shown: String, spoken: String?): Modifier = if (spoken == null || spoken == shown) {
    this
} else {
    clearAndSetSemantics {
        contentDescription = spoken
        text = AnnotatedString(shown)
    }
}

/**
 * @param description says more than [text] when that is not enough without the screen around it.
 * @param isBusy the action runs: the label stays, the button is off and shows a progress indicator.
 * @param isDestructive for the button that confirms, not for the one that asks.
 */
@Composable
fun StackButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasis: ButtonEmphasis = ButtonEmphasis.FILLED,
    size: ButtonSize = ButtonSize.SMALL,
    icon: DrawableResource? = null,
    enabled: Boolean = true,
    isBusy: Boolean = false,
    isDestructive: Boolean = false,
    description: String? = null,
) {
    val busyLabel = stringResource(Res.string.loading)
    val isOn = enabled && !isBusy
    val item = LocalItemName.current
    val sized = modifier
        .notWiderThan(Sizes.maxButtonWidth)
        .heightIn(min = size.height)
        .then(if (isBusy) Modifier.semantics { stateDescription = busyLabel } else Modifier)
    val padding = ButtonDefaults.contentPaddingFor(size.height, hasStartIcon = icon != null || isBusy)
    val shapes = ButtonDefaults.shapesFor(size.height)
    val content: @Composable RowScope.() -> Unit = { ButtonLabel(text, description ?: describe(text, item), icon, isBusy, size.height) }
    val scheme = MaterialTheme.colorScheme
    when (emphasis) {
        ButtonEmphasis.FILLED -> Button(
            onClick,
            shapes,
            sized,
            isOn,
            if (isDestructive) ButtonDefaults.buttonColors(scheme.error, scheme.onError) else ButtonDefaults.buttonColors(),
            contentPadding = padding,
            content = content,
        )

        ButtonEmphasis.TONAL -> FilledTonalButton(
            onClick,
            shapes,
            sized,
            isOn,
            if (isDestructive) {
                ButtonDefaults.filledTonalButtonColors(scheme.errorContainer, scheme.onErrorContainer)
            } else {
                ButtonDefaults.filledTonalButtonColors()
            },
            contentPadding = padding,
            content = content,
        )

        ButtonEmphasis.OUTLINED -> OutlinedButton(
            onClick,
            shapes,
            sized,
            isOn,
            ButtonDefaults.outlinedButtonColors(contentColor = if (isDestructive) scheme.error else Color.Unspecified),
            contentPadding = padding,
            content = content,
        )

        ButtonEmphasis.TEXT -> TextButton(
            onClick,
            shapes,
            sized,
            isOn,
            ButtonDefaults.textButtonColors(contentColor = if (isDestructive) scheme.error else Color.Unspecified),
            contentPadding = padding,
            content = content,
        )
    }
}

/** In the middle of a wider place: a button that is told to fill a wide window does not become a bar. */
private fun Modifier.notWiderThan(max: Dp) = layout { measurable, constraints ->
    val limit = max.roundToPx()
    val placeable = measurable.measure(
        constraints.copy(minWidth = minOf(constraints.minWidth, limit), maxWidth = minOf(constraints.maxWidth, limit)),
    )
    val width = constraints.constrainWidth(placeable.width)
    layout(width, placeable.height) { placeable.place((width - placeable.width) / 2, 0) }
}

@Composable
private fun ButtonLabel(text: String, spoken: String, icon: DrawableResource?, isBusy: Boolean, height: Dp) {
    val iconSize = ButtonDefaults.iconSizeFor(height)
    when {
        isBusy -> CircularProgressIndicator(
            Modifier.size(iconSize),
            color = LocalContentColor.current,
            strokeWidth = 2.dp,
            trackColor = Color.Transparent,
        )

        icon != null -> StackIcon(icon, contentDescription = null, size = iconSize)
    }
    if (isBusy || icon != null) Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(height)))
    // No weight: in a line that scrolls the button would get its smallest width, and the text would break.
    Text(text, Modifier.spokenAs(text, spoken), style = ButtonDefaults.textStyleFor(height), textAlign = TextAlign.Center)
}

enum class IconButtonEmphasis { STANDARD, TONAL, FILLED }

private fun describe(label: String, item: String?): String = if (item == null || item in label) label else "$label, $item"

/** An icon alone always says what it does: to TalkBack and, on a long press or under the mouse, in a tooltip. */
@Composable
fun StackIconButton(
    icon: DrawableResource,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasis: IconButtonEmphasis = IconButtonEmphasis.STANDARD,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
) {
    val item = LocalItemName.current
    val content = @Composable {
        StackIcon(icon, describe(label, item), tint = if (tint == Color.Unspecified) LocalContentColor.current else tint)
    }
    StackTooltip(label, modifier) {
        when (emphasis) {
            IconButtonEmphasis.STANDARD -> IconButton(onClick, enabled = enabled, content = content)
            IconButtonEmphasis.TONAL -> FilledTonalIconButton(onClick, enabled = enabled, content = content)
            IconButtonEmphasis.FILLED -> FilledIconButton(onClick, enabled = enabled, content = content)
        }
    }
}

@Composable
fun StackTooltip(text: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(text) } },
        state = rememberTooltipState(),
        modifier = modifier,
        content = content,
    )
}

/** The caller copies: a secret needs a clip marked as sensitive. Android 13 and later confirm it on their own. */
@Composable
fun StackCopyButton(
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(Res.string.copy),
    enabled: Boolean = true,
) {
    StackIconButton(StackIcons.ContentCopy, label, onCopy, modifier, enabled = enabled)
}

@Composable
fun StackMoreButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    StackIconButton(StackIcons.MoreVert, stringResource(Res.string.android_more_options), onClick, modifier)
}

/** Opens a page outside the app. */
@Composable
fun StackExternalLink(text: String, onOpen: () -> Unit, modifier: Modifier = Modifier, description: String? = null) {
    TextButton(onOpen, modifier) {
        Text(text, Modifier.weight(1f, fill = false).spokenAs(text, description))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        StackIcon(StackIcons.OpenInNew, contentDescription = null, size = ButtonDefaults.IconSize)
    }
}

@StackPreview
@Composable
private fun ButtonsPreview() = PreviewTheme {
    Column(Modifier.fillMaxWidth()) {
        StackButton("Publish", onClick = {})
        StackButton("Connect", onClick = {}, emphasis = ButtonEmphasis.TONAL, icon = StackIcons.Add)
        StackButton("Saving", onClick = {}, emphasis = ButtonEmphasis.OUTLINED, isBusy = true)
        StackButton("Delete", onClick = {}, emphasis = ButtonEmphasis.TEXT, isDestructive = true)
        StackButton("Submit", onClick = {}, Modifier.fillMaxWidth(), size = ButtonSize.MEDIUM)
        Row(verticalAlignment = Alignment.CenterVertically) {
            StackCopyButton(onCopy = {})
            StackMoreButton(onClick = {})
            StackExternalLink("Privacy policy", onOpen = {})
        }
    }
}
