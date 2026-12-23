package one.zerosixteen.stackconnect.core.push.messages

import one.zerosixteen.stackconnect.core.catalog.body
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.database.AppStoreDao
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.RevenueEventProvider
import one.zerosixteen.stackconnect.core.navigation.DeepLink
import one.zerosixteen.stackconnect.core.push.approval.ApprovalRequest
import one.zerosixteen.stackconnect.core.push.hooks.PushHookStore
import one.zerosixteen.stackconnect.core.push.notify.NotificationImage
import one.zerosixteen.stackconnect.core.push.notify.PushChannel
import one.zerosixteen.stackconnect.core.push.notify.PushNotification
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_push_open_to_see
import one.zerosixteen.stackconnect.core.resources.app_store_connect
import one.zerosixteen.stackconnect.core.resources.google_play
import one.zerosixteen.stackconnect.core.sync.data.RevenueRecorder
import kotlin.time.Clock

/**
 * Words an alert. The push service never learns the name of an app: it is found here, by the hook. A hook this device does
 * not know keeps the general text.
 */
class AlertReader(
    private val hooks: PushHookStore,
    private val appStore: AppStoreDao,
    private val revenue: RevenueRecorder,
    private val clock: Clock,
) {
    private val log = StackLog.tag("PushAlerts")

    /** Keeps the sale of a revenue alert first: nobody else has it. */
    suspend fun read(messageId: String, message: AlertMessage): PushNotification {
        val base = general(messageId, message)
        RevenueAlert.of(message.subject)?.let { return onRevenue(it, base, messageId) }
        AppStoreAlert.of(message.subject)?.let { return onAppStore(it, base) }
        return onCodeHost(message, base)
    }

    private fun general(messageId: String, message: AlertMessage): PushNotification {
        val channel = PushChannel.of(message.category)
        return PushNotification(
            tag = message.tag ?: messageId,
            channel = channel,
            title = AlertWording.text(message.title) ?: UiText.of(channel.title),
            lines = listOf(AlertWording.text(message.body) ?: UiText.of(Res.string.android_push_open_to_see)),
            subText = message.subtitle,
            group = message.group,
            link = message.subject.text("deepLink")?.takeIf { DeepLink.parse(it) != null },
            isSilent = message.isSilent,
        )
    }

    private suspend fun onAppStore(alert: AppStoreAlert, base: PushNotification): PushNotification {
        val hook = hooks.find(alert.hookId) ?: return base
        val app = hook.apps.firstOrNull() ?: return base
        val version = alert.resourceId?.takeIf { alert.eventKind == AppStoreAlert.Event.VERSION_STATE }?.let {
            versionName(hook, app.appId, it)
        }
        return base.copy(
            title = titleOf(app.name),
            lines = alert.body(version)?.let(::listOf) ?: base.lines,
            link = DeepLink.App(hook.accountId, app.appId).url,
            image = NotificationImage.App(hook.accountId, app.appId),
        )
    }

    private suspend fun onRevenue(alert: RevenueAlert, base: PushNotification, messageId: String): PushNotification {
        val hook = hooks.find(alert.hookId) ?: return base
        val isPlay = alert.provider == RevenueEventProvider.GOOGLE_PLAY
        val appId = (if (isPlay) alert.appId else hook.apps.firstOrNull()?.appId) ?: return base
        val name = hook.apps
            .find { it.appId == appId }
            ?.name
            .orEmpty()
            .ifEmpty { if (isPlay) appId else "" }
        alert.event(hook.accountId, appId, messageId, clock.now())?.let { event ->
            val saved = revenue.record(listOf(event))
            if (saved is Outcome.Failure) log.w { "A sale was not kept: ${saved.error::class.simpleName}" }
        }
        return base.copy(
            title = if (isPlay) UiText.of(Res.string.google_play) else titleOf(name),
            lines = listOf(alert.body(name) ?: alert.marked(base.lines.first())),
            link = DeepLink.Revenue(hook.accountId, appId).url,
            image = NotificationImage.App(hook.accountId, appId),
        )
    }

    private fun onCodeHost(message: AlertMessage, base: PushNotification): PushNotification {
        val host = CodeHostKind.entries.find { it.raw == message.subject.text("host") && it != CodeHostKind.UNKNOWN } ?: return base
        val approval = ApprovalRequest.of(message.subject, base.tag)
        return base.copy(
            // Both are left out of a message that is too long.
            link = base.link ?: linkFromIds(message, approval),
            group = base.group ?: message.subject.text("repositoryId"),
            image = NotificationImage.Host(host.raw),
            approval = approval,
        )
    }

    private fun linkFromIds(message: AlertMessage, approval: ApprovalRequest?): String? {
        val accountId = message.subject.text("accountId") ?: return null
        val repositoryId = message.subject.text("repositoryId") ?: return null
        val number = (message.body.args["number"] ?: message.title.args["number"])?.toIntOrNull()
        val runId = approval?.runId?.takeIf { approval.host != CodeHostKind.GITLAB }
        val link = when {
            runId != null -> DeepLink.PipelineRun(accountId, repositoryId, runId)
            number != null -> DeepLink.PullRequest(accountId, repositoryId, number)
            else -> DeepLink.Repository(accountId, repositoryId)
        }
        return link.url
    }

    private fun titleOf(appName: String): UiText = if (appName.isEmpty()) UiText.of(Res.string.app_store_connect) else UiText.Plain(appName)

    private suspend fun versionName(hook: PushHook, appId: String, versionId: String): String? =
        appStore
            .versions(hook.accountId, appId)
            .map { it.toModel() }
            .find { it.id == versionId }
            ?.versionString
}
