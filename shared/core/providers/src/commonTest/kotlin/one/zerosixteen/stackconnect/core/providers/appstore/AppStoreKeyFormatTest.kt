package one.zerosixteen.stackconnect.core.providers.appstore

import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppStoreKeyFormatTest {
    private val issuer = "69a6de7f-1234-47e3-e053-5b8c7c11a4d1"
    private val keyId = "ABC1234567"
    private val body = newKey("secp256r1")
    private val pem = pem(body)

    private fun newKey(curve: String): String =
        Base64.encode(
            KeyPairGenerator
                .getInstance("EC")
                .apply { initialize(ECGenParameterSpec(curve)) }
                .generateKeyPair()
                .private.encoded,
        )

    private fun pem(body: String) =
        "-----BEGIN PRIVATE KEY-----\n${body.chunked(64).joinToString("\n")}\n-----END PRIVATE KEY-----"

    private fun fieldOf(type: AppStoreKeyType, issuer: String, keyId: String, key: String = pem) =
        AppStoreKeyFormat.issue(type, issuer, keyId, key)?.field

    @Test
    fun keyIdsHaveEightToTwentyCapitalsAndDigits() {
        listOf("ABCD1234", keyId, "QWER12TYUI34", "A1".repeat(10)).forEach { assertTrue(AppStoreKeyFormat.isValidKeyId(it), it) }
        listOf("ABC1234", "A1".repeat(10) + "B", "abc1234567", "ABC-234567", "ÄBC1234567").forEach {
            assertFalse(AppStoreKeyFormat.isValidKeyId(it), it)
        }
        assertEquals(keyId, AppStoreKeyFormat.normalizedId("\u200BABC12\u200D34567\u00A0\r\n"))
    }

    @Test
    fun acceptsAKeyHoweverItWasPasted() {
        listOf(pem, body, pem.replace("\n", "\r\n") + "\r\n", "\uFEFF" + pem.replace("\n", "\n\u200B ")).forEach {
            assertTrue(AppStoreKeyFormat.isValidPrivateKey(it))
            assertEquals(body, AppStoreKeyFormat.normalizedPrivateKey(it))
        }
    }

    @Test
    fun refusesWhatIsNotAP256Key() {
        val curve = "secp384r1"
        listOf(
            "",
            "pk",
            pem("not base64 at all!"),
            Base64.encode(ByteArray(138) { 7 }),
            "{\"type\":\"service_account\"}",
            newKey(curve),
        ).forEach {
            assertFalse(AppStoreKeyFormat.isValidPrivateKey(it), it)
        }
    }

    @Test
    fun aGoodFormHasNoIssue() {
        assertNull(fieldOf(AppStoreKeyType.TEAM, issuer.uppercase() + "\n", " $keyId\u200B"))
        assertNull(fieldOf(AppStoreKeyType.INDIVIDUAL, "", "QWER12TYUI34"))
        assertNull(fieldOf(AppStoreKeyType.INDIVIDUAL, "anything", keyId))
    }

    @Test
    fun pointsAtTheFieldToFix() {
        assertEquals(AppStoreKeyField.ISSUER_ID, fieldOf(AppStoreKeyType.TEAM, "my-team", keyId))
        assertEquals(AppStoreKeyField.ISSUER_ID, fieldOf(AppStoreKeyType.TEAM, " ", keyId))
        assertEquals(AppStoreKeyField.SWAPPED_IDS, fieldOf(AppStoreKeyType.TEAM, keyId, ""))
        assertEquals(AppStoreKeyField.SWAPPED_IDS, fieldOf(AppStoreKeyType.TEAM, keyId, issuer))
        assertEquals(AppStoreKeyField.KEY_ID, fieldOf(AppStoreKeyType.INDIVIDUAL, "", issuer))
        assertEquals(AppStoreKeyField.KEY_ID, fieldOf(AppStoreKeyType.TEAM, issuer, "abc1234567"))
        assertEquals(AppStoreKeyField.KEY_ID, fieldOf(AppStoreKeyType.TEAM, issuer, "  "))
        assertEquals(AppStoreKeyField.PRIVATE_KEY, fieldOf(AppStoreKeyType.TEAM, issuer, keyId, "pk"))
        assertEquals(AppStoreKeyField.PRIVATE_KEY, fieldOf(AppStoreKeyType.TEAM, issuer, keyId, pem("")))
    }

    @Test
    fun readsTheKeyIdFromTheFileName() {
        listOf("AuthKey_ABC1234567.p8", "AuthKey_ABC1234567 (1).p8", "AuthKey_ABC1234567-2.p8", "authkey_ABC1234567.P8").forEach {
            assertEquals(keyId, AppStoreKeyFormat.keyIdFromFileName(it), it)
        }
        listOf("key.p8", "AuthKey_ABC123.p8", "AuthKey_abc1234567.p8", "AuthKey_ABC1234567.json", "MyAuthKey_ABC1234567.p8").forEach {
            assertNull(AppStoreKeyFormat.keyIdFromFileName(it), it)
        }
    }
}
