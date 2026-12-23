package one.zerosixteen.stackconnect.core.providers.firebase

import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import io.github.r1b2ns.stackcore.RemoteConfigGroupInfo
import io.github.r1b2ns.stackcore.RemoteConfigParameterInfo
import io.github.r1b2ns.stackcore.RemoteConfigTagColor
import io.github.r1b2ns.stackcore.RemoteConfigTemplateInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueContent
import io.github.r1b2ns.stackcore.RemoteConfigValueInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RemoteConfigDraftTest {
    private fun text(value: String) = RemoteConfigValueInfo(RemoteConfigValueContent.Text(value))

    private fun parameter(name: String, value: String, group: String? = null, conditional: Map<String, String> = emptyMap()) =
        RemoteConfigParameterInfo(name, group, text(value), conditional.mapValues { text(it.value) }, null, null)

    private fun condition(name: String, expression: String = "percent <= 1") = RemoteConfigConditionInfo(name, expression, null, null)

    private val template = RemoteConfigTemplateInfo(
        conditions = listOf(condition("A"), condition("B"), condition("C")),
        parameters = listOf(
            parameter("zoom", "5", group = "Maps"),
            parameter("alpha", "1", conditional = mapOf("A" to "x")),
            parameter("beta", "2"),
        ),
        groups = listOf(RemoteConfigGroupInfo("Maps", "Map settings")),
        version = null,
        extraJson = """{"future":1}""",
    )
    private val published = RemoteConfigDraft(template)

    private fun RemoteConfigDraft.edit(name: String, change: (RemoteConfigParameterInfo) -> RemoteConfigParameterInfo) =
        copy(parameters = parameters.map { if (it.name == name) it.copy(parameter = change(it.parameter)) else it })

    private fun RemoteConfigDraft.setValue(name: String, value: String) = edit(name) { it.copy(defaultValue = text(value)) }

    private fun RemoteConfigDraft.delete(name: String) = copy(parameters = parameters.filter { it.name != name })

    private fun RemoteConfigDraft.value(name: String) = parameters.first { it.name == name }.parameter.defaultValue

    @Test
    fun aFreshDraftHasNothingToPublish() {
        assertEquals(listOf("alpha", "beta", "zoom"), published.parameters.map { it.name })
        assertTrue(published.pendingChanges(published).isEmpty)
    }

    @Test
    fun editsCountUntilTheyAreUndone() {
        val edited = published.setValue("alpha", "9").setValue("zoom", "7")
        assertEquals(RemoteConfigPendingChanges(setOf("alpha", "zoom"), 2), edited.pendingChanges(published))
        assertTrue(
            edited
                .setValue("alpha", "1")
                .setValue("zoom", "5")
                .pendingChanges(published)
                .isEmpty,
        )
    }

    @Test
    fun aMissingTypeIsTextAndAMissingDescriptionIsEmpty() {
        val same = published.edit("alpha") { it.copy(valueType = RemoteConfigValueType.Text, description = "") }
        assertTrue(same.pendingChanges(published).isEmpty)
        val unspecified = published.edit("alpha") { it.copy(valueType = RemoteConfigValueType.Unknown("PARAMETER_VALUE_TYPE_UNSPECIFIED")) }
        assertTrue(unspecified.pendingChanges(published).isEmpty)
        assertEquals(1, published.edit("alpha") { it.copy(valueType = RemoteConfigValueType.Json) }.pendingChanges(published).count)
        val inApp = published.edit("alpha") { it.copy(defaultValue = RemoteConfigValueInfo(RemoteConfigValueContent.InAppDefault)) }
        assertEquals(1, inApp.pendingChanges(published.setValue("alpha", "")).count)
    }

    @Test
    fun addedDeletedAndRenamedParameters() {
        val added = published.copy(parameters = published.parameters + RemoteConfigDraftParameter(parameter("new", "1")))
        assertEquals(RemoteConfigPendingChanges(setOf("new"), 1), added.pendingChanges(published))
        assertEquals(RemoteConfigPendingChanges(emptySet(), 2), published.delete("beta").delete("zoom").pendingChanges(published))
        val renamed = published.edit("zoom") { it.copy(name = "max_zoom") }
        assertEquals(RemoteConfigPendingChanges(setOf("max_zoom"), 1), renamed.pendingChanges(published))
    }

    @Test
    fun conditionsMovedEditedAndDeleted() {
        val moved = published.copy(conditions = listOf(condition("B"), condition("C"), condition("A")))
        assertEquals(1, moved.pendingChanges(published).count)
        val colored = published.replaceCondition("B", condition("B").copy(tagColor = RemoteConfigTagColor.Blue))
        assertEquals(1, colored.pendingChanges(published).count)
        val deleted = published.deleteCondition("A")
        assertEquals(
            emptyMap(),
            deleted.parameters
                .first { it.name == "alpha" }
                .parameter.conditionalValues,
        )
        assertEquals(RemoteConfigPendingChanges(emptySet(), 1), deleted.pendingChanges(published))
        assertEquals(RemoteConfigPendingChanges(setOf("alpha"), 2), deleted.setValue("alpha", "9").pendingChanges(published))
    }

    @Test
    fun aRenamedConditionKeepsItsValues() {
        val renamed = published.replaceCondition("A", condition("A1"))
        assertEquals(
            mapOf("A1" to text("x")),
            renamed.parameters
                .first { it.name == "alpha" }
                .parameter.conditionalValues,
        )
        assertEquals(listOf("A1", "B", "C"), renamed.conditions.map { it.name })
    }

    @Test
    fun theTemplateKeepsWhatTheAppDoesNotKnow() {
        val sent = published.setValue("beta", "3").deleteCondition("A").toTemplate(template)
        assertEquals(template.extraJson, sent.extraJson)
        assertEquals(template.groups, sent.groups)
        assertEquals(listOf("B", "C"), sent.conditions.map { it.name })
        assertEquals("Maps", sent.parameters.first { it.name == "zoom" }.group)
    }

    @Test
    fun aRebaseKeepsBothSides() {
        val mine = published.setValue("alpha", "mine").delete("zoom")
        val latest = RemoteConfigDraft(
            template.copy(
                parameters =
                    template.parameters.map { if (it.name == "beta") parameter("beta", "theirs") else it } + parameter("gamma", "3"),
                conditions = template.conditions + condition("D"),
            ),
        )

        val rebased = mine.rebased(published, latest)

        assertEquals(listOf("alpha", "beta", "gamma"), rebased.parameters.map { it.name })
        assertEquals(text("mine"), rebased.value("alpha"))
        assertEquals(text("theirs"), rebased.value("beta"))
        assertEquals(listOf("A", "B", "C", "D"), rebased.conditions.map { it.name })
        assertEquals(RemoteConfigPendingChanges(setOf("alpha"), 2), rebased.pendingChanges(latest))
    }

    @Test
    fun aRebaseDropsWhatWasDeletedElsewhereUnlessItWasEdited() {
        val latest = RemoteConfigDraft(
            RemoteConfigTemplateInfo(listOf(condition("B")), listOf(parameter("beta", "2")), emptyList(), null),
        )
        val rebased = published.setValue("alpha", "9").rebased(published, latest)
        assertEquals(listOf("alpha", "beta"), rebased.parameters.map { it.name })
        assertEquals(
            emptyMap(),
            rebased.parameters
                .first()
                .parameter.conditionalValues,
        )
        assertEquals(listOf("B"), rebased.conditions.map { it.name })
    }

    @Test
    fun theOrderOfTheUserWinsWhenTheyMovedConditions() {
        val mine = published.copy(conditions = listOf(condition("C"), condition("A"), condition("B")))
        val latest = published.copy(conditions = listOf(condition("A"), condition("New"), condition("B"), condition("C")))
        assertEquals(listOf("C", "A", "New", "B"), mine.rebased(published, latest).conditions.map { it.name })
        assertEquals(listOf("A", "New", "B", "C"), published.rebased(published, latest).conditions.map { it.name })
    }
}
