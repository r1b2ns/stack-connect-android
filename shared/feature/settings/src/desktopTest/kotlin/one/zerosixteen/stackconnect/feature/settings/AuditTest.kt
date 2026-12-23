package one.zerosixteen.stackconnect.feature.settings

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import one.zerosixteen.stackconnect.core.networkaudit.AuditCategory
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventKind
import one.zerosixteen.stackconnect.core.networkaudit.AuditExportFormat
import one.zerosixteen.stackconnect.core.networkaudit.AuditRecorder
import one.zerosixteen.stackconnect.core.networkaudit.AuditRetention
import one.zerosixteen.stackconnect.core.networkaudit.AuditSecretVault
import one.zerosixteen.stackconnect.core.networkaudit.AuditSettings
import one.zerosixteen.stackconnect.core.networkaudit.AuditStore
import one.zerosixteen.stackconnect.core.networkaudit.AuditTokenInclusion
import one.zerosixteen.stackconnect.core.security.OwnerCheck
import one.zerosixteen.stackconnect.feature.settings.audit.AuditFilter
import one.zerosixteen.stackconnect.feature.settings.audit.AuditViewModel
import one.zerosixteen.stackconnect.feature.settings.audit.EventExportViewModel
import one.zerosixteen.stackconnect.feature.settings.audit.EventViewModel
import one.zerosixteen.stackconnect.feature.settings.audit.ExportScope
import one.zerosixteen.stackconnect.feature.settings.audit.ExportSource
import one.zerosixteen.stackconnect.feature.settings.audit.RecordsExportViewModel
import one.zerosixteen.stackconnect.feature.settings.audit.RetentionViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class AuditTest {
    private val token = "Bearer example-token-that-nobody-can-use"

    private suspend fun SettingsFixture.record() {
        val store = koin.get<AuditStore>()
        val sealed = koin.get<AuditSecretVault>().seal(mapOf(AuditRecorder.secretKey(isRequest = true, 1) to token))
        store.append(auditEvent("old", clock.now(), age = 10.days, host = "www.example.com"))
        store.append(
            auditEvent("google", clock.now(), age = 2.minutes, category = AuditCategory.GOOGLE, host = "play.example.com", status = 500),
        )
        store.append(auditEvent("apple", clock.now(), sealedSecrets = sealed))
    }

    private suspend fun SettingsFixture.exports() =
        koin.get<AuditStore>().summaries(Instant.DISTANT_PAST).filter { it.kind == AuditEventKind.EXPORT }

    @Test
    fun theLogIsGroupedFilteredAndSearched() = settingsTest { app ->
        app.record()
        val viewModel = app.viewModel<AuditViewModel>(AuditFilter.ALL)
        val all = viewModel.state.first { !it.isLoading }
        assertEquals(3, all.eventCount)
        assertEquals(2, all.days.size)
        assertEquals("apple", all.firstEventId)
        assertEquals(2, all.totals.requests)
        assertEquals(1800, all.totals.received)
        assertEquals(3, all.destinations.size)

        viewModel.setFilter(AuditFilter.ERRORS)
        assertEquals("google", viewModel.state.first { it.filter == AuditFilter.ERRORS }.firstEventId)
        viewModel.setFilter(AuditFilter.ALL)
        viewModel.query.setTextAndPlaceCursorAtEnd("www")
        Snapshot.sendApplyNotifications()
        assertEquals("old", viewModel.state.first { it.eventCount == 1 }.firstEventId)
        assertTrue(viewModel.state.value.hasEvents)
    }

    @Test
    fun aSecretShowsOnlyToTheOwner() = settingsTest { app ->
        app.record()
        val viewModel = app.viewModel<EventViewModel>("apple")
        assertTrue(viewModel.state.first { !it.isLoading }.hasSecrets)
        app.owner.answer = OwnerCheck.CANCELLED
        viewModel.reveal()
        runCurrent()
        assertNull(viewModel.state.value.revealed)
        app.owner.answer = OwnerCheck.SUCCESS
        viewModel.reveal()
        assertEquals(
            listOf(token),
            viewModel.state
                .first { it.revealed != null }
                .revealed
                ?.values
                ?.toList(),
        )
        viewModel.copySecret("Authorization", token)
        assertEquals(
            token,
            app.clipboard.copied
                .single()
                .first,
        )
        viewModel.hide()
        assertNull(viewModel.state.value.revealed)
    }

    @Test
    fun aDeletedEventSaysSo() = settingsTest { app ->
        val state = app.viewModel<EventViewModel>("gone").state.first { !it.isLoading }
        assertNull(state.event)
        assertFalse(state.hasSecrets)
    }

    @Test
    fun aShorterPeriodAsksBeforeItDeletes() = settingsTest { app ->
        app.record()
        val settings = app.koin.get<AuditSettings>()
        val viewModel = app.viewModel<RetentionViewModel>()
        backgroundScope.launch { viewModel.state.collect {} }
        viewModel.choose(AuditRetention.SEVEN_DAYS)
        val reduction = assertNotNull(viewModel.state.first { it.reduction != null }.reduction)
        assertEquals(1, reduction.eventCount)
        assertEquals(AuditRetention.FIFTEEN_DAYS, settings.currentRetention())
        viewModel.reduce()
        viewModel.state.first { it.retention == AuditRetention.SEVEN_DAYS && it.stats.eventCount == 2 }
        viewModel.choose(AuditRetention.THIRTY_DAYS)
        viewModel.state.first { it.retention == AuditRetention.THIRTY_DAYS }

        viewModel.askToDelete()
        assertTrue(viewModel.state.first { it.asksToDelete }.asksToDelete)
        viewModel.deleteAll()
        viewModel.deletions.first()
        assertEquals(
            0,
            app.koin
                .get<AuditStore>()
                .stats()
                .eventCount,
        )
    }

    @Test
    fun theTokenLeavesOnlyWithTheOwnerAndOnlyWhole() = settingsTest { app ->
        app.record()
        val viewModel = app.viewModel<EventExportViewModel>("apple")
        val state = viewModel.state.first { it.preview.isNotEmpty() }
        assertEquals(AuditExportFormat.CURL, state.format)
        assertTrue(state.token is AuditTokenInclusion.Available)
        assertFalse(token in state.preview)

        app.owner.answer = OwnerCheck.CANCELLED
        viewModel.setIncludesToken(true)
        runCurrent()
        assertFalse(viewModel.state.value.includesToken)
        app.owner.answer = OwnerCheck.SUCCESS
        viewModel.setIncludesToken(true)
        viewModel.state.first { it.includesToken }
        assertFalse(token in viewModel.state.value.preview, "the preview never has all of it")
        viewModel.copy()
        runCurrent()
        assertTrue(
            token in app.clipboard.copied
                .single()
                .first,
        )
        assertEquals(1, app.exports().size)

        // Another format has no place for it.
        viewModel.setFormat(AuditExportFormat.JSON)
        assertFalse(viewModel.state.value.includesToken)
        viewModel.export(isShared = false)
        val file = assertNotNull(viewModel.state.first { it.file != null }.file)
        assertFalse(token in file.file.bytes.decodeToString())
    }

    @Test
    fun aTokenThatExpiresLeavesTheCommand() = settingsTest { app ->
        val vault = app.koin.get<AuditSecretVault>()
        val sealed = vault.seal(mapOf(AuditRecorder.secretKey(isRequest = true, 1) to token))
        app.koin.get<AuditStore>().append(auditEvent("apple", app.clock.now(), sealedSecrets = sealed, tokenLasts = 5.minutes))
        val viewModel = app.viewModel<EventExportViewModel>("apple")
        viewModel.state.first { it.token is AuditTokenInclusion.Available }
        viewModel.setIncludesToken(true)
        viewModel.state.first { it.includesToken }
        app.clock.advanceBy(1.hours)
        viewModel.state.first { it.token is AuditTokenInclusion.Expired }
        assertFalse(viewModel.state.value.includesToken)
        viewModel.copy()
        runCurrent()
        assertFalse(
            token in app.clipboard.copied
                .single()
                .first,
        )
    }

    @Test
    fun anExportOfTheListTakesWhatWasChosen() = settingsTest { app ->
        app.record()
        val viewModel = app.viewModel<RecordsExportViewModel>(ExportSource(AuditFilter.GOOGLE, ""))
        val state = viewModel.state.first { it.counts.isNotEmpty() }
        assertEquals(mapOf(ExportScope.FILTER to 1, ExportScope.TODAY to 2, ExportScope.ENTIRE_LOG to 3), state.counts)
        viewModel.setScope(ExportScope.TODAY)
        viewModel.setFormat(AuditExportFormat.CSV)
        assertFalse(viewModel.state.value.canIncludeBodies)
        viewModel.export(isShared = true)
        val ready = assertNotNull(viewModel.state.first { it.file != null }.file)
        assertTrue(ready.isShared)
        assertTrue(ready.file.name.endsWith(".csv"))
        val text = ready.file.bytes.decodeToString()
        assertTrue("play.example.com" in text)
        assertFalse("www.example.com" in text || token in text)
        assertEquals(1, app.exports().size)
        viewModel.onFileTaken()
        assertNull(viewModel.state.value.file)
    }
}
