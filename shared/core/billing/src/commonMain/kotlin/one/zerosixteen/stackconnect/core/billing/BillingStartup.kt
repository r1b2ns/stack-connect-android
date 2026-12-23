package one.zerosixteen.stackconnect.core.billing

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.common.Connectivity
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlements
import one.zerosixteen.stackconnect.core.push.entitlement.PushReportTrigger

/**
 * Hears of what is bought outside of the screens that sell: a payment that arrived late, a purchase in the Play Store or on
 * another device, a report the push service never got.
 */
class BillingStartup(
    private val store: Store,
    private val subscriptions: StorePushStore,
    private val tips: TipJar,
    private val entitlements: PushEntitlements,
    private val preferences: PreferenceStore,
    private val connectivity: Connectivity,
    private val scope: CoroutineScope,
) {
    /** Once for each process. @param isAppActive the store is asked each time the app comes back, as Google asks for */
    fun start(isAppActive: Flow<Boolean>) {
        scope.launch {
            store.updates.collect { purchases ->
                subscriptions.onUpdate(purchases)
                tips.onUpdate(purchases)
            }
        }
        scope.launch {
            combine(isAppActive, connectivity.isOnline) { isActive, isOnline -> isActive && isOnline }
                .distinctUntilChanged()
                .filter { it }
                .collect { onReturn() }
        }
    }

    private suspend fun onReturn() {
        tips.recheck()
        subscriptions.recheck()
        // Without the answer of the push service there is no access and no acknowledgement, and Google Play refunds in 3 days.
        if (preferences.get(PreferenceKeys.pushEntitlementReportPending)) {
            val _ = entitlements.report(PushReportTrigger.LAUNCH)
        }
    }
}
