package one.zerosixteen.stackconnect.core.sync.deletion

import one.zerosixteen.stackconnect.core.networkaudit.AuditRecorder
import one.zerosixteen.stackconnect.core.sync.data.ProjectPhotoStore

/** The files of the core: the photos of the projects and the log of the network. */
internal class LocalFilesReset(private val photos: ProjectPhotoStore, private val audit: AuditRecorder) : ResetStep {
    override val phase = ResetStep.Phase.LOCAL

    override suspend fun run() {
        photos.deleteAll()
        audit.deleteAll()
    }
}
