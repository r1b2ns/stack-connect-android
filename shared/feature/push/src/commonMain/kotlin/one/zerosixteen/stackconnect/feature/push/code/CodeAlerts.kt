package one.zerosixteen.stackconnect.feature.push.code

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.deliveries.DeliveryStageKind.CI
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CIPushScope
import one.zerosixteen.stackconnect.core.model.CIPushSubscription
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.push.hooks.repository
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryItem
import one.zerosixteen.stackconnect.feature.push.common.ItemKey
import one.zerosixteen.stackconnect.feature.push.common.PushTarget
import one.zerosixteen.stackconnect.feature.push.common.pushItems
import kotlin.time.Instant

@Immutable
data class CodeAlertRow(
    val accountId: String,
    val repository: CodeRepository,
    /** Left out when the screen is about one account. */
    val accountName: String?,
    val subscription: CIPushSubscription?,
    /** Which runs show live; remembered while the repository is off. */
    val scope: CIPushScope,
) {
    val key: String get() = rowKey(accountId, repository.id)
    val isOn: Boolean get() = subscription != null
}

/** Hosts write a path in more than one case. */
internal fun rowKey(accountId: String, repositoryId: String) = "$accountId|${repositoryId.lowercase()}"

@Immutable
data class CodeAccountSection(val accountId: String, val name: String, val rows: List<CodeAlertRow>, val isEmpty: Boolean)

@Immutable
data class CodeAlerts(
    /** The repository or the account the screen is about; `null` for all. */
    val title: String? = null,
    val isOneRepository: Boolean = false,
    val hasAccounts: Boolean = true,
    val receiving: List<CodeAlertRow> = emptyList(),
    val sections: List<CodeAccountSection> = emptyList(),
) {
    val rows: List<CodeAlertRow> get() = receiving + sections.flatMap { it.rows }
}

internal data class CodeSources(
    val accounts: List<AccountModel>,
    val repositories: List<CodeRepositoryItem>,
    val subscriptions: List<CIPushSubscription>,
    val project: StackProject?,
    /** The repositories Now shows, in its order, by account. */
    val watched: Map<String, List<String>> = emptyMap(),
    val scopes: Map<String, CIPushScope> = emptyMap(),
)

internal fun CodeSources.toAlerts(target: PushTarget): CodeAlerts {
    val own = accounts
        .filter { it.providerType == target.provider && (target.accountId == null || it.id == target.accountId) }
        .sortedBy { it.name.lowercase() }
    val items = if (target.projectId == null) null else project?.pushItems().orEmpty()
    val isLimited = target.isLimited
    val byAccount = own.associateWith { account ->
        rowsOf(account, target, hasName = target.accountId == null && own.size > 1).filter { row ->
            (target.itemId == null || row.repository.id.equals(target.itemId, ignoreCase = true)) &&
                (items == null || ItemKey.of(target.provider, account.id, row.repository.fullPath) in items)
        }
    }
    return CodeAlerts(
        title = if (target.itemId != null) {
            byAccount.values
                .flatten()
                .firstOrNull()
                ?.repository
                ?.name ?: target.itemId.substringAfterLast('/')
        } else {
            own.firstOrNull()?.name.takeIf { target.accountId != null }
        },
        isOneRepository = target.itemId != null,
        hasAccounts = own.isNotEmpty(),
        receiving = byAccount.values.flatten().filter { it.isOn },
        sections = byAccount.mapNotNull { (account, rows) ->
            // The header of the section names the account.
            val off = rows.filter { !it.isOn }.map { it.copy(accountName = null) }
            val isEmpty = rows.isEmpty() && !isLimited
            CodeAccountSection(account.id, account.name, off, isEmpty).takeIf { off.isNotEmpty() || isEmpty }
        },
    )
}

private fun CodeSources.rowsOf(account: AccountModel, target: PushTarget, hasName: Boolean): List<CodeAlertRow> {
    val on = subscriptions.filter { it.accountId == account.id }.associateBy { rowKey(account.id, it.repositoryId) }
    val listed = repositories.filter {
        it.accountId == account.id && (target.isLimited || !it.isArchived || rowKey(account.id, it.repository.id) in on)
    }
    val order = watched[account.id].orEmpty().withIndex().associate { (index, id) -> id.lowercase() to index }
    val rows = listed
        .map { it.repository }
        .sortedWith(
            compareBy<CodeRepository> { order[it.id.lowercase()] ?: Int.MAX_VALUE }
                .thenByDescending { it.lastActivityAt ?: Instant.DISTANT_PAST }
                .thenBy { it.fullPath.lowercase() },
        )
    val keys = rows.map { rowKey(account.id, it.id) }.toSet()
    // One that is on stays, also when the account no longer lists it. Those come first.
    val lost = on.filterKeys { it !in keys }.values.map { it.repository() }
    return (lost + rows).map { repository ->
        val key = rowKey(account.id, repository.id)
        val subscription = on[key]
        CodeAlertRow(
            account.id,
            repository,
            account.name.takeIf { hasName },
            subscription,
            subscription?.scope ?: scopes[key] ?: CIPushScope.MINE,
        )
    }
}

/** The kinds of alerts a host can send, in the groups of the screen. */
internal enum class CodeAlertGroup(val categories: List<PushAlertCategory>) {
    PULL_REQUESTS(
        listOf(
            PushAlertCategory.REVIEW_REQUESTED,
            PushAlertCategory.PULL_REQUEST_REVIEW,
            PushAlertCategory.PULL_REQUEST_MERGED,
            PushAlertCategory.PULL_REQUEST_COMMENT,
            PushAlertCategory.PULL_REQUEST_CHECK_FAILED,
        ),
    ),
    CI(listOf(PushAlertCategory.CI_FAILED_ON_DEFAULT_BRANCH)),
    DEPLOYMENTS(listOf(PushAlertCategory.DEPLOYMENT, PushAlertCategory.DEPLOYMENT_APPROVAL)),
    RELEASES_SECURITY(listOf(PushAlertCategory.RELEASE, PushAlertCategory.SECURITY_ALERT)),
    COMMUNITY(listOf(PushAlertCategory.STAR)),
    ;

    fun of(host: CodeHostKind): List<PushAlertCategory> = categories - unsupported(host)

    companion object {
        private fun unsupported(host: CodeHostKind): Set<PushAlertCategory> = when (host) {
            CodeHostKind.GITLAB -> {
                setOf(PushAlertCategory.SECURITY_ALERT, PushAlertCategory.STAR)
            }

            CodeHostKind.AZURE_DEV_OPS -> {
                setOf(PushAlertCategory.SECURITY_ALERT, PushAlertCategory.DEPLOYMENT, PushAlertCategory.STAR)
            }

            else -> {
                emptySet()
            }
        }

        fun all(host: CodeHostKind): List<PushAlertCategory> = entries.flatMap { it.of(host) }
    }
}
