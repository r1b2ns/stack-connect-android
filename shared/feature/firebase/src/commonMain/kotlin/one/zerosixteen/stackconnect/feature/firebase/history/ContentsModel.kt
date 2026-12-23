package one.zerosixteen.stackconnect.feature.firebase.history

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import io.github.r1b2ns.stackcore.RemoteConfigContentsParameter
import io.github.r1b2ns.stackcore.RemoteConfigParameterInfo
import io.github.r1b2ns.stackcore.RemoteConfigSnapshotInfo
import io.github.r1b2ns.stackcore.remoteConfigContents
import io.ktor.client.request.parameter
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.conditions
import one.zerosixteen.stackconnect.core.resources.remote_config_value_lines
import one.zerosixteen.stackconnect.core.resources.text_b947
import one.zerosixteen.stackconnect.feature.firebase.config.color
import one.zerosixteen.stackconnect.feature.firebase.config.summary
import kotlin.time.Instant

@Immutable
data class ContentsCondition(val priority: Int, val name: String, val expression: String, val color: Color)

@Immutable
data class ContentsRow(val info: RemoteConfigParameterInfo, val summary: UiText)

/** @param name `null` for the parameters outside of every group. */
@Immutable
data class ContentsSection(val name: String?, val description: String?, val parameters: List<ContentsRow>)

/** Everything one version has. */
@Immutable
data class ContentsModel(val time: Instant?, val conditions: List<ContentsCondition>, val groups: List<ContentsSection>) {
    val isEmpty: Boolean get() = conditions.isEmpty() && groups.all { it.parameters.isEmpty() }

    fun matching(query: String): ContentsModel = if (query.isBlank()) {
        this
    } else {
        copy(
            conditions = conditions.filter { StackSearch.matches(query, it.name, it.expression) },
            groups = groups.map { it.matching(query) }.filter { it.parameters.isNotEmpty() },
        )
    }

    private fun ContentsSection.matching(query: String) =
        copy(parameters = parameters.filter { StackSearch.matches(query, it.info.name, it.info.description, name) })
}

internal fun RemoteConfigSnapshotInfo.toContents(): ContentsModel {
    val contents = remoteConfigContents(template)
    return ContentsModel(
        version.updateTime?.let(Instant::parseOrNull),
        contents.conditions.map { (priority, condition) ->
            ContentsCondition(priority.toInt(), condition.name, condition.expression.orEmpty(), condition.tagColor.color)
        },
        contents.groups.map { group ->
            ContentsSection(group.name, group.description.ifBlank { null }, group.parameters.map { ContentsRow(it.parameter, it.summary) })
        },
    )
}

/** "8 · Premium: 50", "JSON · 12 lines", "x · 3 conditions" */
private val RemoteConfigContentsParameter.summary: UiText
    get() {
        val lines = jsonLineCount?.toInt()
        val value = if (lines != null) {
            joined(UiText.Plain("JSON"), UiText.of(Res.plurals.remote_config_value_lines, lines))
        } else {
            parameter.defaultValue?.content.inOneLine()
        }
        val values = parameter.conditionalValues.entries
        val conditions = when (values.size) {
            0 -> null
            1 -> values.first().let { (name, value) -> UiText.of(Res.string.text_b947, UiText.Plain(name), value.content.inOneLine()) }
            else -> UiText.of(Res.plurals.conditions, values.size)
        }
        return joined(value, conditions)
    }
