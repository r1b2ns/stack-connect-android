package one.zerosixteen.stackconnect.feature.firebase.history

import androidx.compose.runtime.Immutable
import io.github.r1b2ns.stackcore.RemoteConfigChangeKind
import io.github.r1b2ns.stackcore.RemoteConfigConditionChange
import io.github.r1b2ns.stackcore.RemoteConfigConditionField
import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import io.github.r1b2ns.stackcore.RemoteConfigConditionOrderChange
import io.github.r1b2ns.stackcore.RemoteConfigDiff
import io.github.r1b2ns.stackcore.RemoteConfigGroupChange
import io.github.r1b2ns.stackcore.RemoteConfigParameterChange
import io.github.r1b2ns.stackcore.RemoteConfigParameterField
import io.github.r1b2ns.stackcore.RemoteConfigParameterInfo
import io.github.r1b2ns.stackcore.RemoteConfigTextChange
import io.github.r1b2ns.stackcore.RemoteConfigValueChange
import io.github.r1b2ns.stackcore.RemoteConfigValueContent
import io.github.r1b2ns.stackcore.RemoteConfigValueInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueType
import io.github.r1b2ns.stackcore.RemoteConfigVariantInfo
import io.github.r1b2ns.stackcore.TextDiffHunk
import io.github.r1b2ns.stackcore.TextDiffLineKind
import one.zerosixteen.stackconnect.core.designsystem.code.DiffHunk
import one.zerosixteen.stackconnect.core.designsystem.code.DiffLine
import one.zerosixteen.stackconnect.core.designsystem.code.DiffRows
import one.zerosixteen.stackconnect.core.designsystem.component.ChangeKind
import one.zerosixteen.stackconnect.core.designsystem.component.ChangeSide
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_rc_from_to
import one.zerosixteen.stackconnect.core.resources.color
import one.zerosixteen.stackconnect.core.resources.data_type
import one.zerosixteen.stackconnect.core.resources.default_value
import one.zerosixteen.stackconnect.core.resources.description
import one.zerosixteen.stackconnect.core.resources.expression
import one.zerosixteen.stackconnect.core.resources.in_app_default
import one.zerosixteen.stackconnect.core.resources.name
import one.zerosixteen.stackconnect.core.resources.remote_config_change_added
import one.zerosixteen.stackconnect.core.resources.remote_config_change_formatting_only
import one.zerosixteen.stackconnect.core.resources.remote_config_change_removed
import one.zerosixteen.stackconnect.core.resources.remote_config_field_after
import one.zerosixteen.stackconnect.core.resources.remote_config_field_before
import one.zerosixteen.stackconnect.core.resources.remote_config_field_default
import one.zerosixteen.stackconnect.core.resources.remote_config_field_default_was
import one.zerosixteen.stackconnect.core.resources.remote_config_field_group
import one.zerosixteen.stackconnect.core.resources.remote_config_field_now
import one.zerosixteen.stackconnect.core.resources.remote_config_field_value_for
import one.zerosixteen.stackconnect.core.resources.remote_config_field_was
import one.zerosixteen.stackconnect.core.resources.remote_config_no_group
import one.zerosixteen.stackconnect.core.resources.remote_config_order_priority
import one.zerosixteen.stackconnect.core.resources.remote_config_order_title
import one.zerosixteen.stackconnect.core.resources.remote_config_value_empty
import one.zerosixteen.stackconnect.core.resources.remote_config_value_formatting_note
import one.zerosixteen.stackconnect.core.resources.remote_config_value_no_change
import one.zerosixteen.stackconnect.core.resources.remote_config_value_no_description
import one.zerosixteen.stackconnect.core.resources.remote_config_value_none
import one.zerosixteen.stackconnect.core.resources.remote_config_value_too_long
import one.zerosixteen.stackconnect.core.resources.text_b947
import one.zerosixteen.stackconnect.feature.firebase.config.managedTitle
import one.zerosixteen.stackconnect.feature.firebase.config.summary
import one.zerosixteen.stackconnect.feature.firebase.config.title
import java.text.NumberFormat

/** Which value of a template: the default one without a [condition], the whole template without a [parameter]. */
@Immutable
data class ValueKey(val parameter: String? = null, val condition: String? = null)

/** One thing that changed, in words. */
@Immutable
data class ChangeCard(
    /** Its place in the comparison, for the screen of one change. */
    val key: String,
    val title: UiText,
    /** `null`: only spaces or the order of keys changed. */
    val kind: ChangeKind?,
    /** The change in one line. */
    val summary: UiText,
    val facts: UiText? = null,
    val description: String? = null,
    val parts: List<ChangePart> = emptyList(),
    val order: OrderChange? = null,
)

@Immutable
sealed interface ChangePart {
    val title: UiText?

    /** @param key set when a value was too long to show here. */
    data class Sides(override val title: UiText?, val sides: List<Side>, val key: ValueKey? = null) : ChangePart

    data class Lines(override val title: UiText?, val rows: DiffRows, val key: ValueKey) : ChangePart

    /** The two texts are only shown on their own. */
    data class Originals(override val title: UiText?, val note: UiText, val key: ValueKey) : ChangePart
}

@Immutable
data class Side(val label: UiText, val value: UiText, val kind: ChangeSide.Kind)

/** @param sentences one for each condition that moved. */
@Immutable
data class OrderChange(
    val before: List<String>,
    val after: List<String>,
    val moved: Set<String>,
    val sentences: List<UiText>,
    val affected: List<String>,
)

@Immutable
data class ChangeCards(
    val conditions: List<ChangeCard> = emptyList(),
    val parameters: List<ChangeCard> = emptyList(),
    val groups: List<ChangeCard> = emptyList(),
) {
    val all: List<ChangeCard> get() = conditions + parameters + groups
}

/** What the core found, ready to show. Off the main thread: a template can be long. */
internal fun RemoteConfigDiff.toCards() = ChangeCards(
    conditions = conditions.map { it.toCard() } + listOfNotNull(conditionOrder?.toCard()),
    parameters = parameters.map { it.toCard() },
    groups = groups.map { it.toCard() },
)

private fun text(value: String) = UiText.Plain(value)

private fun change(before: UiText, after: UiText): UiText = UiText.of(Res.string.android_rc_from_to, before, after)

private fun labelled(label: UiText, value: UiText): UiText = UiText.of(Res.string.text_b947, label, value)

private val RemoteConfigChangeKind.shown: ChangeKind
    get() = when (this) {
        RemoteConfigChangeKind.ADDED -> ChangeKind.ADDED
        RemoteConfigChangeKind.REMOVED -> ChangeKind.REMOVED
        RemoteConfigChangeKind.CHANGED -> ChangeKind.CHANGED
        RemoteConfigChangeKind.MOVED -> ChangeKind.MOVED
        RemoteConfigChangeKind.RENAMED -> ChangeKind.RENAMED
    }

private fun beforeAndAfter(before: UiText, after: UiText) = listOf(
    Side(UiText.of(Res.string.remote_config_field_before), before, ChangeSide.Kind.BEFORE),
    Side(UiText.of(Res.string.remote_config_field_after), after, ChangeSide.Kind.AFTER),
)

// Values

/** A value with all it says, also for one that only the Firebase console edits. */
internal val RemoteConfigValueContent?.fullText: UiText
    get() = when (this) {
        null, is RemoteConfigValueContent.Empty -> {
            UiText.of(Res.string.remote_config_value_none)
        }

        is RemoteConfigValueContent.Text -> {
            if (value.isEmpty()) UiText.of(Res.string.remote_config_value_empty) else text(value)
        }

        is RemoteConfigValueContent.InAppDefault -> {
            UiText.of(Res.string.in_app_default)
        }

        is RemoteConfigValueContent.Rollout -> {
            joined(managedTitle, percent?.asPercent(), value?.let(::text), rolloutId?.let(::text))
        }

        is RemoteConfigValueContent.Personalization -> {
            joined(managedTitle, personalizationId?.let(::text))
        }

        is RemoteConfigValueContent.Experiment -> {
            joined(managedTitle, exposurePercent?.asPercent(), *variants.map { it.text }.toTypedArray(), experimentId?.let(::text))
        }
    }

private fun Double.asPercent(): UiText = text("${NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }.format(this)}%")

private val RemoteConfigVariantInfo.text: UiText
    get() {
        val shown =
            value?.let(::text)
                ?: UiText.of(if (noChange == true) Res.string.remote_config_value_no_change else Res.string.remote_config_value_none)
        return variantId?.let { labelled(text(it), shown) } ?: shown
    }

private fun UiText.cut(length: Int): UiText = if (this is UiText.Plain && value.length > length) text(value.take(length) + "…") else this

private val UiText.isLong: Boolean get() = this is UiText.Plain && value.length > MAX_VALUE

private fun valueTitle(condition: String?): UiText =
    condition?.let { UiText.of(Res.string.remote_config_field_value_for, it) } ?: UiText.of(Res.string.default_value)

/** One line: a long value is cut and has no line breaks. */
internal fun RemoteConfigValueContent?.inOneLine(): UiText =
    fullText.let { if (it is UiText.Plain) text(it.value.replace(lineBreaks, " ")) else it }.cut(MAX_IN_LINE)

private val lineBreaks = Regex("\\s*\\n\\s*")

private fun List<TextDiffHunk>.toRows(): DiffRows = DiffRows.of(
    map { hunk ->
        DiffHunk(
            "@@ -${hunk.oldStart},${hunk.oldCount} +${hunk.newStart},${hunk.newCount} @@",
            hunk.newStart.toInt(),
            hunk.lines.map { DiffLine(it.kind.shown, it.oldNumber?.toInt(), it.newNumber?.toInt(), it.text) },
        )
    },
)

private val TextDiffLineKind.shown: DiffLine.Kind
    get() = when (this) {
        TextDiffLineKind.CONTEXT -> DiffLine.Kind.CONTEXT
        TextDiffLineKind.ADDED -> DiffLine.Kind.ADDED
        TextDiffLineKind.REMOVED -> DiffLine.Kind.REMOVED
    }

/** `null` when it is not shown line by line. */
internal fun RemoteConfigTextChange.asRows(): DiffRows? = (this as? RemoteConfigTextChange.Lines)?.hunks?.toRows()

private fun RemoteConfigValueChange.toPart(parameter: String): ChangePart {
    val title = valueTitle(condition)
    val key = ValueKey(parameter, condition)
    val change = text
    return when {
        old == null || new == null -> {
            onlySide(title, key)
        }

        change is RemoteConfigTextChange.Lines -> {
            ChangePart.Lines(if (change.isJson) joined(title, text("JSON")) else title, change.hunks.toRows(), key)
        }

        change is RemoteConfigTextChange.FormattingOnly -> {
            ChangePart.Originals(title, UiText.of(Res.string.remote_config_value_formatting_note), key)
        }

        change is RemoteConfigTextChange.TooLarge -> {
            ChangePart.Originals(title, UiText.of(Res.string.remote_config_value_too_long), key)
        }

        else -> {
            val before = old.fullText
            val after = new.fullText
            ChangePart.Sides(
                title,
                beforeAndAfter(before.cut(MAX_VALUE), after.cut(MAX_VALUE)),
                key.takeIf { before.isLong || after.isLong },
            )
        }
    }
}

/** There was no value before, or there is none any more. */
private fun RemoteConfigValueChange.onlySide(title: UiText, key: ValueKey): ChangePart.Sides {
    val isAdded = old == null
    val value = (new ?: old).fullText
    val side = Side(
        UiText.of(if (isAdded) Res.string.remote_config_field_now else Res.string.remote_config_field_was),
        value.cut(MAX_VALUE),
        if (isAdded) ChangeSide.Kind.AFTER else ChangeSide.Kind.BEFORE,
    )
    val what = UiText.of(if (isAdded) Res.string.remote_config_change_added else Res.string.remote_config_change_removed)
    return ChangePart.Sides(joined(title, what), listOf(side), key.takeIf { value.isLong })
}

private val RemoteConfigValueChange.summary: UiText
    get() {
        val label =
            condition?.let { UiText.of(Res.string.remote_config_field_value_for, it) } ?: UiText.of(Res.string.remote_config_field_default)
        return when (val change = text) {
            is RemoteConfigTextChange.Lines -> change.hunks.toRows().let { rows ->
                labelled(label, joined(text("JSON").takeIf { change.isJson }, text("+${rows.additions} −${rows.deletions}")))
            }

            is RemoteConfigTextChange.FormattingOnly -> UiText.of(Res.string.remote_config_change_formatting_only)

            else -> labelled(label, change(old.inOneLine(), new.inOneLine()))
        }
    }

// Parameters

private fun group(name: String?): UiText = name?.let(::text) ?: UiText.of(Res.string.remote_config_no_group)

private fun description(value: String): UiText = if (value.isBlank()) {
    UiText.of(
        Res.string.remote_config_value_no_description,
    )
} else {
    text(value)
}

private fun RemoteConfigParameterChange.toCard(): ChangeCard {
    val whole = if (kind == RemoteConfigChangeKind.ADDED) new else old.takeIf { kind == RemoteConfigChangeKind.REMOVED }
    if (whole != null) return whole.toCard(isAdded = kind == RemoteConfigChangeKind.ADDED)
    val isFormatting = fields.isNotEmpty() && fields.all { field ->
        (field as? RemoteConfigParameterField.Value)?.change?.text is RemoteConfigTextChange.FormattingOnly
    }
    return ChangeCard(
        key = "parameter/$name",
        title = text(name),
        kind = kind.shown.takeIf { !isFormatting },
        summary = fields.firstOrNull()?.summary ?: text(""),
        parts = fields.map { it.toPart(name) },
    )
}

/** All of it is new, or gone. */
private fun RemoteConfigParameterInfo.toCard(isAdded: Boolean): ChangeCard {
    val side = if (isAdded) ChangeSide.Kind.AFTER else ChangeSide.Kind.BEFORE
    val default = UiText.of(if (isAdded) Res.string.remote_config_field_default else Res.string.remote_config_field_default_was)

    fun part(label: UiText, content: RemoteConfigValueContent?, condition: String?): ChangePart {
        val value = content.fullText
        val key = ValueKey(name, condition).takeIf { value.isLong }
        return ChangePart.Sides(null, listOf(Side(label, value.cut(MAX_VALUE), side)), key)
    }
    return ChangeCard(
        key = "parameter/$name",
        title = text(name),
        kind = if (isAdded) ChangeKind.ADDED else ChangeKind.REMOVED,
        summary = labelled(default, defaultValue?.content.inOneLine()),
        facts = joined(valueType.title, group(group)),
        description = description?.ifBlank { null },
        parts = listOf(part(default, defaultValue?.content, null)) + conditionalValues.map { (condition, value) ->
            part(UiText.of(Res.string.remote_config_field_value_for, condition), value.content, condition)
        },
    )
}

private fun RemoteConfigParameterField.toPart(parameter: String): ChangePart = when (this) {
    is RemoteConfigParameterField.Value -> {
        change.toPart(parameter)
    }

    is RemoteConfigParameterField.Type -> {
        ChangePart.Sides(UiText.of(Res.string.data_type), beforeAndAfter(from.title, to.title))
    }

    is RemoteConfigParameterField.Description -> {
        ChangePart.Sides(UiText.of(Res.string.description), beforeAndAfter(description(from), description(to)))
    }

    is RemoteConfigParameterField.Group -> {
        ChangePart.Sides(UiText.of(Res.string.remote_config_field_group), beforeAndAfter(group(from), group(to)))
    }
}

private val RemoteConfigParameterField.summary: UiText
    get() = when (this) {
        is RemoteConfigParameterField.Value -> change.summary
        is RemoteConfigParameterField.Type -> change(from.title, to.title)
        is RemoteConfigParameterField.Description -> UiText.of(Res.string.description)
        is RemoteConfigParameterField.Group -> change(group(from), group(to))
    }

// Conditions and groups

private fun RemoteConfigConditionChange.toCard(): ChangeCard {
    val key = "condition/$name"
    val whole = if (kind == RemoteConfigChangeKind.ADDED) new else old.takeIf { kind == RemoteConfigChangeKind.REMOVED }
    if (whole != null) return whole.toCard(key, isAdded = kind == RemoteConfigChangeKind.ADDED)
    return ChangeCard(
        key = key,
        title = text(name),
        kind = kind.shown,
        summary = (fields.firstOrNull() as? RemoteConfigConditionField.Name)?.let { change(text(it.from), text(it.to)) }
            ?: joined(*fields.map { it.title }.toTypedArray()),
        parts = fields.map { ChangePart.Sides(it.title, it.sides) },
    )
}

private fun RemoteConfigConditionInfo.toCard(key: String, isAdded: Boolean): ChangeCard {
    val expression = text(expression.orEmpty())
    val side = Side(
        UiText.of(Res.string.expression),
        expression,
        if (isAdded) ChangeSide.Kind.AFTER else ChangeSide.Kind.BEFORE,
    )
    return ChangeCard(
        key = key,
        title = text(name),
        kind = if (isAdded) ChangeKind.ADDED else ChangeKind.REMOVED,
        summary = expression,
        facts = tagColor?.title?.let { UiText.of(it) },
        description = description?.ifBlank { null },
        parts = listOf(ChangePart.Sides(null, listOf(side))),
    )
}

private val RemoteConfigConditionField.title: UiText
    get() = when (this) {
        is RemoteConfigConditionField.Name -> UiText.of(Res.string.name)
        is RemoteConfigConditionField.Expression -> UiText.of(Res.string.expression)
        is RemoteConfigConditionField.Color -> UiText.of(Res.string.color)
        is RemoteConfigConditionField.Description -> UiText.of(Res.string.description)
    }

private val RemoteConfigConditionField.sides: List<Side>
    get() = when (this) {
        is RemoteConfigConditionField.Name -> beforeAndAfter(text(from), text(to))
        is RemoteConfigConditionField.Expression -> beforeAndAfter(text(from), text(to))
        is RemoteConfigConditionField.Color -> beforeAndAfter(UiText.of(from.title), UiText.of(to.title))
        is RemoteConfigConditionField.Description -> beforeAndAfter(description(from), description(to))
    }

private fun RemoteConfigConditionOrderChange.toCard(): ChangeCard {
    val sentences = moved.map {
        labelled(text(it.name), UiText.of(Res.string.remote_config_order_priority, it.from.toInt(), it.to.toInt()))
    }
    return ChangeCard(
        key = "order",
        title = UiText.of(Res.string.remote_config_order_title),
        kind = ChangeKind.REORDERED,
        summary = sentences.firstOrNull() ?: text(""),
        order = OrderChange(before, after, moved.mapTo(mutableSetOf()) { it.name }, sentences, affectedParameters),
    )
}

private fun RemoteConfigGroupChange.toCard(): ChangeCard {
    val title = UiText.of(Res.string.description)
    return ChangeCard(
        key = "group/$name",
        title = text(name),
        kind = kind.shown,
        summary = description(newDescription.ifBlank { oldDescription }),
        description = (
            newDescription.takeIf { kind == RemoteConfigChangeKind.ADDED }
                ?: oldDescription.takeIf { kind == RemoteConfigChangeKind.REMOVED }
        )?.ifBlank { null },
        parts = if (kind == RemoteConfigChangeKind.CHANGED) {
            listOf(ChangePart.Sides(title, beforeAndAfter(description(oldDescription), description(newDescription))))
        } else {
            emptyList()
        },
    )
}

/** Longer values have a screen of their own. */
private const val MAX_VALUE = 1_000
private const val MAX_IN_LINE = 40
