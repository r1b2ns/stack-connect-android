package one.zerosixteen.stackconnect.core.push.relay

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import one.zerosixteen.stackconnect.core.testing.FixedClock
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/** Real P-256 keys, in memory. */
class MemoryDeviceKeys : DeviceKeys {
    val pairs = mutableMapOf<String, KeyPair>()
    private var count = 0

    override suspend fun create(): DevicePublicKey {
        val generator = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }
        val alias = "key-${++count}"
        val pair = generator.generateKeyPair().also { pairs[alias] = it }
        return DevicePublicKey(alias, Base64.getEncoder().encodeToString(pair.public.encoded))
    }

    override suspend fun sign(alias: String, data: ByteArray): ByteArray {
        val key = pairs[alias]?.private ?: throw DeviceKeyLost()
        return Signature.getInstance("SHA256withECDSA").run {
            initSign(key)
            update(data)
            sign()
        }
    }

    override suspend fun delete(alias: String) {
        pairs -= alias
    }
}

/**
 * Checks what a device sends as the push service does: the nonce of the Integrity token, and a signature of each change
 * that is good once. Written from the README of the push service, not from the code of the app.
 */
class RelayServer(private val clock: FixedClock) : RelayTransport {
    class Device(val ownerId: String, val id: String, val secret: String, var publicKey: String?)

    val requests = mutableListOf<RelayRequest>()
    val devices = mutableListOf<Device>()
    var isOffline = false

    /** Answers instead of [route], once each. */
    val next = ArrayDeque<RelayResponse>()

    /** The answers of the calls the server does not have. */
    var route: (RelayRequest) -> RelayResponse = { RelayResponse(200, "{}") }
    private var challenges = mutableSetOf<String>()
    private val usedSignatures = mutableSetOf<String>()
    private var count = 0

    val paths: List<String> get() = requests.map { "${it.method} ${it.path}" }

    fun json(index: Int): JsonObject = bodyOf(requests[index])

    override suspend fun send(request: RelayRequest): RelayResponse {
        requests += request
        if (isOffline) throw AppError.Offline()
        next.removeFirstOrNull()?.let { return it }
        return when (request.path) {
            "/v1/attest/challenge" -> RelayResponse(200, """{"challenge":"${"challenge-${++count}".also { challenges += it }}"}""")
            "/v1/devices" -> register(request)
            else -> authorized(request)
        }
    }

    private fun register(request: RelayRequest): RelayResponse {
        val body = bodyOf(request)
        val environment = body.getValue("environment").jsonPrimitive.content
        val attestation = body["attestation"]?.jsonObject
        if (environment == "production" && attestation == null) return refused("attest_required")
        val token = body["alertToken"]?.jsonPrimitive?.content.orEmpty()
        val key = attestation?.let { proof -> accept(proof, "/v1/devices", environment, token) ?: return refused("attest_invalid") }
        val number = devices.size + 1
        val device = Device("owner-$number", "device-$number", "secret-$number", key).also { devices += it }
        return RelayResponse(201, """{"ownerId":"${device.ownerId}","deviceId":"${device.id}","deviceSecret":"${device.secret}"}""")
    }

    private fun authorized(request: RelayRequest): RelayResponse {
        val secret = request.headers["Authorization"]?.removePrefix("Bearer ")
        val device = devices.find { it.secret == secret } ?: return RelayResponse(401, """{"error":"unauthorized"}""")
        if (request.path == "/v1/devices/me/attest") {
            val accepted = accept(bodyOf(request), request.path, "production", "")
            device.publicKey = accepted ?: device.publicKey
            return if (accepted == null) refused("attest_invalid") else RelayResponse(200, """{"attested":true}""")
        }
        val isChange = request.method != "GET" && !(request.method == "DELETE" && request.path == "/v1/devices/me")
        val key = device.publicKey
        val isProven = !isChange || key == null || isSignedBy(key, request)
        return if (isProven) route(request) else refused("attest_required")
    }

    private fun accept(proof: JsonObject, path: String, environment: String, alertToken: String): String? {
        val challenge = proof.getValue("challenge").jsonPrimitive.content
        val publicKey = proof.getValue("publicKey").jsonPrimitive.content
        val text = "stackconnect-integrity-v1\nPOST\n$path\n$environment\n$challenge\n$publicKey\n$alertToken"
        val digest = MessageDigest.getInstance("SHA-256").digest(text.encodeToByteArray())
        val nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
        val isGood = proof.getValue("integrityToken").jsonPrimitive.content == "token for $nonce" && challenges.remove(challenge)
        return publicKey.takeIf { isGood }
    }

    private fun isSignedBy(publicKey: String, request: RelayRequest): Boolean {
        val timestamp = request.headers["X-Attest-Timestamp"] ?: return false
        val assertion = request.headers["X-Attest-Assertion"] ?: return false
        if (timestamp.toLong() != clock.now().epochSeconds || !usedSignatures.add(assertion)) return false
        val hash = MessageDigest
            .getInstance("SHA-256")
            .digest(request.body ?: ByteArray(0))
            .joinToString("") { "%02x".format(it) }
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(publicKey)))
        return Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            update("${request.method}\n${request.path}\n$hash\n$timestamp".encodeToByteArray())
            verify(Base64.getDecoder().decode(assertion))
        }
    }

    private fun refused(reason: String) = RelayResponse(401, """{"error":"$reason"}""")

    private fun bodyOf(request: RelayRequest) = StackJson.parseToJsonElement(request.body!!.decodeToString()).jsonObject
}

class RelayFixture(environment: RelayEnvironment = RelayEnvironment.SANDBOX) {
    val clock = FixedClock()
    val server = RelayServer(clock)
    val keys = MemoryDeviceKeys()
    val preferences = FakePreferenceStore()
    val secrets = FakeSecretStore()
    val store = RelayStore(secrets, preferences)
    var integrity: suspend (String) -> String = { "token for $it" }
    val client = RelayClient(RelayParts(server, store, environment, keys, { integrity(it) }, clock))
}
