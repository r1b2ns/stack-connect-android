package one.zerosixteen.stackconnect.core.push.hooks

import one.zerosixteen.stackconnect.core.model.PushHook

/** What an account of Google Play can tell of its sales. A renewal is off until it is asked for: it repeats every month. */
enum class PlayAlertKind(val raw: String, val isOnByDefault: Boolean = true) {
    PURCHASE("purchase"),
    SUBSCRIPTION("subscription"),
    RENEWAL("renewal", isOnByDefault = false),
    REFUND("refund"),
    CANCELLATION("cancellation"),
    BILLING_PROBLEM("billing_problem"),
    ;

    fun isOn(hook: PushHook): Boolean = hook.categories[raw] ?: isOnByDefault

    companion object {
        val defaults: Map<PlayAlertKind, Boolean> = entries.associateWith { it.isOnByDefault }
    }
}
