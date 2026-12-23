package one.zerosixteen.stackconnect.core.providers.firebase

import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.after
import one.zerosixteen.stackconnect.core.resources.app
import one.zerosixteen.stackconnect.core.resources.app_version
import one.zerosixteen.stackconnect.core.resources.between
import one.zerosixteen.stackconnect.core.resources.build_number_ce21
import one.zerosixteen.stackconnect.core.resources.contains
import one.zerosixteen.stackconnect.core.resources.country_region
import one.zerosixteen.stackconnect.core.resources.custom_signal
import one.zerosixteen.stackconnect.core.resources.date_time
import one.zerosixteen.stackconnect.core.resources.does_not_contain
import one.zerosixteen.stackconnect.core.resources.exactly_matches
import one.zerosixteen.stackconnect.core.resources.first_open
import one.zerosixteen.stackconnect.core.resources.in_all_of
import one.zerosixteen.stackconnect.core.resources.in_at_least_one_of
import one.zerosixteen.stackconnect.core.resources.installation_id
import one.zerosixteen.stackconnect.core.resources.is_not
import one.zerosixteen.stackconnect.core.resources.is_one_of
import one.zerosixteen.stackconnect.core.resources.is_text
import one.zerosixteen.stackconnect.core.resources.languages
import one.zerosixteen.stackconnect.core.resources.matches_regex
import one.zerosixteen.stackconnect.core.resources.not_in_all_of
import one.zerosixteen.stackconnect.core.resources.not_in_at_least_one_of
import one.zerosixteen.stackconnect.core.resources.on_or_before
import one.zerosixteen.stackconnect.core.resources.platform
import one.zerosixteen.stackconnect.core.resources.user_audience_s
import one.zerosixteen.stackconnect.core.resources.user_in_random_percentile
import one.zerosixteen.stackconnect.core.resources.user_property
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// The rules of a Remote Config condition, compiled to the expression Google evaluates.
// Syntax: https://firebase.google.com/docs/remote-config/condition-reference
// Each rule gives one element of that reference, joined with ` && `, the only operator there is.

enum class RemoteConfigRuleType {
    APP,
    APP_VERSION,
    BUILD_NUMBER,
    PLATFORM,
    COUNTRY,
    LANGUAGE,
    USER_PROPERTY,
    USER_AUDIENCE,
    RANDOM_PERCENTILE,
    DATE_TIME,
    FIRST_OPEN,
    INSTALLATION_ID,
    CUSTOM_SIGNAL,
    ;

    /** The first one is the default. */
    val operators: List<RemoteConfigRuleOperator>
        get() = when (this) {
            APP, PLATFORM -> {
                listOf(RemoteConfigRuleOperator.EQUALS, RemoteConfigRuleOperator.NOT_EQUALS)
            }

            APP_VERSION, BUILD_NUMBER, USER_PROPERTY, CUSTOM_SIGNAL -> {
                RemoteConfigRuleOperator.textOperators + RemoteConfigRuleOperator.comparisons
            }

            COUNTRY, LANGUAGE, INSTALLATION_ID -> {
                listOf(RemoteConfigRuleOperator.IN_LIST)
            }

            USER_AUDIENCE -> {
                listOf(
                    RemoteConfigRuleOperator.IN_AT_LEAST_ONE,
                    RemoteConfigRuleOperator.NOT_IN_AT_LEAST_ONE,
                    RemoteConfigRuleOperator.IN_ALL,
                    RemoteConfigRuleOperator.NOT_IN_ALL,
                )
            }

            RANDOM_PERCENTILE -> {
                listOf(
                    RemoteConfigRuleOperator.LESS_THAN_OR_EQUAL,
                    RemoteConfigRuleOperator.GREATER_THAN,
                    RemoteConfigRuleOperator.BETWEEN,
                )
            }

            DATE_TIME, FIRST_OPEN -> {
                listOf(RemoteConfigRuleOperator.BEFORE, RemoteConfigRuleOperator.AFTER)
            }
        }

    /** The rule names a property or a signal. */
    val needsKey: Boolean get() = this == USER_PROPERTY || this == CUSTOM_SIGNAL

    val title: UiText
        get() = when (this) {
            APP -> UiText.of(Res.string.app)
            APP_VERSION -> UiText.of(Res.string.app_version)
            BUILD_NUMBER -> UiText.of(Res.string.build_number_ce21)
            PLATFORM -> UiText.of(Res.string.platform)
            COUNTRY -> UiText.of(Res.string.country_region)
            LANGUAGE -> UiText.of(Res.string.languages)
            USER_PROPERTY -> UiText.of(Res.string.user_property)
            USER_AUDIENCE -> UiText.of(Res.string.user_audience_s)
            RANDOM_PERCENTILE -> UiText.of(Res.string.user_in_random_percentile)
            DATE_TIME -> UiText.of(Res.string.date_time)
            FIRST_OPEN -> UiText.of(Res.string.first_open)
            INSTALLATION_ID -> UiText.of(Res.string.installation_id)
            CUSTOM_SIGNAL -> UiText.of(Res.string.custom_signal)
        }
}

/** Written in the expression as a [symbol] or as a [method]. */
enum class RemoteConfigRuleOperator(val symbol: String? = null, val method: String? = null) {
    EQUALS(symbol = "=="),
    NOT_EQUALS(symbol = "!="),
    LESS_THAN(symbol = "<"),
    LESS_THAN_OR_EQUAL(symbol = "<="),
    GREATER_THAN(symbol = ">"),
    GREATER_THAN_OR_EQUAL(symbol = ">="),
    CONTAINS(method = "contains"),
    NOT_CONTAINS(method = "notContains"),
    EXACTLY_MATCHES(method = "exactlyMatches"),
    MATCHES(method = "matches"),
    IN_LIST,
    IN_AT_LEAST_ONE(method = "inAtLeastOne"),
    NOT_IN_AT_LEAST_ONE(method = "notInAtLeastOne"),
    IN_ALL(method = "inAll"),
    NOT_IN_ALL(method = "notInAll"),
    BETWEEN,
    BEFORE(symbol = "<="),
    AFTER(symbol = ">"),
    ;

    val isComparison: Boolean get() = this in comparisons

    fun title(type: RemoteConfigRuleType): UiText {
        val isName = type == RemoteConfigRuleType.APP || type == RemoteConfigRuleType.PLATFORM
        return when (this) {
            EQUALS -> if (isName) UiText.of(Res.string.is_text) else UiText.Plain("==")
            NOT_EQUALS -> if (isName) UiText.of(Res.string.is_not) else UiText.Plain("!=")
            LESS_THAN, LESS_THAN_OR_EQUAL, GREATER_THAN, GREATER_THAN_OR_EQUAL -> UiText.Plain(symbol.orEmpty())
            BETWEEN -> UiText.of(Res.string.between)
            BEFORE -> UiText.of(Res.string.on_or_before)
            AFTER -> UiText.of(Res.string.after)
            else -> listTitle
        }
    }

    private val listTitle: UiText
        get() = when (this) {
            CONTAINS -> UiText.of(Res.string.contains)
            NOT_CONTAINS -> UiText.of(Res.string.does_not_contain)
            EXACTLY_MATCHES -> UiText.of(Res.string.exactly_matches)
            MATCHES -> UiText.of(Res.string.matches_regex)
            IN_AT_LEAST_ONE -> UiText.of(Res.string.in_at_least_one_of)
            NOT_IN_AT_LEAST_ONE -> UiText.of(Res.string.not_in_at_least_one_of)
            IN_ALL -> UiText.of(Res.string.in_all_of)
            NOT_IN_ALL -> UiText.of(Res.string.not_in_all_of)
            else -> UiText.of(Res.string.is_one_of)
        }

    companion object {
        val comparisons = listOf(LESS_THAN, LESS_THAN_OR_EQUAL, EQUALS, NOT_EQUALS, GREATER_THAN_OR_EQUAL, GREATER_THAN)
        val textOperators = listOf(CONTAINS, NOT_CONTAINS, EXACTLY_MATCHES, MATCHES)
    }
}

/** Which field the editor shows for the value. */
enum class RemoteConfigRuleInput { TEXT, LIST, PLATFORM, PERCENT, PERCENT_RANGE, DATE }

enum class RemoteConfigPlatform(val raw: String, val title: String) {
    IOS("ios", "iOS"),
    ANDROID("android", "Android"),
}

/** One rule as it is edited: the fields its [input] does not show keep their defaults. */
data class RemoteConfigRule(
    val type: RemoteConfigRuleType = RemoteConfigRuleType.APP,
    val operator: RemoteConfigRuleOperator = type.operators.first(),
    /** The property or the signal, for the types that need one. */
    val key: String = "",
    val value: String = "",
    val values: List<String> = emptyList(),
    val platform: RemoteConfigPlatform = RemoteConfigPlatform.IOS,
    /** Two conditions with the same seed pick the same people. */
    val percentSeed: String = "",
    val percent: Double = 10.0,
    val percentLower: Double = 0.0,
    val percentUpper: Double = 10.0,
    /** In the time zone of [timeZoneId]. */
    val date: LocalDateTime? = null,
    val timeZoneId: String = ZoneId.systemDefault().id,
) {
    val input: RemoteConfigRuleInput
        get() = when (type) {
            RemoteConfigRuleType.APP -> {
                RemoteConfigRuleInput.TEXT
            }

            RemoteConfigRuleType.APP_VERSION,
            RemoteConfigRuleType.BUILD_NUMBER,
            RemoteConfigRuleType.USER_PROPERTY,
            RemoteConfigRuleType.CUSTOM_SIGNAL,
            -> {
                if (operator.isComparison) RemoteConfigRuleInput.TEXT else RemoteConfigRuleInput.LIST
            }

            RemoteConfigRuleType.PLATFORM -> {
                RemoteConfigRuleInput.PLATFORM
            }

            RemoteConfigRuleType.COUNTRY,
            RemoteConfigRuleType.LANGUAGE,
            RemoteConfigRuleType.INSTALLATION_ID,
            RemoteConfigRuleType.USER_AUDIENCE,
            -> {
                RemoteConfigRuleInput.LIST
            }

            RemoteConfigRuleType.RANDOM_PERCENTILE -> {
                if (operator == RemoteConfigRuleOperator.BETWEEN) RemoteConfigRuleInput.PERCENT_RANGE else RemoteConfigRuleInput.PERCENT
            }

            RemoteConfigRuleType.DATE_TIME, RemoteConfigRuleType.FIRST_OPEN -> {
                RemoteConfigRuleInput.DATE
            }
        }

    /** Another type starts over, with only the date kept. */
    fun changingType(newType: RemoteConfigRuleType): RemoteConfigRule =
        if (newType == type) this else RemoteConfigRule(newType, date = date, timeZoneId = timeZoneId)

    /** `null` while something is missing or not valid. */
    val expression: String?
        get() = when (type) {
            RemoteConfigRuleType.APP -> value.orNull()?.let { "app.id ${operator.symbol} ${it.quoted()}" }
            RemoteConfigRuleType.APP_VERSION -> element("app.version", versionNumber)
            RemoteConfigRuleType.BUILD_NUMBER -> element("app.build", versionNumber)
            RemoteConfigRuleType.USER_PROPERTY -> key.orNull()?.let { element("app.userProperty[${it.quoted()}]", number) }
            RemoteConfigRuleType.CUSTOM_SIGNAL -> key.orNull()?.let { element("app.customSignal[${it.quoted()}]", number) }
            RemoteConfigRuleType.PLATFORM -> "device.os ${operator.symbol} ${platform.raw.quoted()}"
            RemoteConfigRuleType.COUNTRY -> values.map(String::lowercase).asList()?.let { "device.country in $it" }
            RemoteConfigRuleType.LANGUAGE -> values.asList()?.let { "device.language in $it" }
            RemoteConfigRuleType.INSTALLATION_ID -> values.asList()?.let { "app.firebaseInstallationId in $it" }
            RemoteConfigRuleType.USER_AUDIENCE -> values.asList()?.let { "app.audiences.${operator.method}($it)" }
            RemoteConfigRuleType.RANDOM_PERCENTILE -> percentExpression
            RemoteConfigRuleType.DATE_TIME -> timestamp?.let { "dateTime ${operator.symbol} dateTime($it)" }
            RemoteConfigRuleType.FIRST_OPEN -> timestamp?.let { "app.firstOpenTimestamp ${operator.symbol} ($it)" }
        }

    val isComplete: Boolean get() = expression != null

    private fun element(name: String, validTarget: Regex): String? = if (operator.isComparison) {
        value.orNull()?.takeIf(validTarget::matches)?.let { "$name.${operator.symbol}([${it.quoted()}])" }
    } else {
        values.asList()?.let { "$name.${operator.method}($it)" }
    }

    private val percentExpression: String?
        get() {
            val element = percentSeed.orNull()?.let { "percent(${it.quoted()})" } ?: "percent"
            return when {
                operator != RemoteConfigRuleOperator.BETWEEN -> {
                    "$element ${operator.symbol} ${percent.asNumber()}".takeIf { percent in percentages }
                }

                percentLower in percentages && percentUpper in percentages && percentLower < percentUpper -> {
                    "$element between ${percentLower.asNumber()} and ${percentUpper.asNumber()}"
                }

                else -> {
                    null
                }
            }
        }

    private val timestamp: String?
        get() = date?.takeIf { zoneOrNull(timeZoneId) != null }?.let { "${dateFormat.format(it).quoted()}, ${timeZoneId.quoted()}" }

    companion object {
        internal val dateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss")
        private val percentages = 0.0..100.0
        private val versionNumber = Regex("""\d+(\.\d+)*""")
        private val number = Regex("""-?\d+(\.\d+)?""")
        private const val MAX_DECIMALS = 6

        /** The expression of a condition, `null` while a rule is not complete. */
        fun compile(rules: List<RemoteConfigRule>): String? =
            rules.map { it.expression ?: return null }.ifEmpty { null }?.joinToString(" && ")

        internal fun zoneOrNull(id: String): ZoneId? = try {
            ZoneId.of(id)
        } catch (_: DateTimeException) {
            null
        }

        private fun String.orNull(): String? = trim().ifEmpty { null }

        private fun String.quoted(): String = "'" + replace("'", "\\'") + "'"

        private fun List<String>.asList(): String? = mapNotNull { it.orNull() }
            .distinct()
            .ifEmpty { null }
            ?.joinToString(", ", "[", "]") { it.quoted() }

        private fun Double.asNumber(): String =
            BigDecimal(this).setScale(MAX_DECIMALS, RoundingMode.HALF_EVEN).stripTrailingZeros().toPlainString()
    }
}
