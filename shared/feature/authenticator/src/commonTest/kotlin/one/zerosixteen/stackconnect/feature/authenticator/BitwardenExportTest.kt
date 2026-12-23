package one.zerosixteen.stackconnect.feature.authenticator

import one.zerosixteen.stackconnect.core.model.OtpAlgorithm
import one.zerosixteen.stackconnect.core.secrets.NewAuthenticatorCode
import one.zerosixteen.stackconnect.feature.authenticator.imports.BitwardenExport
import one.zerosixteen.stackconnect.feature.authenticator.imports.BitwardenExport.Result
import one.zerosixteen.stackconnect.feature.authenticator.imports.SkippedEntry
import one.zerosixteen.stackconnect.feature.authenticator.imports.SkippedEntry.Reason
import one.zerosixteen.stackconnect.feature.authenticator.imports.csvRows
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class BitwardenExportTest {
    private val key = "JBSWY3DPEHPK3PXP"

    private fun parse(text: String) = BitwardenExport.parse(text.encodeToByteArray())

    private fun found(text: String) = assertIs<Result.Found>(parse(text)).codes

    @Test
    fun theCodesOfAJsonExport() {
        val codes = found(
            """
            { "encrypted": false, "items": [
              { "type": 1, "name": "Shop", "login": { "username": "dana", "password": "hunter2",
                "totp": "otpauth://totp/Store:dana@example.com?secret=$key&issuer=Store&algorithm=SHA256&digits=8&period=60" } },
              { "name": "GitHub", "login": { "username": "dana", "totp": "jbsw y3dp ehpk 3pxp" } },
              { "name": "No names in the link", "login": { "username": "dana", "totp": "otpauth://totp/?secret=$key" } },
              { "name": "No code", "login": { "username": "dana", "totp": null } },
              { "name": "A note" }
            ] }
            """,
        )

        assertEquals(
            listOf(
                NewAuthenticatorCode("Store", "dana@example.com", key, OtpAlgorithm.SHA256, 8, 60),
                NewAuthenticatorCode("GitHub", "dana", key),
                NewAuthenticatorCode("No names in the link", "dana", key),
            ),
            codes.codes,
        )
        assertEquals(emptyList(), codes.skipped)
    }

    @Test
    fun theCodesOfACsvExport() {
        val codes = found(
            "\uFEFFfolder,favorite,type,Name,notes,fields,reprompt,login_uri,login_username,login_password,LOGIN_TOTP\r\n" +
                ",,login,\"Expo, Inc \"\"Dev\"\"\",\"two\nlines\",,0,,dana,,$key\r\n" +
                ",,login,Nothing,,,0,,dana,,\r\n",
        )

        assertEquals(listOf(NewAuthenticatorCode("Expo, Inc \"Dev\"", "dana", key)), codes.codes)
    }

    @Test
    fun entriesThatCannotBeUsedSayWhy() {
        fun item(name: String, totp: String, username: String = "") =
            """{ "name": "$name", "login": { "username": "$username", "totp": "$totp" } }"""

        val items = listOf(
            item("Games", "steam://ABCDEF"),
            item("Counter", "otpauth://hotp/a?secret=$key"),
            item("Old", "otpauth://totp/a?secret=$key&algorithm=MD5"),
            item("Seven", "otpauth://totp/a?secret=$key&digits=7"),
            item("", "otpauth://totp/a?issuer=x", "lonely"),
            item("Bad key", "not a key!"),
            item("Link", "https://example.com"),
        )

        assertEquals(
            listOf(
                SkippedEntry("Games", Reason.Steam),
                SkippedEntry("Counter", Reason.CounterBased),
                SkippedEntry("Old", Reason.Algorithm("MD5")),
                SkippedEntry("Seven", Reason.Settings),
                SkippedEntry("lonely", Reason.NoValidKey),
                SkippedEntry("Bad key", Reason.NoValidKey),
                SkippedEntry("Link", Reason.Unreadable),
            ),
            found("""{ "items": ${items.joinToString(",", "[", "]")} }""").skipped,
        )
    }

    @Test
    fun anEncryptedExportIsRefused() {
        assertEquals(Result.Problem.ENCRYPTED, parse("""{ "encrypted": true, "data": "x" }"""))
        assertEquals(Result.Problem.ENCRYPTED, parse("""{ "encrypted": false, "passwordProtected": true, "items": [] }"""))
    }

    @Test
    fun anotherFileIsRefused() {
        listOf("", "{", "{}", """{ "items": 3 }""", "[]", "name,password\na,b", "%PDF-1.7").forEach {
            assertEquals(Result.Problem.OTHER_FILE, parse(it), it)
        }
        assertEquals(Result.Problem.OTHER_FILE, BitwardenExport.parse(byteArrayOf(-1, -2, -3)))
    }

    @Test
    fun anExportWithoutCodesSaysSo() {
        assertEquals(Result.Problem.NO_CODES, parse("""{ "items": [ { "name": "A note" } ] }"""))
        assertEquals(Result.Problem.NO_CODES, parse("name,login_totp\nGitHub,\n"))
    }

    @Test
    fun csvFieldsCanHoldAnything() {
        assertEquals(
            listOf(listOf("a", "b,\"c\"\r\nd", ""), listOf("5\" disk", "", "é")),
            csvRows("a,\"b,\"\"c\"\"\r\nd\",\n\n5\" disk,,é"),
        )
    }
}
