package one.zerosixteen.stackconnect.feature.push.code

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.CIPushScope
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.push.hooks.CodePush
import one.zerosixteen.stackconnect.core.push.hooks.PushFailure
import one.zerosixteen.stackconnect.core.push.hooks.repository
import one.zerosixteen.stackconnect.core.push.notify.PushChannel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.your_token_cant_manage_service_hooks_add
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryRepository
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.feature.push.common.AdminRequest
import one.zerosixteen.stackconnect.feature.push.common.ChangeReport
import one.zerosixteen.stackconnect.feature.push.common.ProviderViewModel
import one.zerosixteen.stackconnect.feature.push.common.PushServices
import one.zerosixteen.stackconnect.feature.push.common.PushTarget

class CodeParts(
    val accounts: AccountRepository,
    val repositories: CodeRepositoryRepository,
    val projects: ProjectRepository,
    val caches: CacheStore,
    val push: CodePush,
)

class CodePushViewModel(target: PushTarget, private val parts: CodeParts, services: PushServices) :
    ProviderViewModel(services, target, target.host.pushScreen, PushChannel.LIVE_RUNS) {
    private val scopes = MutableStateFlow<Map<String, CIPushScope>>(emptyMap())
    private val watched = parts.caches.observeAll(CacheTypes.codeHostAccount).map { accounts ->
        accounts.associate { it.accountId to it.watchedRepositoryIds }
    }

    private val alerts: Flow<CodeAlerts> = combine(
        combine(parts.accounts.accounts, parts.repositories.observeAll(), ::Pair),
        parts.push.subscriptions,
        target.projectId?.let(parts.projects::observe) ?: flowOf(null),
        watched,
        scopes,
    ) { (accounts, repositories), subscriptions, project, watched, scopes ->
        CodeSources(accounts, repositories, subscriptions, project, watched, scopes).toAlerts(target)
    }

    /** `null` until read. */
    val state: StateFlow<CodeAlerts?> = alerts.stateIn(viewModelScope, whileShown, null)

    private val tokenRow = MutableStateFlow<CodeAlertRow?>(null)
    private val isWaitingForToken = MutableStateFlow(false)

    /** The repository that waits for a token that may do more. */
    val tokenQuestion: StateFlow<CodeAlertRow?> = tokenRow

    /** The wizard is over this screen. */
    val isUpdatingToken: StateFlow<Boolean> = isWaitingForToken

    /** Everything on screen is stored here. */
    override suspend fun read() = Unit

    fun onRepository(row: CodeAlertRow, isOn: Boolean) = if (isOn) enable(row, row.scope) else disable(row)

    /** What the wizard did not solve is said in the row, not by the same sheet again. */
    private var isBackFromWizard = false

    fun onScope(row: CodeAlertRow, scope: CIPushScope) {
        scopes.update { it + (row.key to scope) }
        if (row.isOn && scope != row.scope) enable(row, scope)
    }

    private fun enable(row: CodeAlertRow, scope: CIPushScope) =
        changes.run(row.key, report(AnalyticsAction.ENABLE_CIPUSH, scope), { request(row, it) }) {
            try {
                val _ = parts.push.enable(row.accountId, row.repository, scope)
            } catch (failure: PushFailure) {
                throw azureToken(row, failure) ?: failure
            }
        }

    /** The sheet explains what the token needs, and leads to a new one. */
    private fun azureToken(row: CodeAlertRow, failure: PushFailure): PushFailure? {
        if (target.host != CodeHostKind.AZURE_DEV_OPS || failure.kind != PushFailure.Kind.HOST_PERMISSION) return null
        if (!isBackFromWizard) tokenRow.value = row
        isBackFromWizard = false
        val text = UiText.of(Res.string.your_token_cant_manage_service_hooks_add)
        return PushFailure(failure.kind, text, failure.category, isRetryable = true, failure)
    }

    private fun disable(row: CodeAlertRow) {
        val subscription = row.subscription ?: return
        scopes.update { it + (row.key to row.scope) }
        changes.run(row.key, report(AnalyticsAction.DISABLE_CIPUSH, row.scope), { request(row, it) }) {
            // It is off either way: what stays on the host is said in the row.
            parts.push.disable(subscription)?.let { throw it }
        }
    }

    private fun report(action: AnalyticsAction, scope: CIPushScope) = ChangeReport(
        action,
        mapOf(AnalyticsParameterKey.KIND to target.host.raw.analytics, AnalyticsParameterKey.SCOPE to scope.raw.analytics),
    )

    private fun request(row: CodeAlertRow, failure: PushFailure): AdminRequest? = when (failure.kind) {
        PushFailure.Kind.HOST_PERMISSION, PushFailure.Kind.HOST_PROJECT_PERMISSION -> services.requests.ofRepository(row.repository.id)
        else -> null
    }

    fun onDismissToken() {
        tokenRow.value = null
        isWaitingForToken.value = false
    }

    /** The wizard opens over this screen. */
    fun onUpdateToken() {
        isWaitingForToken.value = true
    }

    /** Back from the wizard: the repository is turned on if the new token may. */
    fun onReturn() {
        val row = tokenRow.value ?: return
        if (!isWaitingForToken.value) return
        onDismissToken()
        isBackFromWizard = true
        enable(row, row.scope)
    }
}

internal val CodeHostKind.pushScreen: AnalyticsScreen
    get() = when (this) {
        CodeHostKind.GITLAB -> AnalyticsScreen.PUSH_SETTINGS_GIT_LAB
        CodeHostKind.AZURE_DEV_OPS -> AnalyticsScreen.PUSH_SETTINGS_AZURE_DEV_OPS
        else -> AnalyticsScreen.PUSH_SETTINGS_GIT_HUB
    }
