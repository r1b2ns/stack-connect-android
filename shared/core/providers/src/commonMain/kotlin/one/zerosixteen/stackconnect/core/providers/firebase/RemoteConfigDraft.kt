package one.zerosixteen.stackconnect.core.providers.firebase

import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import io.github.r1b2ns.stackcore.RemoteConfigParameterInfo
import io.github.r1b2ns.stackcore.RemoteConfigTagColor
import io.github.r1b2ns.stackcore.RemoteConfigTemplateInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueType

/** A parameter while it is edited. [publishedName] is the one it was read with, `null` for a new one. */
data class RemoteConfigDraftParameter(val parameter: RemoteConfigParameterInfo, val publishedName: String? = null) {
    val name: String get() = parameter.name
}

/** How many changes wait to be published. */
data class RemoteConfigPendingChanges(val editedParameters: Set<String> = emptySet(), val count: Int = 0) {
    val isEmpty: Boolean get() = count == 0
}

/**
 * The template with the user's changes, not published yet. When somebody else publishes in the meantime the changes are
 * put on top of the new template ([rebased]), so nobody loses their work.
 */
data class RemoteConfigDraft(
    val parameters: List<RemoteConfigDraftParameter> = emptyList(),
    /** In their order of priority. */
    val conditions: List<RemoteConfigConditionInfo> = emptyList(),
) {
    constructor(template: RemoteConfigTemplateInfo) : this(
        parameters = template.parameters
            // Google allows a name once; the ungrouped one wins if it ever does not.
            .sortedBy { it.group != null }
            .distinctBy { it.name }
            .sortedBy { it.name }
            .map { RemoteConfigDraftParameter(it, publishedName = it.name) },
        conditions = template.conditions,
    )

    /** What to publish: [published] (its groups and what the app does not know) with this draft's content. */
    fun toTemplate(published: RemoteConfigTemplateInfo): RemoteConfigTemplateInfo =
        published.copy(parameters = withoutLostConditions().parameters.map { it.parameter }, conditions = conditions)

    fun deleteCondition(name: String): RemoteConfigDraft = copy(conditions = conditions.filter { it.name != name }).withoutLostConditions()

    /** A new name also changes the values that use the condition. */
    fun replaceCondition(name: String, condition: RemoteConfigConditionInfo): RemoteConfigDraft {
        if (conditions.none { it.name == name }) return this
        return RemoteConfigDraft(
            parameters = parameters.map { it.copy(parameter = it.parameter.renamingCondition(name, condition.name)) },
            conditions = conditions.map { if (it.name == name) condition else it },
        )
    }

    private fun withoutLostConditions(): RemoteConfigDraft {
        val names = conditions.mapTo(mutableSetOf()) { it.name }
        return copy(parameters = parameters.map { it.copy(parameter = it.parameter.keepingConditions(names)) })
    }

    // Pending changes

    fun pendingChanges(published: RemoteConfigDraft): RemoteConfigPendingChanges {
        val before = published.parameters.associateBy { it.name }
        val conditionNames = conditions.mapTo(mutableSetOf()) { it.name }
        val edited = parameters.filter { item -> before[item.name]?.let { !item.isSame(it, conditionNames) } ?: true }
        val removed = before.keys - parameters.mapTo(mutableSetOf()) { it.name }
        // A renamed parameter is one change: its old name is not one more.
        val renamed = edited.filter { it.name !in before }.mapNotNullTo(mutableSetOf()) { it.publishedName }
        return RemoteConfigPendingChanges(
            editedParameters = edited.mapTo(mutableSetOf()) { it.name },
            count = edited.size + (removed - renamed).size + conditionChanges(published),
        )
    }

    private fun conditionChanges(published: RemoteConfigDraft): Int {
        val before = published.conditions.associateBy { it.name }
        val now = conditions.associateBy { it.name }
        val edited = now.values.count { condition -> before[condition.name]?.let { !condition.isSame(it) } ?: false }
        // The fewest conditions to move from one order to the other.
        val positions = published.conditions.withIndex().associate { (index, condition) -> condition.name to index }
        val order = conditions.mapNotNull { positions[it.name] }
        return (before.keys - now.keys).size + (now.keys - before.keys).size + edited + order.size - longestIncreasingRun(order)
    }

    // Rebase

    /** This draft was made from [base]; the same changes on top of [latest]. The user's side wins where both changed. */
    fun rebased(base: RemoteConfigDraft, latest: RemoteConfigDraft): RemoteConfigDraft =
        RemoteConfigDraft(rebasedParameters(base, latest), rebasedConditions(base, latest)).withoutLostConditions()

    private fun rebasedParameters(base: RemoteConfigDraft, latest: RemoteConfigDraft): List<RemoteConfigDraftParameter> {
        val conditionNames = conditions.mapTo(mutableSetOf()) { it.name }
        val before = base.parameters.associateBy { it.name }
        val merged = merge(parameters, base.parameters, latest.parameters, { it.name }) { item ->
            before[item.name]?.let { !item.isSame(it, conditionNames) } ?: true
        }
        val theirs = latest.parameters.mapTo(mutableSetOf()) { it.name }
        return merged.map { if (it.name in theirs) it.copy(publishedName = it.name) else it }.sortedBy { it.name }
    }

    private fun rebasedConditions(base: RemoteConfigDraft, latest: RemoteConfigDraft): List<RemoteConfigConditionInfo> {
        val before = base.conditions.associateBy { it.name }
        val theirs = latest.conditions.associateBy { it.name }

        fun isEdited(condition: RemoteConfigConditionInfo) = before[condition.name]?.let { !condition.isSame(it) } ?: true

        val fromLatest = keptFrom(latest.conditions, conditions, base.conditions, { it.name }, ::isEdited)
        val fromMine = conditions.mapNotNull { if (isEdited(it)) it else theirs[it.name] }

        // The user's order when they moved conditions, else the latest one.
        val shared = conditions.mapTo(mutableSetOf()) { it.name } intersect before.keys intersect theirs.keys
        val isReordered = conditions.map { it.name }.filter(shared::contains) != base.conditions.map { it.name }.filter(shared::contains)
        return if (isReordered) insertMissing(fromLatest, into = fromMine) else insertMissing(fromMine, into = fromLatest)
    }
}

private fun <T> merge(mine: List<T>, base: List<T>, latest: List<T>, name: (T) -> String, isEdited: (T) -> Boolean): List<T> {
    val theirs = latest.mapTo(mutableSetOf(), name)
    // Not edited here and gone from the latest one: it was deleted elsewhere.
    return keptFrom(latest, mine, base, name, isEdited) + mine.filter { name(it) !in theirs && isEdited(it) }
}

/** The latest items: the user's version where they edited it, without those they deleted or renamed. */
private fun <T> keptFrom(latest: List<T>, mine: List<T>, base: List<T>, name: (T) -> String, isEdited: (T) -> Boolean): List<T> {
    val own = mine.associateBy(name)
    val before = base.mapTo(mutableSetOf(), name)
    return latest.mapNotNull { item ->
        val edited = own[name(item)]
        when {
            edited == null -> item.takeIf { name(item) !in before }
            isEdited(edited) -> edited
            else -> item
        }
    }
}

/** Puts each condition [into] does not have before the one that follows it in [others]. */
private fun insertMissing(others: List<RemoteConfigConditionInfo>, into: List<RemoteConfigConditionInfo>): List<RemoteConfigConditionInfo> {
    val result = into.toMutableList()
    val names = into.mapTo(mutableSetOf()) { it.name }
    others.forEachIndexed { index, condition ->
        if (names.add(condition.name)) {
            val next = others.drop(index + 1).firstOrNull { it.name in names && it.name != condition.name }
            val position = next?.let { result.indexOfFirst { kept -> kept.name == it.name } } ?: result.size
            result.add(position, condition)
        }
    }
    return result
}

/** The content alone: what Google adds or leaves out by itself is no change. */
private fun RemoteConfigDraftParameter.isSame(other: RemoteConfigDraftParameter, conditions: Set<String>): Boolean {
    val mine = parameter.keepingConditions(conditions)
    val theirs = other.parameter.keepingConditions(conditions)
    return mine.group == theirs.group &&
        mine.valueType.orText() == theirs.valueType.orText() &&
        mine.description.orEmpty() == theirs.description.orEmpty() &&
        mine.defaultValue == theirs.defaultValue &&
        mine.conditionalValues == theirs.conditionalValues
}

private fun RemoteConfigConditionInfo.isSame(other: RemoteConfigConditionInfo): Boolean = name == other.name &&
    expression.orEmpty() == other.expression.orEmpty() &&
    (tagColor ?: RemoteConfigTagColor.Unspecified) == (other.tagColor ?: RemoteConfigTagColor.Unspecified) &&
    description.orEmpty() == other.description.orEmpty()

/** Google reads a parameter without a type as text. */
private fun RemoteConfigValueType?.orText(): RemoteConfigValueType =
    if (this == null || this == RemoteConfigValueType.Unknown("PARAMETER_VALUE_TYPE_UNSPECIFIED")) RemoteConfigValueType.Text else this

private fun RemoteConfigParameterInfo.keepingConditions(names: Set<String>): RemoteConfigParameterInfo =
    if (conditionalValues.keys.all(names::contains)) this else copy(conditionalValues = conditionalValues.filterKeys(names::contains))

private fun RemoteConfigParameterInfo.renamingCondition(old: String, new: String): RemoteConfigParameterInfo {
    val value = conditionalValues[old]
    return if (old == new || value == null) this else copy(conditionalValues = conditionalValues - old + (new to value))
}

/** The length of the longest increasing subsequence. */
private fun longestIncreasingRun(values: List<Int>): Int {
    val tails = mutableListOf<Int>()
    values.forEach { value ->
        val position = tails.binarySearch(value).let { if (it < 0) -it - 1 else it }
        if (position == tails.size) tails += value else tails[position] = value
    }
    return tails.size
}
