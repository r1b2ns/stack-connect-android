package one.zerosixteen.stackconnect.core.sync.deletion

import one.zerosixteen.stackconnect.core.model.ProviderType

/** What the deletion screen lists. Only the steps that apply to the account are in its [AccountDeletionPlan]. */
enum class AccountDeletionStep {
    PREPARING,
    REMOVING_ITEMS,
    CLEARING_CACHE,
    UNLINKING_PROJECTS,
    TURNING_OFF_PUSH,
    REMOVING_ACCOUNT,
    DELETING_CREDENTIALS,
    SIGNING_OUT,
}

enum class AccountDeletionStepState {
    ACTIVE,
    DONE,

    /** Done, with something the user has to check. */
    WARNING,
    FAILED,
}

sealed interface AccountDeletionEvent {
    /** Everything was read: the steps that apply, with their counts. */
    data class Planned(val plan: AccountDeletionPlan) : AccountDeletionEvent

    data class Step(val step: AccountDeletionStep, val state: AccountDeletionStepState) : AccountDeletionEvent
}

/**
 * @param itemCount apps or repositories
 * @param versionCount App Store Connect versions
 * @param pushTargetCount apps or repositories whose push notifications are on
 * @param signOut the login that nothing else uses after this account
 */
data class AccountDeletionPlan(
    val steps: List<AccountDeletionStep>,
    val itemCount: Int = 0,
    val versionCount: Int = 0,
    val pushTargetCount: Int = 0,
    val signOut: SignOut? = null,
) {
    enum class SignOut { GOOGLE, APPLE_ID }

    companion object {
        /** To show while everything is being read. */
        fun provisional(provider: ProviderType) = AccountDeletionPlan(steps(provider, hasPush = false, signOut = null))

        fun steps(provider: ProviderType, hasPush: Boolean, signOut: SignOut?): List<AccountDeletionStep> =
            AccountDeletionStep.entries.filter { step ->
                when (step) {
                    // A Firebase account keeps no list of its own.
                    AccountDeletionStep.REMOVING_ITEMS -> provider != ProviderType.FIREBASE

                    AccountDeletionStep.TURNING_OFF_PUSH -> hasPush

                    AccountDeletionStep.SIGNING_OUT -> signOut != null

                    else -> true
                }
            }
    }
}

/**
 * A webhook that could not be removed from the service. Never holds the address it delivers to.
 *
 * @param name "owner/repo" or the name of the app
 * @param settingsUrl the page of the service that lists its webhooks
 * @param isDisconnected it no longer reaches the app
 */
data class WebhookLeftover(
    val name: String,
    val settingsUrl: String? = null,
    val isDisconnected: Boolean = false,
    val itemId: String? = null,
)

data class AccountDeletionResult(
    val itemCount: Int = 0,
    val versionCount: Int = 0,
    val projectLinksRemoved: Int = 0,
    val webhookCount: Int = 0,
    val leftovers: List<WebhookLeftover> = emptyList(),
) {
    val webhooksRemoved: Int get() = (webhookCount - leftovers.size).coerceAtLeast(0)
}
