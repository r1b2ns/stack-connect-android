package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.ProjectDao
import one.zerosixteen.stackconnect.core.database.ProjectWithItems
import one.zerosixteen.stackconnect.core.database.StackProjectGroupEntity
import one.zerosixteen.stackconnect.core.database.toEntities
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectGroup
import one.zerosixteen.stackconnect.core.model.StackProjectItem

/** Where a project goes in the list. */
data class ProjectPlace(val projectId: String, val groupId: String?)

/**
 * The projects of the user and their groups, which live only on the device. Changes are made one after the other, so that
 * none is lost.
 */
@Suppress("TooManyFunctions")
class ProjectRepository(private val dao: ProjectDao) {
    private val writes = Mutex()

    /** In the order of the user. */
    fun observe(): Flow<List<StackProject>> =
        dao.observeAll().map { rows -> rows.map(ProjectWithItems::toModel) }.distinctUntilChanged()

    /** `null` once it is deleted. */
    fun observe(id: String): Flow<StackProject?> = dao.observe(id).map { it?.toModel() }.distinctUntilChanged()

    fun observeGroups(): Flow<List<StackProjectGroup>> =
        dao.observeGroups().map { rows -> rows.map(StackProjectGroupEntity::toModel) }.distinctUntilChanged()

    /** Adds a project at the end of the list. If its group is gone the project is still saved, in none. */
    suspend fun add(project: StackProject): Outcome<Unit> = change {
        val groupId = project.groupId?.takeIf { it in dao.groupIds() }
        dao.save(project.copy(items = project.items.distinct(), sortIndex = nextIndex(), groupId = groupId).toEntities())
    }

    /** Changes what is stored now, not what a screen read before. [AppError.NotFound] when the project was deleted. */
    suspend fun update(id: String, change: (StackProject) -> StackProject): Outcome<StackProject> = change {
        val project = stored(id)
        val changed = change(
            project,
        ).let { it.copy(items = it.items.distinct(), favoriteItems = it.favoriteItems.filter(it.items::contains)) }
        if (changed != project) dao.save(changed.toEntities())
        changed
    }

    /** Replaces the items. Those this version cannot read stay: the user never saw them. */
    suspend fun setItems(id: String, items: List<StackProjectItem>): Outcome<StackProject> = update(id) { it.withItems(items) }

    /** Adds an item to a project or takes it out. */
    suspend fun setLinked(projectId: String, item: StackProjectItem, isLinked: Boolean): Outcome<Unit> = change {
        val project = stored(projectId)
        if ((item in project.items) == isLinked) return@change
        val changed = if (isLinked) {
            project.copy(items = project.items + item)
        } else {
            project.copy(items = project.items - item, favoriteItems = project.favoriteItems - item)
        }
        dao.save(changed.toEntities())
    }

    /** Only an item of the project can be pinned in it. */
    suspend fun setPinned(projectId: String, item: StackProjectItem, isPinned: Boolean): Outcome<StackProject> = update(projectId) {
        val others = it.favoriteItems - item
        it.copy(favoriteItems = if (isPinned) others + item else others)
    }

    /** What the project links stays in its account. */
    suspend fun delete(id: String): Outcome<Unit> = change { dao.delete(id) }

    /** At the end of a group, or of the projects of none. */
    suspend fun move(id: String, groupId: String?): Outcome<Unit> = change { place(id, groupId) }

    /** In the order given. */
    suspend fun move(ids: List<String>, groupId: String?): Outcome<Unit> = change { ids.forEach { place(it, groupId) } }

    /** The whole list in a new order. A project that is not in it goes after the others. */
    suspend fun arrange(places: List<ProjectPlace>): Outcome<Unit> = change {
        val groups = dao.groupIds()
        val index = places.withIndex().associate { (index, place) -> place.projectId to index }
        val projects = observe().first().sortedBy { index[it.id] ?: Int.MAX_VALUE }
        projects.forEachIndexed { position, project ->
            val place = index[project.id]?.let(places::get)
            val groupId = if (place == null) project.groupId else place.groupId?.takeIf { it in groups }
            val changed = project.copy(sortIndex = position, groupId = groupId)
            if (changed != project) dao.save(changed.toEntities())
        }
    }

    suspend fun addGroup(group: StackProjectGroup): Outcome<Unit> = change {
        val last = observeGroups().first().maxOfOrNull { it.sortIndex } ?: -1
        dao.saveGroup(group.copy(sortIndex = last + 1).toEntity())
    }

    suspend fun renameGroup(id: String, name: String): Outcome<Unit> = change {
        val group = observeGroups().first().firstOrNull { it.id == id } ?: throw AppError.NotFound()
        dao.saveGroup(group.copy(name = name).toEntity())
    }

    /** Its projects stay, in no group. */
    suspend fun deleteGroup(id: String): Outcome<Unit> = change { dao.deleteGroup(id) }

    /** A group that is not in [ids] goes after the others. */
    suspend fun arrangeGroups(ids: List<String>): Outcome<Unit> = change {
        observeGroups()
            .first()
            .sortedBy { group -> ids.indexOf(group.id).takeIf { it >= 0 } ?: Int.MAX_VALUE }
            .forEachIndexed { position, group ->
                if (group.sortIndex !=
                    position
                ) {
                    dao.saveGroup(group.copy(sortIndex = position).toEntity())
                }
            }
    }

    private suspend fun place(id: String, groupId: String?) {
        val project = stored(id)
        if (project.groupId == groupId) return
        if (groupId != null && groupId !in dao.groupIds()) throw AppError.NotFound()
        dao.save(project.copy(groupId = groupId, sortIndex = nextIndex()).toEntities())
    }

    private suspend fun nextIndex() = (observe().first().maxOfOrNull { it.sortIndex } ?: -1) + 1

    private suspend fun stored(id: String) = dao.observe(id).first()?.toModel() ?: throw AppError.NotFound()

    private suspend fun <T> change(block: suspend () -> T): Outcome<T> = storageOutcome { writes.withLock { block() } }
}

/** With other items, and still with those this version cannot read. */
fun StackProject.withItems(items: List<StackProjectItem>): StackProject =
    copy(items = items.distinct() + this.items.filterIsInstance<StackProjectItem.Unknown>())
