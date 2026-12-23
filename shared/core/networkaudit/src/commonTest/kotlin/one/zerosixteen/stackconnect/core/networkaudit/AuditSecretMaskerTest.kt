package one.zerosixteen.stackconnect.core.networkaudit

import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class AuditSecretMaskerTest {
    private fun jwt(payload: String): String {
        val encoder = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
        return listOf("""{"alg":"ES256"}""", payload, "signature").joinToString(".") { encoder.encode(it.encodeToByteArray()) }
    }

    @Test
    fun authorizationKeepsItsSchemeAndAShortPreview() {
        val header = AuditSecretMasker.maskHeader("Authorization", "Bearer abcdef123456")
        assertEquals("Bearer [MASKED]", header.value)
        assertEquals("Bearer abcdef••••••••", header.maskedPreview)
        assertTrue(header.isSecret)
    }

    @Test
    fun cookiesKeepTheirNames() {
        assertEquals("a=[MASKED]; b=[MASKED]", AuditSecretMasker.maskHeader("Cookie", "a=1; b=2").value)
        assertEquals("s=[MASKED]; Path=/; Secure", AuditSecretMasker.maskHeader("Set-Cookie", "s=1; Path=/; Secure").value)
    }

    @Test
    fun unknownHeadersAreSecretByTheirName() {
        listOf("X-Attest-Assertion", "X-Session-Thing", "X-Firebase-AppCheck", "Private-Token", "scnt").forEach {
            assertEquals("[MASKED]", AuditSecretMasker.maskHeader(it, "value").value, it)
        }
        assertFalse(AuditSecretMasker.maskHeader("Accept", "json").isSecret)
    }

    @Test
    fun urlsLoseTheirSecretParametersOnly() {
        assertEquals(
            "https://user:MASKED@example.com/a?key=[MASKED]&page=2&access%5Ftoken=[MASKED]#top",
            AuditSecretMasker.maskUrl("https://user:pass@example.com/a?key=1&page=2&access%5Ftoken=3#top"),
        )
    }

    @Test
    fun jsonIsMaskedByFieldAndSorted() {
        val masked = AuditSecretMasker.maskBody("""{"z":1,"private_key":"x","key":"kept","a":{"idToken":"y"}}""".encodeToByteArray(), null)
        assertEquals(
            "{\n  \"a\": {\n    \"idToken\": \"[MASKED]\"\n  },\n  \"key\": \"kept\",\n  \"private_key\": \"[MASKED]\",\n  \"z\": 1\n}",
            masked,
        )
    }

    @Test
    fun theAppleSignInFieldsAreOnlySecretWhereAsked() {
        val body = """{"a":"1","securityCode":{"code":"123456"}}""".encodeToByteArray()
        assertTrue("123456" in AuditSecretMasker.maskBody(body, "application/json").orEmpty())
        val masked = AuditSecretMasker.maskBody(body, "application/json", AuditSecretMasker.appleSignInFields).orEmpty()
        assertFalse("123456" in masked)
        assertFalse("\"1\"" in masked)
    }

    @Test
    fun formsAreMaskedLikeAQuery() {
        assertEquals(
            "grant_type=x&assertion=[MASKED]",
            AuditSecretMasker.maskBody("grant_type=x&assertion=abc".encodeToByteArray(), "application/x-www-form-urlencoded"),
        )
        assertEquals("a=1&token=[MASKED]", AuditSecretMasker.maskBody("a=1&token=abc".encodeToByteArray(), null))
    }

    @Test
    fun secretsAreFoundInAnyText() {
        val text = "k -----BEGIN PRIVATE KEY-----\\nABC\\n-----END PRIVATE KEY----- " +
            "${jwt("{}").let { "eyJhbGciOiJ.eyJhdWQiOiJ.sig" }} ya29.abcdefghijkl 1//abcdefghijklmnopqrstuv AIza${"x".repeat(35)}"
        assertEquals("k [MASKED] [MASKED] [MASKED] [MASKED] [MASKED]", AuditSecretMasker.maskFreeText(text))
    }

    @Test
    fun tokensOfCodeHostsAreFoundInAnyText() {
        val token = "a1".repeat(18)
        listOf("ghp_$token", "gho_$token", "ghs_$token", "github_pat_${token}_$token", "glpat-$token").forEach {
            assertEquals("a [MASKED]!", AuditSecretMasker.maskFreeText("a $it!"), it)
        }
    }

    @Test
    fun addressesLoseTheirSecretsWhereverTheyAre() {
        val signed = "https://files.example.com/a.zip?page=1&X-Amz-Signature=abc&sig=def"
        val masked = "https://files.example.com/a.zip?page=1&X-Amz-Signature=[MASKED]&sig=[MASKED]"
        assertEquals(masked, AuditSecretMasker.maskHeader("Location", signed).value)
        assertEquals("<$masked>; rel=\"next\"", AuditSecretMasker.maskHeader("Link", "<$signed>; rel=\"next\"").value)
        assertEquals("{\n  \"url\": \"$masked\"\n}", AuditSecretMasker.maskBody("""{"url":"$signed"}""".encodeToByteArray(), null))
        assertEquals("see $masked", AuditSecretMasker.maskBody("see $signed".encodeToByteArray(), "text/plain"))
        assertEquals("https://MASKED@git.example.com/a.git", AuditSecretMasker.maskUrl("https://abcdef@git.example.com/a.git"))
        assertEquals("app://done#state=1&access_token=[MASKED]", AuditSecretMasker.maskUrl("app://done#state=1&access_token=x"))
        assertEquals("https://a.example/@dana?q=me@b", AuditSecretMasker.maskUrl("https://a.example/@dana?q=me@b"))
    }

    @Test
    fun jsonThatCannotBeReadIsStillMasked() {
        val cut = """{"name":"app","private_key":"abc\"def","n":1,"token": 12,"client_secret":"never-en"""
        assertEquals(
            """{"name":"app","private_key":"[MASKED]","n":1,"token": "[MASKED]","client_secret":"[MASKED]"""",
            AuditSecretMasker.maskBody(cut.encodeToByteArray(), "application/json"),
        )
        val lines = """{"password":"one"}""" + "\n" + """{"password":"two"}"""
        assertFalse("one" in AuditSecretMasker.maskBody(lines.encodeToByteArray(), "application/x-ndjson").orEmpty())
    }

    @Test
    fun hugeAndDeepBodiesDoNotFillTheStack() {
        val deep = "[".repeat(100_000) + """{"password":"hidden"}"""
        assertFalse("hidden" in AuditSecretMasker.maskBody(deep.encodeToByteArray(), "application/json").orEmpty())
        val escapes = """{"password":"${"\\n".repeat(200_000)}"""
        assertEquals("""{"password":"[MASKED]"""", AuditSecretMasker.maskBody(escapes.encodeToByteArray(), "application/json"))
        val form = (1..50_000).joinToString("&") { "a$it=1" } + "&token=hidden"
        assertFalse("hidden" in AuditSecretMasker.maskBody(form.encodeToByteArray(), null).orEmpty())
    }

    @Test
    fun binaryIsNotText() {
        assertNull(AuditSecretMasker.maskBody(byteArrayOf(0, 1, 2), null))
        assertNull(AuditSecretMasker.maskBody(byteArrayOf(0xC3.toByte(), 0x28), "text/plain"))
    }

    @Test
    fun anAppStoreConnectTokenTellsItsExpiry() {
        val credential = AuditSecretMasker.credential("Bearer ${jwt("""{"aud":"appstoreconnect-v1","exp":1800000000}""")}")
        assertEquals(AuditCredential(AuditCredentialKind.APP_STORE_CONNECT_JWT, Instant.fromEpochSeconds(1_800_000_000)), credential)
        assertEquals(AuditCredentialKind.OTHER, AuditSecretMasker.credential("Bearer ${jwt("""{"aud":["other"]}""")}").kind)
        assertEquals(AuditCredentialKind.OTHER, AuditSecretMasker.credential("Basic abc").kind)
    }
}
