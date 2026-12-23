package one.zerosixteen.stackconnect.feature.billing.offers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.billing.PushShop
import one.zerosixteen.stackconnect.core.billing.Tip
import one.zerosixteen.stackconnect.core.billing.TipJar
import one.zerosixteen.stackconnect.core.billing.orNull
import one.zerosixteen.stackconnect.core.designsystem.component.StackCover
import one.zerosixteen.stackconnect.core.navigation.LocalNavigator
import one.zerosixteen.stackconnect.core.navigation.OnboardingPushResult
import one.zerosixteen.stackconnect.core.navigation.PushSubscriptionPages
import one.zerosixteen.stackconnect.core.navigation.SupportOffer
import one.zerosixteen.stackconnect.core.navigation.SupportOfferKind
import one.zerosixteen.stackconnect.core.navigation.SupportOfferOutcome
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlement
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlements
import one.zerosixteen.stackconnect.core.push.entitlement.PushPlan
import one.zerosixteen.stackconnect.feature.billing.common.isKnownToBeAbsent
import one.zerosixteen.stackconnect.feature.billing.tips.TipJarPage
import one.zerosixteen.stackconnect.feature.billing.tips.TipJarViewModel
import one.zerosixteen.stackconnect.feature.billing.tips.TipSource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The subscription, for the support sheets: only to who saw the pages about push once, and for sure does not have it. */
internal class PushPlanSupportOffer(
    private val shop: PushShop,
    private val entitlements: PushEntitlements,
    private val preferences: PreferenceStore,
    /** The push feature draws the pages; without it there is nothing to show. */
    private val pages: PushSubscriptionPages?,
) : SupportOffer {
    override val kind = SupportOfferKind.PUSH_PLAN

    override suspend fun isEligible(): Boolean {
        if (pages == null || !preferences.get(PreferenceKeys.pushUpdatePromptShown)) return false
        val entitlement = entitlements.state.value.let { if (it == PushEntitlement.Loading) entitlements.refresh() else it }
        val hasNone = entitlement == PushEntitlement.None || entitlement is PushEntitlement.Lapsed
        return hasNone && !shop.plans().orNull().isNullOrEmpty()
    }

    override suspend fun prices(): List<String?> {
        val plans = shop.plans().orNull().orEmpty()
        return listOf(PushPlan.MONTHLY, PushPlan.YEARLY).map { plan -> plans.find { it.plan == plan }?.price }
    }

    @Composable
    override fun Content(onEnd: (SupportOfferOutcome) -> Unit) {
        val end by rememberUpdatedState(onEnd)
        if (pages == null) {
            LaunchedEffect(Unit) { end(SupportOfferOutcome.SKIPPED) }
        } else {
            pages.Content(LocalNavigator.current) { result ->
                end(
                    when (result) {
                        OnboardingPushResult.SUBSCRIBED -> SupportOfferOutcome.SUBSCRIBED
                        OnboardingPushResult.DECLINED -> SupportOfferOutcome.DECLINED
                        OnboardingPushResult.SKIPPED -> SupportOfferOutcome.SKIPPED
                    },
                )
            }
        }
    }
}

/** The tip jar, for the support sheets: not to who tipped already or pays for the subscription. */
internal class TipSupportOffer(private val jar: TipJar, private val entitlements: PushEntitlements) : SupportOffer {
    override val kind = SupportOfferKind.TIP_JAR

    override suspend fun isEligible(): Boolean {
        if (!jar.isOpenNow || jar.hasTipped.first()) return false
        val entitlement = entitlements.state.value.let { if (it == PushEntitlement.Loading) entitlements.refresh() else it }
        return entitlement.isKnownToBeAbsent && !jar.tips().orNull().isNullOrEmpty()
    }

    override suspend fun prices(): List<String?> {
        val tips = jar.tips().orNull().orEmpty()
        return Tip.entries.map { tip ->
            tips
                .find { it.tip == tip }
                ?.product
                ?.price
                ?.text
        }
    }

    @Composable
    override fun Content(onEnd: (SupportOfferOutcome) -> Unit) {
        val viewModel = koinViewModel<TipJarViewModel>(key = "tips.$SOURCE") { parametersOf(TipSource(SOURCE)) }
        val end by rememberUpdatedState(onEnd)
        val close = { hasTipped: Boolean -> end(if (hasTipped) SupportOfferOutcome.TIPPED else SupportOfferOutcome.NO_TIP) }
        StackCover(onBack = { close(viewModel.state.value.hasTipped) }) { TipJarPage(SOURCE, isCover = true, onBack = close) }
    }

    private companion object {
        const val SOURCE = "support_sheet"
    }
}
