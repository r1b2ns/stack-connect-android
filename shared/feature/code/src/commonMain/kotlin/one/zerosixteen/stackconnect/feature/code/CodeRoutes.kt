package one.zerosixteen.stackconnect.feature.code

import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.model.CodePushReference
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.feature.code.browsing.reference
import kotlin.time.Instant

// Screens only this area opens. The others are in core/navigation.

@Serializable
internal data class HiddenRepositoriesRoute(val accountId: String) : Route

@Serializable
internal data class NotImportedRepositoriesRoute(val accountId: String) : Route

/** What one git push brought, as the feed named it. */
@Serializable
internal data class PushRoute(
    val accountId: String,
    val repositoryId: String,
    val branch: String,
    val beforeSha: String? = null,
    val headSha: String? = null,
    val pushId: String? = null,
    val actor: String? = null,
    val dateMs: Long? = null,
    val commitCount: Int? = null,
) : Route {
    val reference: CodePushReference
        get() = CodePushReference(branch, beforeSha, headSha, pushId, actor, dateMs?.let(Instant::fromEpochMilliseconds), commitCount)
}

@Serializable
internal data class BranchesRoute(val accountId: String, val repositoryId: String) : Route

@Serializable
internal data class TagsRoute(val accountId: String, val repositoryId: String, val createsTag: Boolean = false) : Route

/** A folder at a branch or a tag. @param path empty for the root. */
@Serializable
internal data class FilesRoute(
    val accountId: String,
    val repositoryId: String,
    val refName: String,
    val refIsTag: Boolean = false,
    val path: String = "",
) : Route

@Serializable
internal data class FileRoute(
    val accountId: String,
    val repositoryId: String,
    val refName: String,
    val refIsTag: Boolean,
    val path: String,
) : Route

@Serializable
internal data class CommitRoute(val accountId: String, val repositoryId: String, val sha: String) : Route

/** The change of one file in a commit. */
@Serializable
internal data class FileDiffRoute(val accountId: String, val repositoryId: String, val sha: String, val path: String) : Route

/** What a pull request changes. */
@Serializable
internal data class PullFilesRoute(val accountId: String, val repositoryId: String, val number: Int) : Route

/** The change of one file in a pull request, with its comments. */
@Serializable
internal data class PullFileRoute(val accountId: String, val repositoryId: String, val number: Int, val path: String) : Route

@Serializable
internal data class ContributorsRoute(val accountId: String, val repositoryId: String) : Route

@Serializable
internal data class ReadmeRoute(val accountId: String, val repositoryId: String) : Route

@Serializable
internal data class RepositorySettingsRoute(val accountId: String, val repositoryId: String) : Route

internal val CodeRef.isTag: Boolean get() = kind == CodeRefKind.TAG

internal fun codeRef(name: String, isTag: Boolean) = CodeRef(name, if (isTag) CodeRefKind.TAG else CodeRefKind.BRANCH)
