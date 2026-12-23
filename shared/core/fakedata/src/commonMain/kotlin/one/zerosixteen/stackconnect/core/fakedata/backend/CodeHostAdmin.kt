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
import io.github.r1b2ns.stackcore.CodeRepositorySettings
import io.github.r1b2ns.stackcore.CodeSettingChange
import io.github.r1b2ns.stackcore.CodeSettingFlag
import io.github.r1b2ns.stackcore.CodeSettingsAccess
import io.github.r1b2ns.stackcore.CodeWebhook
import io.github.r1b2ns.stackcore.CodeWebhookConfig
import io.github.r1b2ns.stackcore.GitHubBranchProtection
import io.github.r1b2ns.stackcore.GitHubSettings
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

/** The core has only the settings of GitHub so far, so the demo has no others to show. */
internal class FakeCodeSettings(private val store: FakeStore<CodeHostState>, private val access: FakeTokenAccess) :
    CodeHostRepositorySettings(NoHandle) {
    private val CodeRepositoryState.known: CodeRepositorySettings get() = settings ?: throw CodeHostException.Server(NOT_IMPLEMENTED)

    override suspend fun read(repository: CodeHostRepository): CodeRepositorySettings = store.reading(access) {
        val settings = repository(repository).known
        if (access == FakeTokenAccess.READ_ONLY) settings.copy(access = CodeSettingsAccess.READ_ONLY_TOKEN) else settings
    }

    override suspend fun apply(repository: CodeHostRepository, change: CodeSettingChange) = store.writing(access) {
        val state = repository(repository)
        state.settings = state.applying(state.known, change)
        val record = state.record
        val settings = state.known
        state.record = record.copy(
            name = settings.name,
            fullPath = record.fullPath.substringBeforeLast('/') + "/" + settings.name,
            summary = settings.description,
            defaultBranch = settings.defaultBranch,
            visibility = settings.visibility ?: record.visibility,
        )
    }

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
    }

    private fun CodeRepositorySettings.withGitHub(change: (GitHubSettings) -> GitHubSettings) = copy(
        hostSettings = when (val own = hostSettings) {
            is CodeHostSettings.GitHub -> CodeHostSettings.GitHub(change(own.settings))
        },
    )

    private fun CodeRepositoryState.requirePlan() {
        val needsPlan = when (val own = known.hostSettings) {
            is CodeHostSettings.GitHub -> own.settings.protectionNeedsPaidPlan
        }
        if (needsPlan) throw CodeHostException.PlanRequired()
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
        when (rules) {
            is CodeBranchRules.GitHub -> state.setRules(rules.protection.branch, rules, rules.protection)
        }
        rules
    }

    override suspend fun removeBranchRules(repository: CodeHostRepository, branch: String) = store.writing(access) {
        repository(repository).run {
            requirePlan()
            setRules(branch, null, null)
        }
    }

    private fun CodeRepositoryState.setRules(branch: String, value: CodeBranchRules?, protection: GitHubBranchProtection?) {
        if (value == null) rules -= branch else rules[branch] = value
        branches.replaceAll { if (it.name == branch) it.copy(isProtected = value != null) else it }
        if (branch == defaultBranch) settings = known.withGitHub { it.copy(defaultBranchProtection = protection) }
    }

    override fun close() = Unit

    private companion object {
        const val NOT_IMPLEMENTED: UShort = 501u
    }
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

    override fun close() = Unit
}
