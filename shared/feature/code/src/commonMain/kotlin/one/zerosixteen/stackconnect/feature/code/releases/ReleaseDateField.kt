package one.zerosixteen.stackconnect.feature.code.releases

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackDateDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTimeDialog
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_code_release_time
import one.zerosixteen.stackconnect.core.resources.android_date_in_past
import one.zerosixteen.stackconnect.core.resources.code_new_release_date
import one.zerosixteen.stackconnect.feature.code.common.asDayTitle
import one.zerosixteen.stackconnect.feature.code.common.asTime
import one.zerosixteen.stackconnect.feature.code.common.day
import org.jetbrains.compose.resources.stringResource
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

private enum class DatePart { DAY, TIME }

/** The day, then the time, both in the zone of the device. */
@Composable
internal fun ReleaseDateField(date: kotlin.time.Instant, isInPast: Boolean, onChange: (kotlin.time.Instant) -> Unit) = Column {
    var open by rememberSaveable { mutableStateOf<DatePart?>(null) }
    val zone = ZoneId.systemDefault()
    val local = date.toJavaInstant().atZone(zone)
    val time = stringResource(Res.string.android_code_release_time)
    StackListRow(
        stringResource(Res.string.code_new_release_date),
        value = date.day().asDayTitle(LocalDate.now()),
        leading = { StackIcon(StackIcons.Event, contentDescription = null) },
        onClick = { open = DatePart.DAY },
        position = RowPosition(0, 2),
    )
    StackListRow(
        time,
        value = date.asTime(),
        leading = { StackIcon(StackIcons.Schedule, contentDescription = null) },
        onClick = { open = DatePart.TIME },
        position = RowPosition(1, 2),
    )
    if (isInPast) StackInlineError(stringResource(Res.string.android_date_in_past))
    when (open) {
        DatePart.DAY -> StackDateDialog(
            local
                .toLocalDate()
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli(),
            onPick = { millis ->
                val day = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                onChange(
                    day
                        .atTime(local.toLocalTime())
                        .atZone(zone)
                        .toInstant()
                        .toKotlinInstant(),
                )
                open = DatePart.TIME
            },
            onDismiss = { open = null },
        )

        DatePart.TIME -> StackTimeDialog(
            time,
            local.hour,
            local.minute,
            onPick = { hour, minute ->
                onChange(
                    local
                        .withHour(hour)
                        .withMinute(minute)
                        .toInstant()
                        .toKotlinInstant(),
                )
                open = null
            },
            onDismiss = { open = null },
        )

        null -> Unit
    }
}
