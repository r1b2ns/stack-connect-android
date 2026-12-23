package one.zerosixteen.stackconnect.core.push.hooks

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.database.CiPushSubscriptionEntity
import one.zerosixteen.stackconnect.core.database.PushDao
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.database.unlessAccountIsGone
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CIPushScope
import one.zerosixteen.stackconnect.core.model.CIPushSubscription
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeWebhookAlert
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import one.zerosixteen.stackconnect.core.push.relay.PushRelay
import one.zerosixteen.stackconnect.core.push.relay.RelayError
import one.zerosixteen.stackconnect.core.push.relay.RelayHookSummary
import one.zerosixteen.stackconnect.core.sync.deletion.RemovedHooks
import one.zerosixteen.stackconnect.core.sync.deletion.WebhookLeftover
import one.zerosixteen.stackconnect.core.sync.deletion.webhookSettingsUrl

/** The repositories whose alerts and runs reach this device. Calls throw a [PushFailure]. */
class CodePush(
    private val registrar: CodeWebhookRegistrar,
    private val dao: PushDao,
    private val preferences: AlertPreferences,
    private val rules: CodeHostRules,
    private val relay: PushRelay,
) {
    private val log = StackLog.tag("CodePush")
    private val changes = Mutex()

    val subscriptions: Flow<List<CIPushSubscription>> = dao.observeSubscriptions().map { rows ->
        rows.map(
            CiPushSubscriptionEntity::toModel,
        )
    }

    /** Also changes the scope of a repository that is on. */
    suspend fun enable(accountId: String, repository: CodeRepository, scope: CIPushScope): CIPushSubscription = changes.withLock {
        val events = events(preferences.read(), repository.host)
        val known = stored(accountId, repository.id)
        val made = registrar.register(accountId, repository, scope, events)
        made.copy(enabledAt = known?.enabledAt ?: made.enabledAt).also { save(it) }
    }

    /** The answer is what stays on the host. */
    suspend fun disable(subscription: CIPushSubscription): PushFailure? = changes.withLock {
        var leftover = registrar.unregister(subscription)
        dao.deleteSubscription(subscription.accountId, subscription.repositoryId)
        val project = subscription.azureProjectId
        if (project != null && subscriptions.first().none { it.azureProjectId == project }) {
            // The repository is off either way: what is left of the project goes the next time.
            val _ = attempt({ log.w { "The webhooks of the project stay: $it" } }) {
                val ofProject = registrar.releaseProject(subscription)
                leftover = leftover ?: ofProject
            }
        }
        leftover
    }

    /**
     * Everything of an account that goes away. First on the push service, so that nothing arrives any more even when the
     * host does not answer. A repository another account also has on is left alone.
     */
    suspend fun removeAll(account: AccountModel, repositories: List<CodeRepository>): RemovedHooks = changes.withLock {
        val (owned, others) = subscriptions.first().partition { it.accountId == account.id }
        val orphans = orphans(account, owned, others, repositories)
        if (owned.isEmpty() && orphans.isEmpty()) return@withLock RemovedHooks()
        val shared = others.map { it.hookId }.toSet()
        val known = repositories.associateBy { comparableRepositoryId(it.id) }
        val webhooks = owned.filter { it.hookId !in shared }.map { Webhook(it.hookId, it.hookUrl, it.repository()) } +
            orphans.mapNotNull { hook -> known[comparableRepositoryId(hook.repositoryId)]?.let { Webhook(hook.hookId, hook.url, it) } }
        val stopped = (webhooks.map { it.hookId } + orphans.map { it.hookId }).distinct().filter { id ->
            attempt({ log.w { "Hook of a deleted account not removed: $it" } }) { ignoringGone { relay.deleteHook(id) } }
        }
        val leftovers = webhooks.mapNotNull { webhook ->
            val isGone = attempt({ log.w { "Webhook of a deleted account left on the host: $it" } }) {
                registrar.removeHostWebhook(account.id, webhook.repository, webhook.url)
            }
            val page = known[comparableRepositoryId(webhook.repository.id)] ?: webhook.repository
            WebhookLeftover(page.fullPath, page.webhookSettingsUrl(), webhook.hookId in stopped, webhook.hookId).takeIf { !isGone }
        }
        val projects = releaseProjects(owned, others, known)
        owned.forEach { dao.deleteSubscription(it.accountId, it.repositoryId) }
        RemovedHooks(webhooks.size, leftovers) + projects
    }

    private class Webhook(val hookId: String, val url: String, val repository: CodeRepository)

    /** The projects of Azure DevOps that no other account follows. */
    private suspend fun releaseProjects(
        owned: List<CIPushSubscription>,
        others: List<CIPushSubscription>,
        known: Map<String, CodeRepository>,
    ): RemovedHooks {
        val kept = others.mapNotNull { it.azureProjectId }.toSet()
        val released = owned.filter { it.azureProjectId != null && it.azureProjectId !in kept }.distinctBy { it.azureProjectId }
        val leftovers = released.mapNotNull { subscription ->
            var isDisconnected = false
            val isDone = attempt({ log.w { "The webhooks of a project stay: $it" } }) {
                isDisconnected = registrar.releaseProject(subscription) != null
            }
            val page = known[comparableRepositoryId(subscription.repositoryId)] ?: subscription.repository()
            val name = subscription.repositoryName.split('/').let {
                if (it.size >
                    2
                ) {
                    it.take(2).joinToString("/")
                } else {
                    it.joinToString("/")
                }
            }
            WebhookLeftover(name, page.webhookSettingsUrl(), isDisconnected, "azure-project:${subscription.azureProjectId}")
                .takeIf { !isDone || isDisconnected }
        }
        return RemovedHooks(released.size, leftovers)
    }

    /** Hooks of the account that this device does not know, as after an app that lost its data. */
    private suspend fun orphans(
        account: AccountModel,
        owned: List<CIPushSubscription>,
        others: List<CIPushSubscription>,
        repositories: List<CodeRepository>,
    ): List<RelayHookSummary> {
        val host = account.providerType.codeHost
        if (host == null || !relay.isConfigured) return emptyList()
        val hooks = try {
            if (relay.identity() == null) emptyList() else relay.hooks()
        } catch (error: RelayError) {
            log.w { "Hooks not listed: ${error.category}" }
            emptyList()
        }
        val known = (owned + others).map { it.hookId }.toSet()
        val otherRepositories = others.map { comparableRepositoryId(it.repositoryId) }.toSet()
        val ownRepositories = repositories.map { comparableRepositoryId(it.id) }.toSet() - otherRepositories
        return hooks.filter { hook ->
            when {
                hook.hookId in known -> false
                hook.accountId != null -> hook.accountId == account.id
                else -> hook.host == host.raw && comparableRepositoryId(hook.repositoryId) in ownRepositories
            }
        }
    }

    /** Brings the webhooks in line with what the user wants to hear of. Only those of a host whose list is another one. */
    suspend fun applyPreferences(previous: Map<PushAlertCategory, Boolean>, current: Map<PushAlertCategory, Boolean>) {
        val hosts = CodeHostKind.entries.filter { it != CodeHostKind.UNKNOWN && events(previous, it) != events(current, it) }
        alignEvents(hosts.toSet())
    }

    /** A host that does not answer keeps the events it has, until the next time. */
    suspend fun alignEvents(hosts: Set<CodeHostKind> = CodeHostKind.entries.toSet()) = changes.withLock {
        val current = preferences.read()
        for (subscription in subscriptions.first().filter { it.host in hosts }) {
            val _ = attempt({ log.w { "Events of a webhook not changed: $it" } }) {
                registrar.updateEvents(subscription, events(current, subscription.host))
            }
        }
    }

    /** Makes every webhook again after the push service forgot this device. `false` when some could not be. */
    suspend fun rebuild(): Boolean = changes.withLock {
        val current = preferences.read()
        val all = subscriptions.first()
        val rebuilt = all.count { subscription ->
            settled({ log.w { "Webhook not made again: $it" } }) {
                val events = events(current, subscription.host)
                val made = registrar.register(subscription.accountId, subscription.repository(), subscription.scope, events)
                if (made.hookUrl != subscription.hookUrl) {
                    val _ = attempt { registrar.removeHostWebhook(subscription.accountId, subscription.repository(), subscription.hookUrl) }
                }
                save(made.copy(enabledAt = subscription.enabledAt))
            }
        }
        removeStale()
        log.i { "Webhooks made again: $rebuilt of ${all.size}" }
        rebuilt == all.size
    }

    private suspend fun removeStale() {
        val azure = subscriptions.first().filter { it.azureProjectId != null }
        val projects = azure.distinctBy { it.azureProjectId }
        val inUse = azure.map { it.hookUrl } + projects.mapNotNull { registrar.projectHookUrl(it.azureProjectId.orEmpty()) }
        projects.forEach { attempt { registrar.removeStale(it, inUse) } }
    }

    private suspend fun stored(accountId: String, repositoryId: String): CIPushSubscription? =
        subscriptions.first().find { it.accountId == accountId && it.repositoryId == repositoryId }

    private suspend fun save(subscription: CIPushSubscription) {
        val _ = unlessAccountIsGone { dao.saveSubscription(subscription.toEntity()) }
    }

    private suspend fun events(categories: Map<PushAlertCategory, Boolean>, host: CodeHostKind): List<String> =
        rules.webhookEvents(host, categories.filterValues { it }.keys.mapNotNull { it.webhookAlert })
}

private val PushAlertCategory.webhookAlert: CodeWebhookAlert?
    get() = when (this) {
        PushAlertCategory.REVIEW_REQUESTED -> CodeWebhookAlert.REVIEW_REQUESTED

        PushAlertCategory.PULL_REQUEST_REVIEW -> CodeWebhookAlert.PULL_REQUEST_REVIEW

        PushAlertCategory.PULL_REQUEST_MERGED -> CodeWebhookAlert.PULL_REQUEST_MERGED

        PushAlertCategory.PULL_REQUEST_COMMENT -> CodeWebhookAlert.PULL_REQUEST_COMMENT

        PushAlertCategory.PULL_REQUEST_CHECK_FAILED -> CodeWebhookAlert.PULL_REQUEST_CHECK_FAILED

        PushAlertCategory.CI_FAILED_ON_DEFAULT_BRANCH -> CodeWebhookAlert.DEFAULT_BRANCH_CI_FAILED

        PushAlertCategory.DEPLOYMENT -> CodeWebhookAlert.DEPLOYMENT

        PushAlertCategory.DEPLOYMENT_APPROVAL -> CodeWebhookAlert.DEPLOYMENT_APPROVAL

        PushAlertCategory.RELEASE -> CodeWebhookAlert.RELEASE

        PushAlertCategory.SECURITY_ALERT -> CodeWebhookAlert.SECURITY_ALERT

        PushAlertCategory.STAR -> CodeWebhookAlert.STAR

        PushAlertCategory.APP_VERSION_STATUS, PushAlertCategory.BUILD_PROCESSING, PushAlertCategory.TESTFLIGHT_REVIEW,
        PushAlertCategory.TESTFLIGHT_FEEDBACK, PushAlertCategory.REVENUE, PushAlertCategory.REVENUE_RENEWALS,
        PushAlertCategory.BACKGROUND_SYNC,
        -> null
    }
