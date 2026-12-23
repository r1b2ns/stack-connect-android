package one.zerosixteen.stackconnect.feature.accounts.detail

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.backup.RestoredAccounts
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.canView
import one.zerosixteen.stackconnect.core.model.isAppleIdSession
import one.zerosixteen.stackconnect.core.model.isSignIn
import one.zerosixteen.stackconnect.core.providers.AccountFeature
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.providers.canBeExported
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.accounts_added_with_a_google_account
import one.zerosixteen.stackconnect.core.resources.accounts_cant_be_exported
import one.zerosixteen.stackconnect.core.resources.accounts_imported_from_a_file_cant_be
import one.zerosixteen.stackconnect.core.sync.deletion.DeletionRunner
import one.zerosixteen.stackconnect.feature.accounts.data.AccountStatuses

/** What repairs an account. */
internal enum class Repair { SIGN_IN, REIMPORT, UPDATE_TOKEN }

@Immutable
internal data class AccountDetailState(
    val isLoading: Boolean = true,
    /** `null` once it was deleted. */
    val account: AccountModel? = null,
    /** What is wrong with the account, the most serious first. */
    val issues: List<AccountIssue> = emptyList(),
    val repair: Repair? = null,
    /** Restored from a backup a few days ago. */
    val isFromBackup: Boolean = false,
    val showsProvisioning: Boolean = false,
    /** Why the account cannot be shared; `null` when it can. */
    val exportDenial: UiText? = null,
) {
    /** The most serious one: it decides what the screen offers. */
    val issue: AccountIssue? get() = issues.firstOrNull()
}

internal class AccountDetailViewModel(
    accountId: String,
    statuses: AccountStatuses,
    restored: RestoredAccounts,
    private val deletion: DeletionRunner,
) : ViewModel() {
    val state: StateFlow<AccountDetailState> = combine(statuses.of(accountId), restored.recentIds) { status, recent ->
        val account = status?.account ?: return@combine AccountDetailState(isLoading = false)
        AccountDetailState(
            isLoading = false,
            account = account,
            issues = status.issues,
            repair = repair(account, status.issue),
            isFromBackup = accountId in recent,
            showsProvisioning = account.providerType == ProviderType.APPLE && account.canView(AccountRuleResource.PROVISIONING),
            exportDenial = exportDenial(account),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_DELAY), AccountDetailState())

    fun delete() {
        state.value.account?.let { deletion.delete(it, AnalyticsScreen.ACCOUNT_DETAIL) }
    }

    companion object {
        /** Long enough for a rotation. */
        private const val STOP_DELAY = 5_000L

        /** Nothing to do while the app signs in by itself, and nothing that can be done about a key. */
        fun repair(account: AccountModel, issue: AccountIssue?): Repair? = when {
            issue == AccountIssue.RECONNECTING -> null
            issue == AccountIssue.SHARE_EXPIRED -> Repair.REIMPORT
            account.origin == AccountOrigin.IMPORTED -> null
            account.authMethod == AccountAuthMethod.ACCESS_TOKEN -> Repair.UPDATE_TOKEN
            account.isSignIn && (issue == AccountIssue.SIGN_IN_EXPIRED || issue == AccountIssue.MISSING_CREDENTIALS) -> Repair.SIGN_IN
            else -> null
        }

        fun exportDenial(account: AccountModel): UiText? = when {
            account.canBeExported -> null
            account.isAppleIdSession -> AccountFeature.EXPORT.denial(account)
            account.authMethod == AccountAuthMethod.GOOGLE_SIGN_IN -> UiText.of(Res.string.accounts_added_with_a_google_account)
            account.origin == AccountOrigin.IMPORTED -> UiText.of(Res.string.accounts_imported_from_a_file_cant_be)
            else -> UiText.of(Res.string.accounts_cant_be_exported, account.providerType.style.name)
        }
    }
}
