package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.CodeBranch
import io.github.r1b2ns.stackcore.CodeCommit
import io.github.r1b2ns.stackcore.CodeCommitDetail
import io.github.r1b2ns.stackcore.CodeCommitPage
import io.github.r1b2ns.stackcore.CodeContributor
import io.github.r1b2ns.stackcore.CodeDiff
import io.github.r1b2ns.stackcore.CodeDiscoveredRepository
import io.github.r1b2ns.stackcore.CodeDiscoveredRepositoryPage
import io.github.r1b2ns.stackcore.CodeFileBody
import io.github.r1b2ns.stackcore.CodeFileChange
import io.github.r1b2ns.stackcore.CodeFileContent
import io.github.r1b2ns.stackcore.CodeForkDestination
import io.github.r1b2ns.stackcore.CodeForkDestinationKind
import io.github.r1b2ns.stackcore.CodeForkReadiness
import io.github.r1b2ns.stackcore.CodeForkRequest
import io.github.r1b2ns.stackcore.CodeHostCapability
import io.github.r1b2ns.stackcore.CodeHostContents
import io.github.r1b2ns.stackcore.CodeHostDeployments
import io.github.r1b2ns.stackcore.CodeHostException
import io.github.r1b2ns.stackcore.CodeHostFeed
import io.github.r1b2ns.stackcore.CodeHostHistory
import io.github.r1b2ns.stackcore.CodeHostIssues
import io.github.r1b2ns.stackcore.CodeHostKind
import io.github.r1b2ns.stackcore.CodeHostPipelines
import io.github.r1b2ns.stackcore.CodeHostProvider
import io.github.r1b2ns.stackcore.CodeHostPullRequests
import io.github.r1b2ns.stackcore.CodeHostReleases
import io.github.r1b2ns.stackcore.CodeHostRepositories
import io.github.r1b2ns.stackcore.CodeHostRepository
import io.github.r1b2ns.stackcore.CodeHostRepositorySettings
import io.github.r1b2ns.stackcore.CodeHostUser
import io.github.r1b2ns.stackcore.CodeHostWebhooks
import io.github.r1b2ns.stackcore.CodeHostWriteAccess
import io.github.r1b2ns.stackcore.CodePushDetail
import io.github.r1b2ns.stackcore.CodePushReference
import io.github.r1b2ns.stackcore.CodeReadme
import io.github.r1b2ns.stackcore.CodeRef
import io.github.r1b2ns.stackcore.CodeRefKind
import io.github.r1b2ns.stackcore.CodeRepositoryExtras
import io.github.r1b2ns.stackcore.CodeRepositorySearchSort
import io.github.r1b2ns.stackcore.CodeTag
import io.github.r1b2ns.stackcore.CodeTagDraft
import io.github.r1b2ns.stackcore.CodeTreeEntry
import io.github.r1b2ns.stackcore.CodeTreeEntryKind
import io.github.r1b2ns.stackcore.NoHandle

/** GitHub, GitLab or Azure DevOps, in memory. Without [canWrite] the token only reads, as many do. */
internal class FakeCodeHostProvider(private val store: FakeStore<CodeHostState>, private val access: FakeTokenAccess) : CodeHostProvider(NoHandle) {
    private val host = store.use { host }

    override fun host(): CodeHostKind = host

    override suspend fun currentUser(): CodeHostUser = store.reading(access) { user }

    override fun repositories(): CodeHostRepositories = FakeCodeRepositories(store, access)

    override fun history(): CodeHostHistory = FakeCodeHistory(store, access)

    override fun contents(): CodeHostContents = FakeCodeContents(store, access)

    override fun pipelines(): CodeHostPipelines = FakeCodePipelines(store, access)

    override fun deployments(): CodeHostDeployments = FakeCodeDeployments(store, access)

    override fun pullRequests(): CodeHostPullRequests = FakeCodePullRequests(store, access)

    override fun issues(): CodeHostIssues = FakeCodeIssues(store, access)

    override fun releases(): CodeHostReleases = FakeCodeReleases(store, access)

    override fun feed(): CodeHostFeed = FakeCodeFeed(store, access)

    override fun settings(): CodeHostRepositorySettings =
        if (host == CodeHostKind.GIT_HUB) FakeCodeSettings(store, access) else FakeOwnSettings(store, access)

    override fun webhooks(): CodeHostWebhooks = FakeCodeWebhooks(store, access)

    override fun close() = Unit
}

/** What the token typed in the demo may do, to see the screens of a bad token and of one that only reads. */
internal enum class FakeTokenAccess {
    WRITE,
    READ_ONLY,
    INVALID,
    ;

    companion object {
        fun of(token: String?): FakeTokenAccess = when (token) {
            "fake-invalid" -> INVALID
            "fake-read-only" -> READ_ONLY
            else -> WRITE
        }
    }
}

internal fun <T> FakeStore<CodeHostState>.reading(access: FakeTokenAccess, block: CodeHostState.() -> T): T {
    if (access == FakeTokenAccess.INVALID) throw CodeHostException.InvalidToken()
    return use(block)
}

internal fun <T> FakeStore<CodeHostState>.writing(access: FakeTokenAccess, block: CodeHostState.() -> T): T {
    if (access == FakeTokenAccess.READ_ONLY) throw CodeHostException.MissingScope()
    return reading(access, block)
}

internal val FakeStore<*>.nowMs: Long get() = now.toEpochMilliseconds()

internal fun CodeHostState.require(capability: CodeHostCapability, vararg hosts: CodeHostKind) {
    if (host !in hosts) throw CodeHostException.Unsupported(capability)
}

internal val gitHubAndGitLab = arrayOf(CodeHostKind.GIT_HUB, CodeHostKind.GIT_LAB)

internal const val CODE_PAGE = 30u

internal class FakeCodeRepositories(private val store: FakeStore<CodeHostState>, private val access: FakeTokenAccess) :
    CodeHostRepositories(NoHandle) {
    override suspend fun list(): List<CodeHostRepository> = store.reading(access) { repositories.filterNot { it.isArchived }.map { it.record } }

    override suspend fun find(fullPath: String): CodeHostRepository = store.reading(access) {
        repositories.firstOrNull { it.record.fullPath == fullPath }?.record
            ?: community.firstOrNull { it.repository.fullPath == fullPath }?.repository
            ?: throw CodeHostException.NotFound()
    }

    override suspend fun writeAccess(repository: CodeHostRepository): CodeHostWriteAccess =
        store.reading(access) {
            val isMine = repositories.any { it.record.externalId == repository.externalId }
            if (access == FakeTokenAccess.WRITE && isMine) CodeHostWriteAccess.CAN_WRITE else CodeHostWriteAccess.READ_ONLY
        }

    override suspend fun extras(repository: CodeHostRepository): CodeRepositoryExtras = store.reading(access) {
        require(CodeHostCapability.REPOSITORY_EXTRAS, *gitHubAndGitLab)
        community.firstOrNull { it.repository.externalId == repository.externalId }?.extras ?: repository(repository).extras
    }

    private val CodeHostState.everything: List<CodeDiscoveredRepository>
        get() = repositories.map { CodeDiscoveredRepository(it.record, it.extras) } + community

    override suspend fun starred(): List<CodeDiscoveredRepository> = store.reading(access) {
        require(CodeHostCapability.STARRING, *gitHubAndGitLab)
        everything.filter { it.extras.isStarred == true }
    }

    override suspend fun setStarred(repository: CodeHostRepository, isStarred: Boolean) = store.writing(access) {
        require(CodeHostCapability.STARRING, *gitHubAndGitLab)
        change(repository) {
            val stars = (it.stars ?: 0u).toInt() + if (isStarred == (it.isStarred == true)) {
                0
            } else if (isStarred) {
                1
            } else {
                -1
            }
            it.copy(isStarred = isStarred, stars = stars.coerceAtLeast(0).toUInt())
        }
    }

    override suspend fun watched(known: List<CodeHostRepository>): List<CodeDiscoveredRepository> = store.reading(access) {
        require(CodeHostCapability.WATCHING, *gitHubAndGitLab)
        everything.filter { it.extras.isWatching == true }
    }

    override suspend fun setWatching(repository: CodeHostRepository, isWatching: Boolean) = store.writing(access) {
        require(CodeHostCapability.WATCHING, *gitHubAndGitLab)
        change(repository) { it.copy(isWatching = isWatching) }
    }

    private fun CodeHostState.change(repository: CodeHostRepository, change: (CodeRepositoryExtras) -> CodeRepositoryExtras) {
        val index = community.indexOfFirst { it.repository.externalId == repository.externalId }
        if (index >= 0) {
            community[index] = community[index].copy(extras = change(community[index].extras))
        } else {
            repository(repository).run { extras = change(extras) }
        }
    }

    override suspend fun search(query: String, sort: CodeRepositorySearchSort, cursor: String?): CodeDiscoveredRepositoryPage = store.reading(access) {
        require(CodeHostCapability.REPOSITORY_SEARCH, *gitHubAndGitLab)
        val found = everything.filter { it.repository.fullPath.contains(query.trim(), ignoreCase = true) }
        val sorted = when (sort) {
            CodeRepositorySearchSort.BEST_MATCH -> found
            CodeRepositorySearchSort.MOST_STARS -> found.sortedByDescending { it.extras.stars }
            CodeRepositorySearchSort.RECENTLY_UPDATED -> found.sortedByDescending { it.repository.lastActivityAtMs }
        }
        val (items, next) = sorted.page(CODE_PAGE, cursor)
        CodeDiscoveredRepositoryPage(items, next)
    }

    override suspend fun contributors(repository: CodeHostRepository): List<CodeContributor> = store.reading(access) {
        require(CodeHostCapability.CONTRIBUTORS, *gitHubAndGitLab)
        repository(repository).contributors.toList()
    }

    override suspend fun forkDestinations(repository: CodeHostRepository): List<CodeForkDestination> = store.reading(access) {
        val owner = repository.fullPath.substringBefore('/')
        if (host == CodeHostKind.AZURE_DEV_OPS) {
            val project = repository.fullPath.split('/')[1]
            return@reading listOf(project, "Web", "Research").distinct().map {
                CodeForkDestination(it, it, CodeForkDestinationKind.PROJECT, isDisabled = false, isSource = it == project)
            }
        }
        val shared = if (host == CodeHostKind.GIT_HUB) CodeForkDestinationKind.ORGANIZATION else CodeForkDestinationKind.GROUP
        listOf(
            CodeForkDestination(user.login, user.displayName ?: user.login, CodeForkDestinationKind.PERSONAL, owner == user.login, owner == user.login),
            CodeForkDestination("trail-guild", "Trail Guild", shared, isDisabled = false, isSource = false),
        )
    }

    override suspend fun fork(repository: CodeHostRepository, request: CodeForkRequest): CodeHostRepository = store.writing(access) {
        val name = request.name?.ifBlank { null } ?: repository.name
        val path = if (host == CodeHostKind.AZURE_DEV_OPS) {
            val (organization, project) = repository.fullPath.split('/')
            "$organization/${request.namespace ?: project}/$name"
        } else {
            "${request.namespace ?: user.login}/$name"
        }
        if (repositories.any { it.record.fullPath == path }) throw CodeHostException.AlreadyExists()
        val record = repository.copy(externalId = "fork-${nextNumber()}", fullPath = path, name = name, lastActivityAtMs = store.nowMs)
        val source = repository(repository)
        repositories += CodeRepositoryState(record).apply {
            branches += source.branches
            commits += source.commits
            files += source.files
            tags += source.tags
            contributors += source.contributors
            extras = source.extras
            extras = extras.copy(forkedFrom = repository.fullPath, parent = repository, isStarred = false)
        }
        record
    }

    /** The first answer is that the host is still copying, as it is for a repository of any size. */
    override suspend fun forkReadiness(fork: CodeHostRepository): CodeForkReadiness = store.reading(access) {
        if (repository(fork).wasAsked) return@reading CodeForkReadiness.Ready(repository(fork).record)
        repository(fork).wasAsked = true
        CodeForkReadiness.Creating
    }

    override suspend fun waitForFork(fork: CodeHostRepository): CodeHostRepository = store.reading(access) { repository(fork).record }

    override fun close() = Unit
}

internal class FakeCodeHistory(private val store: FakeStore<CodeHostState>, private val access: FakeTokenAccess) : CodeHostHistory(NoHandle) {
    override suspend fun branches(repository: CodeHostRepository): List<CodeBranch> = store.reading(access) {
        repository(repository).branches.sortedWith(compareByDescending<CodeBranch> { it.isDefault }.thenByDescending { it.lastCommitAtMs })
    }

    override suspend fun tags(repository: CodeHostRepository, withDetails: Boolean): List<CodeTag> = store.reading(access) {
        repository(repository).tags.map { if (withDetails) it else it.copy(commitTitle = null, commitAuthor = null, hasRelease = null) }
    }

    override suspend fun commits(repository: CodeHostRepository, reference: CodeRef, cursor: String?): CodeCommitPage = store.reading(access) {
        val (items, next) = repository(repository).commitsOf(reference).page(CODE_PAGE, cursor)
        CodeCommitPage(items, next)
    }

    override suspend fun commitsBetween(repository: CodeHostRepository, sinceTag: String?, untilTag: String?): List<CodeCommit> = store.reading(access) {
        val state = repository(repository)
        val commits = state.commitsOf(untilTag?.let { CodeRef(it, CodeRefKind.TAG) })
        val end = sinceTag?.let { tag -> state.tags.firstOrNull { it.name == tag }?.commitSha }
        if (end == null) commits.take(CODE_PAGE.toInt()) else commits.takeWhile { it.sha != end }
    }

    override suspend fun commit(repository: CodeHostRepository, sha: String): CodeCommitDetail = store.reading(access) {
        val state = repository(repository)
        val branch = state.commits.values.firstOrNull { list -> list.any { it.sha == sha } } ?: throw CodeHostException.NotFound()
        val index = branch.indexOfFirst { it.sha == sha }
        val commit = branch[index]
        val changes = CodeHostTexts.changes(CodeHostTexts.of(state.record.fullPath))
        CodeCommitDetail(
            commit = commit,
            message = "${commit.title}\n\nMeasured on the oldest phone we support.",
            authorLogin = commit.author.takeIf { host == CodeHostKind.GIT_HUB },
            authorEmail = null,
            parentShas = listOfNotNull(branch.getOrNull(index + 1)?.sha),
            files = if (index % 2 == 0) changes else changes.take(2),
            filesTruncated = false,
        )
    }

    override suspend fun commitFileDiff(repository: CodeHostRepository, commit: CodeCommitDetail, file: CodeFileChange): CodeDiff =
        store.reading(access) { fakeDiff(file) }

    override suspend fun pushDetail(repository: CodeHostRepository, reference: CodePushReference): CodePushDetail = store.reading(access) {
        val all = repository(repository).commitsOf(CodeRef(reference.branch, CodeRefKind.BRANCH))
        val head = all.indexOfFirst { it.sha == reference.headSha }.coerceAtLeast(0)
        val commits = all.drop(head).take((reference.commitCount ?: 1u).toInt())
        CodePushDetail(reference, commits, commits.size.toUInt(), 6u, 9u, 5u, repository.webUrl)
    }

    override suspend fun createTag(repository: CodeHostRepository, draft: CodeTagDraft): CodeTag = store.writing(access) {
        ownRepository(repository).addTag(draft.name, draft.commitSha, draft.message)
    }

    override fun close() = Unit
}

/** Names under `protected/` are what a ruleset of the demo forbids. */
internal fun CodeRepositoryState.addTag(name: String, sha: String, message: String?): CodeTag {
    val refusal = when {
        name.isBlank() -> CodeHostException.InvalidArgument("The name of the tag is empty")
        tags.any { it.name == name } -> CodeHostException.AlreadyExists()
        name.startsWith("protected/") -> CodeHostException.BlockedByRule(null)
        else -> null
    }
    if (refusal != null) throw refusal
    val commit = commits.values.flatten().firstOrNull { it.sha == sha } ?: throw CodeHostException.NotFound()
    val tag = CodeTag(name, sha, commit.dateMs, commit.title, commit.author, message?.ifBlank { null }, false, "${record.webUrl}/tree/$name")
    tags.add(0, tag)
    return tag
}

internal class FakeCodeContents(private val store: FakeStore<CodeHostState>, private val access: FakeTokenAccess) : CodeHostContents(NoHandle) {
    override suspend fun directory(repository: CodeHostRepository, path: String, reference: CodeRef): List<CodeTreeEntry> = store.reading(access) {
        val state = repository(repository)
        state.commitsOf(reference)
        val start = path.trim('/').let { if (it.isEmpty()) "" else "$it/" }
        val inside = state.files.filterKeys { it.startsWith(start) }
        if (inside.isEmpty() && start.isNotEmpty()) throw CodeHostException.NotFound()
        inside.entries
            .groupBy { (file, _) -> file.removePrefix(start).substringBefore('/') }
            .map { (name, files) ->
                val isFile = files.size == 1 && files.single().key == start + name
                CodeTreeEntry(
                    name = name,
                    path = start + name,
                    kind = if (isFile) CodeTreeEntryKind.FILE else CodeTreeEntryKind.DIRECTORY,
                    sizeBytes = if (isFile) {
                        files
                            .single()
                            .value.size
                            .toLong()
                    } else {
                        null
                    },
                    webUrl = "${repository.webUrl}/blob/${reference.name}/$start$name",
                )
            }.sortedWith(compareBy({ it.kind != CodeTreeEntryKind.DIRECTORY }, { it.name.lowercase() }))
    }

    override suspend fun file(repository: CodeHostRepository, path: String, reference: CodeRef): CodeFileContent {
        val bytes = fileBytes(repository, path, reference)
        val body = if (path.endsWith(".png")) CodeFileBody.Binary else CodeFileBody.Text(bytes.decodeToString())
        return CodeFileContent(path.trim('/'), body, "${repository.webUrl}/blob/${reference.name}/$path")
    }

    override suspend fun fileBytes(repository: CodeHostRepository, path: String, reference: CodeRef): ByteArray = store.reading(access) {
        repository(repository).files[path.trim('/')] ?: throw CodeHostException.NotFound()
    }

    override suspend fun readme(repository: CodeHostRepository, reference: CodeRef?): CodeReadme? = store.reading(access) {
        repository(repository)
            .files["README.md"]
            ?.let { CodeReadme("README.md", it.decodeToString(), "${repository.webUrl}#readme") }
    }

    override fun close() = Unit
}
