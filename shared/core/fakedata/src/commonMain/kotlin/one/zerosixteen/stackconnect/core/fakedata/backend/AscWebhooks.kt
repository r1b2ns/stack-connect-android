package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.AppServerNotificationUrls
import io.github.r1b2ns.stackcore.AppServerNotificationUrlsUpdate
import io.github.r1b2ns.stackcore.BuildUploadInfo
import io.github.r1b2ns.stackcore.NoHandle
import io.github.r1b2ns.stackcore.ServerNotificationFieldChange
import io.github.r1b2ns.stackcore.StackException
import io.github.r1b2ns.stackcore.WebhookCreate
import io.github.r1b2ns.stackcore.WebhookDeliveryInfo
import io.github.r1b2ns.stackcore.WebhookDeliveryState
import io.github.r1b2ns.stackcore.WebhookErrorReason
import io.github.r1b2ns.stackcore.WebhookInfo
import io.github.r1b2ns.stackcore.WebhookUpdate
import io.github.r1b2ns.stackcore.Webhooks

private const val MAX_WEBHOOKS = 10

private fun failure(reason: WebhookErrorReason, status: Int, detail: String) =
    StackException.Webhook(reason, status.toUShort(), "$detail (fake data).")

/** The rules of App Store Connect: ten per app, `https` only, and a ping of a disabled webhook leaves no trace. */
@Suppress("TooManyFunctions")
internal class AscWebhooks(private val team: FakeStore<AscState>) : Webhooks(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchWebhooks(appId: String): List<WebhookInfo> = team.use { webhooks.of(appId) }

    override suspend fun fetchWebhook(webhookId: String): WebhookInfo = team.use { webhook(webhookId) }

    override suspend fun createWebhook(create: WebhookCreate): WebhookInfo = team.use {
        if (webhooks.of(create.appId).size >= MAX_WEBHOOKS) {
            throw failure(WebhookErrorReason.TOO_MANY_WEBHOOKS, 409, "The app already has $MAX_WEBHOOKS webhooks")
        }
        requireHttps(create.url)
        WebhookInfo(fakeId("wh"), create.appId, create.name, create.url, create.enabled, create.eventTypes)
            .also { webhooks.append(create.appId, it) }
    }

    override suspend fun updateWebhook(webhookId: String, update: WebhookUpdate): WebhookInfo = team.use {
        webhook(webhookId)
        update.url?.let(::requireHttps)
        webhooks.change("Webhook", { it.id == webhookId }) {
            it.copy(
                name = update.name ?: it.name,
                url = update.url ?: it.url,
                enabled = update.enabled ?: it.enabled,
                eventTypes = update.eventTypes ?: it.eventTypes,
            )
        }
    }

    override suspend fun deleteWebhook(webhookId: String) = team.use<Unit> {
        webhook(webhookId)
        webhooks.removeAll { it.id == webhookId }
        webhookDeliveries.remove(webhookId)
    }

    override suspend fun pingWebhook(webhookId: String): String = team.use {
        val delivery = delivery()
        if (webhook(webhookId).enabled == true) webhookDeliveries.append(webhookId, delivery)
        delivery.id
    }

    override suspend fun fetchWebhookDeliveries(webhookId: String, createdSince: String, limit: UInt): List<WebhookDeliveryInfo> = team.use {
        webhook(webhookId)
        webhookDeliveries.of(webhookId).filter { (it.createdDate ?: createdSince) >= createdSince }.take(limit.toInt())
    }

    override suspend fun redeliverWebhookDelivery(deliveryId: String): WebhookDeliveryInfo = team.use {
        val webhook = webhookDeliveries.keyOf { it.id == deliveryId } ?: throw notFound()
        delivery().copy(redelivery = true).also { webhookDeliveries.append(webhook, it) }
    }

    override suspend fun fetchBuildUpload(buildUploadId: String): BuildUploadInfo = throw FakeErrors.notFound("Build upload $buildUploadId")

    override suspend fun fetchServerNotificationUrls(appId: String): AppServerNotificationUrls = team.use { urls(appId) }

    override suspend fun updateServerNotificationUrls(appId: String, update: AppServerNotificationUrlsUpdate): AppServerNotificationUrls =
        team.use {
            val current = urls(appId)
            val isHttps = { value: String -> value.startsWith("https://") }
            val isVersion = { value: String -> value == "V1" || value == "V2" }
            AppServerNotificationUrls(
                productionUrl = update.productionUrl.applyTo(current.productionUrl, isHttps),
                productionVersion = update.productionVersion.applyTo(current.productionVersion, isVersion),
                sandboxUrl = update.sandboxUrl.applyTo(current.sandboxUrl, isHttps),
                sandboxVersion = update.sandboxVersion.applyTo(current.sandboxVersion, isVersion),
            ).also { notificationUrls[appId] = it }
        }

    private fun AscState.urls(appId: String) = notificationUrls[appId] ?: AppServerNotificationUrls(null, null, null, null)

    private fun AscState.webhook(id: String) = webhooks.find { it.id == id } ?: throw notFound()

    private fun notFound() = failure(WebhookErrorReason.NOT_FOUND, 404, "The webhook does not exist")

    private fun delivery() = WebhookDeliveryInfo(
        id = fakeId("whd"),
        createdDate = team.now.iso,
        sentDate = team.now.iso,
        deliveryState = WebhookDeliveryState.Succeeded,
        errorMessage = null,
        redelivery = false,
        requestUrl = null,
        responseStatusCode = 200,
        responseBody = null,
    )

    private fun requireHttps(url: String) {
        if (!url.startsWith("https://")) throw failure(WebhookErrorReason.INVALID_ATTRIBUTE, 409, "The address must use HTTPS")
    }

    private fun ServerNotificationFieldChange.applyTo(current: String?, isValid: (String) -> Boolean): String? = when (this) {
        ServerNotificationFieldChange.Keep -> current

        ServerNotificationFieldChange.Clear -> null

        is ServerNotificationFieldChange.Set -> value.also {
            if (!isValid(it)) throw failure(WebhookErrorReason.INVALID_ATTRIBUTE, 409, "The value is not accepted")
        }
    }
}
