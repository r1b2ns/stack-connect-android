package one.zerosixteen.stackconnect.feature.firebase.config

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import io.github.r1b2ns.stackcore.RemoteConfigTagColor
import one.zerosixteen.stackconnect.core.designsystem.draft.FormTexts
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigRule
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigRuleOperator
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigRuleType
import one.zerosixteen.stackconnect.core.providers.firebase.parseRemoteConfigRules
import one.zerosixteen.stackconnect.core.resources.UiText
import java.math.BigDecimal

/** A rule while it is edited: what is typed lives in fields, the rest in [picked]. */
@Stable
class RuleForm(rule: RemoteConfigRule = RemoteConfigRule()) {
    var picked: RemoteConfigRule by mutableStateOf(rule)
    val key = TextFieldState(rule.key)
    val value = TextFieldState(rule.value)
    val seed = TextFieldState(rule.percentSeed)
    val percent = TextFieldState(rule.percent.asText())
    val lower = TextFieldState(rule.percentLower.asText())
    val upper = TextFieldState(rule.percentUpper.asText())

    val rule: RemoteConfigRule
        get() = picked.copy(
            key = key.text.toString(),
            value = value.text.toString(),
            percentSeed = seed.text.toString(),
            percent = percent.asPercent(),
            percentLower = lower.asPercent(),
            percentUpper = upper.asPercent(),
        )

    fun pick(type: RemoteConfigRuleType) {
        val new = rule.changingType(type)
        if (type == picked.type) return
        picked = new
        listOf(
            key to new.key,
            value to new.value,
            seed to new.percentSeed,
            percent to new.percent.asText(),
            lower to new.percentLower.asText(),
            upper to new.percentUpper.asText(),
        ).forEach { (field, text) -> field.setTextAndPlaceCursorAtEnd(text) }
    }

    fun pick(operator: RemoteConfigRuleOperator) {
        picked = picked.copy(operator = operator)
    }

    private companion object {
        /** Outside of the percentages, so the rule is not complete. */
        const val NOT_A_NUMBER = -1.0

        fun Double.asText(): String = BigDecimal.valueOf(this).stripTrailingZeros().toPlainString()

        fun TextFieldState.asPercent(): Double = text
            .trim()
            .toString()
            .replace(',', '.')
            .toDoubleOrNull()
            ?.takeIf(Double::isFinite)
            ?: NOT_A_NUMBER
    }
}

/** A condition while it is edited, `null` for a new one. Rules the app cannot show are edited as text. */
@Stable
class ConditionForm(private val original: RemoteConfigConditionInfo?) {
    val name = TextFieldState(original?.name.orEmpty())
    val description = TextFieldState(original?.description.orEmpty())
    var color: RemoteConfigTagColor? by mutableStateOf(if (original == null) RemoteConfigTagColor.Purple else original.tagColor)
    val rules = mutableStateListOf<RuleForm>()
    var isManual: Boolean by mutableStateOf(false)
        private set
    val manual = TextFieldState(original?.expression.orEmpty())
    var nameError: UiText? by mutableStateOf(null)
    var hasExpressionError: Boolean by mutableStateOf(false)

    init {
        val parsed = original?.expression?.let(::parseRemoteConfigRules)
        when {
            original == null -> rules.add(RuleForm())
            parsed == null -> isManual = true
            else -> rules.addAll(parsed.map(::RuleForm))
        }
    }

    private val parsedRules: List<RemoteConfigRule> = rules.map { it.rule }

    val isNew: Boolean get() = original == null
    val trimmedName: String get() = name.text.trim().toString()

    /** The text cannot be shown as rules: going back to them starts over. */
    val isUnsupported: Boolean
        get() = isManual && manual.text.isNotBlank() && parseRemoteConfigRules(manual.text.toString()) == null

    /** `null` while something is missing. Rules nobody touched keep the text they were read with. */
    val expression: String?
        get() {
            if (isManual) {
                return manual.text
                    .trim()
                    .toString()
                    .ifEmpty { null }
            }
            val now = rules.map { it.rule }
            return if (original != null && now == parsedRules) original.expression else RemoteConfigRule.compile(now)
        }

    fun editManually(isOn: Boolean) {
        if (isOn) {
            if (manual.text.isBlank() || !isUnsupportedText()) expression?.let(manual::setTextAndPlaceCursorAtEnd)
        } else {
            rules.clear()
            rules.addAll(parseRemoteConfigRules(manual.text.toString()).orEmpty().map(::RuleForm).ifEmpty { listOf(RuleForm()) })
        }
        isManual = isOn
        hasExpressionError = false
    }

    private fun isUnsupportedText() = parseRemoteConfigRules(manual.text.toString()) == null

    fun build() = RemoteConfigConditionInfo(
        name = trimmedName,
        expression = expression,
        tagColor = color,
        description = description.text.toString().let { typed ->
            if (typed == original?.description.orEmpty()) original?.description else typed.ifBlank { null }
        },
        extraJson = original?.extraJson,
    )

    /** What was on screen first, to know whether there is something to lose. */
    private val first = contents()

    private fun contents() = listOf(
        trimmedName,
        color,
        description.text.toString(),
        isManual,
        manual.text.toString(),
        rules.map { it.rule },
    )

    val hasChanges: Boolean get() = contents() != first

    companion object {
        /** For when Android ends the app while the user types. A rule that was not complete yet is left out. */
        val texts = FormTexts<ConditionForm>(
            id = { it.original?.name.orEmpty() },
            read = { form ->
                listOf(form.name.text.toString(), form.description.text.toString(), form.isManual.toString(), form.expression.orEmpty())
                    .takeIf { form.hasChanges }
            },
            write = { form, texts ->
                val (isManual, expression) = texts.drop(2)
                form.name.setTextAndPlaceCursorAtEnd(texts[0])
                form.description.setTextAndPlaceCursorAtEnd(texts[1])
                if (expression.isNotEmpty()) {
                    form.manual.setTextAndPlaceCursorAtEnd(expression)
                    form.editManually(isOn = false)
                }
                if (isManual.toBoolean()) form.editManually(isOn = true)
            },
        )
    }
}
