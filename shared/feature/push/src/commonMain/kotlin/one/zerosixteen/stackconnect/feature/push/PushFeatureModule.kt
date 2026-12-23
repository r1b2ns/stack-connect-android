package one.zerosixteen.stackconnect.feature.push

import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.navigation.BackupFollowUp
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.LaunchNotice
import one.zerosixteen.stackconnect.core.navigation.OnboardingPushPages
import one.zerosixteen.stackconnect.core.navigation.ProjectPushLink
import one.zerosixteen.stackconnect.core.navigation.PushPaywallPage
import one.zerosixteen.stackconnect.core.navigation.PushSubscriptionPages
import one.zerosixteen.stackconnect.core.push.hooks.PushAccountHooks
import one.zerosixteen.stackconnect.feature.push.appstore.AppStoreParts
import one.zerosixteen.stackconnect.feature.push.appstore.AppStorePushViewModel
import one.zerosixteen.stackconnect.feature.push.code.CodeParts
import one.zerosixteen.stackconnect.feature.push.code.CodePushViewModel
import one.zerosixteen.stackconnect.feature.push.common.AdminRequests
import one.zerosixteen.stackconnect.feature.push.common.AlertSwitches
import one.zerosixteen.stackconnect.feature.push.common.GateViewModel
import one.zerosixteen.stackconnect.feature.push.common.LapseViewModel
import one.zerosixteen.stackconnect.feature.push.common.NotificationPermission
import one.zerosixteen.stackconnect.feature.push.common.PushAccess
import one.zerosixteen.stackconnect.feature.push.common.PushServices
import one.zerosixteen.stackconnect.feature.push.common.PushTarget
import one.zerosixteen.stackconnect.feature.push.flow.FlowSource
import one.zerosixteen.stackconnect.feature.push.flow.FlowViewModel
import one.zerosixteen.stackconnect.feature.push.flow.OnboardingPages
import one.zerosixteen.stackconnect.feature.push.flow.PaywallSlot
import one.zerosixteen.stackconnect.feature.push.flow.SubscriptionPages
import one.zerosixteen.stackconnect.feature.push.flow.UpdatePrompt
import one.zerosixteen.stackconnect.feature.push.googleplay.PlayParts
import one.zerosixteen.stackconnect.feature.push.googleplay.PlayPushViewModel
import one.zerosixteen.stackconnect.feature.push.hub.HubReader
import one.zerosixteen.stackconnect.feature.push.hub.HubViewModel
import one.zerosixteen.stackconnect.feature.push.project.ProjectPushViewModel
import one.zerosixteen.stackconnect.feature.push.removal.RemovalViewModel
import one.zerosixteen.stackconnect.feature.push.removal.WebhookRemoval
import one.zerosixteen.stackconnect.feature.push.removal.platformRemovalModule
import one.zerosixteen.stackconnect.feature.push.restore.RestoredAlerts
import one.zerosixteen.stackconnect.feature.push.restore.RestoredAlertsViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

/** Push: what sends alerts to this device, the permission to notify and what the subscription is about. */
val pushFeatureModule: Module = module {
    single { PushAccess(get(), get(), get(), get()) }
    single { AlertSwitches(get(), get(), get(), get()) }
    single { NotificationPermission(get(), get(), get(), get()) }
    single { AdminRequests(STORE_PAGE + get<AppInfo>().applicationId.removeSuffix(".debug")) }
    single { PushServices(get(), get(), get(), get(), get(), get()) }
    single { HubReader(get(), get(), get()) }
    single { AppStoreParts(get(), get(), get(), get(), get()) }
    single { PlayParts(get(), get(), get(), get()) }
    single { CodeParts(get(), get(), get(), get(), get()) }
    single { WebhookRemoval(get(), get(), get<PushAccountHooks>(), get(), get()) }
    single { PaywallSlot(getOrNull<PushPaywallPage>()) }

    single { PushEntry() } bind FeatureEntry::class
    single { ProjectPushLink(::ProjectPushRoute) }
    single { OnboardingPages(get()) } bind OnboardingPushPages::class
    single { SubscriptionPages() } bind PushSubscriptionPages::class
    single { UpdatePrompt(get(), get()) } bind LaunchNotice::class
    single { RestoredAlerts() } bind BackupFollowUp::class
    includes(platformRemovalModule)

    viewModel { GateViewModel(get()) }
    viewModel { LapseViewModel(get()) }
    viewModel { SubscriptionLinkViewModel(get()) }
    viewModel { (isInFlow: Boolean) -> HubViewModel(isInFlow, get(), get()) }
    viewModel { (target: PushTarget) -> AppStorePushViewModel(target, get(), get()) }
    viewModel { (target: PushTarget) -> PlayPushViewModel(target, get(), get()) }
    viewModel { (target: PushTarget) -> CodePushViewModel(target, get(), get()) }
    viewModel { (projectId: String) -> ProjectPushViewModel(projectId, get(), get(), get()) }
    viewModel { (source: FlowSource) -> FlowViewModel(source, get(), get(), get()) }
    viewModel { RemovalViewModel(get()) }
    viewModel { RestoredAlertsViewModel(get(), get()) }
}

private const val STORE_PAGE = "https://play.google.com/store/apps/details?id="
