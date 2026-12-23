package one.zerosixteen.stackconnect.feature.code.common

import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.navigation.RemoteRunLookup

/** Asks the host for a run that a link names and the device does not know. */
class RunLookup(private val hosts: CodeHosts) : RemoteRunLookup {
    override suspend fun exists(accountId: String, repositoryId: String, runId: String): Boolean =
        hosts.ask(RepositoryRef(accountId, repositoryId)) { pipelines.run(it, runId) }.getOrNull() != null
}
