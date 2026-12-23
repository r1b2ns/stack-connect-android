package one.zerosixteen.stackconnect.feature.projects

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.model.RevenueEventProvider
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.sync.data.ProjectContents
import one.zerosixteen.stackconnect.core.sync.data.ProjectItemKind
import one.zerosixteen.stackconnect.core.sync.data.ProjectLook
import one.zerosixteen.stackconnect.feature.projects.detail.ProjectActions
import one.zerosixteen.stackconnect.feature.projects.detail.ProjectScreen
import one.zerosixteen.stackconnect.feature.projects.detail.ProjectState
import one.zerosixteen.stackconnect.feature.projects.detail.previewCandidates
import one.zerosixteen.stackconnect.feature.projects.editor.EditorActions
import one.zerosixteen.stackconnect.feature.projects.editor.EditorState
import one.zerosixteen.stackconnect.feature.projects.editor.EditorStep
import one.zerosixteen.stackconnect.feature.projects.editor.IconActions
import one.zerosixteen.stackconnect.feature.projects.editor.IconDialog
import one.zerosixteen.stackconnect.feature.projects.editor.IconDraft
import one.zerosixteen.stackconnect.feature.projects.editor.ProjectEditorDialog
import one.zerosixteen.stackconnect.feature.projects.list.MoveToGroupSheet
import one.zerosixteen.stackconnect.feature.projects.list.ProjectListActions
import one.zerosixteen.stackconnect.feature.projects.list.ProjectListScreen
import one.zerosixteen.stackconnect.feature.projects.list.ProjectListState
import one.zerosixteen.stackconnect.feature.projects.list.ProjectListWindow
import one.zerosixteen.stackconnect.feature.projects.list.previewProjects
import one.zerosixteen.stackconnect.feature.projects.list.previewSections
import one.zerosixteen.stackconnect.feature.projects.picker.ItemPickerActions
import one.zerosixteen.stackconnect.feature.projects.picker.ItemPickerDialog
import one.zerosixteen.stackconnect.feature.projects.picker.ItemPickerState
import one.zerosixteen.stackconnect.feature.projects.picker.PickerSection
import one.zerosixteen.stackconnect.feature.projects.revenue.RevenueActions
import one.zerosixteen.stackconnect.feature.projects.revenue.RevenueScreen
import one.zerosixteen.stackconnect.feature.projects.revenue.RevenueUiState
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

@OptIn(ExperimentalTestApi::class)
class ScreensTest {
    private val calls = mutableListOf<String>()

    @BeforeTest
    fun speakEnglish() = Locale.setDefault(Locale.US)

    private fun uiTest(content: @Composable () -> Unit, block: SkikoComposeUiTest.() -> Unit) = runSkikoComposeUiTest {
        setContent { StackTheme { content() } }
        waitForIdle()
        block()
    }

    private val listActions = ProjectListActions(onOpen = { calls += "open $it" }, onWindow = { calls += it.toString() })

    @Composable
    private fun List(state: ProjectListState) = ProjectListScreen(state, listActions, rememberStackSnackbarState())

    @Test
    fun aProjectOpensAndItsMenuMovesIt() = uiTest({ List(ProjectListState(isLoading = false, previewSections)) }) {
        onNodeWithText("Trailhead").performClick()
        onNodeWithText("Trailhead").performTouchInput { longClick() }
        onNode(hasText("Move") and hasClickAction()).performClick()
        assertEquals(listOf("open 1", ProjectListWindow.MoveProject("1").toString()), calls)
    }

    @Test
    fun anEmptyGroupOffersAProject() = uiTest({ List(ProjectListState(isLoading = false, previewSections)) }) {
        onNodeWithText("Add project").performClick()
        onNodeWithText("Move existing project…").performClick()
        assertEquals(listOf(ProjectListWindow.MoveInto("e").toString()), calls)
    }

    @Test
    fun anEmptyListOffersTheFirstProject() = uiTest({ List(ProjectListState(isLoading = false)) }) {
        onNodeWithText("No projects yet").assertIsDisplayed()
        onNodeWithText("Create project").performClick()
        assertEquals(1, calls.size)
    }

    @Test
    fun deletingAProjectAsksFirst() {
        val contents = ProjectContents(emptyList(), mapOf(ProjectItemKind.CODE to previewCandidates.drop(1)))
        val project = StackProject("1", "Trailhead", createdAt = Instant.DISTANT_PAST, sortIndex = 0)
        val actions = ProjectActions(
            onItem = { calls += it.title },
            onDelete = { calls += "delete" },
            onRemove = { calls += "remove ${it.title}" },
        )
        val state = ProjectState(isLoading = false, project, contents = contents)
        uiTest({ ProjectScreen(state, actions, rememberStackSnackbarState()) }) {
            onNodeWithText("trailhead-ios").performClick()
            // Nothing is known of it: it does not open, but it can be removed.
            onNodeWithText("api").performClick()
            onNodeWithText("Remove").performClick()
            onNodeWithContentDescription("More options").performClick()
            onNodeWithText("Delete project").performClick()
            assertEquals(listOf("trailhead-ios", "remove api"), calls)
            onNodeWithText("Delete project").performClick()
            assertEquals("delete", calls.last())
        }
    }

    @Test
    fun aGroupIsPickedWithATap() = uiTest({
        MoveToGroupSheet(previewProjects[0], previewSections.dropLast(1), { calls += "move $it" }, { calls += "new" }, {})
    }) {
        onNodeWithText("Clients").performClick()
        onNodeWithText("New group").performClick()
        assertEquals(listOf("move e", "new"), calls)
    }

    @Test
    fun theEditorKeepsPushOutUntilTheAppHasIt() {
        val state = EditorState(isLoading = false, projectId = "1")
        uiTest({ ProjectEditorDialog(state, TextFieldState("Trailhead"), TextFieldState(), EditorActions(onSave = { calls += "save" })) }) {
            onNodeWithText("Push").assertDoesNotExist()
            onNodeWithText("Save").performClick()
            assertEquals(listOf("save"), calls)
        }
    }

    @Test
    fun theSymbolsAreRadioButtonsWithNames() {
        val step = EditorStep.Icon(IconDraft())
        val actions = IconActions(onIcon = { calls += it.toString() })
        uiTest({ IconDialog(EditorState(isLoading = false), step, hasChanges = false, ProjectLook.Default, actions) }) {
            onNodeWithContentDescription("Stack").assertIsSelected()
            onNodeWithContentDescription("Bolt").performClick()
            assertEquals(listOf(StackProjectIcon.Symbol("bolt.fill").toString()), calls)
        }
    }

    @Test
    fun theNameOfAnAccountFindsAllItHas() {
        val rows = previewCandidates.take(1)
        val account = rows.single().account
        val state = ItemPickerState(isLoading = false, listOf(PickerSection(account, rows, PickerSection.Status.Loaded)))
        uiTest({ ItemPickerDialog(state, ItemPickerActions()) }) {
            onNode(hasSetTextAction()).performTextInput(account.name.lowercase())
            onNodeWithText(rows.single().title).assertIsDisplayed()
            onNode(hasSetTextAction()).performTextInput(" nothing")
            onNodeWithText(rows.single().title).assertDoesNotExist()
        }
    }

    @Test
    fun theSalesOfGooglePlaySayThatPricesAreMissing() {
        val state = RevenueUiState(isLoading = false, provider = RevenueEventProvider.GOOGLE_PLAY)
        runSkikoComposeUiTest(size = Size(412f, 2400f)) {
            setContent { StackTheme { RevenueScreen(state, { Instant.DISTANT_PAST }, RevenueActions(), rememberStackSnackbarState()) } }
            onNodeWithText("Prices and countries come in a later version.", substring = true).assertIsDisplayed()
        }
    }
}
