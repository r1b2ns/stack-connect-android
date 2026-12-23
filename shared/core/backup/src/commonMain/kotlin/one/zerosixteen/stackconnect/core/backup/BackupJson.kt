package one.zerosixteen.stackconnect.core.backup

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import one.zerosixteen.stackconnect.core.common.StackLog
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** The JSON of a backup, shared with iOS: no key for what has no value, unknown keys ignored. */
@OptIn(ExperimentalSerializationApi::class)
internal val BackupJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
    coerceInputValues = true
}

/** ISO 8601 in UTC, always with three decimals as iOS writes it. Reads it without them too. */
internal object BackupDateSerializer : KSerializer<Instant> {
    override val descriptor = PrimitiveSerialDescriptor("one.zerosixteen.stackconnect.BackupDate", PrimitiveKind.STRING)
    private val format = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeString(format.format(value.toJavaInstant()))

    override fun deserialize(decoder: Decoder): Instant =
        Instant.parseOrNull(decoder.decodeString()) ?: throw SerializationException("Not a date")
}

/** A list whose entries do not depend on each other: one that cannot be read is dropped, the others stay. */
internal class LossyListSerializer<T>(private val element: KSerializer<T>) : KSerializer<List<T>> {
    private val list = ListSerializer(element)
    override val descriptor = list.descriptor

    override fun serialize(encoder: Encoder, value: List<T>) = list.serialize(encoder, value)

    override fun deserialize(decoder: Decoder): List<T> {
        val json = decoder as JsonDecoder
        val entries = json.decodeJsonElement() as? JsonArray ?: throw SerializationException("Not a list")
        val read = entries.mapNotNull { entry ->
            try {
                json.json.decodeFromJsonElement(element, entry)
            } catch (_: IllegalArgumentException) {
                null
            }
        }
        if (read.size < entries.size) StackLog.tag("Backup").w { "Dropped ${entries.size - read.size} unreadable entries" }
        return read
    }
}

/**
 * The id as a file writes it. iOS keys the photos by the upper case form, and refuses the whole file for an id that is not
 * a UUID; no such id is made by the app, only by demo data.
 */
internal fun fileUuid(id: String): String = try {
    UUID.fromString(id).toString()
} catch (_: IllegalArgumentException) {
    UUID.nameUUIDFromBytes(id.encodeToByteArray()).toString()
}.uppercase()
