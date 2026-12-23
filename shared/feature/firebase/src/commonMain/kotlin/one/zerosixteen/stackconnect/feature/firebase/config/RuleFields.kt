package one.zerosixteen.stackconnect.feature.firebase.config

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import one.zerosixteen.stackconnect.core.appstoreui.FilterField
import one.zerosixteen.stackconnect.core.appstoreui.OptionSheet
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackCardSection
import one.zerosixteen.stackconnect.core.designsystem.component.StackDateDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackDropdownField
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackRadioRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.StackTimeDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackTokenField
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.extendedColors
import one.zerosixteen.stackconnect.core.model.FirebaseAppModel
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigPlatform
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigRule
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigRuleInput
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigRuleOperator
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigRuleType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.add_a_country_code_us_br
import one.zerosixteen.stackconnect.core.resources.add_a_language_en_us_pt_br
import one.zerosixteen.stackconnect.core.resources.add_a_value
import one.zerosixteen.stackconnect.core.resources.add_an_audience_name
import one.zerosixteen.stackconnect.core.resources.add_an_installation_id
import one.zerosixteen.stackconnect.core.resources.android_rc_pick_date
import one.zerosixteen.stackconnect.core.resources.android_rc_search_zones
import one.zerosixteen.stackconnect.core.resources.app_id_1_1234567890_ios_abc123
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.build_42
import one.zerosixteen.stackconnect.core.resources.choose_from_the_projects_apps
import one.zerosixteen.stackconnect.core.resources.couldnt_load_the_projects_apps_enter_the
import one.zerosixteen.stackconnect.core.resources.custom_signal_key
import one.zerosixteen.stackconnect.core.resources.date_time
import one.zerosixteen.stackconnect.core.resources.from
import one.zerosixteen.stackconnect.core.resources.loading_the_projects_apps
import one.zerosixteen.stackconnect.core.resources.number
import one.zerosixteen.stackconnect.core.resources.operator
import one.zerosixteen.stackconnect.core.resources.percentile
import one.zerosixteen.stackconnect.core.resources.remove_rule
import one.zerosixteen.stackconnect.core.resources.rule_complete
import one.zerosixteen.stackconnect.core.resources.seed_optional
import one.zerosixteen.stackconnect.core.resources.select_an_app
import one.zerosixteen.stackconnect.core.resources.this_project_has_no_apps_enter_the_app
import one.zerosixteen.stackconnect.core.resources.time_zone
import one.zerosixteen.stackconnect.core.resources.to
import one.zerosixteen.stackconnect.core.resources.type
import one.zerosixteen.stackconnect.core.resources.user_property_name
import one.zerosixteen.stackconnect.core.resources.version_2_6_0
import one.zerosixteen.stackconnect.feature.firebase.common.title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** One rule: what it looks at, how it compares and with what. */
@Composable
internal fun RuleFields(form: RuleForm, apps: AppChoices, onRemove: () -> Unit) {
    val rule = form.rule
    val types = RemoteConfigRuleType.entries.associateWith { it.title.asString() }
    val operators = rule.type.operators.associateWith { it.title(rule.type).asString() }
    StackCard(
        title = types.getValue(rule.type),
        accessory = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (rule.isComplete) {
                    StackIcon(
                        StackIcons.CheckCircleFilled,
                        stringResource(Res.string.rule_complete),
                        tint = MaterialTheme.extendedColors.success.color,
                    )
                }
                StackIconButton(StackIcons.Delete, stringResource(Res.string.remove_rule), onRemove)
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.betweenFields)) {
            StackDropdownField(
                stringResource(Res.string.type),
                RemoteConfigRuleType.entries,
                rule.type,
                types::getValue,
                { form.pick(it) },
            )
            if (rule.type.needsKey) {
                val isProperty = rule.type == RemoteConfigRuleType.USER_PROPERTY
                CodeField(form.key, stringResource(if (isProperty) Res.string.user_property_name else Res.string.custom_signal_key))
            }
            if (operators.size > 1) {
                StackDropdownField(
                    stringResource(Res.string.operator),
                    rule.type.operators,
                    rule.operator,
                    operators::getValue,
                    { form.pick(it) },
                )
            }
            RuleValue(form, rule, apps)
        }
    }
}

@Composable
private fun RuleValue(form: RuleForm, rule: RemoteConfigRule, apps: AppChoices) = when (rule.input) {
    RemoteConfigRuleInput.TEXT -> if (rule.type == RemoteConfigRuleType.APP) {
        AppValue(form.value, apps)
    } else {
        CodeField(form.value, stringResource(rule.type.valueHint))
    }

    RemoteConfigRuleInput.LIST -> StackTokenField(
        stringResource(rule.type.listHint),
        rule.values,
        { form.picked = form.picked.copy(values = it) },
    )

    RemoteConfigRuleInput.PLATFORM -> StackSegmentedChoice(
        RemoteConfigPlatform.entries,
        rule.platform,
        RemoteConfigPlatform::title,
        { form.picked = form.picked.copy(platform = it) },
    )

    RemoteConfigRuleInput.PERCENT -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.betweenFields)) {
        PercentField(form.percent, stringResource(Res.string.percentile))
        CodeField(form.seed, stringResource(Res.string.seed_optional))
    }

    RemoteConfigRuleInput.PERCENT_RANGE -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.betweenFields)) {
        PercentField(form.lower, stringResource(Res.string.from))
        PercentField(form.upper, stringResource(Res.string.to))
        CodeField(form.seed, stringResource(Res.string.seed_optional))
    }

    RemoteConfigRuleInput.DATE -> DateValue(form, rule)
}

private val RemoteConfigRuleType.valueHint: StringResource
    get() = when (this) {
        RemoteConfigRuleType.APP_VERSION -> Res.string.version_2_6_0
        RemoteConfigRuleType.BUILD_NUMBER -> Res.string.build_42
        else -> Res.string.number
    }

private val RemoteConfigRuleType.listHint: StringResource
    get() = when (this) {
        RemoteConfigRuleType.COUNTRY -> Res.string.add_a_country_code_us_br
        RemoteConfigRuleType.LANGUAGE -> Res.string.add_a_language_en_us_pt_br
        RemoteConfigRuleType.USER_AUDIENCE -> Res.string.add_an_audience_name
        RemoteConfigRuleType.INSTALLATION_ID -> Res.string.add_an_installation_id
        else -> Res.string.add_a_value
    }

/** Text the keyboard must not correct. */
@Composable
private fun CodeField(state: TextFieldState, label: String, supportingText: String? = null) = StackTextField(
    state,
    label,
    supportingText = supportingText,
    isMonospaced = true,
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
)

@Composable
private fun PercentField(state: TextFieldState, label: String) = StackTextField(
    state,
    label,
    trailing = { Text("%") },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
)

/** The id can always be typed: the apps are only a shorter way. */
@Composable
private fun AppValue(value: TextFieldState, choices: AppChoices) {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    val apps = (choices as? AppChoices.Loaded)?.apps.orEmpty()
    val picked = apps.firstOrNull { it.appId == value.text.trim().toString() }
    CodeField(
        value,
        stringResource(Res.string.app_id_1_1234567890_ios_abc123),
        when {
            picked != null -> "${picked.displayName} · ${picked.platform.title.asString()}"
            choices == AppChoices.Loading -> stringResource(Res.string.loading_the_projects_apps)
            choices == AppChoices.Failed -> stringResource(Res.string.couldnt_load_the_projects_apps_enter_the)
            apps.isEmpty() -> stringResource(Res.string.this_project_has_no_apps_enter_the_app)
            else -> null
        },
    )
    if (apps.isNotEmpty()) {
        StackButton(
            stringResource(Res.string.choose_from_the_projects_apps),
            { isPicking = true },
            emphasis = ButtonEmphasis.OUTLINED,
            icon = StackIcons.AppsFilled,
        )
    }
    if (isPicking) {
        OptionSheet(
            stringResource(Res.string.select_an_app),
            apps,
            picked,
            { app -> listOfNotNull(app.displayName, app.platform.title.asString(), app.identifier).joinToString(" · ") },
            {
                isPicking = false
                value.setTextAndPlaceCursorAtEnd(it.appId)
            },
            { isPicking = false },
        )
    }
}

private enum class DatePart { DATE, TIME, ZONE }

@Composable
private fun DateValue(form: RuleForm, rule: RemoteConfigRule) {
    var open by rememberSaveable { mutableStateOf<DatePart?>(null) }
    val format = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    StackCardSection {
        StackListRow(
            stringResource(Res.string.date_time),
            subtitle = rule.date?.let(format::format) ?: stringResource(Res.string.android_rc_pick_date),
            trailing = { StackIcon(StackIcons.CalendarMonth, contentDescription = null) },
            onClick = { open = DatePart.DATE },
            position = RowPosition(0, 2),
        )
        StackListRow(
            stringResource(Res.string.time_zone),
            subtitle = rule.timeZoneId,
            trailing = { StackIcon(StackIcons.UnfoldMore, contentDescription = null) },
            onClick = { open = DatePart.ZONE },
            position = RowPosition(1, 2),
        )
    }
    val change = { new: RemoteConfigRule -> form.picked = new }
    when (open) {
        DatePart.DATE -> {
            StackDateDialog(rule.date?.toInstant(ZoneOffset.UTC)?.toEpochMilli(), {
                // The picker speaks in days of UTC.
                val day = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                change(form.picked.copy(date = LocalDateTime.of(day, form.picked.date?.toLocalTime() ?: LocalTime.NOON)))
                open = DatePart.TIME
            }, { open = null })
        }

        DatePart.TIME -> {
            val time = rule.date ?: LocalDateTime.now()
            StackTimeDialog(stringResource(Res.string.date_time), time.hour, time.minute, { hour, minute ->
                change(
                    form.picked.copy(
                        date = time
                            .withHour(hour)
                            .withMinute(minute)
                            .withSecond(0)
                            .withNano(0),
                    ),
                )
                open = null
            }, { open = null })
        }

        DatePart.ZONE -> {
            ZoneSheet(rule.timeZoneId, {
                change(form.picked.copy(timeZoneId = it))
                open = null
            }, { open = null })
        }

        null -> {}
    }
}

/** Hundreds of zones: the first ones, and the others once something is typed. */
@Composable
private fun ZoneSheet(selected: String, onPick: (String) -> Unit, onClose: () -> Unit) = StackBottomSheet(
    onClose,
    title = stringResource(Res.string.time_zone),
    opensFully = true,
) {
    val query = rememberTextFieldState()
    val zones = remember {
        val own = ZoneId.systemDefault().id
        (listOf("UTC", own, selected) + ZoneId.getAvailableZoneIds().filter { '/' in it && !it.startsWith("Etc/") }.sorted()).distinct()
    }
    val typed = query.text.trim().toString()
    val found = StackSearch.filter(zones, typed.replace(' ', '_')) { listOf(it) }.take(MAX_ZONES)
    FilterField(
        query,
        stringResource(Res.string.android_rc_search_zones),
        Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
    )
    if (found.isEmpty()) StackNoResults(typed)
    Column(Modifier.selectableGroup()) { found.forEach { zone -> StackRadioRow(zone, zone == selected, { onPick(zone) }) } }
}

private const val MAX_ZONES = 40
