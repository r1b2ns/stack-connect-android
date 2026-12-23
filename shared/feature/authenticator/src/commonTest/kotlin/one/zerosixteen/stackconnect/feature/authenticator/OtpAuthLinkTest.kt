package one.zerosixteen.stackconnect.feature.authenticator

import one.zerosixteen.stackconnect.core.model.OtpAlgorithm
import one.zerosixteen.stackconnect.core.secrets.NewAuthenticatorCode
import one.zerosixteen.stackconnect.feature.authenticator.imports.OtpAuthLink
import one.zerosixteen.stackconnect.feature.authenticator.imports.OtpAuthLink.Problem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class OtpAuthLinkTest {
    private val key = "JBSWY3DPEHPK3PXP"

    private fun code(link: String) = assertIs<OtpAuthLink.Code>(OtpAuthLink.parse(link)).code

    private fun problem(link: String) = assertIs<OtpAuthLink.Refused>(OtpAuthLink.parse(link)).problem

    @Test
    fun everyParameterIsRead() {
        assertEquals(
            NewAuthenticatorCode("Example Co", "dana@example.com", key, OtpAlgorithm.SHA256, 8, 60),
            code("otpauth://totp/Example%20Co:dana@example.com?secret=$key&issuer=Example%20Co&algorithm=SHA256&digits=8&period=60"),
        )
    }

    @Test
    fun whatIsMissingHasADefault() {
        assertEquals(NewAuthenticatorCode("", "dana@example.com", key), code("otpauth://totp/dana@example.com?secret=$key"))
        assertEquals(NewAuthenticatorCode("Expo", "dana", key), code("otpauth://totp/Expo:dana?secret=$key"))
    }

    @Test
    fun theIssuerWinsOverThePrefix() {
        assertEquals("GitHub", code("otpauth://totp/Old%20Name:dana?secret=$key&issuer=GitHub").issuer)
        assertEquals("Old Name", code("otpauth://totp/Old%20Name:dana?secret=$key&issuer=%20").issuer)
    }

    @Test
    fun namesAreDecodedAndKeysNormalized() {
        assertEquals(
            NewAuthenticatorCode("Café & Co", "josé+dev@example.com", key),
            code(
                "otpauth://totp/Caf%C3%A9%20%26%20Co%3Ajos%C3%A9%2Bdev%40example.com?secret=jbsw-y3dp%20ehpk3pxp&issuer=Caf%C3%A9%20%26%20Co",
            ),
        )
        assertEquals("a+b", code("otpauth://totp/a+b?secret=$key").accountName)
    }

    @Test
    fun spacesCaseAndRepeatedParametersAreAccepted() {
        assertEquals(NewAuthenticatorCode("My Service", "me", key), code(" OTPAUTH://TOTP/My Service: me?SECRET=$key&secret=AAAA\n"))
        assertEquals(OtpAlgorithm.SHA512, code("otpauth://totp/a?secret=$key&algorithm=sha-512").algorithm)
    }

    @Test
    fun aLinkWithoutAUsableKeyIsRefused() {
        listOf("?issuer=GitHub", "?secret=", "?secret=NOT-BASE32-1890", "?secret=A", "").forEach {
            assertEquals(Problem.NO_VALID_KEY, problem("otpauth://totp/GitHub:dana$it"), it)
        }
    }

    @Test
    fun otherTypesAreRefused() {
        assertEquals(Problem.COUNTER_BASED, problem("otpauth://hotp/GitHub:dana?secret=$key&counter=0"))
        assertEquals(Problem.OTHER_TYPE, problem("otpauth://other/GitHub:dana?secret=$key"))
        assertEquals(Problem.COUNTER_BASED.text, Problem.OTHER_TYPE.text)
    }

    @Test
    fun whatIsNoSetupCodeIsRefused() {
        listOf("https://example.com", "otpauth-migration://offline?data=abc", "just text", "", "otpauth://").forEach {
            assertEquals(Problem.NOT_A_SETUP_CODE, problem(it), it)
        }
    }

    @Test
    fun unsupportedSettingsAreRefused() {
        assertEquals(OtpAuthLink.Refused(Problem.ALGORITHM, "MD5"), OtpAuthLink.parse("otpauth://totp/a?secret=$key&algorithm=md5"))
        listOf("digits=7", "digits=six", "period=0", "period=301", "period=soon").forEach {
            assertEquals(Problem.SETTINGS, problem("otpauth://totp/a?secret=$key&$it"), it)
        }
    }

    @Test
    fun aCodeNeverPrintsItsKey() {
        assertEquals(false, key in code("otpauth://totp/a?secret=$key").toString())
    }
}
