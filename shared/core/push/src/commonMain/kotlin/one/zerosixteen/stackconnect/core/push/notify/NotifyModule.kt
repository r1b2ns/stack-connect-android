package one.zerosixteen.stackconnect.core.push.notify

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.deliveries.DeliveryNotifier
import one.zerosixteen.stackconnect.core.push.approval.ApprovalPerformer
import one.zerosixteen.stackconnect.core.push.approval.DeploymentApproval
import one.zerosixteen.stackconnect.core.push.entitlement.PushEntitlements
import one.zerosixteen.stackconnect.core.push.live.LiveNotifications
import one.zerosixteen.stackconnect.core.push.live.RunJobsReporter
import one.zerosixteen.stackconnect.core.push.local.AccountExpiryNotifications
import one.zerosixteen.stackconnect.core.push.local.LocalNotifications
import one.zerosixteen.stackconnect.core.push.messages.AlertReader
import one.zerosixteen.stackconnect.core.push.messages.InboxActions
import one.zerosixteen.stackconnect.core.push.messages.PushInbox
import one.zerosixteen.stackconnect.core.sync.PostSyncStep
import one.zerosixteen.stackconnect.core.sync.SyncNotifications
import one.zerosixteen.stackconnect.core.sync.SyncScheduler
import one.zerosixteen.stackconnect.core.sync.code.RunJobsListener
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module

/** What a message becomes, and the notifications of the app itself. The platform binds [Notifier] and `LiveNotifier`. */
internal val notifyModule: Module = module {
    single { AlertReader(get(), get<StackDatabase>().appStoreDao(), get(), get()) }
    single { LiveNotifications(get(), get(), get(), get<StackDatabase>().appStoreDao(), get()) }
    single<InboxActions> { SystemInboxActions(get(), get(), get(ApplicationScope)) }
    single { PushInbox(get(), get(), get(), get(), get()) }
    single { DeploymentApproval(get(), get<StackDatabase>().codeRepositoryDao(), get(), get()) }
    single { ApprovalPerformer(get(), get(), get()) }
    single { LocalNotifications(get(), get(), get()) } binds arrayOf(SyncNotifications::class, DeliveryNotifier::class)
    single { AccountExpiryNotifications(get<StackDatabase>().accountDao(), get(), get(), get(), get()) } bind PostSyncStep::class
    single { RunJobsReporter(get(), get(), get(ApplicationScope), get()) } bind RunJobsListener::class
}

private class SystemInboxActions(
    private val scheduler: SyncScheduler,
    private val entitlements: PushEntitlements,
    private val scope: CoroutineScope,
) : InboxActions {
    override fun requestSync() = scheduler.requestNow()

    override fun refreshSubscription() {
        val _ = scope.launch { entitlements.refresh() }
    }
}
