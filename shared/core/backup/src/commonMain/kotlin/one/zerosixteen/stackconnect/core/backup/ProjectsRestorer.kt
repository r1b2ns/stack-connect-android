package one.zerosixteen.stackconnect.core.backup

import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.database.toEntities
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.model.StackProjectGroup
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.model.StackProjectItem

internal class ProjectsRestorer(private val stores: BackupStores) {
    private val projects = stores.database.projectDao()

    /** Projects and groups of the same id are replaced, the others stay. */
    suspend fun restore(section: BackupProjects, run: RestoreRun): Boolean {
        val localGroups = projects.groupIds().associateBy(::fileUuid).toMutableMap()
        val localProjects = projects.projectIds().associateBy(::fileUuid)
        var hasSucceeded = true
        for (group in section.groups) {
            val id = localGroups[fileUuid(group.id)] ?: group.id
            val model = StackProjectGroup(id, group.name, group.createdAt, group.sortIndex)
            if (run.write { projects.saveGroup(model.toEntity()) }) localGroups[fileUuid(group.id)] = id else hasSucceeded = false
        }
        for (project in section.projects) {
            val id = localProjects[fileUuid(project.id)] ?: project.id
            val groupId = project.groupId?.let { localGroups[fileUuid(it)] }
            val photo = section.icons[fileUuid(project.id)].takeIf { project.icon?.type == BackupProjectIcon.PHOTO }
            hasSucceeded = save(project.toModel(id, groupId, icon(project.icon, photo, run), run), run) && hasSucceeded
        }
        return hasSucceeded
    }

    private suspend fun save(project: StackProject, run: RestoreRun): Boolean {
        val previous = (
            projects
                .observe(project.id)
                .first()
                ?.toModel()
                ?.icon as? StackProjectIcon.Photo
        )?.fileName
        val isSaved = run.write { projects.save(project.toEntities()) }
        // The photo that nothing uses any more.
        val unused = if (isSaved) previous else (project.icon as? StackProjectIcon.Photo)?.fileName
        unused?.let { stores.photos.delete(it) }
        if (!isSaved) return false
        run.report = run.report.copy(
            importedProjectIds = run.report.importedProjectIds + project.id,
            unavailableProjectItems = run.report.unavailableProjectItems + project.items.count { it.isUnavailable(run) },
        )
        return true
    }

    private fun StackProjectItem.isUnavailable(run: RestoreRun) = this !is StackProjectItem.Unknown && accountId !in run.localAccountIds

    private suspend fun icon(icon: BackupProjectIcon?, photo: BackupPhoto?, run: RestoreRun): StackProjectIcon? = when (icon?.type) {
        BackupProjectIcon.PHOTO -> {
            photo?.bytes()?.let { stores.photos.save(it).getOrNull() }?.let(StackProjectIcon::Photo) ?: StackProjectIcon.Initials
        }

        // Without its account the app has no icon to lend.
        BackupProjectIcon.APP -> {
            (icon.toModel() as? StackProjectIcon.App)
                ?.let { StackProjectIcon.App(run.item(it.item)) }
                ?.takeIf { it.item.accountId in run.localAccountIds }
                ?: StackProjectIcon.Initials
        }

        else -> {
            icon?.toModel()
        }
    }
}

private fun BackupProject.toModel(id: String, groupId: String?, icon: StackProjectIcon?, run: RestoreRun): StackProject {
    val items = items.map(run::item).distinct()
    return StackProject(
        id = id,
        name = name,
        items = items,
        createdAt = createdAt,
        sortIndex = sortIndex,
        favoriteItems = favoriteItems.map(run::item).filter { it in items },
        color = StackProjectColor.entries.firstOrNull { it.raw == color },
        description = description,
        groupId = groupId,
        icon = icon,
    )
}
