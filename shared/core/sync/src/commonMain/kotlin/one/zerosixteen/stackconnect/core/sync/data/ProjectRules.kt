package one.zerosixteen.stackconnect.core.sync.data

import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.model.StackProjectGroup
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.model.StackProjectItem

/** The parts of a project. The code hosts are one. */
enum class ProjectItemKind {
    APP_STORE,
    GOOGLE_PLAY,
    FIREBASE,
    CODE,
    ;

    companion object {
        fun of(provider: ProviderType?): ProjectItemKind? = when (provider) {
            ProviderType.APPLE -> APP_STORE
            ProviderType.GOOGLE_PLAY -> GOOGLE_PLAY
            ProviderType.FIREBASE -> FIREBASE
            ProviderType.GITHUB, ProviderType.GITLAB, ProviderType.AZURE_DEV_OPS -> CODE
            ProviderType.UNKNOWN, null -> null
        }
    }
}

/** The items of a project as its screen shows them. An item is in one place only. */
data class ProjectContents(val pinned: List<ProjectCandidate>, val groups: Map<ProjectItemKind, List<ProjectCandidate>>) {
    val count: Int get() = pinned.size + groups.values.sumOf { it.size }
}

/** A section of the list of projects. [group] is `null` for the projects that are in none. */
data class ProjectSection(val group: StackProjectGroup?, val projects: List<StackProject>)

/** What the tile of a project shows. [color] is `null` for the default one. */
data class ProjectLook(val color: StackProjectColor?, val content: Content) {
    sealed interface Content {
        data class Initials(val text: String) : Content

        /** @param name as iOS calls the symbol */
        data class Symbol(val name: String) : Content

        /** @param fileName in the `ProjectPhotoStore`. The file can be gone. */
        data class Photo(val fileName: String) : Content

        data class App(val iconUrl: String) : Content
    }

    companion object {
        /** The symbol of a project without an icon of its own. */
        const val DEFAULT_SYMBOL = "square.stack.3d.up.fill"

        val Default = ProjectLook(color = null, Content.Symbol(DEFAULT_SYMBOL))
    }
}

/** How projects are ordered, grouped and named. The same rules as iOS, for every screen and widget that shows one. */
object ProjectRules {
    /** Stores first, then Firebase, then the code hosts; by account inside each. */
    val accountOrder: Comparator<ProjectCandidate> = compareBy<ProjectCandidate> { it.item.provider.sectionOrder }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.account.name }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }

    /** In a project the name matters more than the account. */
    private val nameOrder: Comparator<ProjectCandidate> = compareBy<ProjectCandidate> { it.item.provider.sectionOrder }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.account.name }

    /** Without the links whose account is not on this device. */
    fun grouped(items: List<ProjectCandidate>): Map<ProjectItemKind, List<ProjectCandidate>> = items
        .sortedWith(nameOrder)
        .mapNotNull { candidate -> ProjectItemKind.of(candidate.item.provider)?.let { it to candidate } }
        .groupBy({ it.first }, { it.second })

    /** An item is pinned in the project or in the list of its own account. */
    fun contents(project: StackProject, items: ProjectItems): ProjectContents {
        val resolved = project.items.mapNotNull(items::resolve)
        val (pinned, others) = resolved.partition { it.isPinned || it.item in project.favoriteItems }
        return ProjectContents(pinned.sortedWith(nameOrder), grouped(others))
    }

    /** The groups in their order, also the empty ones, then the projects of none. Without groups there is one section. */
    fun sections(projects: List<StackProject>, groups: List<StackProjectGroup>): List<ProjectSection> {
        val ids = groups.mapTo(mutableSetOf()) { it.id }
        val byGroup = projects.groupBy { project -> project.groupId?.takeIf { it in ids } }
        val ungrouped = byGroup[null].orEmpty()
        return groups.map { ProjectSection(it, byGroup[it.id].orEmpty()) } +
            listOfNotNull(ProjectSection(null, ungrouped).takeIf { ungrouped.isNotEmpty() })
    }

    /** The icon of an app only while the app is in the project and has one; until then the default symbol. */
    fun look(project: StackProject, items: ProjectItems): ProjectLook =
        look(project.name, project.color, project.icon, project.items) { items.resolve(it)?.iconUrl }

    fun look(
        name: String,
        color: StackProjectColor?,
        icon: StackProjectIcon?,
        items: List<StackProjectItem>,
        iconUrl: (StackProjectItem) -> String?,
    ): ProjectLook {
        val content = when (icon) {
            StackProjectIcon.Initials -> {
                ProjectLook.Content.Initials(initials(name))
            }

            is StackProjectIcon.Symbol -> {
                ProjectLook.Content.Symbol(icon.name)
            }

            is StackProjectIcon.Photo -> {
                ProjectLook.Content.Photo(icon.fileName)
            }

            is StackProjectIcon.App -> {
                icon.item
                    .takeIf(items::contains)
                    ?.let(iconUrl)
                    ?.let(ProjectLook.Content::App)
            }

            null -> {
                null
            }
        }
        return ProjectLook(color, content ?: ProjectLook.Default.content)
    }

    /** The first letters of the first two words. */
    fun initials(name: String): String = name
        .split(' ', '\n', '\t')
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { word -> word.substring(0, word.offsetByCodePoints(0, 1)) }
        .uppercase()
        .ifEmpty { "A" }
}

/** Stores first, then Firebase, then the code hosts. */
internal val ProviderType?.sectionOrder: Int
    get() = when (this) {
        ProviderType.APPLE -> 0
        ProviderType.GOOGLE_PLAY -> 1
        ProviderType.FIREBASE -> 2
        ProviderType.GITHUB -> 3
        ProviderType.GITLAB -> 4
        ProviderType.AZURE_DEV_OPS -> 5
        ProviderType.UNKNOWN, null -> 6
    }
