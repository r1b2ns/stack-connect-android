package one.zerosixteen.stackconnect.core.providers.appstore

import one.zerosixteen.stackconnect.core.providers.google.pemArmor
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.enter_the_issuer_id_shown_at_the_top_of
import one.zerosixteen.stackconnect.core.resources.enter_the_key_id_shown_next_to_your_key
import one.zerosixteen.stackconnect.core.resources.paste_or_import_the_p8_private_key_file
import one.zerosixteen.stackconnect.core.resources.thats_an_issuer_id_not_a_key_id_copy_the
import one.zerosixteen.stackconnect.core.resources.the_issuer_id_and_key_id_look_swapped
import one.zerosixteen.stackconnect.core.resources.the_issuer_id_isnt_valid_copy_it_from
import one.zerosixteen.stackconnect.core.resources.the_key_id_isnt_valid_copy_it_from_the
import one.zerosixteen.stackconnect.core.resources.the_private_key_isnt_a_valid_app_store
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.interfaces.ECPrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import kotlin.io.encoding.Base64

enum class AppStoreKeyType { TEAM, INDIVIDUAL }

/** The field to point at. [raw] goes to analytics. */
enum class AppStoreKeyField(val raw: String) {
    ISSUER_ID("issuer_id"),
    KEY_ID("key_id"),
    PRIVATE_KEY("private_key"),

    /** Each of the two ids is in the field of the other. */
    SWAPPED_IDS("swapped_ids"),
}

data class AppStoreKeyIssue(val field: AppStoreKeyField, val text: UiText)

/** Checks an App Store Connect API key before Apple is asked, and cleans what was pasted. */
object AppStoreKeyFormat {
    private val invisible = ('\u200B'..'\u200F') + ('\u2060'..'\u2064') + listOf('\u00A0', '\u00AD', '\u180E', '\uFEFF')
    private val uuid = Regex("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")
    private val anyKeyId = Regex("[A-Za-z0-9]{8,20}")
    private val keyId = Regex("[A-Z0-9]{8,20}")

    // Browsers number a second download: `AuthKey_XXXXXXXXXX (1).p8`.
    private val fileName = Regex("""AuthKey_([A-Z0-9]{8,20})(?:\s*\(\d+\)|[-_ ]\d+)?\.p8""", RegexOption.IGNORE_CASE)
    private const val P256_BITS = 256

    fun normalizedId(text: String): String = text.filterNot { it in invisible }.trim()

    /** The Base64 of the key alone, without the PEM armor. */
    fun normalizedPrivateKey(text: String): String =
        text.filterNot { it in invisible }.replace(pemArmor, "").filterNot(Char::isWhitespace)

    fun isValidKeyId(text: String): Boolean = keyId.matches(text)

    fun isValidPrivateKey(text: String): Boolean = try {
        val key = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(Base64.decode(normalizedPrivateKey(text))))
        (key as ECPrivateKey)
            .params.curve.field.fieldSize == P256_BITS
    } catch (_: GeneralSecurityException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }

    /** The Key ID Apple writes in the name of the file. */
    fun keyIdFromFileName(name: String): String? = fileName
        .matchEntire(normalizedId(name))
        ?.groupValues
        ?.get(1)
        ?.takeIf(::isValidKeyId)

    /** The first thing to fix, `null` when Apple can be asked. */
    fun issue(type: AppStoreKeyType, issuerId: String, keyId: String, privateKey: String): AppStoreKeyIssue? =
        idIssue(type, normalizedId(issuerId), normalizedId(keyId)) ?: when {
            normalizedPrivateKey(privateKey).isEmpty() -> {
                AppStoreKeyIssue(AppStoreKeyField.PRIVATE_KEY, UiText.of(Res.string.paste_or_import_the_p8_private_key_file))
            }

            !isValidPrivateKey(privateKey) -> {
                AppStoreKeyIssue(
                    AppStoreKeyField.PRIVATE_KEY,
                    UiText.of(Res.string.the_private_key_isnt_a_valid_app_store),
                )
            }

            else -> {
                null
            }
        }

    private fun idIssue(type: AppStoreKeyType, issuer: String, key: String): AppStoreKeyIssue? =
        (if (type == AppStoreKeyType.TEAM) issuerIssue(issuer, key) else issuerInKeyId(key)) ?: when {
            key.isEmpty() -> AppStoreKeyIssue(
                AppStoreKeyField.KEY_ID,
                UiText.of(Res.string.enter_the_key_id_shown_next_to_your_key),
            )

            !isValidKeyId(key) -> AppStoreKeyIssue(
                AppStoreKeyField.KEY_ID,
                UiText.of(Res.string.the_key_id_isnt_valid_copy_it_from_the),
            )

            else -> null
        }

    private fun issuerIssue(issuer: String, key: String): AppStoreKeyIssue? = when {
        uuid.matches(key) || anyKeyId.matches(issuer) -> AppStoreKeyIssue(
            AppStoreKeyField.SWAPPED_IDS,
            UiText.of(Res.string.the_issuer_id_and_key_id_look_swapped),
        )

        issuer.isEmpty() -> AppStoreKeyIssue(
            AppStoreKeyField.ISSUER_ID,
            UiText.of(Res.string.enter_the_issuer_id_shown_at_the_top_of),
        )

        !uuid.matches(issuer) -> AppStoreKeyIssue(
            AppStoreKeyField.ISSUER_ID,
            UiText.of(Res.string.the_issuer_id_isnt_valid_copy_it_from),
        )

        else -> null
    }

    private fun issuerInKeyId(key: String): AppStoreKeyIssue? = if (!uuid.matches(key)) {
        null
    } else {
        AppStoreKeyIssue(
            AppStoreKeyField.KEY_ID,
            UiText.of(Res.string.thats_an_issuer_id_not_a_key_id_copy_the),
        )
    }
}
