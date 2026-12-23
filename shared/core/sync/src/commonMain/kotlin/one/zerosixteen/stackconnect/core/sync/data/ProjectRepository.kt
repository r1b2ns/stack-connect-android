package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.database.ProjectDao
import one.zerosixteen.stackconnect.core.database.ProjectWithItems
import one.zerosixteen.stackconnect.core.database.toEntities
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectItem

/** The projects of the user, which live only on the device. */
class ProjectRepository(private val dao: ProjectDao) {
    private val writes = Mutex()

    /** In the order of the user. */
    fun observe(): Flow<List<StackProject>> = dao.observeAll().map { rows -> rows.map(ProjectWithItems::toModel) }

    /** Adds a project at the end of the list. */
    suspend fun add(project: StackProject): Outcome<Unit> = storageOutcome {
        writes.withLock {
            val last = observe().first().maxOfOrNull { it.sortIndex } ?: -1
            dao.save(project.copy(sortIndex = last + 1).toEntities())
        }
    }

    /** Adds an item to a project or takes it out. Quick changes are made one after the other, so none is lost. */
    suspend fun setLinked(projectId: String, item: StackProjectItem, isLinked: Boolean): Outcome<Unit> = storageOutcome {
        writes.withLock {
            val project = dao.observe(projectId).first()?.toModel() ?: throw AppError.NotFound()
            if ((item in project.items) == isLinked) return@withLock
            val changed = if (isLinked) {
                project.copy(items = project.items + item)
            } else {
                project.copy(items = project.items - item, favoriteItems = project.favoriteItems - item)
            }
            dao.save(changed.toEntities())
        }
    }
}
