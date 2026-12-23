package one.zerosixteen.stackconnect.feature.onboarding.flow

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.durationBucket
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsStepExit
import one.zerosixteen.stackconnect.core.analytics.smallCountBucket
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.providers.category
import one.zerosixteen.stackconnect.core.sync.SyncRequest
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The accounts of the onboarding: the ones connected here and how their first sync goes. */
internal class OnboardingAccounts(
    private val scope: CoroutineScope,
    private val dependencies: OnboardingDependencies,
    private val current: MutableStateFlow<OnboardingUiState>,
    private val report: OnboardingReport,
    private val onSynced: () -> Unit,
) {
    /** The first syncs of the accounts connected here. */
    private val firstSyncs = mutableListOf<Job>()
    private val retries = mutableMapOf<String, Int>()
    private val syncing = mutableSetOf<String>()
    private val failed = mutableSetOf<String>()
    private var syncLock: Job? = null
    private var connecting: Connecting? = null

    /** The accounts that a backup brought. */
    var fromBackup: Set<String> = emptySet()

    private class Connecting(val provider: ProviderType, val knownIds: Set<String>)

    /** The wizard opens over the onboarding. */
    fun onConnect(provider: ProviderType) {
        connecting = Connecting(
            provider,
            current.value.accounts
                .map { it.account.id }
                .toSet(),
        )
        report.tap(
            AnalyticsButton.ONBOARDING_CONNECT_PROVIDER,
            AnalyticsParameterKey.KIND to provider.analyticsValue.analytics,
            AnalyticsParameterKey.CATEGORY to
                provider.category
                    ?.analyticsValue
                    .orEmpty()
                    .analytics,
        )
        report.left(AnalyticsStepExit.WIZARD)
        current.update { it.copy(isConnecting = true) }
    }

    /** The wizard has closed and [added] these. */
    fun onAdded(added: List<OnboardingAccount>) {
        connecting?.let { onWizardClosed(it, added) }
        connecting = null
        if (added.isNotEmpty()) sync(added.map { it.account.id }, holdsSteps = true)
    }

    suspend fun awaitFirstSyncs() = firstSyncs.joinAll()

    private fun onWizardClosed(connecting: Connecting, added: List<OnboardingAccount>) {
        if (added.isEmpty()) {
            val kind = connecting.provider.analyticsValue.analytics
            report.tap(AnalyticsButton.ONBOARDING_WIZARD_CANCEL, AnalyticsParameterKey.KIND to kind)
            return
        }
        val counts = current.value.accounts
            .filter { it.account.id in connecting.knownIds }
            .groupingBy { it.account.providerType }
            .eachCount()
            .toMutableMap()
        added.forEach { (account) ->
            val provider = account.providerType
            val count = (counts[provider] ?: 0) + 1
            counts[provider] = count
            report.action(
                AnalyticsAction.ONBOARDING_ACCOUNT_CONNECTED,
                result = AnalyticsResult.SUCCESS,
                details = mapOf(
                    AnalyticsParameterKey.KIND to provider.analyticsValue.analytics,
                    AnalyticsParameterKey.CATEGORY to
                        provider.category
                            ?.analyticsValue
                            .orEmpty()
                            .analytics,
                    AnalyticsParameterKey.COUNT to count.analytics,
                ),
            )
        }
        report.viewed(current.value, mapOf(AnalyticsParameterKey.RETURNING to true.analytics))
    }

    fun onRetry(accountId: String) {
        val account = current.value.accounts.firstOrNull { it.account.id == accountId && it.status == AccountSyncStatus.FAILED } ?: return
        val attempts = (retries[accountId] ?: 0) + 1
        retries[accountId] = attempts
        report.tap(
            AnalyticsButton.ONBOARDING_SYNC_RETRY,
            AnalyticsParameterKey.KIND to account.account.providerType.analyticsValue.analytics,
            AnalyticsParameterKey.ATTEMPTS to smallCountBucket(attempts).analytics,
        )
        sync(listOf(accountId), holdsSteps = !account.isFromBackup)
    }

    /** @param holdsSteps the way on waits for it, but not longer than [LONGEST_WAIT] */
    fun sync(accountIds: List<String>, holdsSteps: Boolean) {
        syncing += accountIds
        failed -= accountIds.toSet()
        if (holdsSteps) holdSteps()
        showStatus()
        val start = dependencies.clock.now()
        // Of the app, not of this screen: it goes on when the onboarding is over.
        val run = dependencies.sync.syncAgain(SyncRequest(screen = AnalyticsScreen.ONBOARDING_CONNECT))
        firstSyncs += scope.launch {
            run.join()
            val results = dependencies.accounts.syncMetadata.first()
            val accounts = current.value.accounts
                .map { it.account }
                .filter { it.id in accountIds }
            // Nothing is stored of the sync of a Firebase account: it has none.
            failed += accounts
                .filter { results[it.id]?.lastError != null || (it.id !in results && it.providerType != ProviderType.FIREBASE) }
                .map { it.id }
            syncing -= accountIds.toSet()
            showStatus()
            onSynced()
            accounts.forEach { reportSync(it, dependencies.clock.now() - start) }
        }
    }

    private fun reportSync(account: AccountModel, duration: Duration) {
        val hasFailed = account.id in failed
        val category = dependencies.sync.state.value.lastRun
            ?.errorCategory ?: AnalyticsErrorCategory.UNKNOWN
        report.action(
            AnalyticsAction.ONBOARDING_ACCOUNT_SYNCED,
            AnalyticsScreen.ONBOARDING_CONNECT,
            if (hasFailed) AnalyticsResult.FAILURE else AnalyticsResult.SUCCESS,
            buildMap {
                put(AnalyticsParameterKey.KIND, account.providerType.analyticsValue.analytics)
                put(AnalyticsParameterKey.DURATION_BUCKET, durationBucket(duration).value.analytics)
                if (hasFailed) {
                    put(AnalyticsParameterKey.ERROR_CATEGORY, category.value.analytics)
                    put(AnalyticsParameterKey.FAILED_COUNT, failed.size.analytics)
                }
            },
        )
        val isOnScreen = (current.value.step as? OnboardingStep.Connect)?.category == account.providerType.category
        if (hasFailed && isOnScreen) report.errorShown(category)
    }

    private fun holdSteps() {
        syncLock?.cancel()
        current.update { it.copy(isWaitingForSync = true) }
        syncLock = scope.launch {
            withTimeoutOrNull(LONGEST_WAIT) { current.first { !it.isSyncingNewAccount } }
            current.update { it.copy(isWaitingForSync = false) }
        }
    }

    suspend fun reload() {
        val stored = dependencies.accounts.all()
        val order = ProviderType.entries
        val sorted = stored.sortedWith(
            compareBy<AccountModel> { order.indexOf(it.providerType) }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name },
        )
        current.update { state ->
            state.copy(accounts = sorted.map { OnboardingAccount(it, AccountSyncStatus.SYNCED, isFromBackup = false) })
        }
        showStatus()
    }

    fun showStatus() = current.update { state ->
        val accounts = state.accounts.map { (account) ->
            val status = when (account.id) {
                in syncing -> AccountSyncStatus.SYNCING
                in failed -> AccountSyncStatus.FAILED
                else -> AccountSyncStatus.SYNCED
            }
            OnboardingAccount(account, status, account.id in fromBackup)
        }
        state.copy(accounts = accounts)
    }

    private companion object {
        /** A sync that takes longer goes on behind the next steps. */
        val LONGEST_WAIT = 90.seconds
    }
}
