package one.zerosixteen.stackconnect.core.push.messages

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import one.zerosixteen.stackconnect.core.model.StackJson

// A number can come as a text and a text as a number: both are read.

internal fun JsonObject.text(name: String): String? =
    (get(name) as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

internal fun JsonObject.number(name: String): Double? = (get(name) as? JsonPrimitive)?.let {
    it.doubleOrNull ?: it.content.toDoubleOrNull()
}

internal fun JsonObject.long(name: String): Long? = text(name)?.let { it.toLongOrNull() ?: it.toDoubleOrNull()?.toLong() }

internal fun JsonObject.isTrue(name: String): Boolean = (get(name) as? JsonPrimitive)?.booleanOrNull == true

internal fun JsonObject.child(name: String): JsonObject? = get(name) as? JsonObject

internal fun jsonObjectOf(text: String?): JsonObject? = try {
    text?.let { StackJson.parseToJsonElement(it) as? JsonObject }
} catch (_: SerializationException) {
    null
}
