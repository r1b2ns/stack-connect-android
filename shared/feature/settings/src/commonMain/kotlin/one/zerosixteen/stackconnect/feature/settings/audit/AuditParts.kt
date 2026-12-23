package one.zerosixteen.stackconnect.feature.settings.audit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.ktor.http.isSuccess
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.scaledWithText
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.AuditColors
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.TintPair
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.designsystem.theme.monospace
import one.zerosixteen.stackconnect.core.networkaudit.AuditCategory
import one.zerosixteen.stackconnect.core.networkaudit.AuditDirection
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventKind
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventSummary
import one.zerosixteen.stackconnect.core.networkaudit.AuditStatus
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.action
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.code_hosts
import one.zerosixteen.stackconnect.core.resources.failed_031a
import one.zerosixteen.stackconnect.core.resources.method
import one.zerosixteen.stackconnect.core.resources.on_device
import one.zerosixteen.stackconnect.core.resources.other
import one.zerosixteen.stackconnect.core.resources.received
import one.zerosixteen.stackconnect.core.resources.sent_c16b
import one.zerosixteen.stackconnect.core.resources.telemetry
import one.zerosixteen.stackconnect.feature.settings.common.asByteCount
import one.zerosixteen.stackconnect.feature.settings.common.asTime
import org.jetbrains.compose.resources.stringResource

internal val AuditCategory.title: UiText
    get() = when (this) {
        AuditCategory.APPLE -> UiText.Plain("Apple")
        AuditCategory.GOOGLE -> UiText.Plain("Google")
        AuditCategory.TELEMETRY -> UiText.of(Res.string.telemetry)
        AuditCategory.LOCAL -> UiText.of(Res.string.on_device)
        AuditCategory.CODE -> UiText.of(Res.string.code_hosts)
        AuditCategory.OTHER -> UiText.of(Res.string.other)
    }

/** The same colors in every theme, so a category always looks the same. */
@Composable
internal fun CategoryTag(category: AuditCategory) {
    val colors = AuditColors.current
    val tint = when (category) {
        AuditCategory.APPLE -> colors.blue
        AuditCategory.GOOGLE -> colors.orange
        AuditCategory.TELEMETRY -> colors.purple
        AuditCategory.LOCAL -> colors.green
        AuditCategory.CODE -> colors.indigo
        AuditCategory.OTHER -> null
    }
    TintedTag(category.title.asString(), tint)
}

/** Gray without a [tint]. */
@Composable
internal fun TintedTag(text: String, tint: TintPair?) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text,
        Modifier
            .background(tint?.background ?: scheme.surfaceContainerHighest, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        color = tint?.text ?: scheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelSmall,
    )
}

/** `200`, `404 Not Found`, or what an event of the device says about itself. */
@Composable
internal fun statusText(event: AuditEventSummary): String {
    val code = event.statusCode
    return when {
        event.kind != AuditEventKind.HTTP -> event.statusText.orEmpty()
        code == null -> stringResource(Res.string.failed_031a)
        event.isSuccess -> code.toString()
        else -> "$code ${AuditStatus.reason(code)}".trim()
    }
}

@Composable
internal fun sizesText(event: AuditEventSummary): String =
    if (event.kind == AuditEventKind.HTTP) sizesText(event.bytesSent, event.bytesReceived) else localSize(event).asByteCount()

internal fun sizesText(sent: Long, received: Long, separator: String = " · "): String =
    listOf("↑ ${sent.asByteCount()}", "↓ ${received.asByteCount()}").joinToString(separator) { it.replace(' ', NO_BREAK_SPACE) }

private const val NO_BREAK_SPACE = '\u00A0'

private fun localSize(event: AuditEventSummary): Long = maxOf(event.bytesSent, event.bytesReceived)

@Composable
internal fun EventRow(
    event: AuditEventSummary,
    position: RowPosition,
    isCompact: Boolean = false,
    isSelected: Boolean? = null,
    onClick: (() -> Unit)? = null,
) {
    val sent = stringResource(Res.string.sent_c16b)
    val received = stringResource(Res.string.received)
    val status = statusText(event)
    val time: @Composable () -> Unit = { Text(event.date.asTime(), style = MaterialTheme.typography.labelMedium) }
    // The time would leave no room for the host.
    val isTimeBelow = isLargeText
    StackRow(
        action = onClick?.let { RowAction.Click(isSelected, it) } ?: RowAction.None,
        position = position,
        leading = if (isCompact) {
            null
        } else {
            { DirectionBadge(event.direction, if (event.direction == AuditDirection.OUTBOUND) sent else received) }
        },
        trailing = time.takeUnless { isTimeBelow },
        supporting = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    event.path,
                    style = MaterialTheme.typography.bodySmall.monospace(),
                    maxLines = if (isTimeBelow) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryTag(event.category)
                    if (status.isNotEmpty()) {
                        Text(
                            status,
                            color = if (event.isSuccess) StatusTone.SUCCESS.colors.color else MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    if (!isCompact) Text(sizesText(event), style = MaterialTheme.typography.labelMedium)
                    if (isTimeBelow) time()
                }
            }
        },
    ) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)) { append(event.method) }
                append("  ")
                append(event.host)
            },
            maxLines = if (isTimeBelow) 4 else 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DirectionBadge(direction: AuditDirection, label: String) {
    val isSent = direction == AuditDirection.OUTBOUND
    val tint = if (isSent) AuditColors.current.blue else AuditColors.current.green
    Box(
        Modifier.size(32.dp.scaledWithText()).background(tint.background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        StackIcon(
            if (isSent) StackIcons.ArrowUpward else StackIcons.ArrowDownward,
            contentDescription = label,
            size = Sizes.iconSmall,
            tint = tint.text,
        )
    }
}
