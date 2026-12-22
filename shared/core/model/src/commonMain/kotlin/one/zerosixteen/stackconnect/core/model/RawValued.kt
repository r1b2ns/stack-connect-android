package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** An enum stored and sent as [raw]. Raw values are persisted: never rename one. */
interface RawValued {
    val raw: String
}

/** Reads an unknown raw value (written by a newer version) as [fallback] instead of failing the whole payload. */
abstract class RawEnumSerializer<E>(name: String, private val values: List<E>, private val fallback: E) :
    KSerializer<E> where E : Enum<E>, E : RawValued {
    override val descriptor = PrimitiveSerialDescriptor("one.zerosixteen.stackconnect.$name", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: E) = encoder.encodeString(value.raw)

    override fun deserialize(decoder: Decoder): E = fromRaw(decoder.decodeString())

    fun fromRaw(raw: String?): E = values.firstOrNull { it.raw == raw } ?: fallback
}
