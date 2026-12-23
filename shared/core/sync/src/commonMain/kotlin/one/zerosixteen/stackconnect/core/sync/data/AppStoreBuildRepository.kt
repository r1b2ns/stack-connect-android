package one.zerosixteen.stackconnect.core.sync.data

import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.core.providers.AccountConnections

/** The uploaded builds of an app, to choose one. Never stored: a new upload has to show at once. */
class AppStoreBuildRepository(private val connections: AccountConnections) {
    /** The newest of every platform. */
    suspend fun newest(accountId: String, appId: String): Outcome<List<BuildModel>> = outcomeOf {
        connections
            .appStore(accountId)
            .getOrThrow()
            .builds(appId)
            .getOrThrow()
            .sortedByDescending { it.uploadedDate }
    }

    /** Those of one platform that App Store Connect finished processing, newest first. */
    suspend fun ready(accountId: String, appId: String, platform: String?, pageToken: String?): Outcome<Page<BuildModel>> = outcomeOf {
        connections
            .appStore(accountId)
            .getOrThrow()
            .buildsPage(appId, platform, listOf(READY), pageToken = pageToken)
            .getOrThrow()
    }

    private companion object {
        const val READY = "VALID"
    }
}
