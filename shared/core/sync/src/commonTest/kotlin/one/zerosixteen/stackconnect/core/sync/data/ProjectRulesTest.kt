package one.zerosixteen.stackconnect.core.sync.data

import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectGroup
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class ProjectRulesTest {
    private val epoch = Instant.fromEpochMilliseconds(0)
    private val apple = AccountModel("a", "Northwind Labs", ProviderType.APPLE, createdAt = epoch)
    private val github = AccountModel("h", "northwind-labs", ProviderType.GITHUB, createdAt = epoch)
    private val azure = AccountModel("z", "northwind", ProviderType.AZURE_DEV_OPS, createdAt = epoch)
    private val app = StackProjectItem.AppStoreApp("a", "1")
    private val repository = StackProjectItem.Repository("h", CodeHostKind.GITHUB, "northwind-labs/web")
    private val azureRepository = StackProjectItem.Repository("z", CodeHostKind.AZURE_DEV_OPS, "northwind/Mobile/App")

    private val items = ProjectItems(
        accounts = listOf(azure, github, apple),
        all = listOf(
            ProjectCandidate(azureRepository, azure, "App"),
            ProjectCandidate(repository, github, "web", isPinned = true),
            ProjectCandidate(app, apple, "Trailhead"),
            ProjectCandidate(app.copy(appId = "2"), apple, "Archived", isArchived = true),
        ),
        unread = setOf("z"),
    )

    private val withIcon = ProjectItems(
        listOf(apple),
        listOf(ProjectCandidate(app, apple, "Trailhead", iconUrl = "https://example.com/icon.png")),
        emptySet(),
    )

    private fun project(id: String, vararg items: StackProjectItem, groupId: String? = null) =
        StackProject(id, "Trailhead", items.toList(), createdAt = epoch, sortIndex = 0, groupId = groupId)

    @Test
    fun `an item is shown once and pinned in the project or in its own list`() {
        val gone = StackProjectItem.AppStoreApp("gone", "1")
        val contents = ProjectRules.contents(project("p", azureRepository, gone, app, repository), items)
        assertEquals(listOf("web"), contents.pinned.map { it.title })
        assertEquals(listOf(ProjectItemKind.APP_STORE, ProjectItemKind.CODE), contents.groups.keys.toList())
        assertEquals(3, contents.count)

        val pinned = ProjectRules.contents(project("p", app, repository).copy(favoriteItems = listOf(app)), items)
        assertEquals(listOf("Trailhead", "web"), pinned.pinned.map { it.title })
        assertTrue(pinned.groups.isEmpty())
    }

    @Test
    fun `an item the app does not have is named by its link`() {
        val missing = items.resolve(repository.copy(path = "northwind-labs/docs"))
        assertEquals("docs", missing?.title)
        assertEquals("northwind-labs/docs", missing?.detail)
        assertEquals(true, missing?.isMissing)
        assertNull(items.resolve(app.copy(accountId = "h")))
    }

    @Test
    fun `azure paths match whatever their case and the link stays as it is`() {
        val link = azureRepository.copy(path = "northwind/mobile/app")
        val found = items.resolve(link)
        assertEquals("App", found?.title)
        assertEquals<StackProjectItem?>(link, found?.item)
        assertEquals(true, items.resolve(repository.copy(path = "northwind-labs/WEB"))?.isMissing)
    }

    @Test
    fun `sections offer what is not archived and know what was never read`() {
        assertEquals(listOf("a", "h", "z"), items.sections.map { it.account.id })
        assertEquals(listOf("Trailhead"), items.sections[0].items?.map { it.title })
        assertNull(items.sections[2].items)
    }

    @Test
    fun `projects without a group come last`() {
        val groups = listOf(StackProjectGroup("g", "Clients", epoch, 0), StackProjectGroup("e", "Empty", epoch, 1))
        val sections = ProjectRules.sections(listOf(project("p"), project("q", groupId = "g"), project("r", groupId = "gone")), groups)
        assertEquals(
            listOf("g" to listOf("q"), "e" to emptyList(), null to listOf("p", "r")),
            sections.map {
                it.group?.id to
                    it.projects.map(StackProject::id)
            },
        )
        assertEquals(1, ProjectRules.sections(listOf(project("p")), emptyList()).size)
    }

    @Test
    fun `the icon of an app goes with the app`() {
        fun look(project: StackProject) = ProjectRules.look(project.copy(icon = StackProjectIcon.App(app)), withIcon).content
        assertEquals(ProjectLook.Content.App("https://example.com/icon.png"), look(project("p", app)))
        assertEquals(ProjectLook.Default.content, look(project("p", repository)))
        assertEquals(
            ProjectLook.Default.content,
            ProjectRules.look(project("p", app).copy(icon = StackProjectIcon.App(app)), items).content,
        )
    }

    @Test
    fun `initials are of the first two words`() {
        assertEquals("TA", ProjectRules.initials("  trailhead  app one"))
        assertEquals("L", ProjectRules.initials("Ledger"))
        assertEquals("A", ProjectRules.initials(" "))
    }
}
