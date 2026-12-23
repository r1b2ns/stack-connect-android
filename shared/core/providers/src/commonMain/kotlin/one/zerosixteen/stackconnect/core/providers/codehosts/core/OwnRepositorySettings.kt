package one.zerosixteen.stackconnect.core.providers.codehosts.core

import io.github.r1b2ns.stackcore.CodeHostException
import one.zerosixteen.stackconnect.core.model.CodeBranchRules
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositorySettings
import one.zerosixteen.stackconnect.core.model.CodeSettingChange

/**
 * Settings the types of the core cannot carry: core 1.8.0 knows those of GitHub only. A provider whose `settings()` also
 * is this one is asked here, in the models of the app. Only the demo does it, for GitLab and Azure DevOps.
 *
 * It goes away with the core that has the three hosts; failures are [CodeHostException], as in the core.
 */
interface OwnRepositorySettings {
    suspend fun readSettings(repository: CodeRepository): CodeRepositorySettings

    suspend fun applyChange(repository: CodeRepository, change: CodeSettingChange)

    suspend fun rulesOf(repository: CodeRepository, branch: String): CodeBranchRules?

    suspend fun saveRules(repository: CodeRepository, rules: CodeBranchRules): CodeBranchRules

    suspend fun removeRules(repository: CodeRepository, branch: String)
}

/** What the core of this version has no word for. */
internal fun notInCore(): Nothing = throw CodeHostException.Server(NOT_IMPLEMENTED)

private const val NOT_IMPLEMENTED: UShort = 501u
