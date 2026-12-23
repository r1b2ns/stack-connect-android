package one.zerosixteen.stackconnect.core.push.relay

import kotlin.io.encoding.Base64
import kotlin.time.Clock

/** The signing keys of this device. They never leave its secure hardware. */
interface DeviceKeys {
    /** Makes a P-256 key. Throws [DeviceKeyLost] when the device cannot. */
    suspend fun create(): DevicePublicKey

    /** The DER signature (`SHA256withECDSA`) of [data]. Throws [DeviceKeyLost] when the key is gone. */
    suspend fun sign(alias: String, data: ByteArray): ByteArray

    suspend fun delete(alias: String)
}

/** [publicKey] is the SPKI DER in base64, on one line. */
class DevicePublicKey(val alias: String, val publicKey: String)

class DeviceKeyLost(cause: Throwable? = null) : Exception("The signing key is gone", cause)

/** Google's word for this copy of the app and this device. */
fun interface IntegrityTokens {
    /** A Play Integrity token that covers [nonce]. Throws [IntegrityUnavailable]. */
    suspend fun token(nonce: String): String
}

/** With [isTransient] Google Play may answer in a moment. */
class IntegrityUnavailable(val isTransient: Boolean, cause: Throwable? = null) : Exception("Play Integrity is not available", cause)

/** SHA-256 of the platform. */
expect fun sha256(data: ByteArray): ByteArray

/** The texts both sides build in the same way: see "Android" in the README of the push service. */
object DeviceProof {
    const val TIMESTAMP_HEADER = "X-Attest-Timestamp"
    const val ASSERTION_HEADER = "X-Attest-Assertion"
    const val REGISTER_PATH = "/v1/devices"
    const val ATTEST_PATH = "/v1/devices/me/attest"
    private const val VERSION = "stackconnect-integrity-v1"

    /** What the token of Google covers: this request, this key and one challenge. */
    fun nonce(path: String, environment: RelayEnvironment, challenge: String, publicKey: String, alertToken: String): String {
        val text = listOf(VERSION, "POST", path, environment.raw, challenge, publicKey, alertToken).joinToString("\n")
        return Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(sha256(text.encodeToByteArray()))
    }

    fun isSigned(method: String, path: String): Boolean = when {
        method == "GET" -> false
        method == "DELETE" && path == "/v1/devices/me" -> false
        else -> path != ATTEST_PATH
    }

    fun signedText(method: String, path: String, body: ByteArray?, timestamp: Long): ByteArray {
        val hash = sha256(body ?: ByteArray(0)).toHexString()
        return "$method\n${path.substringBefore('?')}\n$hash\n$timestamp".encodeToByteArray()
    }

    /** Good for one call: the push service takes each signature once. */
    suspend fun headers(keys: DeviceKeys, alias: String, request: RelayRequest, clock: Clock): Map<String, String> {
        val timestamp = clock.now().epochSeconds
        val signature = keys.sign(alias, signedText(request.method, request.path, request.body, timestamp))
        return mapOf(TIMESTAMP_HEADER to timestamp.toString(), ASSERTION_HEADER to Base64.encode(signature))
    }
}
