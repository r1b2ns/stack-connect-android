package one.zerosixteen.stackconnect.feature.firebase.config

import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import io.github.r1b2ns.stackcore.RemoteConfigParameterInfo
import io.github.r1b2ns.stackcore.RemoteConfigRevision
import io.github.r1b2ns.stackcore.RemoteConfigValueInfo
import io.ktor.client.request.parameter
import io.ktor.util.toMap
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigDraft
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigDraftParameter
import one.zerosixteen.stackconnect.core.providers.firebase.RemoteConfigPendingChanges

/** The Remote Config of a project as it was read, and what the user made of it. */
data class RemoteConfigEdit(val published: RemoteConfigRevision, val draft: RemoteConfigDraft = RemoteConfigDraft(published.template)) {
    val publishedDraft: RemoteConfigDraft = RemoteConfigDraft(published.template)
    val pending: RemoteConfigPendingChanges = draft.pendingChanges(publishedDraft)

    /** Without the mark of its version nobody can tell whether somebody else published in the meantime. */
    val canPublish: Boolean get() = !published.etag.isNullOrBlank() && published.etag != "*"

    /** The changes made on [base], on top of what is published now. */
    fun onTopOf(latest: RemoteConfigRevision, base: RemoteConfigDraft = publishedDraft) =
        RemoteConfigEdit(latest, draft.rebased(base, RemoteConfigDraft(latest.template)))
}

/** @param name the parameter it takes the place of, `null` for a new one. */
internal fun RemoteConfigDraft.withParameter(name: String?, parameter: RemoteConfigParameterInfo): RemoteConfigDraft {
    val old = parameters.firstOrNull { it.name == name }
    val kept = parameters.filter { it.name != name && it.name != parameter.name }
    return copy(parameters = (kept + RemoteConfigDraftParameter(parameter, old?.publishedName)).sortedBy { it.name })
}

internal fun RemoteConfigDraft.withoutParameter(name: String) = copy(parameters = parameters.filter { it.name != name })

/** Undoes [withoutParameter], unless the name was taken since. */
internal fun RemoteConfigDraft.restoring(parameter: RemoteConfigDraftParameter): RemoteConfigDraft =
    if (parameters.any { it.name == parameter.name }) this else copy(parameters = (parameters + parameter).sortedBy { it.name })

/** A deleted condition with its place and the values that went with it. */
internal class DeletedCondition(
    val condition: RemoteConfigConditionInfo,
    val index: Int,
    val values: Map<String, RemoteConfigValueInfo>,
)

internal fun RemoteConfigDraft.deletionOf(name: String): DeletedCondition? {
    val index = conditions.indexOfFirst { it.name == name }
    if (index < 0) return null
    val values = parameters.mapNotNull { item -> item.parameter.conditionalValues[name]?.let { item.name to it } }.toMap()
    return DeletedCondition(conditions[index], index, values)
}

internal fun RemoteConfigDraft.restoring(deleted: DeletedCondition): RemoteConfigDraft {
    val name = deleted.condition.name
    if (conditions.any { it.name == name }) return this
    return RemoteConfigDraft(
        parameters = parameters.map { item ->
            val value = deleted.values[item.name] ?: return@map item
            item.copy(parameter = item.parameter.copy(conditionalValues = item.parameter.conditionalValues + (name to value)))
        },
        conditions = conditions.toMutableList().apply { add(deleted.index.coerceAtMost(size), deleted.condition) },
    )
}

/** Puts [from] in the place of [to]. */
internal fun RemoteConfigDraft.movingCondition(from: String, to: String): RemoteConfigDraft {
    val source = conditions.indexOfFirst { it.name == from }
    val target = conditions.indexOfFirst { it.name == to }
    if (source < 0 || target < 0) return this
    return copy(conditions = conditions.toMutableList().apply { add(target, removeAt(source)) })
}

/** The copy goes right below, as `name_copy`, `name_copy2` and so on. */
internal fun RemoteConfigDraft.duplicatingCondition(name: String): RemoteConfigDraft {
    val index = conditions.indexOfFirst { it.name == name }
    if (index < 0) return this
    val names = conditions.mapTo(mutableSetOf()) { it.name }
    val copy = generateSequence(1) { it + 1 }.map { if (it == 1) "${name}_copy" else "${name}_copy$it" }.first { it !in names }
    return copy(conditions = conditions.toMutableList().apply { add(index + 1, get(index).copy(name = copy)) })
}

/** With a condition the editor published: an [originalName] this draft has is replaced, any other is new. */
internal fun RemoteConfigDraft.withCondition(originalName: String?, condition: RemoteConfigConditionInfo): RemoteConfigDraft =
    if (originalName != null && conditions.any { it.name == originalName }) {
        replaceCondition(originalName, condition)
    } else {
        copy(conditions = conditions + condition)
    }

/** The same condition, whatever Google adds to it by itself. */
internal fun RemoteConfigConditionInfo.says(other: RemoteConfigConditionInfo): Boolean = name == other.name &&
    expression.orEmpty() == other.expression.orEmpty() &&
    tagColor == other.tagColor &&
    description.orEmpty() == other.description.orEmpty()
