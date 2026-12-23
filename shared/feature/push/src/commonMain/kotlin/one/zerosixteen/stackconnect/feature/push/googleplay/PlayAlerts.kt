package one.zerosixteen.stackconnect.feature.push.googleplay

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookApp
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.isSignIn
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.revenue_alerts_need_a_google_play
import one.zerosixteen.stackconnect.core.resources.revenue_alerts_work_only_with_accounts
import one.zerosixteen.stackconnect.core.sync.data.PlayApp
import one.zerosixteen.stackconnect.feature.push.common.PushTarget
import org.jetbrains.compose.resources.StringResource

/** An account of Google Play and what of it is on. Its alerts cover all its apps. */
@Immutable
data class PlayAccountAlerts(
    val accountId: String,
    val name: String,
    val hasReleaseAlerts: Boolean,
    val hook: PushHook?,
    val apps: List<PushHookApp>,
    /** Why its sales cannot be told. */
    val limit: StringResource?,
) {
    val releaseKey: String get() = "$accountId.releases"
    val revenueKey: String get() = "$accountId.revenue"
}

@Immutable
data class PlayAlerts(
    /** The app or the account the screen is about; `null` for all. */
    val title: String? = null,
    /** Opened for some apps: its switches cover all of the account. */
    val isLimited: Boolean = false,
    val hasAccounts: Boolean = true,
    /** Those that tell their sales first. */
    val accounts: List<PlayAccountAlerts> = emptyList(),
)

internal data class PlaySources(
    val accounts: List<AccountModel>,
    val apps: List<PlayApp>,
    val releaseAlertAccountIds: Set<String>,
    val hooks: List<PushHook>,
    val project: StackProject?,
)

private val AccountModel.limit: StringResource?
    get() = when {
        origin != AccountOrigin.CREATED -> Res.string.revenue_alerts_work_only_with_accounts
        isSignIn -> Res.string.revenue_alerts_need_a_google_play
        else -> null
    }

internal fun PlaySources.toAlerts(target: PushTarget): PlayAlerts {
    val ofProject = if (target.projectId == null) {
        null
    } else {
        project
            ?.items
            .orEmpty()
            .filterIsInstance<StackProjectItem.GooglePlayApp>()
            .map { it.accountId }
            .toSet()
    }
    val shown = accounts.filter {
        it.providerType == ProviderType.GOOGLE_PLAY &&
            (target.accountId == null || it.id == target.accountId) &&
            (ofProject == null || it.id in ofProject)
    }
    val rows = shown.map { account ->
        PlayAccountAlerts(
            account.id,
            account.name,
            hasReleaseAlerts = account.id in releaseAlertAccountIds,
            hook = hooks.find { it.accountId == account.id },
            apps = apps
                .filter { it.accountId == account.id && !it.item.isArchived && account.allowsApp(it.item.packageName) }
                .map { PushHookApp(it.item.packageName, it.item.title ?: it.item.packageName) },
            limit = account.limit,
        )
    }
    val app = target.itemId?.let { id -> apps.find { it.accountId == target.accountId && it.item.packageName == id } }
    return PlayAlerts(
        title = when {
            app != null -> app.item.title ?: app.item.packageName
            target.itemId != null || target.accountId != null -> shown.firstOrNull()?.name
            else -> null
        },
        isLimited = target.isLimited,
        hasAccounts = shown.isNotEmpty(),
        accounts = rows.sortedWith(compareBy({ it.hook == null }, { it.name.lowercase() })),
    )
}
