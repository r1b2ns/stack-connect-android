package one.zerosixteen.stackconnect.feature.authenticator

import one.zerosixteen.stackconnect.core.model.OtpAlgorithm
import one.zerosixteen.stackconnect.core.secrets.Base32
import one.zerosixteen.stackconnect.core.secrets.NewAuthenticatorCode
import one.zerosixteen.stackconnect.feature.authenticator.imports.GoogleExport
import one.zerosixteen.stackconnect.feature.authenticator.imports.GoogleExportParts
import one.zerosixteen.stackconnect.feature.authenticator.imports.SkippedEntry
import one.zerosixteen.stackconnect.feature.authenticator.imports.SkippedEntry.Reason
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GoogleExportTest {
    private val key = ByteArray(10) { (it + 1).toByte() }

    private fun parse(payload: ByteArray) = GoogleExport.parse(googleExportLink(payload))

    @Test
    fun theSampleOfAnotherDecoderIsRead() {
        val link = "otpauth-migration://offline?data=CjEKCkhlbGxvId6tvu8SGEV4YW1wbGU6YWxpY2VAZ29vZ2xlLmNvbRoHRXhhbXBsZSABKAEwAhABGAEgACgA"

        val part = assertNotNull(GoogleExport.parse(link))

        assertEquals(listOf(NewAuthenticatorCode("Example", "alice@google.com", "JBSWY3DPEHPK3PXP")), part.codes.codes)
        assertEquals(listOf(1, 0, 0), listOf(part.total, part.index, part.exportId))
    }

    @Test
    fun everyFieldOfAnEntryIsRead() {
        val part = parse(googleEntry(key, "GitHub:dana", "", algorithm = 3, digits = 2) + googleEntry(key, "dana", "Expo", algorithm = 2))

        assertEquals(
            listOf(
                NewAuthenticatorCode("GitHub", "dana", Base32.encode(key), OtpAlgorithm.SHA512, 8),
                NewAuthenticatorCode("Expo", "dana", Base32.encode(key), OtpAlgorithm.SHA256),
            ),
            part?.codes?.codes,
        )
    }

    @Test
    fun entriesThatCannotBeUsedSayWhy() {
        val payload = googleEntry(key, "a", type = 1) + googleEntry(key, "b", type = 9) + googleEntry(key, "c", algorithm = 4) +
            googleEntry(key, "d", digits = 3) + googleEntry(ByteArray(0), "e") + googleEntry(ByteArray(0), "")

        assertEquals(
            listOf(
                SkippedEntry("a", Reason.CounterBased),
                SkippedEntry("b", Reason.Unreadable),
                SkippedEntry("c", Reason.Algorithm("MD5")),
                SkippedEntry("d", Reason.Settings),
                SkippedEntry("e", Reason.NoValidKey),
                SkippedEntry("", Reason.NoValidKey),
            ),
            parse(payload)?.codes?.skipped,
        )
    }

    @Test
    fun aNegativeExportIdAndUnknownFieldsAreFine() {
        val payload = googleEntry(key, "a") + byteArrayOf(0x10, 1) + googleExportPlace(total = 3, index = 2, id = -7) +
            byteArrayOf(0x4D, 1, 2, 3, 4) + byteArrayOf(0x52, 1, 9)

        val part = assertNotNull(parse(payload))

        assertEquals(listOf(3, 2, -7), listOf(part.total, part.index, part.exportId))
    }

    @Test
    fun everyWayToWriteBase64IsRead() {
        val payload = googleEntry(byteArrayOf(-5, -17, -66, -1, -2, -3, 0x3E, 0x3F, -8, -1), "?>?>~~dana", "Expo")
        val base64 = Base64.encode(payload)
        assertTrue("+" in base64 && "/" in base64, base64)
        val expected = parse(payload)?.codes

        listOf(base64, base64.trimEnd('='), base64.replace('+', '-').replace('/', '_'), base64.replace('+', ' ')).forEach {
            assertEquals(expected, GoogleExport.parse("otpauth-migration://offline?data=$it")?.codes, it)
        }
    }

    @Test
    fun aDamagedExportIsRefused() {
        val damaged = listOf(byteArrayOf(0x08, 0x01), byteArrayOf(0x0B), byteArrayOf(0x0A, 0x7F), byteArrayOf(0x12, 0), byteArrayOf(-1))
        damaged.forEach { assertNull(parse(it), it.toList().toString()) }
        listOf("", "?data=", "?data=%%%%", "?data=A").forEach { assertNull(GoogleExport.parse("otpauth-migration://offline$it"), it) }
        assertNull(GoogleExport.parse("otpauth://totp/a?secret=JBSWY3DPEHPK3PXP"))
    }

    @Test
    fun onlyTheLinkOfAnExportCounts() {
        assertTrue(GoogleExport.isExport(" OTPAUTH-MIGRATION://offline?data=abc"))
        assertFalse(GoogleExport.isExport("otpauth://totp/a?secret=JBSWY3DPEHPK3PXP"))
    }

    @Test
    fun partsAddUpInAnyOrder() {
        fun part(name: String, index: Int, id: Int = 5, total: Int = 2) =
            assertNotNull(parse(googleEntry(key, name) + googleExportPlace(total, index, id)))

        val one = assertNotNull(GoogleExportParts().with(part("second", 1)))
        assertEquals(listOf(1, 2), listOf(one.count, one.total))
        assertFalse(one.isComplete)
        assertEquals(one, one.with(part("second", 1)))
        assertNull(one.with(part("other", 0, id = 6)))
        assertNull(one.with(part("beyond", 2)))

        val all = assertNotNull(one.with(part("first", 0)))
        assertTrue(all.isComplete)
        assertEquals(listOf("first", "second"), all.codes.codes.map { it.accountName })
        assertFalse(GoogleExportParts().isComplete)
    }
}
