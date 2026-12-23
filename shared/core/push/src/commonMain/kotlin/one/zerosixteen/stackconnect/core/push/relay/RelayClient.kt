package one.zerosixteen.stackconnect.core.push.relay

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.model.StackJson

/** Ids come from the push service and from links: none of them may change the path of a call. */
private fun segment(id: String): String = if (idPattern.matches(id)) id else throw RelayError.NotFound()

private val idPattern = Regex("[A-Za-z0-9_-]+")

class RelayClient(private val parts: RelayParts) : PushRelay {
    private val log = StackLog.tag("PushRelay")
    private val session = RelaySession(parts)
    private val store = parts.store

    override val isConfigured: Boolean get() = session.isConfigured
    override val isRegistered: Flow<Boolean> = store.isRegistered
    override val events = session.events

    override suspend fun identity(): RelayIdentity? = store.identity()

    override suspend fun ensureRegistered(alertToken: String?): RelayIdentity = session.ensureRegistered(alertToken)

    override suspend fun status(): RelayDeviceStatus {
        val status = session.call("GET", ME).decode<RelayDeviceStatus>()
        if (status.needsAttestation) {
            try {
                val _ = session.attest(store.identity()?.keyAlias)
            } catch (error: RelayError) {
                // The next call that needs the proof tries again.
                log.e { "Device not proven: ${error.category}" }
            }
        }
        // It lost the token: forgotten here too, so the next one is sent.
        if (!status.hasAlertToken) store.saveLastToken(null)
        return status
    }

    override suspend fun updateAlertToken(token: String?) {
        if (token == store.lastToken()) return
        val body = buildJsonObject {
            put("environment", parts.environment.raw)
            // `null` clears it, a missing field would keep it.
            put("alertToken", token?.let(::JsonPrimitive) ?: JsonNull)
        }
        val _ = session.call("PUT", ME, body.toString())
        store.saveLastToken(token)
        log.i { if (token == null) "Token cleared" else "Token sent" }
    }

    override suspend fun deleteDevice() {
        val alias = store.identity()?.keyAlias
        try {
            val _ = session.call("DELETE", ME, recovers = false)
        } catch (_: RelayError.Unauthorized) {
            log.i { "The device was already gone" }
        }
        store.clear()
        alias?.let { parts.keys.delete(it) }
    }

    override suspend fun alertPreferences() = session.call("GET", PREFERENCES).decode<Preferences>().known()

    override suspend fun updateAlertPreferences(changes: Map<PushAlertCategory, Boolean>): Map<PushAlertCategory, Boolean> {
        val body = Preferences(changes.mapKeys { it.key.raw })
        return session.call("PUT", PREFERENCES, StackJson.encodeToString(body)).decode<Preferences>().known()
    }

    override suspend fun reportPurchases(purchases: List<RelayPurchase>): RelayEntitlementReport {
        val body = Purchases("googlePlay", purchases.take(MAX_PURCHASES))
        val report = session.call("POST", "/v1/entitlements", StackJson.encodeToString(body)).decode<RelayEntitlementReport>()
        log.i { "Reported ${body.purchases.size} purchases: canPush ${report.canPush}, ${report.entitlement?.status ?: "none"}" }
        val identity = store.identity()
        if (identity != null && identity.ownerId != report.ownerId) {
            log.w { "The device moved to the owner of its subscription" }
            store.save(identity.copy(ownerId = report.ownerId))
            store.setHooksLost(true)
            session.emit(RelayEvent.HOOKS_LOST)
        }
        return report
    }

    override suspend fun reportRunJobs(jobs: RelayRunJobs) {
        val _ = session.call("POST", "/v1/run-jobs", StackJson.encodeToString(jobs))
    }

    override suspend fun createHook(request: RelayHookRequest) = create("/v1/hooks", StackJson.encodeToString(request))

    override suspend fun hooks() = session.call("GET", "/v1/hooks").decode<List<RelayHookSummary>>()

    override suspend fun deleteHook(id: String) = delete("/v1/hooks/${segment(id)}")

    override suspend fun deleteAllHooks() = delete("/v1/hooks")

    override suspend fun createAzureProjectHook(projectId: String) =
        create("/v1/azure-project-hooks", buildJsonObject { put("externalProjectId", projectId) }.toString())

    override suspend fun azureProjectHooks() =
        session.call("GET", "/v1/azure-project-hooks").decode<List<RelayAzureProjectHookSummary>>()

    override suspend fun deleteAzureProjectHook(id: String) = delete("/v1/azure-project-hooks/${segment(id)}")

    override suspend fun createAppStoreHook() = create("/v1/asc-hooks", "{}")

    override suspend fun appStoreHooks() = session.call("GET", "/v1/asc-hooks").decode<List<RelayAppStoreHookSummary>>()

    override suspend fun deleteAppStoreHook(id: String) = delete("/v1/asc-hooks/${segment(id)}")

    override suspend fun createRevenueHook() = session.call("POST", REVENUE, "{}").decode<RelayRevenueHook>()

    override suspend fun revenueHooks() = session.call("GET", REVENUE).decode<List<RelayRevenueHook>>()

    override suspend fun deleteRevenueHook(id: String) = delete("$REVENUE/${segment(id)}")

    override suspend fun registerPlayHook(request: RelayPlayHookRequest): RelayPlayHook {
        val response = session.call("POST", REVENUE, StackJson.encodeToString(request))
        return response.decode<RelayPlayHook>().copy(isNew = response.status == CREATED)
    }

    override suspend fun updatePlayHook(id: String, changes: RelayPlayHookChanges) =
        session.call("PATCH", "$REVENUE/${segment(id)}", StackJson.encodeToString(changes)).decode<RelayPlayHook>()

    override suspend fun playHook(id: String) = session.call("GET", "$REVENUE/${segment(id)}").decode<RelayPlayHook>()

    private suspend fun create(path: String, body: String): RelayHook {
        val response = session.call("POST", path, body)
        return response.decode<RelayHook>().copy(isNew = response.status == CREATED)
    }

    private suspend fun delete(path: String) {
        val _ = session.call("DELETE", path)
    }

    @Serializable
    private class Preferences(val categories: Map<String, Boolean>) {
        /** What a newer push service knows is left out. */
        fun known(): Map<PushAlertCategory, Boolean> = PushAlertCategory.entries.associateWith { categories[it.raw] ?: it.isOnByDefault }
    }

    @Serializable
    private class Purchases(val store: String, val purchases: List<RelayPurchase>)

    companion object {
        const val MAX_PURCHASES = 10
        private const val ME = "/v1/devices/me"
        private const val PREFERENCES = "/v1/alert-prefs"
        private const val REVENUE = "/v1/revenue-hooks"
        private const val CREATED = 201
    }
}
