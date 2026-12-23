package one.zerosixteen.stackconnect.core.fakedata

import io.github.r1b2ns.stackcore.RemoteConfigDiff
import io.github.r1b2ns.stackcore.RemoteConfigParameterField
import io.github.r1b2ns.stackcore.RemoteConfigTextChange
import io.github.r1b2ns.stackcore.remoteConfigDiff
import io.github.r1b2ns.stackcore.remoteConfigSnapshot
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the real differ of the core sees between the versions of the demo. */
class FakeRemoteConfigHistoryTest {
    private val demo = FakeConnections()

    private suspend fun diff(project: String, old: Int, new: Int): RemoteConfigDiff {
        val connection = demo.firebase()
        val versions = connection
            .versions(project)
            .value.versions
            .associateBy { it.number.toInt() }
        return remoteConfigDiff(
            connection.snapshot(project, versions.getValue(old)).value,
            connection.snapshot(project, versions.getValue(new)).value,
        )
    }

    @Test
    fun trailheadShowsEveryKindOfChange() = runTest {
        val latest = diff(TRAILHEAD, 46, 47)
        val changes = latest.parameters.map { "${it.name} ${it.kind.name.lowercase()}" }
        assertEquals(
            listOf(
                "gps_interval_seconds moved",
                "legacy_banner_text removed",
                "map_style_config changed",
                "min_supported_version changed",
                "offline_maps_v2_enabled added",
                "shade_forecast_enabled changed",
            ),
            changes,
        )
        assertEquals(listOf("welcome_message"), latest.conditionOrder?.affectedParameters)

        val formatting = diff(TRAILHEAD, 42, 43).parameters.flatMap { it.fields }
        assertTrue(formatting.any { (it as? RemoteConfigParameterField.Value)?.change?.text is RemoteConfigTextChange.FormattingOnly })
        assertEquals(0u, diff(TRAILHEAD, 41, 42).changeCount)
        assertEquals(0u, diff(TRAILHEAD, 43, 45).changeCount, "A rollback brings the content back")
        assertEquals(listOf("paywall_variant"), diff(TRAILHEAD, 44, 45).parameters.map { it.name })
    }

    @Test
    fun mosaicHasAFieldNewerThanTheApp() = runTest {
        assertTrue(diff("mosaic-notes-91c0e", 110, 111).hasUnrecognizedChanges)
    }

    @Test
    fun theSourceOfAVersionReadsBackAsTheSameTemplate() = runTest {
        val connection = demo.firebase()
        connection.versions(TRAILHEAD).value.versions.forEach { version ->
            val snapshot = connection.snapshot(TRAILHEAD, version).value
            assertEquals(0u, remoteConfigDiff(snapshot, remoteConfigSnapshot(version, snapshot.rawJson)).changeCount)
        }
    }

    private companion object {
        const val TRAILHEAD = "trailhead-prod-4f2a1"
    }
}
