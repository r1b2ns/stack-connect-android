package one.zerosixteen.stackconnect.feature.settings

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.runBlocking
import one.zerosixteen.stackconnect.core.backup.BackupImportSelection
import one.zerosixteen.stackconnect.core.backup.ConflictChoice
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.feature.settings.audit.AuditActions
import one.zerosixteen.stackconnect.feature.settings.audit.AuditScreen
import one.zerosixteen.stackconnect.feature.settings.audit.AuditState
import one.zerosixteen.stackconnect.feature.settings.audit.EventActions
import one.zerosixteen.stackconnect.feature.settings.audit.EventScreen
import one.zerosixteen.stackconnect.feature.settings.audit.EventState
import one.zerosixteen.stackconnect.feature.settings.audit.previewAudit
import one.zerosixteen.stackconnect.feature.settings.backup.BackupExportActions
import one.zerosixteen.stackconnect.feature.settings.backup.BackupExportScreen
import one.zerosixteen.stackconnect.feature.settings.backup.BackupExportState
import one.zerosixteen.stackconnect.feature.settings.backup.BackupImportActions
import one.zerosixteen.stackconnect.feature.settings.backup.BackupImportPhase
import one.zerosixteen.stackconnect.feature.settings.backup.BackupImportScreen
import one.zerosixteen.stackconnect.feature.settings.backup.BackupImportState
import one.zerosixteen.stackconnect.feature.settings.backup.BackupPasswordFields
import one.zerosixteen.stackconnect.feature.settings.backup.BackupPreviewActions
import one.zerosixteen.stackconnect.feature.settings.backup.BackupPreviewScreen
import one.zerosixteen.stackconnect.feature.settings.backup.previewContents
import one.zerosixteen.stackconnect.feature.settings.license.LibraryLicenses
import one.zerosixteen.stackconnect.feature.settings.license.LicenseLinks
import one.zerosixteen.stackconnect.feature.settings.license.LicenseScreen
import one.zerosixteen.stackconnect.feature.settings.license.OpenSourceScreen
import one.zerosixteen.stackconnect.feature.settings.platform.SystemPages
import one.zerosixteen.stackconnect.feature.settings.root.SettingsActions
import one.zerosixteen.stackconnect.feature.settings.root.SettingsPlace
import one.zerosixteen.stackconnect.feature.settings.root.SettingsScreen
import one.zerosixteen.stackconnect.feature.settings.root.previewApp
import one.zerosixteen.stackconnect.feature.settings.root.previewSettings
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The screens draw their states and answer to taps. What they lead to is tested on the view models. */
@OptIn(ExperimentalTestApi::class)
class ScreensTest {
    private val phone = Size(412f, 915f)
    private val wide = Size(1200f, 800f)

    @BeforeTest
    fun speakEnglish() = Locale.setDefault(Locale.US)

    private fun screen(size: Size, fontScale: Float, content: @Composable () -> Unit, block: SkikoComposeUiTest.() -> Unit) =
        runSkikoComposeUiTest(size, Density(1f, fontScale)) {
            setContent { StackTheme { content() } }
            block()
        }

    /** On a phone, with the largest text and on a wide window. */
    private fun everywhere(vararg shows: String, content: @Composable () -> Unit) =
        listOf(phone to 1f, phone to 2f, wide to 1f).forEach { (size, fontScale) ->
            screen(size, fontScale, content) {
                shows.forEach { text ->
                    waitUntil(timeoutMillis = TIMEOUT) { onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }
                }
            }
        }

    @Test
    fun theSettings() {
        val system = SystemPages({}, {}, {})
        everywhere("Settings", "Audit", "Delete all accounts", "1.0.0") {
            SettingsScreen(previewSettings, previewApp, system, canUseDynamicColor = true, SettingsActions())
        }
        val opened = mutableListOf<SettingsPlace>()
        screen(phone, 1f, {
            SettingsScreen(previewSettings, previewApp, system, canUseDynamicColor = false, SettingsActions(onOpen = opened::add))
        }) {
            listOf("Audit", "License").forEach { onNodeWithText(it).performScrollTo().performClick() }
            assertEquals(0, onAllNodesWithText("Dynamic color").fetchSemanticsNodes().size)
            assertEquals(0, onAllNodesWithText("Developer tools").fetchSemanticsNodes().size)
        }
        assertEquals(listOf(SettingsPlace.AUDIT, SettingsPlace.LICENSE), opened)
    }

    @Test
    fun aDebugBuildOffersItsInspector() {
        var opened = 0
        val state = previewSettings.copy(inspectorName = "Inspector")
        screen(phone, 1f, {
            val actions = SettingsActions(onOpenInspector = { opened++ })
            SettingsScreen(state, previewApp, SystemPages({}, {}, {}), canUseDynamicColor = false, actions)
        }) {
            onNodeWithText("Open Inspector").performScrollTo().performClick()
        }
        assertEquals(1, opened)
    }

    @Test
    fun theAudit() {
        everywhere("Stays on this device") { AuditScreen(previewAudit, TextFieldState(), AuditActions()) }
        screen(phone, 1f, { AuditScreen(previewAudit, TextFieldState(), AuditActions()) }) {
            onNodeWithText("2 events in this filter").assertExists()
        }
        everywhere("Stays on this device") { AuditScreen(AuditState(isLoading = false), TextFieldState(), AuditActions()) }
        everywhere("Event") { EventScreen(EventState(false), EventActions(onBack = {})) }
    }

    @Test
    fun theImport() {
        everywhere("Open", "a.scbackup") {
            val state = BackupImportState(BackupImportPhase.PASSWORD, fileName = "a.scbackup", isPasswordWrong = true)
            BackupImportScreen(state, TextFieldState("wrong"), BackupImportActions())
        }
        everywhere("Backup contents", "Import 3 items") {
            BackupPreviewScreen(previewContents, BackupImportSelection(setOf("a")), 3, BackupPreviewActions())
        }
    }

    @Test
    fun showingAPasswordIsHeard() {
        var shown = 0
        val import = BackupImportState(BackupImportPhase.PASSWORD, fileName = "a.scbackup")
        screen(phone, 1f, { BackupImportScreen(import, TextFieldState("secret"), BackupImportActions(onToggleReveal = { shown++ })) }) {
            onNodeWithContentDescription("Show").performScrollTo().performClick()
        }
        assertEquals(1, shown)
        val actions = BackupExportActions(onToggleReveal = { shown++ })
        val export = BackupExportState(isLoading = false, isProtected = true)
        // Both passwords show at once: nothing is under the button at the bottom.
        screen(Size(412f, 2400f), 1f, { BackupExportScreen(export, BackupPasswordFields(), canExport = false, actions) }) {
            repeat(2) { onAllNodesWithContentDescription("Show")[0].performClick() }
        }
        assertEquals(3, shown)
    }

    @Test
    fun anAccountThatIsAlreadyHereCanBeLeftOutOrReplaced() {
        val account = previewContents.accounts.first { it.isAlreadyHere }
        val toggled = mutableListOf<String>()
        val chosen = mutableListOf<ConflictChoice>()
        val actions = BackupPreviewActions(onToggleAccount = toggled::add, onChoose = { _, choice -> chosen += choice })
        screen(phone, 1f, { BackupPreviewScreen(previewContents, BackupImportSelection(setOf(account.fileId)), 1, actions) }) {
            onAllNodesWithText(account.entry.account.name)[0].performScrollTo().performClick()
            onNodeWithText("Skip").performScrollTo().performClick()
        }
        assertEquals(listOf(account.fileId), toggled)
        assertEquals(listOf(ConflictChoice.SKIP), chosen)
    }

    @Test
    fun theLicense() = everywhere("MIT License") { LicenseScreen("MIT License", onBack = {}) }

    @Test
    fun aLibraryOpensItsLicense() {
        val opened = mutableListOf<Pair<String, String>>()
        val libraries = mapOf("MIT License" to listOf("tokio", "slab"), "ISC License" to listOf("untrusted"))
        screen(phone, 1f, { OpenSourceScreen(libraries, onOpen = { name, license -> opened += name to license }, onBack = {}) }) {
            onNodeWithText("slab").performClick()
        }
        assertEquals(listOf("slab" to "MIT License"), opened)
    }

    @Test
    fun theLicenseOfALibrary() {
        val page = runBlocking { LibraryLicenses.page("slab", "MIT License") }
        everywhere("slab", "MIT License", "Copyright (c) 2019 Carl Lerche") {
            LicenseScreen("slab", "MIT License", page.texts, page.links, onOpenLink = {}, onBack = {})
        }
        val links = mutableListOf<String>()
        val terms = LicenseLinks(terms = "Terms" to "https://example.com/terms", source = "https://example.com/source")
        screen(phone, 2f, { LicenseScreen("library", "Terms", emptyList(), terms, links::add, onBack = {}) }) {
            onNodeWithText("Terms").performClick()
            onNodeWithText("Source code").performClick()
        }
        assertEquals(listOf("https://example.com/terms", "https://example.com/source"), links)
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }

    @Test
    fun aCopyFromOutsideOfGooglePlayHasNeitherPushNorTips() {
        val system = SystemPages({}, {}, {})
        listOf(true, false).forEach { isFromStore ->
            val app = previewApp.copy(isFromStore = isFromStore)
            screen(phone, 1f, { SettingsScreen(previewSettings, app, system, canUseDynamicColor = false, SettingsActions()) }) {
                val expected = if (isFromStore) 1 else 0
                assertEquals(expected, onAllNodesWithText("Push").fetchSemanticsNodes().size)
                assertEquals(expected, onAllNodesWithText("Support the project").fetchSemanticsNodes().size)
                assertEquals(1, onAllNodesWithText("Authenticator settings").fetchSemanticsNodes().size)
            }
        }
    }
}
