package one.zerosixteen.stackconnect.core.providers.google

import io.github.r1b2ns.stackcore.CredentialStore
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.service_account_json_is_required
import one.zerosixteen.stackconnect.core.resources.the_private_key_in_this_file_cant_be
import one.zerosixteen.stackconnect.core.resources.the_service_account_e_mail_client_email
import one.zerosixteen.stackconnect.core.resources.the_service_account_key_is_missing
import one.zerosixteen.stackconnect.core.resources.the_service_account_key_is_missing_0031
import one.zerosixteen.stackconnect.core.resources.this_is_your_apps_firebase_config_file
import one.zerosixteen.stackconnect.core.resources.this_isnt_a_valid_json_file_paste_or
import one.zerosixteen.stackconnect.core.resources.this_isnt_a_valid_json_file_paste_or_12c4
import one.zerosixteen.stackconnect.core.resources.this_json_isnt_a_service_account_key_in
import one.zerosixteen.stackconnect.core.resources.this_json_isnt_a_service_account_key_in_7d1a
import one.zerosixteen.stackconnect.core.rustcore.ConnectionCredentials
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.spec.PKCS8EncodedKeySpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** A Google service account key file (the JSON that Google Cloud downloads), for Google Play and Firebase. */
data class ServiceAccountKey(
    val clientEmail: String,
    val privateKeyId: String?,
    /** The PEM exactly as in the file. */
    val privateKey: String,
    val projectId: String?,
) {
    /** What the core signs in with. */
    val credentials: CredentialStore
        get() = ConnectionCredentials(
            buildMap {
                put("clientEmail", clientEmail)
                put("privateKey", privateKey)
                privateKeyId?.let { put("privateKeyId", it) }
            },
        )

    override fun toString(): String = "ServiceAccountKey(…)"

    companion object {
        const val TYPE = "service_account"
    }
}

/** What a key file has, before it is checked. Blank values read as missing. */
class ServiceAccountFile private constructor(wire: Wire) {
    val type: String? = wire.type
    val projectId: String? = wire.projectId.trimmed()
    val privateKeyId: String? = wire.privateKeyId.trimmed()
    val privateKey: String? = wire.privateKey?.takeIf { it.isNotBlank() }
    val clientEmail: String? = wire.clientEmail.trimmed()

    /** A file without a type is given the benefit of the doubt. */
    val isServiceAccount: Boolean get() = type == null || type == ServiceAccountKey.TYPE

    private fun String?.trimmed() = this?.trim()?.ifEmpty { null }

    @Serializable
    private class Wire(
        val type: String? = null,
        @SerialName("client_email") val clientEmail: String? = null,
        @SerialName("private_key_id") val privateKeyId: String? = null,
        @SerialName("private_key") val privateKey: String? = null,
        @SerialName("project_id") val projectId: String? = null,
    )

    companion object {
        /** `null` when it is not JSON. The error is not logged: it can quote the key. */
        fun parse(json: String): ServiceAccountFile? = try {
            ServiceAccountFile(StackJson.decodeFromString<Wire>(json.trim()))
        } catch (_: SerializationException) {
            null
        }
    }
}

/** Why a key file cannot be used, found before anything is sent. [code] goes to analytics. */
sealed interface ServiceAccountIssue {
    val code: String

    data object Empty : ServiceAccountIssue {
        override val code = "empty"
    }

    data object NotJson : ServiceAccountIssue {
        override val code = "not_json"
    }

    /** `google-services.json` or its iOS twin: people take it for the key. */
    data object AppConfigFile : ServiceAccountIssue {
        override val code = "app_config_file"
    }

    data object NotAServiceAccount : ServiceAccountIssue {
        override val code = "wrong_type"
    }

    /** [field] is its name in the file. */
    data class MissingField(val field: String) : ServiceAccountIssue {
        override val code = "missing_field"
    }

    data object InvalidEmail : ServiceAccountIssue {
        override val code = "invalid_client_email"
    }

    data object UnreadablePrivateKey : ServiceAccountIssue {
        override val code = "unreadable_private_key"
    }
}

sealed interface ServiceAccountCheck {
    data class Valid(val key: ServiceAccountKey) : ServiceAccountCheck

    data class Invalid(val issue: ServiceAccountIssue) : ServiceAccountCheck
}

val ServiceAccountCheck.keyOrNull: ServiceAccountKey? get() = (this as? ServiceAccountCheck.Valid)?.key

/** Checks a key file for one service. */
enum class ServiceAccountUse {
    GOOGLE_PLAY {
        override fun issueOf(file: ServiceAccountFile): ServiceAccountIssue? = when {
            file.clientEmail == null -> ServiceAccountIssue.MissingField(CLIENT_EMAIL)
            '@' !in file.clientEmail -> ServiceAccountIssue.InvalidEmail
            file.privateKeyId == null -> ServiceAccountIssue.MissingField("private_key_id")
            file.privateKey == null -> ServiceAccountIssue.MissingField(PRIVATE_KEY)
            else -> null
        }

        override fun text(issue: ServiceAccountIssue): UiText = when (issue) {
            ServiceAccountIssue.Empty -> {
                UiText.of(Res.string.service_account_json_is_required)
            }

            ServiceAccountIssue.NotJson -> {
                UiText.of(Res.string.this_isnt_a_valid_json_file_paste_or_12c4)
            }

            ServiceAccountIssue.NotAServiceAccount, ServiceAccountIssue.AppConfigFile -> {
                UiText.of(Res.string.this_json_isnt_a_service_account_key_in_7d1a)
            }

            is ServiceAccountIssue.MissingField -> {
                UiText.of(Res.string.the_service_account_key_is_missing_0031, issue.field)
            }

            ServiceAccountIssue.InvalidEmail -> {
                UiText.of(Res.string.the_service_account_e_mail_client_email)
            }

            ServiceAccountIssue.UnreadablePrivateKey -> {
                UiText.of(Res.string.the_private_key_in_this_file_cant_be)
            }
        }
    },
    FIREBASE {
        override fun issueOf(file: ServiceAccountFile): ServiceAccountIssue? = when {
            file.clientEmail == null -> ServiceAccountIssue.MissingField(CLIENT_EMAIL)
            file.privateKey == null -> ServiceAccountIssue.MissingField(PRIVATE_KEY)
            file.projectId == null -> ServiceAccountIssue.MissingField("project_id")
            !isReadableRsaKey(file.privateKey) -> ServiceAccountIssue.UnreadablePrivateKey
            else -> null
        }

        override fun text(issue: ServiceAccountIssue): UiText = when (issue) {
            ServiceAccountIssue.Empty -> {
                UiText.of(Res.string.service_account_json_is_required)
            }

            ServiceAccountIssue.NotJson -> {
                UiText.of(Res.string.this_isnt_a_valid_json_file_paste_or)
            }

            ServiceAccountIssue.AppConfigFile -> {
                UiText.of(Res.string.this_is_your_apps_firebase_config_file)
            }

            ServiceAccountIssue.NotAServiceAccount -> {
                UiText.of(Res.string.this_json_isnt_a_service_account_key_in)
            }

            is ServiceAccountIssue.MissingField -> {
                UiText.of(Res.string.the_service_account_key_is_missing, issue.field)
            }

            ServiceAccountIssue.InvalidEmail -> {
                UiText.of(Res.string.the_service_account_e_mail_client_email)
            }

            ServiceAccountIssue.UnreadablePrivateKey -> {
                UiText.of(Res.string.the_private_key_in_this_file_cant_be)
            }
        }
    }, ;

    protected abstract fun issueOf(file: ServiceAccountFile): ServiceAccountIssue?

    /** What to tell the user, with where to get the right file. */
    abstract fun text(issue: ServiceAccountIssue): UiText

    fun check(json: String): ServiceAccountCheck {
        val file = ServiceAccountFile.parse(json)
        val issue = when {
            json.isBlank() -> ServiceAccountIssue.Empty
            this == FIREBASE && isAppConfigFile(json) -> ServiceAccountIssue.AppConfigFile
            file == null -> ServiceAccountIssue.NotJson
            !file.isServiceAccount -> ServiceAccountIssue.NotAServiceAccount
            else -> issueOf(file)
        }
        if (issue != null || file?.clientEmail == null || file.privateKey == null) {
            return ServiceAccountCheck.Invalid(issue ?: ServiceAccountIssue.NotJson)
        }
        return ServiceAccountCheck.Valid(ServiceAccountKey(file.clientEmail, file.privateKeyId, file.privateKey, file.projectId))
    }
}

private const val CLIENT_EMAIL = "client_email"
private const val PRIVATE_KEY = "private_key"

private val androidConfigKeys = setOf("project_info", "client", "configuration_version")
private val iosConfigKeys = listOf("GOOGLE_APP_ID", "GCM_SENDER_ID")

internal fun isAppConfigFile(text: String): Boolean {
    val json = try {
        StackJson.parseToJsonElement(text) as? JsonObject
    } catch (_: SerializationException) {
        null
    }
    return if (json == null) iosConfigKeys.any { it in text } else json.keys.any { it in androidConfigKeys } && PRIVATE_KEY !in json
}

@OptIn(ExperimentalEncodingApi::class)
private fun isReadableRsaKey(pem: String): Boolean = try {
    val body = pem.replace(pemArmor, "").filterNot(Char::isWhitespace)
    KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(Base64.decode(body)))
    true
} catch (_: GeneralSecurityException) {
    false
} catch (_: IllegalArgumentException) {
    false
}

internal val pemArmor = Regex("-----(BEGIN|END)[^-]*-----")
