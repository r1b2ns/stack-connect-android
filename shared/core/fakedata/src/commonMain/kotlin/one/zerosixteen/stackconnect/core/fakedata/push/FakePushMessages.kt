package one.zerosixteen.stackconnect.core.fakedata.push

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import one.zerosixteen.stackconnect.core.fakedata.FakeAccountIds
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.model.PushHookKind
import java.util.UUID
import kotlin.time.Clock

/**
 * Messages as the push service sends them, about the things of the demo. A debug build shows one with
 * `adb shell am broadcast -a one.zerosixteen.stackconnect.FAKE_PUSH -p <package> --es message review_requested`.
 */
class FakePushMessages(private val clock: Clock, private val hooks: suspend () -> List<PushHook>) {
    /** The messages of [name], in order; empty for a name the demo does not know. */
    suspend fun of(name: String): List<Map<String, String>> {
        alerts[name]?.let { return listOf(alert(name, it)) }
        return when (name) {
            "version_status" -> store("app_version_status", "appStoreVersionAppVersionStateUpdated", "REJECTED", "v-1")
            "build_failed" -> store("build_processing", "buildUploadStateUpdated", "FAILED", "b-1")
            "revenue" -> revenue()
            "play_revenue" -> playRevenue()
            "ci_run" -> run(RUN_KEY, runPhases)
            "ci_run_waiting" -> run(RUN_KEY, runPhases.take(WAITING_STEPS))
            "ci_run_failed" -> run("$RUN_KEY-2", runPhases.take(2) + RunStep("failed", listOf("done", "failed", "pending"), 1, null))
            "app_review" -> reviewPhases.map { review(it.first, it.second) }
            "app_review_started" -> listOf(review("waiting", "WAITING_FOR_REVIEW"))
            "app_review_rejected" -> listOf(review("inReview", "IN_REVIEW"), review("rejected", "REJECTED"))
            "sync" -> listOf(message("sync", "background_sync", null))
            else -> emptyList()
        }
    }

    // Alerts

    private class Alert(
        val category: String,
        val title: String,
        val body: String,
        val bodyValues: Map<String, String> = emptyMap(),
        val titleValues: Map<String, String> = emptyMap(),
        val isSilent: Boolean = false,
        val subject: JsonObjectBuilder.() -> Unit = {},
    )

    private fun alert(name: String, alert: Alert): Map<String, String> = message(
        "alert",
        alert.category,
        buildJsonObject {
            put("title", text(alert.title, alert.titleValues))
            put("body", text(alert.body, alert.bodyValues))
            put("subtitle", REPOSITORY)
            put("tag", "demo-$name")
            put("group", REPOSITORY_ID)
            if (alert.isSilent) put("silent", true)
            putJsonObject("sc") {
                put("v", 1)
                put("kind", alert.category)
                put("host", "github")
                put("accountId", github)
                put("repositoryId", REPOSITORY_ID)
                alert.subject(this)
            }
        },
    )

    private suspend fun store(category: String, event: String, value: String, resource: String) = listOf(
        message(
            "alert",
            category,
            buildJsonObject {
                put("title", text("app_store_connect_title"))
                put("body", text("build_failed_body".takeIf { value == "FAILED" } ?: "app_version_status_body", mapOf("state" to value)))
                put("tag", "demo-$event")
                putJsonObject("sc") {
                    put("v", 1)
                    put("kind", category)
                    put("host", "appStoreConnect")
                    put("hookId", hook(PushHookKind.APP_STORE) ?: hook(PushHookKind.APP_STORE_REVENUE) ?: "unknown")
                    put("event", event)
                    put("newValue", value)
                    put("resourceId", resource)
                }
            },
        ),
    )

    private suspend fun revenue() = listOf(
        message(
            "alert",
            "revenue",
            buildJsonObject {
                put("title", text("app_store_connect_title"))
                put("body", text("revenue_subscription_body", mapOf("what" to "trailhead.pro.yearly")))
                putJsonObject("sc") {
                    put("v", 1)
                    put("kind", "revenue")
                    put("host", "appStoreConnect")
                    put("hookId", hook(PushHookKind.APP_STORE_REVENUE) ?: "unknown")
                    put("event", "SUBSCRIBED")
                    put("productId", "trailhead.pro.yearly")
                    put("price", YEARLY_PRICE)
                    put("currency", "USD")
                    put("storefront", "USA")
                    put("transactionId", "demo-${clock.now().epochSeconds}")
                }
            },
        ),
    )

    private suspend fun playRevenue() = listOf(
        message(
            "alert",
            "revenue",
            buildJsonObject {
                put("title", text("google_play_title"))
                put("body", text("revenue_purchase_body", mapOf("what" to "trailhead.maps")))
                putJsonObject("sc") {
                    put("v", 1)
                    put("kind", "revenue")
                    put("host", "googlePlay")
                    put("hookId", hook(PushHookKind.GOOGLE_PLAY_REVENUE) ?: "unknown")
                    put("event", "ONE_TIME_PRODUCT_PURCHASED")
                    put("category", "purchase")
                    put("appId", "com.northwind.trailhead")
                    put("productId", "trailhead.maps")
                    put("orderId", "demo-${clock.now().epochSeconds}")
                }
            },
        ),
    )

    private suspend fun hook(kind: PushHookKind): String? = hooks().firstOrNull { it.kind == kind }?.hookId

    // Live

    private class RunStep(val phase: String, val tones: List<String>, val stage: Int, val job: String?)

    private fun run(runId: String, steps: List<RunStep>): List<Map<String, String>> {
        val now = clock.now()
        val started = now.epochSeconds - RUN_AGE
        return steps.mapIndexed { index, step ->
            val isEnd = step.phase in setOf("succeeded", "failed")
            message(
                "live",
                "ci_run",
                buildJsonObject {
                    put("event", if (isEnd) "end" else "update".takeIf { index > 0 } ?: "start")
                    put("key", "$github|$REPOSITORY_ID|$runId")
                    put("seq", now.toEpochMilliseconds() + index)
                    put("attempt", 1)
                    if (!isEnd) put("staleAt", now.epochSeconds + STALE_AFTER)
                    putJsonObject("attributes") {
                        put("runKey", "$github|$REPOSITORY_ID|$runId")
                        put("accountId", github)
                        put("repositoryId", REPOSITORY_ID)
                        put("runId", runId)
                        put("host", "github")
                        put("repositoryName", REPOSITORY)
                        put("repositoryShortName", "trailhead-ios")
                        put("workflowName", "Release")
                        put("title", "Release #808")
                        put("runNumber", "#808")
                        put("ref", "release/3.2")
                        put("triggerLine", "push by avery-j on release/3.2")
                    }
                    putJsonObject("state") {
                        put("phase", step.phase)
                        put("startedAt", started)
                        put("expectedEndAt", now.epochSeconds + RUN_AGE)
                        put("updatedAt", now.epochSeconds)
                        if (isEnd) put("finishedAt", now.epochSeconds + index)
                        put("currentStage", stageNames[step.stage])
                        step.job?.let { put("currentJob", it) }
                        put("stages", JsonArray(stageNames.mapIndexed { place, title -> stage(title, step, place) }))
                    }
                },
            )
        }
    }

    private fun stage(title: String, step: RunStep, place: Int) = buildJsonObject {
        put("title", title)
        put("tone", step.tones[place])
        put("isHighlighted", place == step.stage)
        put("isActive", place == step.stage && step.phase == "running")
    }

    private var reviewSeq = 0L

    private suspend fun review(phase: String, state: String): Map<String, String> {
        val hookId = hook(PushHookKind.APP_STORE) ?: hook(PushHookKind.APP_STORE_REVENUE) ?: "unknown"
        val now = clock.now()
        reviewSeq = maxOf(reviewSeq + 1, now.toEpochMilliseconds())
        val isEnd = phase == "ready" || phase == "rejected"
        return message(
            "live",
            "app_review",
            buildJsonObject {
                put("event", if (isEnd) "end" else "update")
                put("key", "$hookId|demo-version")
                put("seq", reviewSeq)
                putJsonObject("attributes") {
                    put("activityKey", "$hookId|demo-version")
                    put("hookId", hookId)
                    put("versionId", "demo-version")
                }
                putJsonObject("state") {
                    put("state", state)
                    put("phase", phase)
                    put("since", now.epochSeconds - REVIEW_AGE)
                    put("updatedAt", now.epochSeconds)
                }
            },
        )
    }

    private fun message(type: String, category: String, payload: JsonObject?): Map<String, String> = buildMap {
        put("v", "1")
        put("id", UUID.randomUUID().toString())
        put("type", type)
        put("category", category)
        put("sentAt", clock.now().epochSeconds.toString())
        payload?.let { put("payload", it.toString()) }
    }

    companion object {
        private const val REPOSITORY = "northwind-labs/trailhead-ios"
        private const val REPOSITORY_ID = "github:$REPOSITORY"

        /** The run of the demo that waits for an approval. */
        private const val RUN_KEY = "810001-run-live"
        private const val RUN_AGE = 250
        private const val STALE_AFTER = 1_200
        private const val REVIEW_AGE = 2_400
        private const val YEARLY_PRICE = 29_990
        private const val WAITING_STEPS = 3
        private val github = FakeAccountIds.codeHost(CodeHostKind.GITHUB)

        private fun text(key: String, values: Map<String, String> = emptyMap()) = buildJsonObject {
            put("key", key)
            put("args", JsonObject(values.mapValues { JsonPrimitive(it.value) }))
        }

        private val pull = mapOf("person" to "mateus-r", "number" to "41", "title" to "Bump version to 3.2.0")

        private val alerts = mapOf(
            "review_requested" to Alert("review_requested", "review_requested_title", "review_requested_body", pull),
            "pr_approved" to Alert("pr_review", "pr_approved_title", "pr_approved_body", pull),
            "pr_comment" to Alert(
                "pr_comment",
                "pr_comment_title",
                "pr_comment_body",
                mapOf("person" to "lukas-k", "comment" to "Ready once CI is green."),
                mapOf("number" to "41"),
            ),
            "ci_failed" to Alert(
                "ci_failed_default",
                "ci_failed_title",
                "ci_failed_body",
                mapOf("workflow" to "CI", "runNumber" to "807"),
                mapOf("branch" to "main"),
            ),
            "release" to Alert(
                "release",
                "release_title",
                "by_person_body",
                mapOf("what" to "Trailhead 3.1", "person" to "avery-j"),
                mapOf("tag" to "v3.1.0"),
            ),
            "star" to Alert(
                "star",
                "star_title",
                "star_body",
                mapOf("person" to "lukas-k", "total" to "128"),
                isSilent = true,
            ),
            "approval" to Alert(
                "deployment_approval",
                "deployment_approval_title",
                "deployment_approval_body",
                mapOf("what" to "Release #808", "where" to "production"),
            ) {
                putJsonObject("approval") {
                    put("runId", RUN_KEY)
                    put("environment", "production")
                }
            },
            "on_hold" to Alert("billing", "push_on_hold_title", "push_on_hold_body") {
                put("deepLink", "stackconnect://push-subscription/manage")
            },
        )

        private val stageNames = listOf("Build", "Test", "Upload")
        private val runPhases = listOf(
            RunStep("queued", listOf("pending", "pending", "pending"), 0, null),
            RunStep("running", listOf("done", "running", "pending"), 1, "Unit tests"),
            RunStep("waitingForApproval", listOf("done", "done", "attention"), 2, null),
            RunStep("running", listOf("done", "done", "running"), 2, "Archive and upload"),
            RunStep("succeeded", listOf("done", "done", "done"), 2, null),
        )
        private val reviewPhases = listOf(
            "waiting" to "WAITING_FOR_REVIEW",
            "inReview" to "IN_REVIEW",
            "approved" to "PENDING_DEVELOPER_RELEASE",
            "ready" to "READY_FOR_DISTRIBUTION",
        )
    }
}
