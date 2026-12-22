package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/**
 * A reference to one item inside one of the user's accounts: no credentials, no copied data. Stored as a flat
 * JSON object with a stable `type`, the same one iOS writes. A kind this version does not know stays as
 * [Unknown] and is written back unchanged.
 */
@Serializable(with = StackProjectItemSerializer::class)
sealed interface StackProjectItem {
    val accountId: String?
    val provider: ProviderType?

    /** The item's own id in its service. */
    val externalRef: String?

    data class AppStoreApp(override val accountId: String, val appId: String) : StackProjectItem {
        override val provider get() = ProviderType.APPLE
        override val externalRef get() = appId
    }

    data class GooglePlayApp(override val accountId: String, val packageName: String) : StackProjectItem {
        override val provider get() = ProviderType.GOOGLE_PLAY
        override val externalRef get() = packageName
    }

    data class FirebaseProject(override val accountId: String, val projectId: String) : StackProjectItem {
        override val provider get() = ProviderType.FIREBASE
        override val externalRef get() = projectId
    }

    data class Repository(override val accountId: String, val host: CodeHostKind, val path: String) : StackProjectItem {
        override val provider get() = host.providerType
        override val externalRef get() = path
    }

    data class Unknown(val json: JsonElement) : StackProjectItem {
        override val accountId get() = (json as? JsonObject)?.text("accountId")
        override val provider get() = null
        override val externalRef get() = null
    }
}

internal object StackProjectItemSerializer : KSerializer<StackProjectItem> {
    override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

    override fun serialize(encoder: Encoder, value: StackProjectItem) {
        (encoder as JsonEncoder).encodeJsonElement(toJson(value))
    }

    override fun deserialize(decoder: Decoder): StackProjectItem = fromJson((decoder as JsonDecoder).decodeJsonElement())

    private fun toJson(item: StackProjectItem): JsonElement = when (item) {
        is StackProjectItem.AppStoreApp -> buildJsonObject {
            put("type", "appStoreApp")
            put("accountId", item.accountId)
            put("appId", item.appId)
        }

        is StackProjectItem.GooglePlayApp -> buildJsonObject {
            put("type", "googlePlayApp")
            put("accountId", item.accountId)
            put("packageName", item.packageName)
        }

        is StackProjectItem.FirebaseProject -> buildJsonObject {
            put("type", "firebaseProject")
            put("accountId", item.accountId)
            put("projectId", item.projectId)
        }

        is StackProjectItem.Repository -> buildJsonObject {
            put("type", "repository")
            put("accountId", item.accountId)
            put("host", item.host.raw)
            put("path", item.path)
        }

        is StackProjectItem.Unknown -> item.json
    }

    private fun fromJson(json: JsonElement): StackProjectItem = (json as? JsonObject)?.let(::known) ?: StackProjectItem.Unknown(json)

    private fun known(json: JsonObject): StackProjectItem? {
        val accountId = json.text("accountId") ?: return null
        return when (json.text("type")) {
            "appStoreApp" -> {
                json.text("appId")?.let { StackProjectItem.AppStoreApp(accountId, it) }
            }

            "googlePlayApp" -> {
                json.text("packageName")?.let { StackProjectItem.GooglePlayApp(accountId, it) }
            }

            "firebaseProject" -> {
                json.text("projectId")?.let { StackProjectItem.FirebaseProject(accountId, it) }
            }

            "repository" -> {
                val host = CodeHostKind.fromRaw(json.text("host"))
                // A host this version does not know must survive a save: keep the raw object.
                json.text("path")?.takeIf { host != CodeHostKind.UNKNOWN }?.let {
                    StackProjectItem.Repository(accountId, host, it)
                }
            }

            else -> {
                null
            }
        }
    }
}

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
