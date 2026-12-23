package one.zerosixteen.stackconnect.feature.billing

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NowBanner
import one.zerosixteen.stackconnect.core.navigation.PushPaywallPage
import one.zerosixteen.stackconnect.core.navigation.PushPlanRoute
import one.zerosixteen.stackconnect.core.navigation.SupportOffer
import one.zerosixteen.stackconnect.core.navigation.TipJarRoute
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlements
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.feature.billing.offers.PushPlanSupportOffer
import one.zerosixteen.stackconnect.feature.billing.offers.TipSupportOffer
import one.zerosixteen.stackconnect.feature.billing.paywall.PaywallPage
import one.zerosixteen.stackconnect.feature.billing.paywall.PaywallSource
import one.zerosixteen.stackconnect.feature.billing.paywall.PaywallViewModel
import one.zerosixteen.stackconnect.feature.billing.plan.ChangePlan
import one.zerosixteen.stackconnect.feature.billing.plan.ChangePlanViewModel
import one.zerosixteen.stackconnect.feature.billing.tips.TipCard
import one.zerosixteen.stackconnect.feature.billing.tips.TipCardOptions
import one.zerosixteen.stackconnect.feature.billing.tips.TipJarPage
import one.zerosixteen.stackconnect.feature.billing.tips.TipJarViewModel
import one.zerosixteen.stackconnect.feature.billing.tips.TipSource
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

internal class BillingEntry : FeatureEntry {
    override fun NavGraphBuilder.screens(navigator: Navigator) {
        composable<PushPlanRoute> { ChangePlan(navigator) }
        composable<TipJarRoute> { TipJarPage(source = null, isCover = false) { navigator.back() } }
    }
}

/** What the app sells: the plans of StackConnect Push and the tips. Needs `billingModule`. */
val billingFeatureModule: Module = module {
    single { BillingEntry() } bind FeatureEntry::class
    single { PaywallPage() } bind PushPaywallPage::class
    single { PushPlanSupportOffer(get(), get(), get(), getOrNull()) } bind SupportOffer::class
    single { TipSupportOffer(get(), get()) } bind SupportOffer::class
    single {
        TipCard(
            jar = get(),
            sync = get<SyncService>().state,
            entitlement = get<PushEntitlements>().state,
            flags = get(),
            preferences = get(),
            analytics = get(),
            options = getOrNull<TipCardOptions>() ?: TipCardOptions(),
        )
    } bind NowBanner::class

    viewModel { (source: PaywallSource) -> PaywallViewModel(source.value, get(), get(), get()) }
    viewModel { ChangePlanViewModel(get(), get(), get()) }
    viewModel { (source: TipSource) -> TipJarViewModel(source.value, get(), get()) }
}
