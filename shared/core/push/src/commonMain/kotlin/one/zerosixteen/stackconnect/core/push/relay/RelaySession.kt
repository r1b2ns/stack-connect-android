package one.zerosixteen.stackconnect.core.push.relay

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.model.StackJson
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/** What a [RelaySession] works with. */
class RelayParts(
    /** `null`: this build has no push service. */
    val transport: RelayTransport?,
    val store: RelayStore,
    val environment: RelayEnvironment,
    val keys: DeviceKeys,
    val integrity: IntegrityTokens,
    val clock: Clock,
)

/** Signs in, proves the device and calls. A device the push service forgot registers again, once, and the call goes on. */
internal class RelaySession(private val parts: RelayParts) {
    private val log = StackLog.tag("PushRelay")
    private val store = parts.store
    private val registration = Mutex()
    private val attestation = Mutex()
    private val eventFlow = MutableSharedFlow<RelayEvent>(extraBufferCapacity = 8)

    val events = eventFlow.asSharedFlow()
    val isConfigured: Boolean get() = parts.transport != null

    fun emit(event: RelayEvent) {
        val _ = eventFlow.tryEmit(event)
    }

    suspend fun ensureRegistered(alertToken: String?): RelayIdentity {
        requireConfigured()
        return registration.withLock { store.identity() ?: register(alertToken) }
    }

    @Suppress("ThrowsCount")
    suspend fun call(method: String, path: String, body: String? = null, recovers: Boolean = true): RelayResponse {
        requireConfigured()
        val identity = store.identity() ?: throw RelayError.NotRegistered()
        return try {
            try {
                proven(identity, method, path, body)
            } catch (unauthorized: RelayError.Unauthorized) {
                if (!recovers) throw unauthorized
                proven(registerAgain(identity), method, path, body)
            }
        } catch (refused: ProofRefused) {
            throw refused.toError()
        } catch (_: DeviceKeyLost) {
            throw RelayError.AttestationFailed()
        }
    }

    private fun requireConfigured() {
        if (!isConfigured) throw RelayError.NotConfigured()
    }

    // Registration

    private suspend fun register(alertToken: String?): RelayIdentity {
        val isProven = parts.environment == RelayEnvironment.PRODUCTION
        var proof = if (isProven) prove(DeviceProof.REGISTER_PATH, alertToken) else null
        val response = try {
            try {
                sendRegistration(alertToken, proof)
            } catch (refused: ProofRefused) {
                if (proof == null || refused.reason != ProofRefused.CHALLENGE) throw refused
                parts.keys.delete(proof.key.alias)
                proof = prove(DeviceProof.REGISTER_PATH, alertToken)
                sendRegistration(alertToken, proof)
            }
        } catch (refused: ProofRefused) {
            proof?.let { parts.keys.delete(it.key.alias) }
            throw refused.toError()
        }
        val answer = response.decode<Registered>()
        val identity = RelayIdentity(answer.ownerId, answer.deviceId, answer.deviceSecret, parts.environment, proof?.key?.alias)
        store.save(identity)
        store.saveLastToken(alertToken)
        log.i { "Device registered (${parts.environment.raw}, proven: ${proof != null})" }
        emit(RelayEvent.REGISTERED)
        return identity
    }

    private suspend fun sendRegistration(alertToken: String?, proof: Proof?): RelayResponse = perform(
        "POST",
        DeviceProof.REGISTER_PATH,
        StackJson.encodeToString(Registration("android", parts.environment, alertToken, proof?.body)),
        identity = null,
    )

    /** @param rejected the identity that got the 401. Another call may have replaced it meanwhile. */
    private suspend fun registerAgain(rejected: RelayIdentity): RelayIdentity = registration.withLock {
        // Turned off meanwhile: never registered again behind the user's back.
        val current = store.identity() ?: throw RelayError.Unauthorized()
        if (current.deviceSecret != rejected.deviceSecret) return@withLock current
        log.w { "The push service does not know this device: registering again" }
        // The old identity stays until there is a new one, so a failure loses nothing.
        val identity = register(store.lastToken())
        current.keyAlias?.let { parts.keys.delete(it) }
        store.setHooksLost(true)
        emit(RelayEvent.HOOKS_LOST)
        identity
    }

    // Device proof

    private class Proof(val key: DevicePublicKey, val body: Attestation)

    private suspend fun prove(path: String, alertToken: String?): Proof {
        val challenge = perform("POST", "/v1/attest/challenge", null, identity = null).decode<Challenge>().challenge
        val key = try {
            parts.keys.create()
        } catch (lost: DeviceKeyLost) {
            log.e { "No signing key: ${lost.cause?.let { it::class.simpleName }}" }
            throw RelayError.AttestationFailed()
        }
        val nonce = DeviceProof.nonce(path, parts.environment, challenge, key.publicKey, alertToken.orEmpty())
        return try {
            Proof(key, Attestation(integrityToken(nonce), key.publicKey, challenge))
        } catch (error: RelayError) {
            parts.keys.delete(key.alias)
            throw error
        }
    }

    private suspend fun integrityToken(nonce: String): String {
        for (wait in listOf(500.milliseconds, 1500.milliseconds, null)) {
            try {
                return parts.integrity.token(nonce)
            } catch (error: IntegrityUnavailable) {
                log.w { "Play Integrity did not answer (transient: ${error.isTransient}, ${error.cause?.let { it::class.simpleName }})" }
                if (!error.isTransient || wait == null) break
                delay(wait)
            }
        }
        throw RelayError.AttestationFailed()
    }

    /** Gives this device a new key. [rejected] is the one that did not do. */
    suspend fun attest(rejected: String?): RelayIdentity = attestation.withLock {
        val identity = store.identity() ?: throw RelayError.NotRegistered()
        if (identity.keyAlias != rejected) return@withLock identity
        var proof = prove(DeviceProof.ATTEST_PATH, alertToken = null)
        try {
            try {
                sendAttestation(identity, proof)
            } catch (refused: ProofRefused) {
                if (refused.reason != ProofRefused.CHALLENGE) throw refused
                parts.keys.delete(proof.key.alias)
                proof = prove(DeviceProof.ATTEST_PATH, alertToken = null)
                sendAttestation(identity, proof)
            }
        } catch (refused: ProofRefused) {
            parts.keys.delete(proof.key.alias)
            throw refused.toError()
        }
        log.i { "Device proven" }
        rejected?.let { parts.keys.delete(it) }
        identity.copy(keyAlias = proof.key.alias).also { store.save(it) }
    }

    private suspend fun sendAttestation(identity: RelayIdentity, proof: Proof) {
        val _ = perform("POST", DeviceProof.ATTEST_PATH, StackJson.encodeToString(proof.body), identity.copy(keyAlias = null))
    }

    /** Signed when the device has a key. A refused signature is made once more, then with a new key. */
    private suspend fun proven(identity: RelayIdentity, method: String, path: String, body: String?): RelayResponse {
        if (!DeviceProof.isSigned(method, path)) return perform(method, path, body, identity)
        repeat(if (identity.keyAlias == null) 1 else 2) {
            try {
                return perform(method, path, body, identity)
            } catch (refused: ProofRefused) {
                if (refused.reason != ProofRefused.REQUIRED) throw refused
                log.w { "$method ${logPath(path)} needs a proof of the device" }
            } catch (_: DeviceKeyLost) {
                log.w { "The signing key is gone" }
                return@repeat
            }
        }
        return perform(method, path, body, attest(identity.keyAlias))
    }

    // HTTP

    @Suppress("ThrowsCount")
    private suspend fun perform(method: String, path: String, body: String?, identity: RelayIdentity?): RelayResponse {
        val transport = parts.transport ?: throw RelayError.NotConfigured()
        val headers = identity?.let { mapOf("Authorization" to "Bearer ${it.deviceSecret}") }.orEmpty()
        var request = RelayRequest(method, path, headers, body?.encodeToByteArray())
        val alias = identity?.keyAlias
        if (alias != null && DeviceProof.isSigned(method, path)) {
            request = RelayRequest(method, path, headers + DeviceProof.headers(parts.keys, alias, request, parts.clock), request.body)
        }
        val response = try {
            transport.send(request)
        } catch (error: AppError) {
            throw failure(request, error)
        }
        val error = response.refusal() ?: RelayError.ofStatus(response.status) ?: return response
        log.e { "$request failed: ${(error as? RelayError)?.category ?: (error as? ProofRefused)?.reason}" }
        throw error
    }

    private fun failure(request: RelayRequest, error: AppError): RelayError =
        error.toRelayError().also { log.e { "$request failed: ${it.category}" } }

    private fun RelayResponse.refusal(): Exception? {
        val reason = if (status == 401 || status == 503) runCatching { decode<ErrorBody>().error }.getOrNull() else null
        return when {
            reason == null -> null
            status == 503 && reason == "integrity_unavailable" -> RelayError.AttestationFailed()
            reason in ProofRefused.reasons -> ProofRefused(reason)
            else -> null
        }
    }

    /** The push service asks for a proof, or does not accept the one it got. Never leaves this class. */
    private class ProofRefused(val reason: String) : Exception(reason) {
        fun toError() = RelayError.AttestationFailed()

        companion object {
            const val REQUIRED = "attest_required"
            const val CHALLENGE = "attest_challenge"
            val reasons = setOf(REQUIRED, CHALLENGE, "attest_invalid")
        }
    }

    @Serializable
    private class ErrorBody(val error: String? = null)

    @Serializable
    private class Challenge(val challenge: String)

    @Serializable
    private class Attestation(val integrityToken: String, val publicKey: String, val challenge: String)

    @Serializable
    private class Registration(
        val platform: String,
        val environment: RelayEnvironment,
        val alertToken: String? = null,
        val attestation: Attestation? = null,
    )

    @Serializable
    private class Registered(val ownerId: String, val deviceId: String, val deviceSecret: String)
}

internal inline fun <reified T> RelayResponse.decode(): T = try {
    StackJson.decodeFromString<T>(body)
} catch (_: SerializationException) {
    throw RelayError.InvalidResponse()
}
