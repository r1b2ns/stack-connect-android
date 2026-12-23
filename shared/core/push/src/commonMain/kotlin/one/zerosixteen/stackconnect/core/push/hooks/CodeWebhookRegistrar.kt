package one.zerosixteen.stackconnect.core.push.hooks

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.AzureProjectHookEntity
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.PushDao
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.deliveries.repositoryId
import one.zerosixteen.stackconnect.core.model.AzureProjectHookRecord
import one.zerosixteen.stackconnect.core.model.CIPushScope
import one.zerosixteen.stackconnect.core.model.CIPushSubscription
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodeProjectWebhookCleanup
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.CodeWebhookConfig
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import one.zerosixteen.stackconnect.core.push.RelayAccess
import one.zerosixteen.stackconnect.core.push.relay.PushRelay
import one.zerosixteen.stackconnect.core.push.relay.RelayHook
import one.zerosixteen.stackconnect.core.push.relay.RelayHookRequest
import kotlin.time.Clock

class CodeWebhookParts(
    val relay: PushRelay,
    val connections: CodeHostConnections,
    val rules: CodeHostRules,
    val dao: PushDao,
    val caches: CacheStore,
    val access: RelayAccess,
    val clock: Clock,
)

/** The webhook of one repository, on the host and on the push service. Every call throws a [PushFailure]. */
class CodeWebhookRegistrar(private val parts: CodeWebhookParts) {
    private val log = StackLog.tag("CodePush")
    private val relay = parts.relay
    private val rules = parts.rules

    suspend fun register(accountId: String, repository: CodeRepository, scope: CIPushScope, events: List<String>): CIPushSubscription =
        failing({ codeHostFailure(it, repository.host) }) {
            val connection = connection(accountId)
            val request = request(connection, accountId, repository, scope)
            val projectId = request.externalProjectId?.takeIf { repository.host == CodeHostKind.AZURE_DEV_OPS && it.isNotEmpty() }
            // Alerts work without it. Once they are off, Azure DevOps disables what it cannot deliver, but lists it on.
            val cannotDelete = projectId != null && connection.webhooks.canDeleteForProject(projectId).getOrNull() == false
            val _ = relay.ensureRegistered()
            val hook = relay.createHook(request)
            orUndo(
                { if (hook.isNew) attempt { relay.deleteHook(hook.hookId) } },
            ) { deliver(connection, repository, hook, projectId, events) }
            log.i { "Webhook ready on ${repository.host.raw} (${scope.raw})" }
            CIPushSubscription(
                accountId = accountId,
                host = repository.host,
                repositoryId = repository.id,
                repositoryName = repository.fullPath,
                scope = scope,
                hookId = hook.hookId,
                hookUrl = hook.url,
                enabledAt = parts.clock.now(),
                externalId = request.externalRepositoryId,
                externalProjectId = request.externalProjectId,
                missingDeletePermission = true.takeIf { cannotDelete },
            )
        }

    private suspend fun deliver(
        connection: CodeHostConnection,
        repository: CodeRepository,
        hook: RelayHook,
        projectId: String?,
        events: List<String>,
    ) {
        if (projectId == null) {
            connection.webhooks.ensure(repository, CodeWebhookConfig(hook.url, hook.secret, events)).getOrThrow()
            return
        }
        val projectHook = ensureProject(connection, projectId, events)
        val undo = suspend {
            if (projectHook.isNew) {
                val _ = connection.webhooks.removeByUrl(repository, projectHook.url)
                val _ = attempt { relay.deleteAzureProjectHook(projectHook.hookId) }
            }
        }
        orUndo(undo) {
            val own = rules.webhookRepositoryEvents(repository.host, events)
            connection.webhooks.ensure(repository, CodeWebhookConfig(hook.url, hook.secret, own)).getOrThrow()
        }
    }

    /** Pipelines of Azure DevOps can only be followed for a whole project. */
    private suspend fun ensureProject(connection: CodeHostConnection, projectId: String, events: List<String>): RelayHook {
        val hook = relay.createAzureProjectHook(projectId)
        orUndo({ if (hook.isNew) attempt { relay.deleteAzureProjectHook(hook.hookId) } }) {
            val shared = rules.webhookProjectEvents(CodeHostKind.AZURE_DEV_OPS, events)
            connection.webhooks.ensureForProject(projectId, CodeWebhookConfig(hook.url, hook.secret, shared)).getOrThrow()
        }
        val known = parts.dao.azureProjectHook(projectId.lowercase())?.let(AzureProjectHookEntity::toModel)
        val previous = known?.previousUrls.orEmpty() + listOfNotNull(known?.url)
        // Kept: the push service can forget the hook, and only its address finds the webhooks again.
        val record = AzureProjectHookRecord(projectId.lowercase(), hook.hookId, hook.url, (previous - hook.url).distinct())
        parts.dao.saveAzureProjectHook(record.toEntity())
        return hook
    }

    /**
     * Turns the webhook off. The answer is what stays on the host for want of a permission. When the host does not answer,
     * nothing changes and it fails: it can be tried again.
     */
    suspend fun unregister(subscription: CIPushSubscription): PushFailure? = failing({ codeHostFailure(it, subscription.host) }) {
        val leftover = removeFromHost(subscription.accountId, subscription.repository(), subscription.hookUrl)
        ignoringGone { relay.deleteHook(subscription.hookId) }
        log.i { "Webhook removed on ${subscription.host.raw}" }
        leftover
    }

    private suspend fun removeFromHost(accountId: String, repository: CodeRepository, url: String): PushFailure? {
        val error = try {
            connection(accountId).webhooks.removeByUrl(repository, url).getOrThrow()
            return null
        } catch (error: AppError) {
            error
        }
        val failure = codeHostFailure(error, repository.host)
        if (failure.isRetryable) throw error
        log.w { "Webhook left on the host: ${failure.category.value}" }
        val isAzure = repository.host == CodeHostKind.AZURE_DEV_OPS
        // Azure DevOps disables by itself what the person may not delete.
        val isRefusedDelete = failure.kind == PushFailure.Kind.HOST_PROJECT_PERMISSION
        return leftOnHost(repository.host).takeIf { isAzure && !isRefusedDelete }
    }

    /** The project has no repository left with alerts. */
    suspend fun releaseProject(subscription: CIPushSubscription): PushFailure? =
        failing({ codeHostFailure(it, CodeHostKind.AZURE_DEV_OPS) }) {
            val projectId = subscription.azureProjectId
            if (projectId == null || relay.identity() == null) return@failing null
            val hook = relay.azureProjectHooks().find { it.externalProjectId.equals(projectId, ignoreCase = true) } ?: return@failing null
            val leftover = removeFromHost(subscription.accountId, subscription.repository(), hook.url)
            ignoringGone { relay.deleteAzureProjectHook(hook.hookId) }
            parts.dao.deleteAzureProjectHook(projectId)
            leftover
        }

    suspend fun removeHostWebhook(accountId: String, repository: CodeRepository, url: String) =
        failing({ codeHostFailure(it, repository.host) }) {
            connection(accountId).webhooks.removeByUrl(repository, url).getOrThrow()
        }

    /** `false` when the webhook already had them. */
    suspend fun updateEvents(subscription: CIPushSubscription, events: List<String>): Boolean =
        failing({ codeHostFailure(it, subscription.host) }) {
            val repository = subscription.repository()
            val connection = connection(subscription.accountId)
            if (subscription.host != CodeHostKind.AZURE_DEV_OPS) {
                return@failing connection.webhooks.alignEvents(repository, subscription.hookUrl, events).getOrThrow()
            }
            val wanted = rules.webhookRepositoryEvents(subscription.host, events)
            val current = connection.webhooks
                .list(repository)
                .getOrThrow()
                .find { it.url == subscription.hookUrl }
                ?.events
                .orEmpty()
            when {
                rules.isWebhookUpToDate(current, wanted) -> {
                    false
                }

                current.containsAll(wanted) -> {
                    connection.webhooks.alignEvents(repository, subscription.hookUrl, wanted).getOrThrow()
                }

                else -> {
                    // Another event is another service hook, which needs the secret: the push service answers the same hook again.
                    val _ = register(subscription.accountId, repository, subscription.scope, events)
                    true
                }
            }
        }

    /** The webhooks of a project that deliver to hooks the push service forgot. */
    suspend fun removeStale(subscription: CIPushSubscription, inUse: List<String>) =
        failing({ codeHostFailure(it, CodeHostKind.AZURE_DEV_OPS) }) {
            val projectId = subscription.azureProjectId ?: return@failing
            val record = parts.dao.azureProjectHook(projectId)?.toModel()
            val cleanup = CodeProjectWebhookCleanup(parts.access.address, record?.previousUrls.orEmpty(), inUse)
            val _ = connection(subscription.accountId).webhooks.removeStaleForProject(projectId, cleanup).getOrThrow()
            record?.let { parts.dao.saveAzureProjectHook(it.copy(previousUrls = emptyList()).toEntity()) }
        }

    suspend fun projectHookUrl(projectId: String): String? = parts.dao.azureProjectHook(projectId)?.url

    private suspend fun connection(accountId: String): CodeHostConnection = parts.connections.codeHost(accountId).getOrThrow()

    private suspend fun request(
        connection: CodeHostConnection,
        accountId: String,
        repository: CodeRepository,
        scope: CIPushScope,
    ): RelayHookRequest {
        val base = RelayHookRequest(repository.host.raw, accountId, repository.id, repository.fullPath, scope, actorLogins = emptyList())
        if (repository.host == CodeHostKind.AZURE_DEV_OPS) {
            val target = connection.webhooks.target(repository).getOrThrow()
            return base.copy(
                actorLogins = target.actorLogins,
                actorIds = target.actorIds,
                externalRepositoryId = target.repositoryId,
                externalProjectId = target.projectId,
                defaultBranch = target.defaultBranch,
            )
        }
        val user = user(connection, accountId, repository.host)
        val isGitLab = repository.host == CodeHostKind.GITLAB
        return base.copy(
            actorLogins = listOf(user.login.lowercase()),
            actorIds = if (isGitLab) listOfNotNull(user.id) else null,
            externalRepositoryId = repository.externalId.takeIf { isGitLab && it.isNotEmpty() },
        )
    }

    private suspend fun user(connection: CodeHostConnection, accountId: String, host: CodeHostKind): CodeHostUser {
        val known = parts.caches.find(CacheTypes.codeHostAccount, CacheIds.codeHostAccount(accountId))?.user
        // GitLab names people by number in what it delivers.
        val isEnough = known != null && known.login.isNotEmpty() && (host != CodeHostKind.GITLAB || known.id?.toLongOrNull() != null)
        return known.takeIf { isEnough } ?: connection.currentUser().getOrThrow()
    }
}

/** Azure DevOps: the project whose pipelines it follows, in lowercase. */
internal val CIPushSubscription.azureProjectId: String?
    get() = externalProjectId?.takeIf { host == CodeHostKind.AZURE_DEV_OPS && it.isNotEmpty() }?.lowercase()

/** Enough of the repository to find its webhooks, also when the account no longer lists it. */
fun CIPushSubscription.repository() = CodeRepository(
    host = host,
    externalId = externalId.orEmpty(),
    fullPath = repositoryName,
    name = repositoryName.substringAfterLast('/'),
    visibility = CodeRepositoryVisibility.PRIVATE,
)

/** Azure DevOps writes the same id in more than one case. */
internal fun comparableRepositoryId(id: String): String = if (id.startsWith("${CodeHostKind.AZURE_DEV_OPS.raw}:")) id.lowercase() else id
