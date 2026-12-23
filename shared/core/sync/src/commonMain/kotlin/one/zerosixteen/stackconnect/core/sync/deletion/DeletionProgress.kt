package one.zerosixteen.stackconnect.core.sync.deletion

import one.zerosixteen.stackconnect.core.model.AccountModel

/** How the deletion of one account goes. A step without a state is still waiting. */
data class AccountProgress(
    val account: AccountModel,
    val plan: AccountDeletionPlan = AccountDeletionPlan.provisional(account.providerType),
    val states: Map<AccountDeletionStep, AccountDeletionStepState> = emptyMap(),
    val result: AccountDeletionResult? = null,
    /** Also when it failed. */
    val isFinished: Boolean = false,
) {
    /** From 1, `0` before the first one. */
    val currentStep: Int get() = plan.steps.indexOfLast { it in states } + 1
    val doneSteps: Int get() = if (isFinished) plan.steps.size else plan.steps.count { it.isOver }
    val failedStep: AccountDeletionStep? get() = plan.steps.firstOrNull { states[it] == AccountDeletionStepState.FAILED }

    private val AccountDeletionStep.isOver: Boolean get() = states[this].let { it != null && it != AccountDeletionStepState.ACTIVE }

    fun with(event: AccountDeletionEvent): AccountProgress = when (event) {
        is AccountDeletionEvent.Planned -> copy(plan = event.plan)
        is AccountDeletionEvent.Step -> copy(states = states + (event.step to event.state))
    }
}

/** What [DeletionRunner] is deleting, or has just deleted, for the screen that covers the app meanwhile. */
sealed interface Deletion {
    val accounts: List<AccountProgress>

    /** 0 to 1, over everything that runs. */
    val progress: Float

    /** `null` while it runs. */
    val outcome: Outcome?

    enum class Outcome {
        DELETED,

        /** Deleted, with webhooks left on a service. */
        DELETED_WITH_LEFTOVERS,

        /** Its data is gone but the account is still there, and works. */
        ACCOUNT_KEPT,

        /** It could not even be read: nothing is gone. */
        NOTHING_DELETED,

        /** Part of what is on the device is still there. */
        RESET_FAILED,
        ;

        val isFailure: Boolean get() = this == ACCOUNT_KEPT || this == NOTHING_DELETED || this == RESET_FAILED
    }

    data class One(val account: AccountProgress, override val outcome: Outcome? = null) : Deletion {
        override val accounts get() = listOf(account)
        override val progress get() = if (account.plan.steps.isEmpty()) {
            0f
        } else {
            account.doneSteps / account.plan.steps.size
                .toFloat()
        }
    }

    /** "Delete All Accounts". */
    data class All(
        override val accounts: List<AccountProgress> = emptyList(),
        /** The account being deleted. */
        val current: Int? = null,
        val wipe: AccountDeletionStepState? = null,
        override val outcome: Outcome? = null,
    ) : Deletion {
        override val progress: Float
            get() {
                val total = accounts.sumOf { it.plan.steps.size } + WIPE_STEPS
                val wiped = if (wipe == null || wipe == AccountDeletionStepState.ACTIVE) 0 else 1
                val restarted = if (outcome == null) 0 else 1
                return (accounts.sumOf { it.doneSteps } + wiped + restarted) / total.toFloat()
            }

        private companion object {
            /** Clearing everything, and starting over. */
            const val WIPE_STEPS = 2
        }
    }
}

val Deletion.leftovers: List<Pair<AccountModel, WebhookLeftover>>
    get() = accounts.flatMap { progress ->
        progress.result
            ?.leftovers
            .orEmpty()
            .map { progress.account to it }
    }
