package one.zerosixteen.stackconnect.feature.firebase.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextOverflow
import io.github.r1b2ns.stackcore.RemoteConfigAuthor
import io.github.r1b2ns.stackcore.RemoteConfigOrigin
import io.github.r1b2ns.stackcore.RemoteConfigVersionInfo
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.asDateTime
import one.zerosixteen.stackconnect.core.appstoreui.asTime
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLabel
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.remote_config_compare_action
import one.zerosixteen.stackconnect.core.resources.remote_config_history_current
import one.zerosixteen.stackconnect.core.resources.remote_config_history_forced
import one.zerosixteen.stackconnect.core.resources.remote_config_history_no_note
import one.zerosixteen.stackconnect.core.resources.remote_config_history_origin_console
import one.zerosixteen.stackconnect.core.resources.remote_config_history_rollback
import one.zerosixteen.stackconnect.core.resources.remote_config_history_rollback_to
import one.zerosixteen.stackconnect.core.resources.remote_config_history_service_account
import one.zerosixteen.stackconnect.core.resources.remote_config_history_unknown_author
import one.zerosixteen.stackconnect.core.resources.remote_config_history_unknown_date
import one.zerosixteen.stackconnect.core.resources.text_ce12
import one.zerosixteen.stackconnect.core.resources.today
import one.zerosixteen.stackconnect.core.resources.yesterday
import one.zerosixteen.stackconnect.feature.firebase.common.encoded
import org.jetbrains.compose.resources.stringResource
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** A version as the lists and the detail show it. */
@Immutable
data class VersionItem(
    val number: String,
    val note: String?,
    val author: UiText,
    /** A service account is only known by its email. */
    val serviceEmail: String?,
    val origin: UiText?,
    val time: Instant?,
    val isCurrent: Boolean,
    val isForced: Boolean,
    val isRollback: Boolean,
    /** `null` when Google does not say to which version. */
    val rollbackSource: String?,
) {
    val day: LocalDate? get() = time?.toJavaInstant()?.atZone(ZoneId.systemDefault())?.toLocalDate()
}

internal fun RemoteConfigVersionInfo.toItem(current: String?) = VersionItem(
    number = number,
    note = note?.ifBlank { null },
    author = author.title,
    serviceEmail = author?.serviceEmail,
    origin = origin?.title,
    time = updateTime?.let(Instant::parseOrNull),
    isCurrent = number == current,
    isForced = isForced,
    isRollback = isRollback,
    rollbackSource = rollbackSource?.takeIf { it.isNotEmpty() && it != "0" },
)

private val RemoteConfigAuthor?.title: UiText
    get() = when {
        this?.serviceEmail != null -> UiText.of(Res.string.remote_config_history_service_account)

        this is RemoteConfigAuthor.Person -> (name ?: email)?.let(UiText::Plain)
            ?: UiText.of(Res.string.remote_config_history_unknown_author)

        else -> UiText.of(Res.string.remote_config_history_unknown_author)
    }

private val RemoteConfigAuthor.serviceEmail: String?
    get() = when (this) {
        is RemoteConfigAuthor.ServiceAccount -> email
        is RemoteConfigAuthor.Person -> email?.takeIf { it.endsWith("gserviceaccount.com") }
    }

private val RemoteConfigOrigin.title: UiText
    get() = when (this) {
        is RemoteConfigOrigin.Console -> UiText.of(Res.string.remote_config_history_origin_console)
        is RemoteConfigOrigin.RestApi -> UiText.Plain("API")
        is RemoteConfigOrigin.AdminSdk -> UiText.Plain("Admin SDK")
        is RemoteConfigOrigin.Other -> UiText.Plain(raw)
    }

/** The parts that are there, with a dot between them. */
internal fun joined(vararg parts: UiText?): UiText =
    parts.filterNotNull().reduceOrNull { all, part -> UiText.of(Res.string.text_ce12, all, part) } ?: UiText.Plain(MISSING)

@Composable
internal fun VersionBadges(version: VersionItem, modifier: Modifier = Modifier) {
    if (!version.isCurrent && !version.isRollback && !version.isForced) return
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (version.isCurrent) StackStatusLabel(stringResource(Res.string.remote_config_history_current), StatusTone.SUCCESS)
        if (version.isRollback) {
            val source = version.rollbackSource
            StackStatusLabel(
                if (source == null) {
                    stringResource(Res.string.remote_config_history_rollback)
                } else {
                    stringResource(Res.string.remote_config_history_rollback_to, source)
                },
                StatusTone.INFO,
            )
        }
        if (version.isForced) StackStatusLabel(stringResource(Res.string.remote_config_history_forced), StatusTone.WARNING)
    }
}

/** @param isSelected `null` where nothing is ever selected. */
@Composable
internal fun VersionRow(
    version: VersionItem,
    onClick: () -> Unit,
    position: RowPosition,
    modifier: Modifier = Modifier,
    isSelected: Boolean? = null,
    isChecked: Boolean? = null,
    onLongClick: (() -> Unit)? = null,
) = StackRow(
    modifier,
    action = if (isChecked == null) RowAction.Click(isSelected, onClick) else RowAction.Toggle(isChecked, Role.Checkbox) { onClick() },
    position = position,
    leading = isChecked?.let {
        {
            StackIcon(
                if (it) StackIcons.CheckCircleFilled else StackIcons.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (it) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    },
    supporting = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            VersionBadges(version)
            Text(version.note ?: stringResource(Res.string.remote_config_history_no_note), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(joined(version.author, version.time?.let { UiText.Plain(it.asTime()) }, version.origin).asString())
        }
    },
    onLongClick = onLongClick,
    onLongClickLabel = stringResource(Res.string.remote_config_compare_action),
) { Text("#${version.number}") }

/** The versions of one day, in the order of the list. */
@Immutable
data class VersionDay(val day: LocalDate?, val versions: List<VersionItem>)

internal fun List<VersionItem>.byDay(): List<VersionDay> = groupBy { it.day }.map { (day, versions) -> VersionDay(day, versions) }

@Composable
internal fun dayTitle(day: LocalDate?, today: LocalDate = LocalDate.now()): String = when (day) {
    null -> stringResource(Res.string.remote_config_history_unknown_date)
    today -> stringResource(Res.string.today)
    today.minusDays(1) -> stringResource(Res.string.yesterday)
    else -> DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale.getDefault()).format(day)
}

internal fun consolePage(projectId: String) = "https://console.firebase.google.com/project/${encoded(projectId)}/config"
