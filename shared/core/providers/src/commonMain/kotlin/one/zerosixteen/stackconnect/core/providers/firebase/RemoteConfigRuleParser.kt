package one.zerosixteen.stackconnect.core.providers.firebase

import java.time.LocalDateTime
import java.time.format.DateTimeParseException

/**
 * Reads an expression back into rules. `null` when it says something the editor cannot show (an `||`, an unknown
 * element): the expression is then edited as text, never changed by guessing.
 */
fun parseRemoteConfigRules(expression: String): List<RemoteConfigRule>? = try {
    splitOnAnd(expression).map { parseElement(it) }.takeIf { rules -> rules.all { it.isComplete } }
} catch (_: NotARule) {
    null
}

private class NotARule : Exception()

/** The elements between the `&&` that are outside quotes and brackets. */
private fun splitOnAnd(expression: String): List<String> {
    val scanner = Scanner(expression)
    val parts = mutableListOf<String>()
    var start = 0
    var depth = 0
    while (!scanner.isAtEnd) {
        if (scanner.isAt("'")) {
            scanner.quoted()
        } else if (depth == 0 && scanner.isAt("&&")) {
            parts += expression.substring(start, scanner.position)
            scanner.position += 2
            start = scanner.position
        } else {
            depth += brackets[expression[scanner.position]] ?: 0
            val isOr = depth == 0 && scanner.isAt("||")
            if (depth < 0 || isOr) throw NotARule()
            scanner.position++
        }
    }
    val all = (parts + expression.substring(start)).map(String::trim)
    return if (depth == 0 && all.none(String::isEmpty)) all else throw NotARule()
}

private val brackets = mapOf('[' to 1, '(' to 1, ']' to -1, ')' to -1)

private val elements: List<Pair<String, Scanner.() -> RemoteConfigRule>> = listOf(
    "app.id" to { RemoteConfigRule(RemoteConfigRuleType.APP, equality(), value = quoted()) },
    "app.version" to { valueRule(RemoteConfigRuleType.APP_VERSION) },
    "app.build" to { valueRule(RemoteConfigRuleType.BUILD_NUMBER) },
    "app.userProperty" to { keyedRule(RemoteConfigRuleType.USER_PROPERTY) },
    "app.customSignal" to { keyedRule(RemoteConfigRuleType.CUSTOM_SIGNAL) },
    "app.audiences" to { audienceRule() },
    "app.firebaseInstallationId" to { listRule(RemoteConfigRuleType.INSTALLATION_ID) },
    "app.firstOpenTimestamp" to { dateRule(RemoteConfigRuleType.FIRST_OPEN) },
    "device.os" to { platformRule() },
    "device.country" to { listRule(RemoteConfigRuleType.COUNTRY) },
    "device.language" to { listRule(RemoteConfigRuleType.LANGUAGE) },
    "dateTime" to { dateRule(RemoteConfigRuleType.DATE_TIME) },
    "percent" to { percentRule() },
)

private fun parseElement(text: String): RemoteConfigRule {
    val scanner = Scanner(text)
    val parse = elements.firstOrNull { (name, _) -> scanner.take(name) }?.second ?: throw NotARule()
    val rule = scanner.parse()
    scanner.skipSpaces()
    return if (scanner.isAtEnd) rule else throw NotARule()
}

private fun Scanner.equality(): RemoteConfigRuleOperator =
    symbol(RemoteConfigRuleOperator.EQUALS, RemoteConfigRuleOperator.NOT_EQUALS) ?: throw NotARule()

private fun Scanner.platformRule(): RemoteConfigRule {
    val operator = equality()
    val name = quoted()
    val platform = RemoteConfigPlatform.entries.firstOrNull { it.raw == name } ?: throw NotARule()
    return RemoteConfigRule(RemoteConfigRuleType.PLATFORM, operator, platform = platform)
}

private fun Scanner.valueRule(type: RemoteConfigRuleType, key: String = ""): RemoteConfigRule {
    expect(".")
    val comparison = symbol(*RemoteConfigRuleOperator.comparisons.toTypedArray())
    val operator = comparison ?: method(RemoteConfigRuleOperator.textOperators)
    expect("(")
    val values = list()
    expect(")")
    return if (comparison == null) {
        RemoteConfigRule(type, operator, key, values = values)
    } else {
        RemoteConfigRule(type, operator, key, value = values.singleOrNull() ?: throw NotARule())
    }
}

private fun Scanner.keyedRule(type: RemoteConfigRuleType): RemoteConfigRule {
    expect("[")
    val key = quoted()
    expect("]")
    return valueRule(type, key)
}

private fun Scanner.audienceRule(): RemoteConfigRule {
    expect(".")
    val operator = method(RemoteConfigRuleType.USER_AUDIENCE.operators)
    expect("(")
    val values = list()
    expect(")")
    return RemoteConfigRule(RemoteConfigRuleType.USER_AUDIENCE, operator, values = values)
}

private fun Scanner.listRule(type: RemoteConfigRuleType): RemoteConfigRule {
    expect("in")
    return RemoteConfigRule(type, values = list())
}

private fun Scanner.percentRule(): RemoteConfigRule {
    var seed = ""
    if (take("(")) {
        seed = quoted()
        expect(")")
    }
    val rule = RemoteConfigRule(RemoteConfigRuleType.RANDOM_PERCENTILE, percentSeed = seed)
    val limit = symbol(RemoteConfigRuleOperator.LESS_THAN_OR_EQUAL, RemoteConfigRuleOperator.GREATER_THAN)
    if (limit != null) return rule.copy(operator = limit, percent = number())
    expect("between")
    val lower = number()
    expect("and")
    return rule.copy(operator = RemoteConfigRuleOperator.BETWEEN, percentLower = lower, percentUpper = number())
}

private fun Scanner.dateRule(type: RemoteConfigRuleType): RemoteConfigRule {
    val operator = symbol(RemoteConfigRuleOperator.BEFORE, RemoteConfigRuleOperator.AFTER) ?: throw NotARule()
    if (type == RemoteConfigRuleType.DATE_TIME) expect("dateTime")
    expect("(")
    val stamp = quoted()
    expect(",")
    val zone = quoted()
    expect(")")
    val date = try {
        LocalDateTime.parse(stamp, RemoteConfigRule.dateFormat)
    } catch (_: DateTimeParseException) {
        throw NotARule()
    }
    return RemoteConfigRule(type, operator, date = date, timeZoneId = zone)
}

/** Spaces do not matter between the tokens. Everything throws [NotARule] when the text is not what was asked for. */
private class Scanner(private val text: String) {
    var position = 0

    val isAtEnd: Boolean get() = position >= text.length

    fun isAt(token: String): Boolean = text.startsWith(token, position)

    fun skipSpaces() {
        while (!isAtEnd && text[position].isWhitespace()) position++
    }

    fun take(token: String): Boolean {
        skipSpaces()
        return isAt(token).also { if (it) position += token.length }
    }

    fun expect(token: String) {
        if (!take(token)) throw NotARule()
    }

    /** `<` alone is not the start of `<=`. */
    fun symbol(vararg operators: RemoteConfigRuleOperator): RemoteConfigRuleOperator? {
        skipSpaces()
        val written = text.drop(position).takeWhile { it in "=!<>" }
        return operators.firstOrNull { it.symbol == written }?.also { position += written.length }
    }

    fun method(operators: List<RemoteConfigRuleOperator>): RemoteConfigRuleOperator {
        skipSpaces()
        val written = text.drop(position).takeWhile(Char::isLetter)
        position += written.length
        return operators.firstOrNull { it.method == written } ?: throw NotARule()
    }

    fun quoted(): String {
        expect("'")
        val value = StringBuilder()
        while (!isAtEnd) {
            when {
                isAt("\\'") -> {
                    value.append('\'')
                    position += 2
                }

                take1('\'') -> {
                    return value.toString()
                }

                else -> {
                    value.append(text[position++])
                }
            }
        }
        throw NotARule()
    }

    private fun take1(char: Char): Boolean = (text[position] == char).also { if (it) position++ }

    fun list(): List<String> {
        expect("[")
        val values = mutableListOf(quoted())
        while (take(",")) values += quoted()
        expect("]")
        return values
    }

    fun number(): Double {
        skipSpaces()
        val written = text.drop(position).takeWhile { it.isDigit() || it == '.' || it == '-' }
        position += written.length
        return written.toDoubleOrNull() ?: throw NotARule()
    }
}
