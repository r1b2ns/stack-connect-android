package one.zerosixteen.stackconnect.feature.projects.common

import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.sync.data.ProjectPhotoStore
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository

/** The changes that also touch the photo of a project. A file goes only after the project no longer needs it. */
internal class ProjectChanges(private val projects: ProjectRepository, private val photos: ProjectPhotoStore) {
    suspend fun delete(project: StackProject): Outcome<Unit> =
        projects.delete(project.id).onSuccess { project.photoName?.let { photos.delete(it) } }

    /** @param photo a new one: the icon of what [change] gives is replaced by it */
    suspend fun update(id: String, photo: ByteArray?, change: (StackProject) -> StackProject): Outcome<StackProject> = outcomeOf {
        val saved = photo?.let { photos.save(it).getOrThrow() }
        var previous: String? = null
        val outcome = projects.update(id) { project ->
            previous = project.photoName
            change(project).withPhoto(saved)
        }
        val current = outcome.getOrNull()?.photoName
        // Whichever file no project points at.
        listOfNotNull(previous.takeIf { outcome is Outcome.Success }, saved).filter { it != current }.forEach { photos.delete(it) }
        outcome.getOrThrow()
    }

    suspend fun add(project: StackProject, photo: ByteArray?): Outcome<Unit> = outcomeOf {
        val saved = photo?.let { photos.save(it).getOrThrow() }
        val outcome = projects.add(project.withPhoto(saved))
        if (outcome is Outcome.Failure && saved != null) photos.delete(saved)
        outcome.getOrThrow()
    }

    private fun StackProject.withPhoto(name: String?) = if (name == null) this else copy(icon = StackProjectIcon.Photo(name))

    private val StackProject.photoName: String? get() = (icon as? StackProjectIcon.Photo)?.fileName
}
