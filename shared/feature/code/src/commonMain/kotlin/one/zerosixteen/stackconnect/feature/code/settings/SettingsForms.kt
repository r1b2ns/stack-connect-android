package one.zerosixteen.stackconnect.feature.code.settings

import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.model.AzureBranchPolicies
import one.zerosixteen.stackconnect.core.model.AzureBuildPolicy
import one.zerosixteen.stackconnect.core.model.CodeBranchRules
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepositorySettings
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.CodeSettingChange
import one.zerosixteen.stackconnect.core.model.CodeSettingFlag
import one.zerosixteen.stackconnect.core.model.GitHubBranchProtection
import one.zerosixteen.stackconnect.core.model.GitHubMergeMessage
import one.zerosixteen.stackconnect.core.model.GitHubMergeSettings
import one.zerosixteen.stackconnect.core.model.GitHubMergeTitle
import one.zerosixteen.stackconnect.core.model.GitHubSquashMessage
import one.zerosixteen.stackconnect.core.model.GitHubSquashTitle
import one.zerosixteen.stackconnect.core.model.GitLabFeature
import one.zerosixteen.stackconnect.core.model.GitLabProtectedBranch
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.feature.code.common.asFileSize
import one.zerosixteen.stackconnect.feature.code.diff.change
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

// The rules of the editors, apart from what they look like.

/** A setting that is one text. */
enum class SettingText {
    NAME,
    DESCRIPTION,

    /** The website of GitHub. */
    HOMEPAGE,
    ;

    fun of(settings: CodeRepositorySettings): String = when (this) {
        NAME -> settings.name
        DESCRIPTION -> settings.description
        HOMEPAGE -> settings.homepage
    }.orEmpty()

    fun change(value: String): CodeSettingChange = when (this) {
        NAME -> CodeSettingChange.Name(value)
        DESCRIPTION -> CodeSettingChange.Description(value)
        HOMEPAGE -> CodeSettingChange.Homepage(value)
    }

    /** What is saved for [text]; `null` when it cannot be. */
    fun accepted(text: String): String? {
        val trimmed = text.trim()
        return when (this) {
            NAME -> trimmed.takeIf { it.isNotEmpty() && it.none(Char::isWhitespace) }
            DESCRIPTION -> trimmed
            HOMEPAGE -> if (trimmed.isEmpty()) "" else webAddress(trimmed)
        }
    }

    private fun webAddress(text: String): String? {
        val address = if ("://" in text) text else "https://$text"
        val isWeb = webAddress.matches(address)
        return address.takeIf { isWeb }
    }

    private companion object {
        val webAddress = Regex("""https?://[^\s/?#]+\.[^\s/?#.]+(?:[/?#]\S*)?""", RegexOption.IGNORE_CASE)
    }
}

/** "example.com/docs" of "https://example.com/docs/". */
internal fun String.withoutScheme(): String = substringAfter("://").removeSuffix("/")

internal object Topics {
    const val GITHUB_LIMIT = 20
    private const val GITHUB_LENGTH = 50
    private val gitHubTopic = Regex("[a-z0-9][a-z0-9-]*")

    /** [text] as the host writes a topic; `null` when it cannot be one. */
    fun normalized(text: String, host: CodeHostKind): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || ',' in trimmed) return null
        if (host != CodeHostKind.GITHUB) return trimmed
        return trimmed
            .lowercase()
            .split(Regex("\\s+"))
            .joinToString("-")
            .takeIf { it.length <= GITHUB_LENGTH && gitHubTopic.matches(it) }
    }

    /** The topics after the user typed [wanted]; `null` when one of them is refused. Two that differ only in case are one. */
    fun accepted(wanted: List<String>, host: CodeHostKind): List<String>? {
        val topics = wanted.map { normalized(it, host) ?: return null }.distinctBy(String::lowercase)
        return topics.takeUnless { host == CodeHostKind.GITHUB && it.size > GITHUB_LIMIT }
    }
}

enum class GitHubMethod { MERGE, SQUASH, REBASE }

internal val GitHubMergeSettings.methods: Set<GitHubMethod>
    get() = GitHubMethod.entries.filterTo(mutableSetOf()) {
        when (it) {
            GitHubMethod.MERGE -> allowMergeCommit
            GitHubMethod.SQUASH -> allowSquashMerge
            GitHubMethod.REBASE -> allowRebaseMerge
        }
    }

/** `null` when it would leave no way to merge. */
internal fun GitHubMergeSettings.with(method: GitHubMethod, isOn: Boolean): GitHubMergeSettings? = when (method) {
    GitHubMethod.MERGE -> copy(allowMergeCommit = isOn)
    GitHubMethod.SQUASH -> copy(allowSquashMerge = isOn)
    GitHubMethod.REBASE -> copy(allowRebaseMerge = isOn)
}.takeIf { it.methods.isNotEmpty() }

/** Only the pairs of title and message GitHub accepts, so that the form shows what is saved. */
internal fun GitHubMergeSettings.normalized(): GitHubMergeSettings = copy(
    squashMessage = if (squashTitle ==
        GitHubSquashTitle.COMMIT_OR_PULL_REQUEST_TITLE
    ) {
        GitHubSquashMessage.COMMIT_MESSAGES
    } else {
        squashMessage
    },
    mergeMessage = when {
        mergeTitle == GitHubMergeTitle.MERGE_MESSAGE -> GitHubMergeMessage.PULL_REQUEST_TITLE
        mergeMessage == GitHubMergeMessage.PULL_REQUEST_TITLE -> GitHubMergeMessage.PULL_REQUEST_BODY
        else -> mergeMessage
    },
)

/** What a branch without rules starts with. */
internal fun newRules(host: CodeHostKind, branch: String): CodeBranchRules = when (host) {
    CodeHostKind.GITLAB -> CodeBranchRules.GitLab(GitLabProtectedBranch(branch))

    CodeHostKind.AZURE_DEV_OPS -> CodeBranchRules.AzureDevOps(AzureBranchPolicies(branch))

    else -> CodeBranchRules.GitHub(
        GitHubBranchProtection(branch, requirePullRequest = true, requiredApprovals = 1),
    )
}

/** On GitHub "Internal" exists only inside an enterprise: it is offered to a repository that already is. */
internal fun visibilitiesOf(host: CodeHostKind, current: CodeRepositoryVisibility?): List<CodeRepositoryVisibility> =
    CodeRepositoryVisibility.entries.filter {
        it != CodeRepositoryVisibility.INTERNAL || host != CodeHostKind.GITHUB || current == CodeRepositoryVisibility.INTERNAL
    }

/** "12h", "1h 30m". */
internal fun validity(minutes: Int): String {
    val hours = minutes / MINUTES
    val rest = minutes % MINUTES
    return listOfNotNull("${hours}h".takeIf { hours > 0 }, "${rest}m".takeIf { rest > 0 }).joinToString(" ")
}

/** Hosts set the limit in whole megabytes of 1024 × 1024. */
internal fun fileLimit(bytes: Long): String = if (bytes % MEGABYTE == 0L) "${bytes / MEGABYTE} MB" else bytes.asFileSize()

private const val MINUTES = 60
private const val MEGABYTE = 1024L * 1024

/** The row a change belongs to, and its name in the analytics. */
internal val CodeSettingChange.key: String
    get() = when (this) {
        is CodeSettingChange.Name -> "name"
        is CodeSettingChange.Description -> "description"
        is CodeSettingChange.Homepage -> "homepage"
        is CodeSettingChange.Topics -> "topics"
        is CodeSettingChange.DefaultBranch -> "default_branch"
        is CodeSettingChange.Visibility -> "visibility"
        is CodeSettingChange.Archived -> "archived"
        is CodeSettingChange.Flag -> flag.key
        is CodeSettingChange.GitHubMerge -> "merge_methods"
        is CodeSettingChange.GitLabAccess -> feature.key
        is CodeSettingChange.GitLabMerge -> "merge_method"
        is CodeSettingChange.GitLabSquash -> "squash_option"
    }

internal val CodeSettingFlag.key: String get() = name.lowercase()
internal val GitLabFeature.key: String get() = "access_" + name.lowercase()

/** The policies of a branch of Azure DevOps are saved one by one too. */
internal enum class PolicyKey { REVIEWERS, REVIEWER_COUNT, CREATOR_VOTE, RESET_ON_PUSH, WORK_ITEMS, COMMENTS, MERGE_TYPES }

internal val PolicyKey.key: String get() = "policy_" + name.lowercase()
internal val AzureBuildPolicy.key: String get() = "policy_build_$id"
