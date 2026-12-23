package one.zerosixteen.stackconnect.feature.code

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.designsystem.code.CodeHighlighter
import one.zerosixteen.stackconnect.core.model.CodeTreeEntry
import one.zerosixteen.stackconnect.core.model.CodeTreeEntryKind
import one.zerosixteen.stackconnect.core.navigation.RemoteRunLookup
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.files.FileContent
import one.zerosixteen.stackconnect.feature.code.files.FileViewModel
import one.zerosixteen.stackconnect.feature.code.files.FilesViewModel
import one.zerosixteen.stackconnect.feature.code.files.ReadmeViewModel
import one.zerosixteen.stackconnect.feature.code.files.Readmes
import one.zerosixteen.stackconnect.feature.code.files.compareNaturally
import one.zerosixteen.stackconnect.feature.code.files.folderOrder
import one.zerosixteen.stackconnect.feature.code.people.ContributorsViewModel
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class FilesTest {
    private val main = codeRef("main", isTag = false)

    private fun Demo.file(target: RepositoryRef, path: String): FileViewModel = keep(koin.get { parametersOf(target, main, path) })

    @Test
    fun foldersComeFirstInNaturalOrder() {
        fun file(name: String, kind: CodeTreeEntryKind = CodeTreeEntryKind.FILE) = CodeTreeEntry(name, name, kind)
        val names = listOf(file("file10"), file("File2"), file("a"), file("zoo", CodeTreeEntryKind.DIRECTORY), file("file2.kt"))
            .sortedWith(folderOrder)
            .map { it.name }
        assertEquals(listOf("zoo", "a", "File2", "file2.kt", "file10"), names)
        assertTrue(compareNaturally("v01", "v1") != 0)
    }

    @Test
    fun aRepositoryIsWalkedAndRead() = demoTest {
        for ((account, path) in listOf(
            GITHUB to "northwind-labs/trailhead-ios",
            GITLAB to "northwind/mobile/trailhead-android",
            AZURE to "northwind/Mobile/Trailhead",
        )) {
            val target = repository(account, path)
            var folder = ""
            var file: String? = null
            while (file == null) {
                val files = keep(koin.get<FilesViewModel> { parametersOf(target, main, folder) })
                val entries = files.state
                    .until { it.entries.value != null }
                    .entries.value
                    .orEmpty()
                val next = entries.firstOrNull {
                    it.kind == CodeTreeEntryKind.DIRECTORY && it.name !in listOf(
                        "docs",
                        "Resources",
                        "route",
                    )
                }
                if (next == null) file = entries.first { "TileStore" in it.name }.path else folder = next.path
            }
            val content = assertIs<FileContent.Text>(
                file(target, file)
                    .state
                    .until { it.content.value != null }
                    .content.value,
            )
            assertNull(content.document)
            assertTrue(content.lines.all.any { content.lines.spansOf(it).isNotEmpty() })
        }
    }

    @Test
    fun aFileShowsInTheWayOfItsKind() = demoTest {
        val target = repository(GITHUB, "northwind-labs/trailhead-ios")

        suspend fun content(path: String) = file(target, path)
            .state
            .until { it.content.value != null }
            .content.value
        assertNotNull(assertIs<FileContent.Text>(content("README.md")).document)
        assertIs<FileContent.Picture>(content("docs/images/banner.png"))
        val long = assertIs<FileContent.Text>(content("Resources/regions.json"))
        assertTrue(long.lines.all.size > CodeHighlighter.MAX_LINES && long.lines.all.all { long.lines.spansOf(it).isEmpty() })
        assertNotNull(
            file(target, "gone.txt")
                .state
                .until { it.content.problem != null }
                .content.problem,
        )
    }

    @Test
    fun theReadmeOpensFromWhatTheHomeRead() = demoTest {
        val target = repository(AZURE, "northwind/Mobile/Trailhead")
        val read = koin.get<Readmes>().read(target, isFresh = true).getOrNull()
        val readme = keep(koin.get<ReadmeViewModel> { parametersOf(target) })
        assertSame(
            read,
            readme.state
                .until { it.document.value != null }
                .document.value,
        )
        assertEquals("main", readme.state.value.reference.name)
    }

    @Test
    fun contributorsAreOfTheHostsThatNameThem() = demoTest {
        for ((account, path) in listOf(GITHUB to "northwind-labs/trailhead-ios", GITLAB to "northwind/mobile/trailhead-android")) {
            val people = keep(koin.get<ContributorsViewModel> { parametersOf(repository(account, path)) })
            val state = people.state.until { it.people.value != null }
            assertEquals(
                state.people.value?.sortedByDescending { it.contributions },
                state.people.value,
            )
            assertTrue(
                state.people.value
                    .orEmpty()
                    .isNotEmpty(),
            )
        }
    }

    @Test
    fun aLinkFindsARunOnTheHost() = demoTest {
        val lookup = koin.get<RemoteRunLookup>()
        val id = "github:northwind-labs/ledger-pocket"
        val run = koin
            .get<CodeHosts>()
            .ask(RepositoryRef(GITHUB, id)) { pipelines.latestRun(it) }
            .getOrNull()
        assertTrue(lookup.exists(GITHUB, id, run?.id.orEmpty()))
        assertFalse(lookup.exists(GITHUB, id, "1"))
        assertFalse(lookup.exists("nobody", id, "1"))
    }
}
