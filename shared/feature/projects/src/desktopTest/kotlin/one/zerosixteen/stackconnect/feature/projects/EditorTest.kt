package one.zerosixteen.stackconnect.feature.projects

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.designsystem.icon.iconForSfSymbol
import one.zerosixteen.stackconnect.core.fakedata.FakeAccountIds
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.model.StackProjectGroup
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.sync.data.ProjectLook
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.feature.projects.common.itemCount
import one.zerosixteen.stackconnect.feature.projects.editor.EditorMode
import one.zerosixteen.stackconnect.feature.projects.editor.EditorStep
import one.zerosixteen.stackconnect.feature.projects.editor.EditorViewModel
import one.zerosixteen.stackconnect.feature.projects.editor.PhotoStatus
import one.zerosixteen.stackconnect.feature.projects.editor.iconSections
import one.zerosixteen.stackconnect.feature.projects.platform.ChosenPhoto
import one.zerosixteen.stackconnect.feature.projects.platform.squarePhoto
import org.koin.core.parameter.parametersOf
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock

private const val TRAILHEAD = "5C0FFEE0-0000-4000-8000-0000000DE770"

class EditorTest {
    private fun Demo.editor(mode: EditorMode) = keep(koin.get<EditorViewModel> { parametersOf(mode) })

    private suspend fun Demo.project(id: String) = koin.get<ProjectRepository>().observe(id).first()

    private fun jpeg(width: Int = 40, height: Int = 20): ByteArray = ByteArrayOutputStream()
        .also { ImageIO.write(BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", it) }
        .toByteArray()

    @Test
    fun aProjectNeedsAName() = demoTest {
        val editor = editor(EditorMode.New())
        editor.name.setTextAndPlaceCursorAtEnd("   ")
        editor.save()
        assertNotNull(editor.state.until { it.nameError != null }.nameError)
        editor.onNameChanged()
        assertNull(editor.state.until { it.nameError == null }.savedId)
        assertEquals(0, tracker.count(AnalyticsAction.CREATE_PROJECT))
    }

    @Test
    fun aNewProjectIsStoredInItsGroup() = demoTest {
        val projects = koin.get<ProjectRepository>()
        projects.addGroup(StackProjectGroup("g", "Mobile", Clock.System.now(), sortIndex = 0))
        val editor = editor(EditorMode.New(groupId = "g"))
        editor.name.setTextAndPlaceCursorAtEnd("  Pocket  ")
        editor.description.setTextAndPlaceCursorAtEnd("  ")
        editor.link(listOf(StackProjectItem.AppStoreApp(FakeAccountIds.APP_STORE, "6479201102")))
        editor.openIcon()
        editor.setIcon { it.copy(color = StackProjectColor.PINK, icon = StackProjectIcon.Initials) }
        editor.applyIcon()
        val draft = editor.state.until { it.hasChanges && it.itemCount == 1 && it.step == null }
        assertEquals(ProjectLook(StackProjectColor.PINK, ProjectLook.Content.Initials("P")), draft.look)
        editor.save()

        val project = assertNotNull(project(assertNotNull(editor.state.until { it.savedId != null }.savedId)))
        assertEquals("Pocket", project.name)
        assertNull(project.description)
        assertEquals("g", project.groupId)
        assertEquals(StackProjectColor.PINK, project.color)
        assertEquals(1, project.items.size)
        assertEquals(1, tracker.count(AnalyticsAction.CREATE_PROJECT))
        assertEquals(1, tracker.count(AnalyticsAction.SET_PROJECT_ICON))
    }

    @Test
    fun editingKeepsWhatThisVersionCannotRead() = demoTest {
        val unknown = StackProjectItem.Unknown(JsonObject(mapOf("type" to JsonPrimitive("later"))))
        koin.get<ProjectRepository>().update(TRAILHEAD) { it.copy(items = it.items + unknown) }
        val editor = editor(EditorMode.Edit(TRAILHEAD))
        val loaded = editor.state.until { !it.isLoading && it.itemCount == 4 }
        assertFalse(loaded.hasChanges)
        editor.unlink(loaded.links.first())
        editor.name.setTextAndPlaceCursorAtEnd("Trailhead Pro")
        editor.state.until { it.hasChanges && it.itemCount == 3 }
        editor.save()
        editor.state.until { it.savedId != null }

        val project = assertNotNull(project(TRAILHEAD))
        assertEquals("Trailhead Pro", project.name)
        assertEquals(4, project.items.size)
        assertTrue(unknown in project.items)
    }

    @Test
    fun aPhotoIsStoredOnlyWithTheProjectAndReplacesTheOldOne() = demoTest {
        val editor = editor(EditorMode.Edit(TRAILHEAD))
        editor.state.until { !it.isLoading }
        editor.openIcon()
        editor.usePhoto { squarePhoto(jpeg()) }
        editor.state.until { (it.step as? EditorStep.Icon)?.draft?.photo != null }
        editor.applyIcon()
        editor.state.until { it.icon.photo != null }
        assertEquals(0, photos.list().orEmpty().size)
        editor.save()
        editor.state.until { it.savedId != null }
        val first = assertIs<StackProjectIcon.Photo>(project(TRAILHEAD)?.icon).fileName
        assertEquals(listOf(first), photos.list().orEmpty().toList())

        val again = editor(EditorMode.Edit(TRAILHEAD))
        again.state.until { !it.isLoading }
        again.openIcon()
        again.setIcon { it.copy(icon = StackProjectIcon.Symbol("map.fill")) }
        again.applyIcon()
        again.save()
        again.state.until { it.savedId != null }
        assertEquals(0, photos.list().orEmpty().size)
    }

    @Test
    fun aFileThatIsNoPhotoIsRefused() = demoTest {
        val editor = editor(EditorMode.New())
        editor.openIcon()
        editor.usePhoto { squarePhoto(byteArrayOf(1, 2, 3)) }
        val step = editor.state.until { (it.step as? EditorStep.Icon)?.photo == PhotoStatus.FAILED }.step
        assertNull(assertIs<EditorStep.Icon>(step).draft.photo)
        editor.onCameraDenied()
        editor.state.until { (it.step as? EditorStep.Icon)?.photo == PhotoStatus.NO_CAMERA_ACCESS }
    }

    @Test
    fun onlyAnAppWithAnIconCanGiveIt() = demoTest {
        val editor = editor(EditorMode.Edit(TRAILHEAD))
        val state = editor.state.until { it.apps.isNotEmpty() }
        assertTrue(state.apps.all { it.iconUrl != null })
        val app = state.apps.first().item
        editor.openIcon()
        editor.setIcon { it.copy(icon = StackProjectIcon.App(app)) }
        editor.applyIcon()
        editor.state.until { it.look.content is ProjectLook.Content.App }
        editor.unlink(app)
        assertEquals(
            ProjectLook.Default.content,
            editor.state
                .until { it.look.content !is ProjectLook.Content.App }
                .look.content,
        )
    }

    @Test
    fun aProjectThatWasDeletedMeanwhileSaysSo() = demoTest {
        val editor = editor(EditorMode.Edit(TRAILHEAD))
        editor.state.until { !it.isLoading }
        koin.get<ProjectRepository>().delete(TRAILHEAD)
        editor.save()
        val state = editor.state.until { it.problem != null }
        assertNull(state.savedId)
        assertFalse(state.isSaving)
        assertNotNull(editor(EditorMode.Edit(TRAILHEAD)).state.until { !it.isLoading }.problem)
    }

    @Test
    fun aPhotoIsTheSquareInItsMiddle() {
        val photo = ImageIO.read(squarePhoto(jpeg(width = 1_200, height = 900))?.inputStream())
        assertEquals(512 to 512, photo.width to photo.height)
        val small = ImageIO.read(squarePhoto(jpeg())?.inputStream())
        assertEquals(20 to 20, small.width to small.height)
    }

    @Test
    fun everySymbolHasAnIcon() = assertEquals(
        emptyList(),
        iconSections.flatMap { it.choices }.map { it.name }.filter { iconForSfSymbol(it) == null },
    )
}
