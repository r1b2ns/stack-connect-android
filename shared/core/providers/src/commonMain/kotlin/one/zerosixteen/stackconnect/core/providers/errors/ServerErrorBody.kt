package one.zerosixteen.stackconnect.core.providers.errors

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import one.zerosixteen.stackconnect.core.model.StackJson

/** The part of an error answer a person can read: App Store Connect, Google APIs and OAuth each have their own form. */
sealed interface ServerErrorBody {
    data class Structured(val title: String, val detail: String?) : ServerErrorBody

    data class PlainText(val text: String) : ServerErrorBody

    /** Nothing to show: empty, a web page, or JSON nobody should have to read. */
    data object Unreadable : ServerErrorBody

    /** One string with everything; `null` when there is nothing to show. */
    val readable: String?
        get() = when (this) {
            is Structured -> joinedSentences(title, detail)
            is PlainText -> text
            Unreadable -> null
        }

    companion object {
        const val MAX_PLAIN_TEXT = 600

        fun read(body: String?): ServerErrorBody {
            val trimmed = body?.trim().orEmpty()
            val start = trimmed.indexOfFirst { it == '{' || it == '[' }
            // The core sometimes writes something before the body: "HTTP 403: {…}".
            val candidate = if (start >= 0) trimmed.substring(start) else null
            val json = candidate?.let(::jsonOf)
            return when {
                trimmed.isEmpty() -> Unreadable
                json != null -> structured(json) ?: Unreadable
                start == 0 || candidate?.contains("\":") == true -> Unreadable
                isWebPage(trimmed) -> Unreadable
                trimmed.length > MAX_PLAIN_TEXT -> PlainText(trimmed.take(MAX_PLAIN_TEXT) + "…")
                else -> PlainText(trimmed)
            }
        }

        private fun isWebPage(text: String) = text.lowercase().let {
            it.startsWith("<!doctype") || it.startsWith("<html") || "<body" in it
        }
    }
}

internal fun joinedSentences(title: String, detail: String?): String = when {
    detail == null -> title
    title.isEmpty() -> detail
    title.last() in SENTENCE_ENDINGS -> "$title $detail"
    else -> "$title. $detail"
}

private const val SENTENCE_ENDINGS = ".!?:。！？：…"

internal fun jsonOf(text: String): JsonElement? = try {
    StackJson.parseToJsonElement(text).takeIf { it is JsonObject || it is JsonArray }
} catch (_: SerializationException) {
    null
}

internal fun JsonElement?.text(key: String): String? =
    ((this as? JsonObject)?.get(key) as? JsonPrimitive)
        ?.takeIf { it.isString }
        ?.contentOrNull
        ?.trim()
        ?.ifEmpty { null }

internal fun JsonElement?.objects(key: String): List<JsonObject> =
    ((this as? JsonObject)?.get(key) as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

private fun structured(json: JsonElement): ServerErrorBody.Structured? {
    val root = json as? JsonObject ?: return appStoreConnect((json as JsonArray).filterIsInstance<JsonObject>())
    val google = root["error"] as? JsonObject
    return appStoreConnect(root.objects("errors"))
        ?: google?.let(::googleApi)
        ?: root.text("error")?.let { oauth(it, root.text("error_description")) }
        ?: root.text("message")?.let { of(it, listOfNotNull(root.text("detail"))) }
}

/** `{"errors": [{"title", "detail"}]}` */
private fun appStoreConnect(errors: List<JsonObject>): ServerErrorBody.Structured? {
    val items = errors.map { it.text("title") to it.text("detail") }.filter { it.first != null || it.second != null }
    val lines = items.mapNotNull { (title, detail) -> detail ?: title }
    val title = items.firstOrNull()?.first ?: lines.firstOrNull() ?: return null
    return of(title, lines)
}

/** `{"error": {"message", "errors": [{"message"}]}}` */
private fun googleApi(error: JsonObject): ServerErrorBody.Structured? {
    val nested = error.objects("errors").mapNotNull { it.text("message") }
    val title = error.text("message") ?: nested.firstOrNull() ?: return null
    return of(title, nested)
}

/** `{"error": "invalid_grant", "error_description"}` */
private fun oauth(code: String, description: String?): ServerErrorBody.Structured =
    ServerErrorBody.Structured(description ?: code.replace('_', ' ').replaceFirstChar(Char::uppercase), null)

private fun of(title: String, lines: List<String>) =
    ServerErrorBody.Structured(title, (lines - title).distinct().joinToString("\n").ifEmpty { null })
