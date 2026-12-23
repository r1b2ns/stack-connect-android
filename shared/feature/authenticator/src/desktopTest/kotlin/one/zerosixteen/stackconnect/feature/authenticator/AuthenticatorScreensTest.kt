package one.zerosixteen.stackconnect.feature.authenticator

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.feature.authenticator.add.CodeFormActions
import one.zerosixteen.stackconnect.feature.authenticator.add.CodeFormFields
import one.zerosixteen.stackconnect.feature.authenticator.add.CodeFormScreen
import one.zerosixteen.stackconnect.feature.authenticator.add.CodeFormState
import one.zerosixteen.stackconnect.feature.authenticator.add.FormMode
import one.zerosixteen.stackconnect.feature.authenticator.add.ImportPreviewActions
import one.zerosixteen.stackconnect.feature.authenticator.add.ImportPreviewScreen
import one.zerosixteen.stackconnect.feature.authenticator.add.ImportPreviewState
import one.zerosixteen.stackconnect.feature.authenticator.add.ImportRow
import one.zerosixteen.stackconnect.feature.authenticator.add.ScannerActions
import one.zerosixteen.stackconnect.feature.authenticator.add.ScannerScreen
import one.zerosixteen.stackconnect.feature.authenticator.add.ScannerState
import one.zerosixteen.stackconnect.feature.authenticator.imports.ImportSource
import one.zerosixteen.stackconnect.feature.authenticator.list.CodesActions
import one.zerosixteen.stackconnect.feature.authenticator.list.CodesScreen
import one.zerosixteen.stackconnect.feature.authenticator.list.CodesState
import one.zerosixteen.stackconnect.feature.authenticator.list.LiveCodes
import one.zerosixteen.stackconnect.feature.authenticator.list.previewLive
import one.zerosixteen.stackconnect.feature.authenticator.list.previewRows
import one.zerosixteen.stackconnect.feature.authenticator.platform.CameraAccess
import one.zerosixteen.stackconnect.feature.authenticator.platform.CameraPermission
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AuthenticatorScreensTest {
    private val calls = mutableListOf<String>()

    @BeforeTest
    fun speakEnglish() = Locale.setDefault(Locale.US)

    private fun uiTest(content: @Composable () -> Unit, block: SkikoComposeUiTest.() -> Unit) = runSkikoComposeUiTest {
        setContent { StackTheme { content() } }
        waitForIdle()
        block()
    }

    private val actions = CodesActions(
        onOpen = { calls += "open $it" },
        onCopy = { calls += "copy $it" },
        onRename = { id, service, account -> calls += "rename $id $service|$account" },
        onDelete = { calls += "delete $it" },
        onMove = { from, to -> calls += "move $from $to" },
        onSaveOrder = { calls += "save" },
        onAdd = { calls += "add" },
        onScan = { calls += "scan" },
        onEnterKey = { calls += "key" },
    )

    @Composable
    private fun Codes(state: CodesState, live: LiveCodes = previewLive) =
        CodesScreen(state, { live }, actions, rememberStackSnackbarState())

    private val someCodes = CodesState(isLoading = false, rows = previewRows)

    @Test
    fun aRowOpensAndItsButtonCopies() = uiTest({ Codes(someCodes) }) {
        onNodeWithText("Northwind ID").performClick()
        onAllNodesWithContentDescription("Copy code").onFirst().performClick()
        onNodeWithContentDescription("1 2 3 4 5 6", useUnmergedTree = true).assertExists()
        onNodeWithContentDescription("Add code").assertExists()

        assertEquals(listOf("open 1", "copy 1"), calls)
    }

    @Test
    fun aHiddenCodeIsNotReadAloud() {
        val hidden = previewLive.copy(codes = previewLive.codes.mapValues { it.value.copy(isHidden = true) })
        uiTest({ Codes(someCodes, hidden) }) {
            assertEquals(3, onAllNodesWithContentDescription("Code hidden", useUnmergedTree = true).fetchSemanticsNodes().size)
            onNodeWithContentDescription("1 2 3 4 5 6", useUnmergedTree = true).assertDoesNotExist()
        }
    }

    @Test
    fun aLongPressOffersTheRest() = uiTest({ Codes(someCodes) }) {
        onNodeWithText("Repovale").performTouchInput { longClick() }
        onNodeWithText("Rename").performClick()
        onNode(hasText("dana-whitfield") and hasSetTextAction()).assertExists()
        val service = onNode(hasText("Service") and hasSetTextAction())
        service.performTextReplacement(" ")
        onNodeWithText("Save").performClick()
        onNodeWithText("Required", useUnmergedTree = true).assertExists()
        service.performTextReplacement("Driftwood")
        onNodeWithText("Save").performClick()

        onNodeWithText("Repovale").performTouchInput { longClick() }
        onNodeWithText("Delete").performClick()
        onNodeWithText("Delete code").performClick()

        assertEquals(listOf("rename 2 Driftwood|dana-whitfield", "delete 2"), calls)
    }

    @Test
    fun rowsMoveWithoutDragging() = uiTest({ Codes(someCodes) }) {
        onNodeWithContentDescription("More options").performClick()
        onNodeWithText("Reorder codes").performClick()
        onNodeWithContentDescription("Move Northwind ID").performClick()
        onNode(hasText("Move down") and hasClickAction()).assertIsNotEnabled()
        onNodeWithText("Move up").performClick()
        assertEquals(emptyList(), calls)
    }

    @Test
    fun anEmptyListSaysHowToStart() = uiTest({ Codes(CodesState(isLoading = false)) }) {
        onNodeWithText("No codes yet").assertIsDisplayed()
        onNodeWithText("Add code").assertDoesNotExist()
        onNodeWithText("Scan QR code").performClick()
        onNodeWithText("Enter setup key").performClick()

        assertEquals(listOf("scan", "key"), calls)
    }

    @Test
    fun aTypedCodeHasEveryField() {
        val fields = CodeFormFields(key = TextFieldState("ABCD"))
        uiTest({ CodeFormScreen(FormMode.Typed, CodeFormState(), fields, CodeFormActions(onSave = { calls += "save" })) }) {
            onNodeWithText("ABCD").assertExists()
            // No linked account: the field says so, it is not blank.
            onNodeWithText("None").assertExists()
            onNodeWithText("SHA-256").assertDoesNotExist()
            onNodeWithText("Advanced").performScrollTo().performClick()
            onNodeWithText("SHA-256").performScrollTo().assertIsDisplayed()
            onNodeWithText("60 seconds").performScrollTo().assertIsDisplayed()
            onNodeWithText("Save").performClick()
            assertEquals(listOf("save"), calls)
        }
    }

    @Test
    fun anEditedCodeHasNoKey() = uiTest({ CodeFormScreen(FormMode.Edit("a"), CodeFormState(), CodeFormFields(), CodeFormActions()) }) {
        onNodeWithText("Edit code").assertIsDisplayed()
        onNodeWithText("Setup key").assertDoesNotExist()
        onNodeWithText("Advanced").assertDoesNotExist()
    }

    @Test
    fun anImportNeedsAChoice() {
        val rows = listOf(ImportRow("Repovale", "dana", isAdded = false), ImportRow("Basalt Cloud", "", isAdded = true))
        var state by mutableStateOf(ImportPreviewState(isLoading = false, rows = rows, selected = setOf(0)))
        val actions = ImportPreviewActions(onToggle = { state = state.copy(selected = emptySet()) }, onSave = { calls += "import" })
        uiTest({ ImportPreviewScreen(ImportSource.BITWARDEN, state, actions, isNested = false) }) {
            onNodeWithText("Already added", useUnmergedTree = true).assertExists()
            onNodeWithText("Import 1 code").assertIsEnabled().performClick()
            onNodeWithText("Repovale").performClick()
            onNodeWithText("Import 0 codes").assertIsNotEnabled()
            assertEquals(listOf("import"), calls)
        }
    }

    @Test
    fun aBlockedCameraLeadsToTheSettingsAndOtherWays() {
        val access = CameraAccess(CameraPermission.BLOCKED, ask = {}, openSettings = { calls += "settings" })
        val actions = ScannerActions(onEnterKey = { calls += "key" }, onChoosePhoto = { calls += "photo" })
        uiTest({ ScannerScreen(ScannerState(), access, actions, isCameraOn = true) }) {
            onNodeWithText("Camera access off").assertIsDisplayed()
            onNodeWithText("Open settings").performClick()
            onNodeWithText("Enter key instead").performClick()
            onNodeWithText("Choose photo").performClick()
            assertEquals(listOf("settings", "key", "photo"), calls)
        }
    }

    @Test
    fun theDesktopHasNoCameraAndNoPictures() {
        val access = CameraAccess(CameraPermission.NO_CAMERA, {}, {})
        uiTest({ ScannerScreen(ScannerState(isImport = true), access, ScannerActions(onChoosePhoto = null), isCameraOn = true) }) {
            onNodeWithText("No camera").assertIsDisplayed()
            onNodeWithText("Choose photo").assertDoesNotExist()
            onNodeWithText("Enter key instead").assertDoesNotExist()
        }
    }
}
