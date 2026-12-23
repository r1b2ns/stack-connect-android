package one.zerosixteen.stackconnect.core.sync.deletion

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.durationBucket
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.AccountModel
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Deletes accounts for the screens, which only ask first: the screen that covers the app shows [current] and what comes
 * out of it. It runs in the scope of the app, so leaving a screen does not stop it, and if the process dies the next
 * launch finishes it (see [InterruptedDeletion]).
 */
class DeletionRunner(
    private val deleter: AccountDeleter,
    private val reset: FactoryReset,
    private val pending: InterruptedDeletion,
    private val analytics: AnalyticsTracker,
    private val scope: CoroutineScope,
    /** An instant deletion must not flash. */
    private val minimumTime: Duration = 1.seconds,
    private val time: TimeSource = TimeSource.Monotonic,
) {
    private val mutex = Mutex()
    private val state = MutableStateFlow<Deletion?>(null)
    private var origin = AnalyticsScreen.ACCOUNTS_LIST

    /** `null` when nothing is deleted. Stays after the end until [close]. */
    val current: StateFlow<Deletion?> = state.asStateFlow()

    /** @param from the screen that asked. Does nothing while another deletion shows. */
    fun delete(account: AccountModel, from: AnalyticsScreen) {
        if (state.compareAndSet(null, Deletion.One(AccountProgress(account)))) {
            origin = from
            start()
        }
    }

    /** "Delete All Accounts". */
    fun deleteAll(from: AnalyticsScreen) {
        if (state.compareAndSet(null, Deletion.All())) {
            origin = from
            start()
        }
    }

    /** From the start, after a failure. */
    fun retry() {
        val failed = state.value?.takeIf { it.outcome?.isFailure == true } ?: return
        val again = when (failed) {
            is Deletion.One -> Deletion.One(AccountProgress(failed.account.account))
            is Deletion.All -> Deletion.All()
        }
        if (state.compareAndSet(failed, again)) start()
    }

    fun close() = state.update { if (it?.outcome == null) it else null }

    private fun start() {
        scope.launch {
            mutex.withLock {
                val began = time.markNow()
                val outcome = when (val deletion = state.value) {
                    is Deletion.One -> deleteOne(deletion.account.account)
                    is Deletion.All -> deleteEverything()
                    null -> return@withLock
                }
                val duration = began.elapsedNow()
                delay(minimumTime - duration)
                state.update { deletion ->
                    when (deletion) {
                        is Deletion.One -> deletion.copy(outcome = outcome)
                        is Deletion.All -> deletion.copy(outcome = outcome)
                        null -> null
                    }
                }
                state.value?.let { track(it, outcome, duration) }
            }
        }
    }

    private suspend fun deleteOne(account: AccountModel): Deletion.Outcome {
        fun change(transform: (AccountProgress) -> AccountProgress) =
            state.update { (it as? Deletion.One)?.copy(account = transform(it.account)) ?: it }

        val outcome = pending.guard(account.id) { deleter.delete(account) { event -> change { it.with(event) } } }
        val result = outcome.getOrNull()
        if (result != null) change { it.copy(result = result, isFinished = true) }
        val progress = (state.value as? Deletion.One)?.account
        return when {
            result?.leftovers?.isNotEmpty() == true -> Deletion.Outcome.DELETED_WITH_LEFTOVERS
            result != null -> Deletion.Outcome.DELETED
            progress?.failedStep == AccountDeletionStep.PREPARING -> Deletion.Outcome.NOTHING_DELETED
            else -> Deletion.Outcome.ACCOUNT_KEPT
        }
    }

    private suspend fun deleteEverything(): Deletion.Outcome {
        val outcome = pending.guard(InterruptedDeletion.ALL) { reset.run(::onReset) }
        val isWiped = outcome is Outcome.Success
        val wipe = if (isWiped) AccountDeletionStepState.DONE else AccountDeletionStepState.FAILED
        state.update { (it as? Deletion.All)?.copy(wipe = wipe) ?: it }
        return when {
            !isWiped -> Deletion.Outcome.RESET_FAILED
            state.value?.leftovers?.isNotEmpty() == true -> Deletion.Outcome.DELETED_WITH_LEFTOVERS
            else -> Deletion.Outcome.DELETED
        }
    }

    private fun onReset(event: FactoryResetEvent) = state.update { deletion ->
        if (deletion !is Deletion.All) return@update deletion

        fun change(index: Int, transform: (AccountProgress) -> AccountProgress) =
            deletion.accounts.mapIndexed { i, progress -> if (i == index) transform(progress) else progress }

        when (event) {
            is FactoryResetEvent.AccountsListed -> {
                deletion.copy(accounts = event.accounts.map(::AccountProgress))
            }

            is FactoryResetEvent.AccountStarted -> {
                deletion.copy(current = event.index)
            }

            is FactoryResetEvent.Account -> {
                deletion.copy(accounts = change(event.index) { it.with(event.event) })
            }

            is FactoryResetEvent.AccountFinished -> {
                deletion.copy(accounts = change(event.index) { it.copy(result = event.result, isFinished = true) })
            }

            FactoryResetEvent.WipeStarted -> {
                deletion.copy(current = null, wipe = AccountDeletionStepState.ACTIVE)
            }
        }
    }

    private fun track(deletion: Deletion, outcome: Deletion.Outcome, duration: Duration) {
        val details = buildMap<String, AnalyticsValue> {
            put(AnalyticsParameterKey.WARNING_COUNT, deletion.leftovers.size.analytics)
            put(AnalyticsParameterKey.DURATION_BUCKET, durationBucket(duration).value.analytics)
            when (deletion) {
                is Deletion.One -> {
                    put(AnalyticsParameterKey.KIND, deletion.account.account.providerType.raw.analytics)
                }

                is Deletion.All -> {
                    if (!outcome.isFailure) {
                        put(AnalyticsParameterKey.COUNT, deletion.accounts.size.analytics)
                        put(AnalyticsParameterKey.FAILED_COUNT, deletion.accounts.count { it.result == null }.analytics)
                    }
                }
            }
        }
        val action = if (deletion is Deletion.One) AnalyticsAction.DELETE_ACCOUNT else AnalyticsAction.DELETE_ALL_ACCOUNTS
        val result = if (outcome.isFailure) AnalyticsResult.FAILURE else AnalyticsResult.SUCCESS
        analytics.track(AnalyticsEvent.action(action, result, origin, details))
    }
}
