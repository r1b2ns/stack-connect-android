package one.zerosixteen.stackconnect.feature.firebase.config

import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import io.github.r1b2ns.stackcore.RemoteConfigGroupInfo
import io.github.r1b2ns.stackcore.RemoteConfigParameterInfo
import io.github.r1b2ns.stackcore.RemoteConfigRevision
import io.github.r1b2ns.stackcore.RemoteConfigTagColor
import io.github.r1b2ns.stackcore.RemoteConfigTemplateInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueContent
import io.github.r1b2ns.stackcore.RemoteConfigValueInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueType
import io.github.r1b2ns.stackcore.RemoteConfigVariantInfo
import io.ktor.client.request.parameter
import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigDraft
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigDraftParameter

/**
 * The changes that wait to be published, kept in case Android closes the app. [published] is the template they were made
 * on: with it they can be put on top of a newer one.
 */
@Serializable
internal class StoredDraft(
    val published: StoredTemplate,
    val etag: String?,
    val parameters: List<StoredParameter>,
    val conditions: List<StoredCondition>,
) {
    constructor(edit: RemoteConfigEdit) : this(
        StoredTemplate(edit.published.template),
        edit.published.etag,
        edit.draft.parameters.map { StoredParameter(it.parameter, it.publishedName) },
        edit.draft.conditions.map(::StoredCondition),
    )

    fun toEdit() = RemoteConfigEdit(
        RemoteConfigRevision(published.toInfo(), etag),
        RemoteConfigDraft(
            parameters.map { RemoteConfigDraftParameter(it.toInfo(), it.publishedName) },
            conditions.map { it.toInfo() },
        ),
    )
}

@Serializable
internal class StoredTemplate(
    val conditions: List<StoredCondition>,
    val parameters: List<StoredParameter>,
    val groups: List<StoredGroup>,
    val extraJson: String? = null,
) {
    constructor(info: RemoteConfigTemplateInfo) : this(
        info.conditions.map(::StoredCondition),
        info.parameters.map { StoredParameter(it) },
        info.groups.map { StoredGroup(it.name, it.description, it.extraJson) },
        info.extraJson,
    )

    /** Without its version: the next read brings it. */
    fun toInfo() = RemoteConfigTemplateInfo(
        conditions = conditions.map { it.toInfo() },
        parameters = parameters.map { it.toInfo() },
        groups = groups.map { RemoteConfigGroupInfo(it.name, it.description, it.extraJson) },
        version = null,
        extraJson = extraJson,
    )
}

@Serializable
internal class StoredGroup(val name: String, val description: String?, val extraJson: String? = null)

@Serializable
internal class StoredCondition(
    val name: String,
    val expression: String?,
    val color: String?,
    val description: String?,
    val extraJson: String? = null,
) {
    constructor(info: RemoteConfigConditionInfo) :
        this(info.name, info.expression, info.tagColor?.raw, info.description, info.extraJson)

    fun toInfo() = RemoteConfigConditionInfo(name, expression, color?.let(::tagColorOf), description, extraJson)
}

@Serializable
internal class StoredParameter(
    val name: String,
    val group: String?,
    val defaultValue: StoredValue?,
    val conditionalValues: Map<String, StoredValue>,
    val description: String?,
    val type: String?,
    val extraJson: String? = null,
    val publishedName: String? = null,
) {
    constructor(info: RemoteConfigParameterInfo, publishedName: String? = null) : this(
        info.name,
        info.group,
        info.defaultValue?.let(::storedValue),
        info.conditionalValues.mapValues { storedValue(it.value) },
        info.description,
        info.valueType?.raw,
        info.extraJson,
        publishedName,
    )

    fun toInfo() = RemoteConfigParameterInfo(
        name,
        group,
        defaultValue?.toInfo(),
        conditionalValues.mapValues { it.value.toInfo() },
        description,
        type?.let(::valueTypeOf),
        extraJson,
    )
}

@Serializable
internal class StoredVariant(val id: String?, val value: String?, val noChange: Boolean?)

@Serializable
internal class StoredValue(
    val kind: Kind,
    val text: String? = null,
    val id: String? = null,
    val percent: Double? = null,
    val variants: List<StoredVariant> = emptyList(),
    val json: String = "",
    val extraJson: String? = null,
) {
    enum class Kind { TEXT, IN_APP_DEFAULT, ROLLOUT, PERSONALIZATION, EXPERIMENT, EMPTY }

    fun toInfo() = RemoteConfigValueInfo(content, extraJson)

    private val content: RemoteConfigValueContent
        get() = when (kind) {
            Kind.TEXT -> RemoteConfigValueContent.Text(text.orEmpty())
            Kind.IN_APP_DEFAULT -> RemoteConfigValueContent.InAppDefault
            Kind.ROLLOUT -> RemoteConfigValueContent.Rollout(id, text, percent, json)
            Kind.PERSONALIZATION -> RemoteConfigValueContent.Personalization(id, json)
            Kind.EXPERIMENT -> RemoteConfigValueContent.Experiment(id, variants.map { it.toInfo() }, percent, json)
            Kind.EMPTY -> RemoteConfigValueContent.Empty
        }

    private fun StoredVariant.toInfo() = RemoteConfigVariantInfo(id, value, noChange)
}

private fun storedValue(info: RemoteConfigValueInfo): StoredValue {
    val extra = info.extraJson
    return when (val content = info.content) {
        is RemoteConfigValueContent.Text -> {
            StoredValue(StoredValue.Kind.TEXT, content.value, extraJson = extra)
        }

        is RemoteConfigValueContent.InAppDefault -> {
            StoredValue(StoredValue.Kind.IN_APP_DEFAULT, extraJson = extra)
        }

        is RemoteConfigValueContent.Rollout -> {
            StoredValue(
                StoredValue.Kind.ROLLOUT,
                content.value,
                content.rolloutId,
                content.percent,
                json = content.json,
                extraJson = extra,
            )
        }

        is RemoteConfigValueContent.Personalization -> {
            StoredValue(StoredValue.Kind.PERSONALIZATION, id = content.personalizationId, json = content.json, extraJson = extra)
        }

        is RemoteConfigValueContent.Experiment -> {
            StoredValue(
                StoredValue.Kind.EXPERIMENT,
                id = content.experimentId,
                percent = content.exposurePercent,
                variants = content.variants.map { StoredVariant(it.variantId, it.value, it.noChange) },
                json = content.json,
                extraJson = extra,
            )
        }

        is RemoteConfigValueContent.Empty -> {
            StoredValue(StoredValue.Kind.EMPTY, extraJson = extra)
        }
    }
}

private val valueTypes = mapOf(
    "STRING" to RemoteConfigValueType.Text,
    "NUMBER" to RemoteConfigValueType.Number,
    "BOOLEAN" to RemoteConfigValueType.Boolean,
    "JSON" to RemoteConfigValueType.Json,
)

private val RemoteConfigValueType.raw: String
    get() = (this as? RemoteConfigValueType.Unknown)?.raw ?: valueTypes.entries.first { it.value == this }.key

private fun valueTypeOf(raw: String): RemoteConfigValueType = valueTypes[raw] ?: RemoteConfigValueType.Unknown(raw)

private val tagColors = mapOf(
    "CONDITION_DISPLAY_COLOR_UNSPECIFIED" to RemoteConfigTagColor.Unspecified,
    "BLUE" to RemoteConfigTagColor.Blue,
    "BROWN" to RemoteConfigTagColor.Brown,
    "CYAN" to RemoteConfigTagColor.Cyan,
    "DEEP_ORANGE" to RemoteConfigTagColor.DeepOrange,
    "GREEN" to RemoteConfigTagColor.Green,
    "INDIGO" to RemoteConfigTagColor.Indigo,
    "LIME" to RemoteConfigTagColor.Lime,
    "ORANGE" to RemoteConfigTagColor.Orange,
    "PINK" to RemoteConfigTagColor.Pink,
    "PURPLE" to RemoteConfigTagColor.Purple,
    "TEAL" to RemoteConfigTagColor.Teal,
)

private val RemoteConfigTagColor.raw: String
    get() = (this as? RemoteConfigTagColor.Unknown)?.raw ?: tagColors.entries.first { it.value == this }.key

private fun tagColorOf(raw: String): RemoteConfigTagColor = tagColors[raw] ?: RemoteConfigTagColor.Unknown(raw)
