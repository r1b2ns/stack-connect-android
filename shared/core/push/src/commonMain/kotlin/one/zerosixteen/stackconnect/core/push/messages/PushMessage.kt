package one.zerosixteen.stackconnect.core.push.messages

import kotlinx.serialization.json.JsonObject
import kotlin.time.Instant

/** A message of the push service, as Firebase hands it over: flat texts, with the payload as JSON. */
class PushMessage private constructor(
    /** The push service keeps it when it sends the same message again. */
    val id: String,
    val content: Content,
    val sentAt: Instant?,
) {
    sealed interface Content {
        class Alert(val alert: AlertMessage) : Content

        /** @param category what is followed: `ci_run` or `app_review` */
        class Live(val category: String, val payload: JsonObject) : Content

        data object Sync : Content
    }

    override fun toString(): String = "PushMessage(${content::class.simpleName})"

    companion object {
        /** `null` for a message this version cannot read. */
        fun of(data: Map<String, String>): PushMessage? {
            val id = data["id"]?.takeIf { it.isNotEmpty() } ?: return null
            val category = data["category"].orEmpty()
            val content = when (data["type"]) {
                "alert" -> jsonObjectOf(data["payload"])?.let { AlertMessage.of(category, it) }?.let(Content::Alert)
                "live" -> jsonObjectOf(data["payload"])?.let { Content.Live(category, it) }
                "sync" -> Content.Sync
                else -> null
            } ?: return null
            return PushMessage(id, content, data["sentAt"]?.toLongOrNull()?.let(Instant::fromEpochSeconds))
        }
    }
}

/** A text of the push service: which one, with its named values. The app has the words. */
data class PushText(val key: String, val args: Map<String, String>) {
    companion object {
        fun of(json: JsonObject?): PushText {
            val args = json?.child("args")
            return PushText(json?.text("key").orEmpty(), args?.keys.orEmpty().associateWith { args?.text(it).orEmpty() })
        }
    }
}

class AlertMessage(
    val category: String,
    val title: PushText,
    val body: PushText,
    /** The path of the repository. */
    val subtitle: String?,
    /** A newer alert about the same thing has the same one, and takes its place. */
    val tag: String?,
    val group: String?,
    val isSilent: Boolean,
    /** What the alert is about, by its kind. */
    val subject: JsonObject,
) {
    companion object {
        fun of(category: String, json: JsonObject) = AlertMessage(
            category = category,
            title = PushText.of(json.child("title")),
            body = PushText.of(json.child("body")),
            subtitle = json.text("subtitle"),
            tag = json.text("tag"),
            group = json.text("group"),
            isSilent = json.isTrue("silent"),
            subject = json.child("sc") ?: JsonObject(emptyMap()),
        )
    }
}
