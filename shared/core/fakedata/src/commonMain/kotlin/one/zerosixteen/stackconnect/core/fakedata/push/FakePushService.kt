package one.zerosixteen.stackconnect.core.fakedata.push

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.push.PushTokens
import one.zerosixteen.stackconnect.core.push.entitlement.PushStore
import one.zerosixteen.stackconnect.core.push.entitlement.StoreSubscription
import one.zerosixteen.stackconnect.core.push.relay.RelayDeviceStatus
import one.zerosixteen.stackconnect.core.push.relay.RelayEntitlement
import one.zerosixteen.stackconnect.core.push.relay.RelayEntitlementReport
import one.zerosixteen.stackconnect.core.push.relay.RelayEnvironment
import one.zerosixteen.stackconnect.core.push.relay.RelayError
import one.zerosixteen.stackconnect.core.push.relay.RelayIdentity
import one.zerosixteen.stackconnect.core.push.relay.RelayRequest
import one.zerosixteen.stackconnect.core.push.relay.RelayResponse
import one.zerosixteen.stackconnect.core.push.relay.RelayStore
import one.zerosixteen.stackconnect.core.push.relay.RelayTransport
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Where the demo pretends the push service is. Nothing is ever sent there. */
const val FAKE_PUSH_ADDRESS = "https://relay.invalid"

/**
 * The push service of the demo, in memory: the app talks to it through its real client. It also stands for the token of
 * Firebase and for the subscription in Google Play.
 */
class FakePushService(
    /** Changes when the demo buys, or when a payment of it fails. */
    var plan: FakePushPlan,
    private val clock: Clock,
    private val answerTime: Duration = 150.milliseconds,
) : RelayTransport,
    PushTokens,
    PushStore {
    private class Hook(val id: String, val kind: String, val url: String, val body: JsonObject, var reads: Int = 0) {
        fun text(name: String): String? = (body[name] as? JsonPrimitive)?.contentOrNull
    }

    private val changing = Mutex()
    private val hooks = mutableListOf<Hook>()
    private val categories = PushAlertCategory.entries.associateTo(mutableMapOf()) { it.raw to it.isOnByDefault }
    private var count = 0

    /** `false`: the push service is away. */
    var isReachable = true

    override val isAvailable: Boolean get() = plan != FakePushPlan.NOT_CONFIGURED

    override suspend fun current(): String = "demo-token"

    override suspend fun subscriptions(): List<StoreSubscription> = plan.owned

    override val changes: Flow<Unit> = MutableSharedFlow()

    override fun openManagement() = Unit

    /** A subscription without a device on the push service cannot be: the demo starts with both or with none. */
    suspend fun signIn(store: RelayStore) {
        if (plan == FakePushPlan.NONE || !isAvailable) return store.clear()
        store.save(RelayIdentity(OWNER, "demo-device", SECRET, RelayEnvironment.SANDBOX))
        store.saveLastToken(current())
    }

    override suspend fun send(request: RelayRequest): RelayResponse {
        delay(answerTime)
        if (!isReachable) throw RelayError.Network()
        return changing.withLock { answer(request) }
    }

    private fun answer(request: RelayRequest): RelayResponse {
        val (collection, id) = request.path
            .removePrefix("/v1/")
            .split('/', limit = 2)
            .let { it.first() to it.getOrNull(1) }
        return when (collection) {
            "devices" -> if (id == null) registered() else json(status())
            "alert-prefs" -> alertPreferences(request)
            "entitlements" -> json(RelayEntitlementReport(OWNER, plan.hasAccess, entitlement(), acknowledged = true))
            in kinds -> hookAnswer(request, collection, id)
            else -> RelayResponse(OK, "{}")
        }
    }

    private fun registered() = RelayResponse(
        CREATED,
        buildJsonObject {
            put("ownerId", OWNER)
            put("deviceId", "demo-device")
            put("deviceSecret", SECRET)
        }.toString(),
    )

    private fun entitlement(): RelayEntitlement? = plan.entitlement(clock)

    private fun status() = RelayDeviceStatus(
        ownerId = OWNER,
        deviceId = "demo-device",
        environment = RelayEnvironment.SANDBOX,
        canPush = plan.hasAccess,
        hasAlertToken = true,
        entitlement = entitlement(),
    )

    private fun alertPreferences(request: RelayRequest): RelayResponse {
        if (request.method == "PUT") {
            bodyOf(request)["categories"]?.jsonObject?.forEach { (name, value) -> categories[name] = value.jsonPrimitive.content == "true" }
        }
        return RelayResponse(OK, JsonObject(mapOf("categories" to flags(categories))).toString())
    }

    private fun hookAnswer(request: RelayRequest, kind: String, id: String?): RelayResponse = when (request.method) {
        "GET" -> if (id == null) list(kind) else find(id)?.let { RelayResponse(OK, read(it).toString()) } ?: notFound()
        "POST" -> create(request, kind)
        "PATCH" -> find(id)?.let { RelayResponse(OK, change(it, bodyOf(request)).toString()) } ?: notFound()
        else -> remove(kind, id)
    }

    private fun list(kind: String) = RelayResponse(OK, JsonArray(hooks.filter { it.kind == kind }.map(::described)).toString())

    /** What the demo starts with is on the push service too. */
    private fun find(id: String?): Hook? = hooks.find { it.id == id }
        ?: id?.takeIf { it.startsWith("fake-") }?.let { Hook(it, "revenue-hooks", "$FAKE_PUSH_ADDRESS/assn/$it", JsonObject(emptyMap())) }?.also { hooks += it }

    private fun remove(kind: String, id: String?): RelayResponse {
        val _ = find(id)
        val isGone = hooks.removeAll { it.kind == kind && (id == null || it.id == id) }
        return if (isGone || id == null) RelayResponse(OK, "{}") else notFound()
    }

    /** One for each repository or project, as the push service has it. */
    private fun create(request: RelayRequest, kind: String): RelayResponse {
        if (!plan.hasAccess) return RelayResponse(PAYMENT_REQUIRED, """{"error":"subscription_required"}""")
        val body = bodyOf(request)
        val key = listOf("accountId", "repositoryId", "externalProjectId").mapNotNull { (body[it] as? JsonPrimitive)?.contentOrNull }
        val same = hooks.find { old -> key.isNotEmpty() && old.kind == kind && old.key == key }
        val hook = same?.let { Hook(it.id, kind, it.url, body) } ?: newHook(kind, body)
        hooks.removeAll { it.id == hook.id }
        hooks += hook
        return RelayResponse(if (same == null) CREATED else OK, described(hook).toString())
    }

    private val Hook.key get() = listOf("accountId", "repositoryId", "externalProjectId").mapNotNull(::text)

    private fun newHook(kind: String, body: JsonObject): Hook {
        val id = "demo%04d-0000-4000-8000-%012d".format(++count, clock.now().epochSeconds)
        val path = if (kind == "revenue-hooks") "assn" else "hooks"
        return Hook(id, kind, "$FAKE_PUSH_ADDRESS/$path/$id", body)
    }

    private fun described(hook: Hook): JsonObject = JsonObject(
        hook.body + buildJsonObject {
            put("hookId", hook.id)
            put("url", hook.url)
            put("secret", "demo-secret")
        },
    )

    /** The test of Play Console "arrives" while the app waits for it. */
    private fun read(hook: Hook): JsonObject {
        hook.reads++
        if (hook.reads < READS_UNTIL_TEST) return described(hook)
        val test: Map<String, JsonElement> = mapOf(
            "testReceived" to JsonPrimitive(true),
            "lastTestAt" to JsonPrimitive(clock.now().epochSeconds),
        )
        return JsonObject(described(hook) + test)
    }

    private fun change(hook: Hook, changes: JsonObject): JsonObject {
        val changed = Hook(hook.id, hook.kind, hook.url, JsonObject(hook.body + changes), hook.reads)
        hooks[hooks.indexOf(hook)] = changed
        return described(changed)
    }

    private fun flags(values: Map<String, Boolean>) = JsonObject(values.mapValues { JsonPrimitive(it.value) })

    private fun bodyOf(request: RelayRequest): JsonObject =
        request.body?.let { StackJson.parseToJsonElement(it.decodeToString()).jsonObject } ?: JsonObject(emptyMap())

    private inline fun <reified T> json(value: T) = RelayResponse(OK, StackJson.encodeToJsonElement(value).toString())

    private fun notFound() = RelayResponse(NOT_FOUND, """{"error":"not_found"}""")

    private companion object {
        const val OWNER = "demo-owner"
        const val SECRET = "demo-secret"
        const val OK = 200
        const val CREATED = 201
        const val PAYMENT_REQUIRED = 402
        const val NOT_FOUND = 404
        const val READS_UNTIL_TEST = 3
        val kinds = setOf("hooks", "azure-project-hooks", "asc-hooks", "revenue-hooks")
    }
}
