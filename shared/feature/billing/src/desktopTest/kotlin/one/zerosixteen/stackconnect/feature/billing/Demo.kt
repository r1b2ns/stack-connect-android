package one.zerosixteen.stackconnect.feature.billing

import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.billing.PushShop
import one.zerosixteen.stackconnect.core.billing.StorePushStore
import one.zerosixteen.stackconnect.core.billing.TipJar
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.fakedata.billing.FakeStore
import one.zerosixteen.stackconnect.core.fakedata.billing.FakeStoreMode
import one.zerosixteen.stackconnect.core.fakedata.billing.FakeStoreTimes
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushPlan
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushService
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.flags.FlagSnapshot
import one.zerosixteen.stackconnect.core.flags.FlagSource
import one.zerosixteen.stackconnect.core.flags.ResolvedFlag
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.OnboardingPushResult
import one.zerosixteen.stackconnect.core.navigation.PushSubscriptionPages
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlements
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.core.push.entitlement.PushReport
import one.zerosixteen.stackconnect.core.push.entitlement.PushReportTrigger
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/** The push service of the demo without the network in between. */
class TestEntitlements(private val service: FakePushService) : PushEntitlements {
    private val current = MutableStateFlow(read())
    override val state: StateFlow<PushEntitlement> = current

    /** For what the demo cannot be in, like not read yet. */
    fun set(entitlement: PushEntitlement) {
        current.value = entitlement
    }

    override suspend fun refresh(): PushEntitlement = read().also { current.value = it }

    override suspend fun accountId(): String = "owner"

    override suspend fun report(trigger: PushReportTrigger): PushReport {
        if (!service.isReachable) return PushReport.Skipped
        return PushReport.Reported(refresh().hasAccess)
    }

    private fun read(): PushEntitlement = when (service.plan) {
        FakePushPlan.YEARLY -> PushEntitlement.Active(PushPlan.YEARLY, PushEntitlement.End.Renews(DAY))
        FakePushPlan.MONTHLY -> PushEntitlement.Active(PushPlan.MONTHLY, PushEntitlement.End.Renews(DAY))
        FakePushPlan.CANCELED -> PushEntitlement.Active(PushPlan.MONTHLY, PushEntitlement.End.Expires(DAY))
        FakePushPlan.GRACE -> PushEntitlement.Active(PushPlan.MONTHLY, PushEntitlement.End.Grace(DAY))
        FakePushPlan.ON_HOLD -> PushEntitlement.Suspended(PushPlan.MONTHLY, isPaused = false)
        FakePushPlan.PAUSED -> PushEntitlement.Suspended(PushPlan.MONTHLY, isPaused = true)
        FakePushPlan.LAPSED -> PushEntitlement.Lapsed(DAY)
        FakePushPlan.NONE -> PushEntitlement.None
        FakePushPlan.NOT_CONFIGURED -> PushEntitlement.NotConfigured
    }

    private companion object {
        val DAY = Instant.parse("2030-01-15T10:00:00Z")
    }
}

class TestFlags(vararg on: FeatureFlag) : FeatureFlags {
    override val changes = MutableStateFlow(snapshot(on.toSet()))

    fun set(vararg on: FeatureFlag) {
        changes.value = snapshot(on.toSet())
    }

    private fun snapshot(on: Set<FeatureFlag>) =
        FlagSnapshot(FeatureFlag.entries.associateWith { ResolvedFlag(it in on, FlagSource.DEFAULT) })
}

class TestPages : PushSubscriptionPages {
    @Composable
    override fun Content(navigator: Navigator, onEnd: (OnboardingPushResult) -> Unit) =
        StackButton("Pages", { onEnd(OnboardingPushResult.DECLINED) })
}

/** What the module needs, on the store and the push service of the demo. */
class Demo(mode: FakeStoreMode, plan: FakePushPlan, scope: CoroutineScope, times: FakeStoreTimes = FakeStoreTimes()) {
    val service = FakePushService(plan, Clock.System, Duration.ZERO)
    val store = FakeStore(mode, service, scope, times)
    val entitlements = TestEntitlements(service)
    val preferences = FakePreferenceStore()
    val flags = TestFlags(FeatureFlag.TIP_JAR)
    val events = mutableListOf<AnalyticsEvent>()
    val analytics = object : AnalyticsTracker {
        override fun track(event: AnalyticsEvent) {
            events += event
        }
    }
    val shop = PushShop(store, StorePushStore(store), entitlements, scope)
    val jar = TipJar(store, preferences, flags, analytics, scope)

    fun results(action: AnalyticsAction): List<AnalyticsValue?> = events
        .filter { it.parameters[AnalyticsParameterKey.ACTION_NAME] == action.value.analytics }
        .map { it.parameters[AnalyticsParameterKey.RESULT] }

    fun reasons(): List<AnalyticsValue?> =
        events.filter { it.name == "error_shown" }.map { it.parameters[AnalyticsParameterKey.REASON] }
}
