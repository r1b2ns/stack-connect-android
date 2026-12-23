package one.zerosixteen.stackconnect.core.providers.google

import java.security.KeyPairGenerator
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ServiceAccountKeyTest {
    private val email = "sa@fictional.iam.gserviceaccount.com"
    private val pem = "-----BEGIN PRIVATE KEY-----\nMIIEfake\n-----END PRIVATE KEY-----\n"

    private fun json(
        email: String? = this.email,
        key: String? = pem,
        keyId: String? = "abc123",
        projectId: String? = "fictional",
        type: String? = "service_account",
    ): String = listOf("type" to type, "client_email" to email, "private_key" to key, "private_key_id" to keyId, "project_id" to projectId)
        .filter { it.second != null }
        .joinToString(",", "{", "}") { (name, value) -> "\"$name\":\"${value?.replace("\\", "\\\\")?.replace("\n", "\\n")}\"" }

    private fun issueOf(json: String, use: ServiceAccountUse = ServiceAccountUse.GOOGLE_PLAY) =
        (use.check(json) as? ServiceAccountCheck.Invalid)?.issue

    @Test
    fun readsTheKeyAsItIs() {
        val key = assertNotNull(ServiceAccountUse.GOOGLE_PLAY.check("\n " + json(email = " $email ") + " \n").keyOrNull)
        assertEquals(ServiceAccountKey(email, "abc123", pem, "fictional"), key)
        assertEquals(pem, key.credentials.secret("any", "privateKey"))
        assertEquals("abc123", key.credentials.secret("any", "privateKeyId"))
        assertFalse("MIIE" in key.toString())
        val escapedTwice = "-----BEGIN PRIVATE KEY-----\\nMIIE\\n-----END PRIVATE KEY-----"
        assertEquals(
            escapedTwice,
            ServiceAccountUse.GOOGLE_PLAY
                .check(json(key = escapedTwice))
                .keyOrNull
                ?.privateKey,
        )
    }

    @Test
    fun typeAndProjectAreOptionalForGooglePlay() {
        assertNull(issueOf(json(type = null, projectId = " ")))
        assertNull(
            ServiceAccountUse.GOOGLE_PLAY
                .check(json(projectId = " "))
                .keyOrNull
                ?.projectId,
        )
    }

    @Test
    fun namesWhatIsWrong() {
        assertEquals(ServiceAccountIssue.Empty, issueOf(" \n"))
        listOf("not json", "{\"type\": \"service_account\", ", "[\"service_account\"]").forEach {
            assertEquals(ServiceAccountIssue.NotJson, issueOf(it), it)
        }
        assertEquals(ServiceAccountIssue.NotAServiceAccount, issueOf(json(type = "authorized_user")))
        assertEquals(ServiceAccountIssue.MissingField("client_email"), issueOf(json(email = "  ")))
        assertEquals(ServiceAccountIssue.InvalidEmail, issueOf(json(email = "nobody")))
        assertEquals(ServiceAccountIssue.MissingField("private_key_id"), issueOf(json(keyId = null)))
        assertEquals(ServiceAccountIssue.MissingField("private_key"), issueOf(json(key = null)))
    }

    @Test
    fun firebaseAlsoNeedsAProjectAndAReadableKey() {
        assertEquals(ServiceAccountIssue.MissingField("project_id"), issueOf(json(projectId = null), ServiceAccountUse.FIREBASE))
        assertEquals(ServiceAccountIssue.UnreadablePrivateKey, issueOf(json(), ServiceAccountUse.FIREBASE))
        val rsa = KeyPairGenerator
            .getInstance("RSA")
            .apply { initialize(2048) }
            .generateKeyPair()
            .private
        val real = "-----BEGIN PRIVATE KEY-----\n${Base64.encode(rsa.encoded)}\n-----END PRIVATE KEY-----\n"
        assertNull(issueOf(json(key = real, keyId = null), ServiceAccountUse.FIREBASE))
    }

    @Test
    fun recognizesTheConfigFileOfAnApp() {
        val files = listOf(
            """{"project_info":{"project_id":"x"},"client":[],"configuration_version":"1"}""",
            "<plist><dict><key>GOOGLE_APP_ID</key><string>1:2:ios:3</string></dict></plist>",
        )
        files.forEach { assertEquals(ServiceAccountIssue.AppConfigFile, issueOf(it, ServiceAccountUse.FIREBASE)) }
    }
}
