package one.zerosixteen.stackconnect.core.networkaudit

import io.github.r1b2ns.stackcore.NetworkAuditBodyState
import io.github.r1b2ns.stackcore.NetworkAuditCredentialKind
import io.github.r1b2ns.stackcore.NetworkAuditEntry
import io.github.r1b2ns.stackcore.NetworkAuditHeader
import io.github.r1b2ns.stackcore.NetworkAuditProvider
import one.zerosixteen.stackconnect.core.networkaudit.AuditAnnotations.CredentialHint
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_runs_title_pipelines
import one.zerosixteen.stackconnect.core.resources.pull_requests
import one.zerosixteen.stackconnect.core.resources.text_ce12
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The core reports code hosts as "other", with the token as one of Google. */
class AuditCodeHostTest {
    private fun entry(
        url: String,
        operation: String = "code_pipelines.recent_runs",
        credential: NetworkAuditCredentialKind = NetworkAuditCredentialKind.GOOGLE_ACCESS_TOKEN,
        parent: String? = null,
    ) = NetworkAuditEntry(
        id = "1",
        startedAtMs = 0,
        durationMs = 5uL,
        attempt = 1u,
        operation = operation,
        parentOperation = parent,
        provider = NetworkAuditProvider.OTHER,
        accountId = "account",
        credentialKind = credential,
        tokenExpiresAtMs = null,
        method = "GET",
        url = url,
        httpVersion = null,
        requestHeaders = listOf(NetworkAuditHeader("Authorization", "Bearer made-up")),
        requestBody = null,
        requestBodyState = NetworkAuditBodyState.EMPTY,
        requestSizeBytes = 0uL,
        responseStatus = 200u,
        responseHeaders = emptyList(),
        responseBody = null,
        responseBodyState = NetworkAuditBodyState.EMPTY,
        responseSizeBytes = 0uL,
        error = null,
    )

    private fun title(host: String?, area: UiText, call: String): UiText {
        val title = UiText.of(Res.string.text_ce12, area, UiText.Plain(call))
        return if (host == null) title else UiText.of(Res.string.text_ce12, UiText.Plain(host), title)
    }

    @Test
    fun theHostGoesFirstInTheTitle() {
        val runs = UiText.of(Res.string.code_runs_title_pipelines)
        val hosts = mapOf(
            "https://api.github.com/repos/northwind/trailhead/actions/runs" to "GitHub",
            "https://git.northwind.example/api/v3/repos/northwind/trailhead" to "GitHub",
            "https://git.northwind.example/api/graphql" to "GitHub",
            "https://gitlab.com/api/v4/projects/1/pipelines" to "GitLab",
            "https://git.northwind.example/api/v4/projects/1" to "GitLab",
            "https://dev.azure.com/northwind/_apis/build/builds" to "Azure DevOps",
            "https://northwind.visualstudio.com/_apis/build/builds" to "Azure DevOps",
            // Where a host keeps its logs.
            "https://storage.example.net/logs/1" to null,
        )
        hosts.forEach { (url, host) -> assertEquals(title(host, runs, "recent runs"), entry(url).toExchange().origin, url) }
    }

    @Test
    fun everyAreaHasAName() {
        val areas = listOf(
            "host",
            "repositories",
            "history",
            "contents",
            "pipelines",
            "deployments",
            "pull_requests",
            "issues",
            "releases",
            "feed",
            "settings",
        )
        areas.forEach { area ->
            val title = AuditOperationCatalog.title("code_$area.list") as UiText.Resource
            assertEquals(UiText.Resource::class, title.arguments.first()::class, area)
        }
        assertEquals(title(null, UiText.Plain("Webhooks"), "list"), AuditOperationCatalog.title("code_webhooks.list"))
    }

    @Test
    fun theCallAroundAnotherOneHasTheSameName() {
        val annotations = entry("https://api.github.com/graphql", parent = "code_pull_requests.open").toAnnotations()
        assertEquals(title("GitHub", UiText.of(Res.string.pull_requests), "open"), annotations.parentOrigin)
    }

    @Test
    fun theTokenIsNotOneOfGoogleAndIsNeverCopied() {
        val annotations = entry("https://git.northwind.example/api/v4/user", "code_host.current_user").toAnnotations()
        assertEquals(AuditCategory.CODE, annotations.category)
        assertEquals(CredentialHint.Known(AuditCredentialKind.ACCESS_TOKEN, null), annotations.credential)
        assertFalse(AuditCredentialKind.ACCESS_TOKEN.isShortLived)
        val storage = entry("https://storage.example.net/logs/1", credential = NetworkAuditCredentialKind.UNAUTHENTICATED).toAnnotations()
        assertEquals(CredentialHint.Unauthenticated, storage.credential)
    }

    @Test
    fun otherTrafficKeepsItsLabels() {
        val annotations = entry("https://firebase.googleapis.com/v1beta1/projects", "firebase_projects.fetch_projects").toAnnotations()
        assertNull(annotations.category)
        assertEquals(CredentialHint.Known(AuditCredentialKind.GOOGLE_ACCESS_TOKEN, null), annotations.credential)
    }

    @Test
    fun anotherReaderGetsTheExchangeAsTheAuditDoes() {
        val seen = mutableListOf<Pair<AuditExchange, AuditAnnotations>>()
        val observer = object : CoreExchangeObserver {
            override val isObserving = true

            override fun onExchange(exchange: AuditExchange, annotations: AuditAnnotations) {
                seen += exchange to annotations
            }
        }
        // The audit of the user is off.
        val sink = ObservedCoreSink(audit = null, observer)
        sink.record(entry("https://api.github.com/user", "code_host.current_user"))
        val (exchange, annotations) = seen.single()
        assertEquals("https://api.github.com/user", exchange.url)
        assertEquals("code_host.current_user", annotations.operation)
        assertTrue(sink.captureBodies())
    }
}
