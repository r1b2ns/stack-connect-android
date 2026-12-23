package one.zerosixteen.stackconnect.feature.accounts.list

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code
import one.zerosixteen.stackconnect.core.sync.deletion.DeletionRunner
import one.zerosixteen.stackconnect.feature.accounts.data.AccountStatus
import one.zerosixteen.stackconnect.feature.accounts.data.AccountStatuses
import one.zerosixteen.stackconnect.feature.accounts.data.CurrentPolicies

/** The groups of the list, in their order. [id] is stored with the collapsed groups, and in backups. */
internal enum class AccountGroup(val id: String, val providers: List<ProviderType>) {
    APP_STORE_CONNECT(ProviderType.APPLE.raw, listOf(ProviderType.APPLE)),
    GOOGLE_PLAY(ProviderType.GOOGLE_PLAY.raw, listOf(ProviderType.GOOGLE_PLAY)),
    FIREBASE(ProviderType.FIREBASE.raw, listOf(ProviderType.FIREBASE)),
    CODE("code", listOf(ProviderType.GITHUB, ProviderType.GITLAB, ProviderType.AZURE_DEV_OPS)),
    ;

    val title: UiText
        get() = if (this == CODE) UiText.of(Res.string.code) else UiText.Plain(providers.first().style.name)

    companion object {
        fun of(provider: ProviderType): AccountGroup? = entries.firstOrNull { provider in it.providers }
    }
}

@Immutable
internal data class AccountGroupRows(val group: AccountGroup, val rows: List<AccountStatus>, val isExpanded: Boolean)

@Immutable
internal data class AccountsState(
    val isLoading: Boolean = true,
    val groups: List<AccountGroupRows> = emptyList(),
    /** The invitation to connect the first account. Without it the empty list only says that there is none. */
    val showsFirstAccountCard: Boolean = false,
    /** A shared account that ended: it opens nothing until its file is imported again. */
    val expired: AccountModel? = null,
) {
    val rows: List<AccountStatus> get() = groups.flatMap { it.rows }
}

/** Where a tap on an account leads. */
internal sealed interface AccountsEffect {
    data class Open(val account: AccountModel) : AccountsEffect

    data class Reconnect(val accountId: String) : AccountsEffect
}

internal class AccountsViewModel(
    reimportAccountId: String?,
    statuses: AccountStatuses,
    private val policies: CurrentPolicies,
    flags: FeatureFlags,
    private val preferences: PreferenceStore,
    private val deletion: DeletionRunner,
) : ViewModel() {
    private val expired = MutableStateFlow<AccountModel?>(null)
    private val opened = Channel<AccountsEffect>(Channel.BUFFERED)

    val effects: Flow<AccountsEffect> = opened.receiveAsFlow()

    val state: StateFlow<AccountsState> =
        combine(
            statuses.all,
            preferences.observe(PreferenceKeys.collapsedAccountGroupIds),
            flags.changes,
            expired,
        ) { all, closed, _, over ->
            AccountsState(
                isLoading = false,
                groups = groups(all, closed),
                showsFirstAccountCard = all.isEmpty() && policies.now().offersAppleIdSignIn(),
                expired = over,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_DELAY), AccountsState())

    init {
        // The link of a warning about a shared account. It opens the wizard over the list, once.
        if (reimportAccountId != null) opened.trySend(AccountsEffect.Reconnect(reimportAccountId))
    }

    private fun groups(all: List<AccountStatus>, collapsed: Set<String>) = AccountGroup.entries.mapNotNull { group ->
        val rows = all
            .filter { it.account.providerType in group.providers }
            .sortedWith(compareBy({ group.providers.indexOf(it.account.providerType) }, { it.account.name.lowercase() }))
        if (rows.isEmpty()) null else AccountGroupRows(group, rows, isExpanded = group.id !in collapsed)
    }

    fun open(account: AccountModel) {
        // Not from what the list last knew: the account can end while it shows.
        if (state.value.rows.any { it.account.id == account.id && it.issue == AccountIssue.SHARE_EXPIRED }) {
            expired.value = account
        } else {
            opened.trySend(AccountsEffect.Open(account))
        }
    }

    fun reimport() {
        val account = expired.value ?: return
        expired.value = null
        opened.trySend(AccountsEffect.Reconnect(account.id))
    }

    fun onExpiredClosed() {
        expired.value = null
    }

    fun toggle(group: AccountGroup) {
        viewModelScope.launch {
            preferences.update(PreferenceKeys.collapsedAccountGroupIds) { if (group.id in it) it - group.id else it + group.id }
        }
    }

    /** The user has confirmed. A cover over the app shows how it goes. */
    fun delete(account: AccountModel) = deletion.delete(account, AnalyticsScreen.ACCOUNTS_LIST)

    private companion object {
        /** Long enough for a rotation. */
        const val STOP_DELAY = 5_000L
    }
}
