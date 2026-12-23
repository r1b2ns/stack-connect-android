package one.zerosixteen.stackconnect.feature.authenticator.imports

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.no_two_factor_codes_were_found_in_this
import one.zerosixteen.stackconnect.core.resources.this_export_is_encrypted_in_bitwarden
import one.zerosixteen.stackconnect.core.resources.this_file_isnt_a_bitwarden_export
import one.zerosixteen.stackconnect.core.secrets.Base32
import one.zerosixteen.stackconnect.core.secrets.NewAuthenticatorCode
import one.zerosixteen.stackconnect.feature.authenticator.imports.SkippedEntry.Reason

/** An unencrypted export of a Bitwarden vault. Only the logins with a two-factor code matter; passwords are not read. */
internal object BitwardenExport {
    sealed interface Result {
        class Found(val codes: ImportedCodes) : Result

        enum class Problem(val text: UiText) : Result {
            ENCRYPTED(UiText.of(Res.string.this_export_is_encrypted_in_bitwarden)),
            OTHER_FILE(UiText.of(Res.string.this_file_isnt_a_bitwarden_export)),
            NO_CODES(UiText.of(Res.string.no_two_factor_codes_were_found_in_this)),
        }
    }

    /** JSON when it starts with `{`, else CSV. */
    fun parse(file: ByteArray): Result {
        val text = try {
            file.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF").trim()
        } catch (_: CharacterCodingException) {
            return Result.Problem.OTHER_FILE
        }
        return if (text.startsWith('{')) json(text) else csv(text)
    }

    private fun json(text: String): Result {
        val root = try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (_: SerializationException) {
            null
        }
        val items = root?.get("items") as? JsonArray
        return when {
            root == null -> Result.Problem.OTHER_FILE

            root["encrypted"].isTrue() || root["passwordProtected"].isTrue() -> Result.Problem.ENCRYPTED

            items == null -> Result.Problem.OTHER_FILE

            else -> found(
                items.filterIsInstance<JsonObject>().map { item ->
                    val login = item["login"] as? JsonObject
                    entry(login?.get("totp").text(), item["name"].text(), login?.get("username").text())
                },
            )
        }
    }

    private fun JsonElement?.isTrue(): Boolean = (this as? JsonPrimitive)?.booleanOrNull == true

    private fun JsonElement?.text(): String = (this as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()

    private fun csv(text: String): Result {
        val rows = csvRows(text)
        val header = rows.firstOrNull().orEmpty().map { it.trim().lowercase() }
        val code = header.indexOf("login_totp")
        if (code < 0) return Result.Problem.OTHER_FILE
        val name = header.indexOf("name")
        val username = header.indexOf("login_username")
        return found(
            rows.drop(1).map { row ->
                entry(row.getOrNull(code).orEmpty(), row.getOrNull(name).orEmpty(), row.getOrNull(username).orEmpty())
            },
        )
    }

    private fun found(entries: List<ImportedCodes>): Result {
        val all = ImportedCodes(entries.flatMap { it.codes }, entries.flatMap { it.skipped })
        return if (all.isEmpty) Result.Problem.NO_CODES else Result.Found(all)
    }

    /** Nothing at all for a login without a code. */
    private fun entry(value: String, itemName: String, itemUsername: String): ImportedCodes {
        val code = value.trim()
        val name = itemName.trim()
        val username = itemUsername.trim()

        fun skipped(reason: Reason) = ImportedCodes(skipped = listOf(SkippedEntry(name.ifEmpty { username }, reason)))
        return when {
            code.isEmpty() -> ImportedCodes()

            code.startsWith("steam://", ignoreCase = true) -> skipped(Reason.Steam)

            code.startsWith("otpauth://", ignoreCase = true) -> when (val link = OtpAuthLink.parse(code)) {
                is OtpAuthLink.Refused -> {
                    skipped(link.reason)
                }

                is OtpAuthLink.Code -> {
                    val found = link.code
                    ImportedCodes(
                        listOf(found.copy(issuer = found.issuer.ifEmpty { name }, accountName = found.accountName.ifEmpty { username })),
                    )
                }
            }

            "://" in code -> skipped(Reason.Unreadable)

            Base32.decodeOrNull(code) == null -> skipped(Reason.NoValidKey)

            else -> ImportedCodes(listOf(NewAuthenticatorCode(name, username, Base32.normalized(code))))
        }
    }

    private val OtpAuthLink.Refused.reason: Reason
        get() = when (problem) {
            OtpAuthLink.Problem.COUNTER_BASED -> Reason.CounterBased
            OtpAuthLink.Problem.NO_VALID_KEY -> Reason.NoValidKey
            OtpAuthLink.Problem.ALGORITHM -> Reason.Algorithm(algorithm.orEmpty())
            OtpAuthLink.Problem.SETTINGS -> Reason.Settings
            OtpAuthLink.Problem.NOT_A_SETUP_CODE, OtpAuthLink.Problem.OTHER_TYPE -> Reason.Unreadable
        }
}
