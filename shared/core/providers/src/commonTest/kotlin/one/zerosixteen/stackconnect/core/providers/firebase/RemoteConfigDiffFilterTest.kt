package one.zerosixteen.stackconnect.core.providers.firebase

import io.github.r1b2ns.stackcore.RemoteConfigChangeKind
import io.github.r1b2ns.stackcore.RemoteConfigConditionChange
import io.github.r1b2ns.stackcore.RemoteConfigConditionOrderChange
import io.github.r1b2ns.stackcore.RemoteConfigDiff
import io.github.r1b2ns.stackcore.RemoteConfigMovedCondition
import io.github.r1b2ns.stackcore.RemoteConfigParameterChange
import io.github.r1b2ns.stackcore.RemoteConfigParameterInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueContent
import io.github.r1b2ns.stackcore.RemoteConfigValueInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RemoteConfigDiffFilterTest {
    private fun parameter(name: String, kind: RemoteConfigChangeKind, condition: String? = null): RemoteConfigParameterChange {
        val value = RemoteConfigValueInfo(RemoteConfigValueContent.Text("1"))
        val info = RemoteConfigParameterInfo(name, null, value, listOfNotNull(condition).associateWith { value }, null, null)
        return RemoteConfigParameterChange(name, kind, null, info, emptyList())
    }

    private val diff = RemoteConfigDiff(
        parameters = listOf(
            parameter("alpha", RemoteConfigChangeKind.ADDED, "São Paulo"),
            parameter("beta", RemoteConfigChangeKind.REMOVED),
            parameter("gamma", RemoteConfigChangeKind.CHANGED),
            parameter("delta", RemoteConfigChangeKind.RENAMED),
        ),
        conditions = listOf(RemoteConfigConditionChange("iOS", RemoteConfigChangeKind.CHANGED, null, null, emptyList())),
        conditionOrder = RemoteConfigConditionOrderChange(
            before = listOf("iOS", "Testers"),
            after = listOf("Testers", "iOS"),
            moved = listOf(RemoteConfigMovedCondition("Testers", 1u, 0u)),
            affectedParameters = emptyList(),
        ),
        groups = emptyList(),
        changedConditionCount = 2u,
        changeCount = 6u,
        hasUnrecognizedChanges = false,
    )

    @Test
    fun filtersByKindAndCountsWhatIsLeft() {
        val changed = diff.filtered(RemoteConfigChangeFilter.CHANGED)
        assertEquals(listOf("gamma", "delta"), changed.parameters.map { it.name })
        assertEquals(4u, changed.changeCount)
        val added = diff.filtered(RemoteConfigChangeFilter.ADDED)
        assertEquals(1u, added.changeCount)
        assertNull(added.conditionOrder)
        assertEquals(6u, diff.filtered(RemoteConfigChangeFilter.ALL).changeCount)
    }

    @Test
    fun searchLooksAtNamesAndConditionsWithoutAccents() {
        assertEquals(listOf("alpha"), diff.filtered(RemoteConfigChangeFilter.ALL, "sao paulo").parameters.map { it.name })
        assertEquals(1u, diff.filtered(RemoteConfigChangeFilter.ALL, "TEST").changeCount)
        assertEquals(0u, diff.filtered(RemoteConfigChangeFilter.ALL, "alpha beta").changeCount)
    }

    @Test
    fun aShortDiffHasNoFilters() {
        assertEquals(RemoteConfigChangeFilter.entries, diff.filters.let { listOf(it[0], it[1], it[2], it[3]) })
        assertEquals(emptyList(), diff.filtered(RemoteConfigChangeFilter.CHANGED).filters)
    }
}
