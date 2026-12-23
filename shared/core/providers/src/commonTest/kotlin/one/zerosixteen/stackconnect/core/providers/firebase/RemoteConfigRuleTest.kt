package one.zerosixteen.stackconnect.core.providers.firebase

import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class RemoteConfigRuleTest {
    private fun rule(
        type: RemoteConfigRuleType,
        operator: RemoteConfigRuleOperator = type.operators.first(),
        value: String = "",
        values: List<String> = emptyList(),
        key: String = "",
    ) = RemoteConfigRule(type, operator, key, value, values, timeZoneId = "UTC")

    @Test
    fun comparisonsUseTheMethodForm() {
        RemoteConfigRuleOperator.comparisons.forEach { operator ->
            assertEquals(
                "app.version.${operator.symbol}(['2.6.0'])",
                rule(RemoteConfigRuleType.APP_VERSION, operator, value = " 2.6.0 ").expression,
            )
        }
        assertNull(rule(RemoteConfigRuleType.APP_VERSION, RemoteConfigRuleOperator.LESS_THAN, value = "2.6.0-beta").expression)
        assertNull(rule(RemoteConfigRuleType.BUILD_NUMBER, RemoteConfigRuleOperator.GREATER_THAN, value = "abc").expression)
    }

    @Test
    fun textOperatorsTakeAList() {
        val values = listOf("2.6", " beta ", "", "2.6")
        RemoteConfigRuleOperator.textOperators.forEach { operator ->
            assertEquals(
                "app.version.${operator.method}(['2.6', 'beta'])",
                rule(RemoteConfigRuleType.APP_VERSION, operator, values = values).expression,
            )
        }
        assertFalse(rule(RemoteConfigRuleType.APP_VERSION).isComplete)
    }

    @Test
    fun aPropertyNeedsItsName() {
        val type = RemoteConfigRuleType.USER_PROPERTY
        assertEquals(
            "app.userProperty['level'].>=(['5'])",
            rule(type, RemoteConfigRuleOperator.GREATER_THAN_OR_EQUAL, "5", key = "level").expression,
        )
        assertNull(rule(type, RemoteConfigRuleOperator.CONTAINS, values = listOf("pro")).expression)
        assertNull(rule(type, RemoteConfigRuleOperator.LESS_THAN, "ten", key = "level").expression)
        assertEquals(
            "app.customSignal['score'].<(['10.5'])",
            rule(RemoteConfigRuleType.CUSTOM_SIGNAL, RemoteConfigRuleOperator.LESS_THAN, "10.5", key = "score").expression,
        )
    }

    @Test
    fun listsAndNames() {
        assertEquals("app.id == '1:123:ios:abc'", rule(RemoteConfigRuleType.APP, value = " 1:123:ios:abc ").expression)
        assertEquals("device.os == 'ios'", rule(RemoteConfigRuleType.PLATFORM).expression)
        assertEquals("device.country in ['gb', 'us']", rule(RemoteConfigRuleType.COUNTRY, values = listOf("GB", "us")).expression)
        assertEquals("device.language in ['pt-BR']", rule(RemoteConfigRuleType.LANGUAGE, values = listOf("pt-BR")).expression)
        assertEquals(
            """app.audiences.inAtLeastOne(['Rock \'n\' roll'])""",
            rule(RemoteConfigRuleType.USER_AUDIENCE, values = listOf("Rock 'n' roll")).expression,
        )
    }

    @Test
    fun percentages() {
        val percent = rule(RemoteConfigRuleType.RANDOM_PERCENTILE)
        assertEquals("percent <= 10", percent.expression)
        assertEquals("percent <= 0.000001", percent.copy(percent = 0.000001).expression)
        assertEquals("percent('a\\'b') <= 100", percent.copy(percent = 100.0, percentSeed = "a'b").expression)
        assertNull(percent.copy(percent = 101.0).expression)
        val between = percent.copy(operator = RemoteConfigRuleOperator.BETWEEN, percentLower = 20.0, percentUpper = 60.0)
        assertEquals("percent between 20 and 60", between.expression)
        assertNull(between.copy(percentUpper = 20.0).expression)
    }

    @Test
    fun datesKeepTheirTimeZone() {
        val date = LocalDateTime.of(2017, 3, 22, 13, 39, 44)
        val rule = RemoteConfigRule(RemoteConfigRuleType.DATE_TIME, date = date, timeZoneId = "America/Los_Angeles")
        assertEquals("dateTime <= dateTime('2017-03-22T13:39:44', 'America/Los_Angeles')", rule.expression)
        assertEquals(
            "app.firstOpenTimestamp > ('2017-03-22T13:39:44', 'America/Los_Angeles')",
            rule.copy(type = RemoteConfigRuleType.FIRST_OPEN, operator = RemoteConfigRuleOperator.AFTER).expression,
        )
        assertNull(rule.copy(timeZoneId = "Mars/Olympus").expression)
    }

    @Test
    fun aConditionNeedsEveryRule() {
        val version = rule(RemoteConfigRuleType.APP_VERSION, RemoteConfigRuleOperator.GREATER_THAN_OR_EQUAL, "2.6.0")
        assertEquals(
            "device.os == 'ios' && app.version.>=(['2.6.0'])",
            RemoteConfigRule.compile(listOf(rule(RemoteConfigRuleType.PLATFORM), version)),
        )
        assertNull(RemoteConfigRule.compile(emptyList()))
        assertNull(RemoteConfigRule.compile(listOf(rule(RemoteConfigRuleType.PLATFORM), rule(RemoteConfigRuleType.APP))))
    }

    @Test
    fun anotherTypeStartsOver() {
        val changed = rule(RemoteConfigRuleType.USER_PROPERTY, RemoteConfigRuleOperator.GREATER_THAN, "5", key = "level")
            .changingType(RemoteConfigRuleType.USER_AUDIENCE)
        assertEquals(RemoteConfigRule(RemoteConfigRuleType.USER_AUDIENCE, timeZoneId = "UTC"), changed)
    }

    private val everyRule = RemoteConfigRuleType.entries.flatMap { type ->
        type.operators.map { operator ->
            RemoteConfigRule(
                type = type,
                operator = operator,
                key = "user's key",
                value = if (type.needsKey) "5" else "2.6.0",
                values = listOf("en-US", "it's", "b\\c"),
                platform = RemoteConfigPlatform.ANDROID,
                percentSeed = "seed",
                percent = 12.5,
                percentLower = 20.0,
                percentUpper = 60.0,
                date = LocalDateTime.of(2023, 11, 14, 22, 13, 20),
                timeZoneId = "America/Sao_Paulo",
            )
        }
    }

    @Test
    fun everyRuleIsReadBack() {
        everyRule.forEach { rule ->
            val expression = assertNotNull(rule.expression, "$rule")
            val parsed = assertNotNull(parseRemoteConfigRules(expression), expression).single()
            assertEquals(rule.type to rule.operator, parsed.type to parsed.operator)
            assertEquals(expression, parsed.expression)
        }
        val all = assertNotNull(RemoteConfigRule.compile(everyRule))
        assertEquals(all, RemoteConfigRule.compile(assertNotNull(parseRemoteConfigRules(all))))
    }

    @Test
    fun operatorsInsideQuotesAreText() {
        val parsed = parseRemoteConfigRules("app.audiences.inAll(['Rock && roll', 'a || b'])")
        assertEquals(listOf("Rock && roll", "a || b"), parsed?.single()?.values)
    }

    @Test
    fun whatTheEditorCannotShowIsRefused() {
        listOf(
            "",
            "device.os == 'ios' || device.os == 'android'",
            "(device.os == 'ios')",
            "device.os == 'web'",
            "app.version >= '2.0'",
            "app.version.notContains([123, 456])",
            "dateTime < dateTime('2017-03-22T13:39:44')",
            "dateTime <= dateTime('2017-03-22T13:39:44')",
            "app.operatingSystemAndVersion.inOne([operatingSystemName('Macintosh').version.==('10.15')])",
            "version(app.customSignal['v']) >= '1.0'",
            "app.unknown == 'x'",
            "device.os == 'ios' && ",
            "app.id == 'unterminated",
            "percent <= 101",
            "app.version.>=(['1', '2'])",
            "a in ['x'",
        ).forEach { assertNull(parseRemoteConfigRules(it), it) }
    }
}
