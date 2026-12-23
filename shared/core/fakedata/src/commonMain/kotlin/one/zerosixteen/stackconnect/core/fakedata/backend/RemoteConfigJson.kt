package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import io.github.r1b2ns.stackcore.RemoteConfigParameterInfo
import io.github.r1b2ns.stackcore.RemoteConfigTagColor
import io.github.r1b2ns.stackcore.RemoteConfigTemplateInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueContent
import io.github.r1b2ns.stackcore.RemoteConfigValueInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/** A template as Google writes it: what the history shows as the source of a version. */
internal fun RemoteConfigTemplateInfo.toJsonText(): String {
    val byGroup = parameters.groupBy { it.group }
    val json = jsonOf(
        extraJson,
        "conditions" to JsonArray(conditions.map(::json)),
        "parameters" to byGroup[null].orEmpty().toJson(),
        "parameterGroups" to JsonObject(
            groups.associate { group ->
                val parameters = byGroup[group.name].orEmpty().toJson()
                group.name to jsonOf(group.extraJson, "description" to text(group.description), "parameters" to parameters)
            },
        ).takeIf { groups.isNotEmpty() },
    )
    return json.toString()
}

private fun List<RemoteConfigParameterInfo>.toJson() = JsonObject(sortedBy { it.name }.associate { it.name to json(it) })

private fun json(condition: RemoteConfigConditionInfo) = jsonOf(
    condition.extraJson,
    "name" to text(condition.name),
    "expression" to text(condition.expression),
    "tagColor" to text(condition.tagColor?.raw),
    "description" to text(condition.description),
)

private fun json(parameter: RemoteConfigParameterInfo) = jsonOf(
    parameter.extraJson,
    "defaultValue" to parameter.defaultValue?.let(::json),
    "conditionalValues" to JsonObject(parameter.conditionalValues.toSortedMap().mapValues { json(it.value) })
        .takeIf { it.isNotEmpty() },
    "description" to text(parameter.description),
    "valueType" to text(parameter.valueType?.raw),
)

private fun json(value: RemoteConfigValueInfo): JsonObject {
    val content = when (val content = value.content) {
        is RemoteConfigValueContent.Text -> "value" to text(content.value)
        RemoteConfigValueContent.InAppDefault -> "useInAppDefault" to JsonPrimitive(true)
        is RemoteConfigValueContent.Rollout -> "rolloutValue" to Json.parseToJsonElement(content.json)
        is RemoteConfigValueContent.Personalization -> "personalizationValue" to Json.parseToJsonElement(content.json)
        is RemoteConfigValueContent.Experiment -> "experimentValue" to Json.parseToJsonElement(content.json)
        RemoteConfigValueContent.Empty -> "value" to null
    }
    return jsonOf(value.extraJson, content)
}

private fun text(value: String?): JsonElement? = value?.let(::JsonPrimitive)

private fun jsonOf(extra: String?, vararg members: Pair<String, JsonElement?>): JsonObject {
    val known = members.mapNotNull { (key, value) -> value?.let { key to it } }.toMap()
    return JsonObject(extra?.let { Json.parseToJsonElement(it).jsonObject }.orEmpty() + known)
}

private val RemoteConfigTagColor.raw: String
    get() = when (this) {
        RemoteConfigTagColor.Unspecified -> "CONDITION_DISPLAY_COLOR_UNSPECIFIED"
        RemoteConfigTagColor.Blue -> "BLUE"
        RemoteConfigTagColor.Brown -> "BROWN"
        RemoteConfigTagColor.Cyan -> "CYAN"
        RemoteConfigTagColor.DeepOrange -> "DEEP_ORANGE"
        RemoteConfigTagColor.Green -> "GREEN"
        RemoteConfigTagColor.Indigo -> "INDIGO"
        RemoteConfigTagColor.Lime -> "LIME"
        RemoteConfigTagColor.Orange -> "ORANGE"
        RemoteConfigTagColor.Pink -> "PINK"
        RemoteConfigTagColor.Purple -> "PURPLE"
        RemoteConfigTagColor.Teal -> "TEAL"
        is RemoteConfigTagColor.Unknown -> raw
    }

private val RemoteConfigValueType.raw: String
    get() = when (this) {
        RemoteConfigValueType.Text -> "STRING"
        RemoteConfigValueType.Number -> "NUMBER"
        RemoteConfigValueType.Boolean -> "BOOLEAN"
        RemoteConfigValueType.Json -> "JSON"
        is RemoteConfigValueType.Unknown -> raw
    }
