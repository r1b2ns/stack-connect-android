package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.CodeActivityEvent
import io.github.r1b2ns.stackcore.CodeBranchRules
import io.github.r1b2ns.stackcore.CodeFeedEvent
import io.github.r1b2ns.stackcore.CodeHostCapability
import io.github.r1b2ns.stackcore.CodeHostException
import io.github.r1b2ns.stackcore.CodeHostFeed
import io.github.r1b2ns.stackcore.CodeHostKind
import io.github.r1b2ns.stackcore.CodeHostRepository
import io.github.r1b2ns.stackcore.CodeHostRepositorySettings
import io.github.r1b2ns.stackcore.CodeHostSettings
import io.github.r1b2ns.stackcore.CodeHostUser
import io.github.r1b2ns.stackcore.CodeHostWebhooks
import io.github.r1b2ns.stackcore.CodeInboxFilter
import io.github.r1b2ns.stackcore.CodeInboxItem
import io.github.r1b2ns.stackcore.CodeProjectWebhookCleanup
import io.github.r1b2ns.stackcore.CodeRepositorySettings
import io.github.r1b2ns.stackcore.CodeSettingChange
import io.github.r1b2ns.stackcore.CodeSettingFlag
import io.github.r1b2ns.stackcore.CodeSettingsAccess
import io.github.r1b2ns.stackcore.CodeWebhook
import io.github.r1b2ns.stackcore.CodeWebhookConfig
import io.github.r1b2ns.stackcore.CodeWebhookTarget
import io.github.r1b2ns.stackcore.GitHubSettings
import io.github.r1b2ns.stackcore.GitLabSettings
import io.github.r1b2ns.stackcore.NoHandle

internal class FakeCodeFeed(private val store: FakeStore<CodeHostState>, private val access: FakeTokenAccess) : CodeHostFeed(NoHandle) {
    override suspend fun activity(viewer: CodeHostUser, repositories: List<CodeHostRepository>): List<CodeFeedEvent> = store.reading(access) {
        require(CodeHostCapability.ACTIVITY_FEED, *gitHubAndGitLab)
        feed.toList()
    }

    override suspend fun repositoryActivity(repository: CodeHostRepository, sinceMs: Long): List<CodeActivityEvent> =
        store.reading(access) { repository(repository).events.filter { it.dateMs >= sinceMs }.sortedByDescending { it.dateMs } }

    override suspend fun inbox(filter: CodeInboxFilter, viewer: CodeHostUser?, repositories: List<CodeHostRepository>): List<CodeInboxItem> =
        store.reading(access) {
            inbox.filter {
                when (filter) {
                    CodeInboxFilter.UNREAD -> it.isUnread
                    CodeInboxFilter.PARTICIPATING -> it.isParticipating
                    CodeInboxFilter.ALL -> true
                }
            }
        }

    override suspend fun markRead(item: CodeInboxItem) = store.writing(access) {
        require(CodeHostCapability.INBOX_READ_STATE, *gitHubAndGitLab)
        inbox.replaceAll { if (it.id == item.id) it.copy(isUnread = false) else it }
    }

    override suspend fun markAllRead() = store.writing(access) {
        require(CodeHostCapability.INBOX_READ_STATE, *gitHubAndGitLab)
        inbox.replaceAll { it.copy(isUnread = false) }
    }

    override suspend fun mute(item: CodeInboxItem) = store.writing(access) {
        require(CodeHostCapability.INBOX_MUTING, CodeHostKind.GIT_HUB)
        inbox.removeAll { it.id == item.id }
        Unit
    }

    override fun close() = Unit
}

internal class FakeCodeSettings(private val store: FakeStore<CodeHostState>, private val access: FakeTokenAccess) :
    CodeHostRepositorySettings(NoHandle) {
    private val CodeRepositoryState.known: CodeRepositorySettings get() = settings ?: throw CodeHostException.MissingScope()

    override suspend fun read(repository: CodeHostRepository): CodeRepositorySettings = store.reading(access) {
        val settings = repository(repository).run { withRules(known) }
        if (access == FakeTokenAccess.READ_ONLY) settings.copy(access = CodeSettingsAccess.READ_ONLY_TOKEN) else settings
    }

    override suspend fun apply(repository: CodeHostRepository, change: CodeSettingChange) = store.writing(access) {
        val state = repository(repository)
        state.settings = state.applying(state.known, change)
        val record = state.record
        val settings = state.known
        state.record = record.copy(
            name = settings.name,
            // On GitLab only the name that shows changes: the address stays.
            fullPath = if (host == CodeHostKind.GIT_LAB) record.fullPath else record.fullPath.substringBeforeLast('/') + "/" + settings.name,
            summary = settings.description ?: record.summary,
            defaultBranch = settings.defaultBranch,
            visibility = settings.visibility ?: record.visibility,
        )
    }

    @Suppress("CyclomaticComplexMethod")
    private fun CodeRepositoryState.applying(settings: CodeRepositorySettings, change: CodeSettingChange): CodeRepositorySettings = when (change) {
        is CodeSettingChange.Name -> {
            settings.copy(name = change.value)
        }

        is CodeSettingChange.Description -> {
            settings.copy(description = change.value)
        }

        is CodeSettingChange.Homepage -> {
            settings.copy(homepage = change.value)
        }

        is CodeSettingChange.Topics -> {
            settings.copy(topics = change.values)
        }

        is CodeSettingChange.DefaultBranch -> {
            if (branches.none { it.name == change.value }) throw CodeHostException.Rejected("The branch ${change.value} was not found.")
            branches.replaceAll { it.copy(isDefault = it.name == change.value) }
            settings.copy(defaultBranch = change.value)
        }

        is CodeSettingChange.Visibility -> {
            settings.copy(visibility = change.value)
        }

        is CodeSettingChange.Archived -> {
            settings.copy(isArchived = change.value)
        }

        is CodeSettingChange.Flag -> {
            // Discussions is the one GitHub accepts and ignores in some repositories.
            if (change.flag == CodeSettingFlag.DISCUSSIONS) throw CodeHostException.NotApplied()
            settings.copy(flags = settings.flags.map { if (it.flag == change.flag) it.copy(isOn = change.isOn) else it })
        }

        is CodeSettingChange.GitHubMerge -> {
            settings.withGitHub { it.copy(merge = change.settings) }
        }

        is CodeSettingChange.GitLabMergeMethod -> {
            settings.withGitLab { it.copy(mergeMethod = change.method) }
        }

        is CodeSettingChange.GitLabSquash -> {
            settings.withGitLab { it.copy(squashOption = change.option) }
        }

        is CodeSettingChange.GitLabAccess -> {
            settings.withGitLab { own ->
                own.copy(features = own.features.map { if (it.feature == change.feature) it.copy(level = change.level) else it })
            }
        }
    }

    private fun CodeRepositorySettings.withGitHub(change: (GitHubSettings) -> GitHubSettings) =
        (hostSettings as? CodeHostSettings.GitHub)?.let { copy(hostSettings = CodeHostSettings.GitHub(change(it.settings))) } ?: ofAnotherHost()

    private fun CodeRepositorySettings.withGitLab(change: (GitLabSettings) -> GitLabSettings) =
        (hostSettings as? CodeHostSettings.GitLab)?.let { copy(hostSettings = CodeHostSettings.GitLab(change(it.settings))) } ?: ofAnotherHost()

    private fun ofAnotherHost(): Nothing = throw CodeHostException.InvalidArgument("A setting of another host")

    private fun CodeRepositoryState.requirePlan() {
        if ((known.hostSettings as? CodeHostSettings.GitHub)?.settings?.protectionNeedsPaidPlan == true) throw CodeHostException.PlanRequired()
    }

    override suspend fun branchRules(repository: CodeHostRepository, branch: String): CodeBranchRules? = store.reading(access) {
        repository(repository).run {
            requirePlan()
            rules[branch]
        }
    }

    override suspend fun saveBranchRules(repository: CodeHostRepository, rules: CodeBranchRules): CodeBranchRules = store.writing(access) {
        val state = repository(repository)
        state.requirePlan()
        val branch = when (rules) {
            is CodeBranchRules.GitHub -> rules.protection.branch
            is CodeBranchRules.GitLab -> rules.branch.name
            is CodeBranchRules.AzureDevOps -> rules.policies.branch
        }
        state.setRules(branch, rules)
        rules
    }

    override suspend fun removeBranchRules(repository: CodeHostRepository, branch: String) = store.writing(access) {
        repository(repository).run {
            requirePlan()
            setRules(branch, null)
        }
    }

    private fun CodeRepositoryState.setRules(branch: String, value: CodeBranchRules?) {
        if (value == null) rules -= branch else rules[branch] = value
        branches.replaceAll { one -> one.copy(isProtected = rules.keys.any { one.name.isCoveredBy(it) }) }
        if (branch != defaultBranch || record.host != CodeHostKind.GIT_HUB) return
        settings = known.withGitHub { it.copy(defaultBranchProtection = (value as? CodeBranchRules.GitHub)?.protection) }
    }

    override fun close() = Unit
}

internal class FakeCodeWebhooks(private val store: FakeStore<CodeHostState>, private val access: FakeTokenAccess) : CodeHostWebhooks(NoHandle) {
    override suspend fun list(repository: CodeHostRepository): List<CodeWebhook> = store.reading(access) { repository(repository).webhooks.toList() }

    private fun <T> hooks(repository: CodeHostRepository, block: MutableList<CodeWebhook>.() -> T): T =
        store.writing(access) { repository(repository).webhooks.block() }

    private fun MutableList<CodeWebhook>.update(id: String, change: (CodeWebhook) -> CodeWebhook) {
        val index = indexOfFirst { it.id == id }
        if (index < 0) throw CodeHostException.NotFound()
        this[index] = change(this[index]).copy(isActive = true)
    }

    override suspend fun create(repository: CodeHostRepository, config: CodeWebhookConfig): CodeWebhook = hooks(repository) {
        if (any { it.url == config.url }) throw CodeHostException.Rejected("Hook already exists on this repository")
        CodeWebhook(fakeId("hook"), config.url, config.events, isActive = true).also { add(it) }
    }

    override suspend fun update(repository: CodeHostRepository, webhookId: String, config: CodeWebhookConfig) =
        hooks(repository) { update(webhookId) { it.copy(url = config.url, events = config.events) } }

    override suspend fun updateEvents(repository: CodeHostRepository, webhookId: String, events: List<String>) =
        hooks(repository) { update(webhookId) { it.copy(events = events) } }

    override suspend fun delete(repository: CodeHostRepository, webhookId: String) = hooks(repository) {
        removeAll { it.id == webhookId }
        Unit
    }

    override suspend fun ensure(repository: CodeHostRepository, config: CodeWebhookConfig) = hooks(repository) {
        val known = firstOrNull { it.url == config.url }
        if (known == null) {
            add(CodeWebhook(fakeId("hook"), config.url, config.events, isActive = true))
            Unit
        } else {
            update(known.id) { it.copy(events = config.events) }
        }
    }

    override suspend fun alignEvents(repository: CodeHostRepository, url: String, events: List<String>): Boolean = hooks(repository) {
        val known = firstOrNull { it.url == url }
        if (known == null || known.events.toSet() == events.toSet()) return@hooks false
        update(known.id) { it.copy(events = events) }
        true
    }

    override suspend fun removeByUrl(repository: CodeHostRepository, url: String) = hooks(repository) {
        removeAll { it.url == url }
        Unit
    }

    private fun <T> onProject(projectId: String, block: MutableList<CodeWebhook>.() -> T): T = store.writing(access) {
        require(CodeHostCapability.PROJECT_WEBHOOKS, CodeHostKind.AZURE_DEV_OPS)
        projectWebhooks.getOrPut(projectId) { mutableListOf() }.block()
    }

    override suspend fun target(repository: CodeHostRepository): CodeWebhookTarget = store.reading(access) {
        require(CodeHostCapability.PROJECT_WEBHOOKS, CodeHostKind.AZURE_DEV_OPS)
        val state = repository(repository)
        val project = state.record.fullPath.substringBeforeLast('/')
        CodeWebhookTarget(state.record.externalId, project, state.defaultBranch, listOf("identity-1"), listOf("dana@fakedata.example"))
    }

    override suspend fun canDeleteForProject(projectId: String): Boolean = store.reading(access) {
        require(CodeHostCapability.PROJECT_WEBHOOKS, CodeHostKind.AZURE_DEV_OPS)
        access == FakeTokenAccess.WRITE
    }

    override suspend fun ensureForProject(projectId: String, config: CodeWebhookConfig) = onProject(projectId) {
        removeAll { it.url == config.url }
        this += CodeWebhook(fakeId("hook"), config.url, config.events, isActive = true)
    }

    override suspend fun removeStaleForProject(projectId: String, cleanup: CodeProjectWebhookCleanup): UInt = onProject(projectId) {
        val before = size
        removeAll { it.url in cleanup.previousUrls && it.url !in cleanup.keeping }
        (before - size).toUInt()
    }

    override fun close() = Unit
}
