package one.zerosixteen.stackconnect.core.providers.appstore

import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CertificateRequestTest {
    /** Made for this test with a key that was thrown away. */
    private val pem =
        """
        -----BEGIN CERTIFICATE REQUEST-----
        MIIChjCCAW4CAQAwQTEeMBwGCSqGSIb3DQEJARYPYW5hQGV4YW1wbGUuY29tMRIw
        EAYDVQQDDAlBbmEgU291emExCzAJBgNVBAYTAlVTMIIBIjANBgkqhkiG9w0BAQEF
        AAOCAQ8AMIIBCgKCAQEAw/wC9BKBtzb7CYUuwnx6XA/VHy3gxcLeiFyPdGtJ7EPj
        Mli8wNxt9w4FZPK4QRgk8Uwp5bwZ9oht9W0OZzzqIJZQJCE4bZgPt5Mk0ShQ83f4
        0O0+akOIBdhzhPLITcPs0bhAcNPr1cBbBUGMjZUXsAp1jE3sZABq7RttirIQGH1D
        5KWXucwyCEUdS7rXQuMK4C6iEaNpgeibLJudkBK/L6FxceXYN0x1sZPgIqUncd/E
        FKF6jCi/hNxzqTSjoFwWjWLPKd0606lokP95sFCfHayHCZfBPGFvya15xJin2x7y
        s/idBL1UDVtbKZvN1w5AnAykC+CWsc8dJepASYjwpQIDAQABoAAwDQYJKoZIhvcN
        AQELBQADggEBADCkrQdW8tV44mu8uRIH5ISnrBAxCOjgJz7qPf3ePEiw15fMtnlV
        9s+OUAmypVKrhIJSaHYom+PDB/OXtLxwbiqVlQFPm82ZBIGnjSbxBth5wZXq4B+r
        48sn2D13QXqcEPsLAtDj3aRrZPPB6WOhoU2D5MoB3adT9Wjxqg723EgGKmNXBXX7
        WNonvLpyTBVcjEO8rXCdjqtBHze9QJiYIBvV9rrjAv/xlP3+GKlgS45AOOWg0qps
        7nweizrTSMNsu8WEhBtntd1BIj5yr7Q00CpAtFSyyvOI4fQS5umeR7wnl2EjCmrm
        ilhk6Khzfdf6q1AaXWNP6mGwEKlgdsGyAiY=
        -----END CERTIFICATE REQUEST-----
        """.trimIndent()

    @Test
    fun readsWhatKeychainAccessSaves() {
        val request = assertNotNull(CertificateRequest.parse(pem.encodeToByteArray()))
        assertEquals("Ana Souza", request.subject)
        assertEquals(2048, request.keyBits)
        assertEquals(
            pem
                .lines()
                .drop(1)
                .dropLast(1)
                .joinToString(""),
            request.content,
        )
    }

    @Test
    fun theFrameAndTheTextAreOptional() {
        val request = assertNotNull(CertificateRequest.parse(pem.encodeToByteArray()))
        assertEquals(request, CertificateRequest.parse(Base64.decode(request.content)))
        assertEquals(request, CertificateRequest.parse(request.content.encodeToByteArray()))
        assertEquals(request, CertificateRequest.parse("Requested by Ana\r\n${pem.replace("\n", "\r\n")}\r\n".encodeToByteArray()))
    }

    @Test
    fun anythingElseIsRefused() {
        val binary = Base64.decode(assertNotNull(CertificateRequest.parse(pem.encodeToByteArray())).content)
        val files = listOf(
            ByteArray(0),
            "hello".encodeToByteArray(),
            pem.replace("CERTIFICATE REQUEST", "PRIVATE KEY").encodeToByteArray(),
            binary.copyOf(binary.size / 2),
            byteArrayOf(0x30, 0x03, 0x02, 0x01, 0x00),
        )
        files.forEachIndexed { index, file -> assertNull(CertificateRequest.parse(file), "$index") }
    }
}
