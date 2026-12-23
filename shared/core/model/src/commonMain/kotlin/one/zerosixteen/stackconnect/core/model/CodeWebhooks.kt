package one.zerosixteen.stackconnect.core.model

/** A webhook of a repository. The host never gives its secret back. */
data class CodeWebhook(
    val id: String,
    /** Where it delivers; `null` when the host hides it. */
    val url: String? = null,
    /** In the host's own words: see `CodeHostRules.webhookEvents`. */
    val events: List<String> = emptyList(),
    val isActive: Boolean = false,
)

/** What a webhook to create or replace carries. `toString` hides the secret. */
data class CodeWebhookConfig(
    val url: String,
    /** Signs every delivery. */
    val secret: String,
    val events: List<String> = emptyList(),
) {
    override fun toString(): String = "CodeWebhookConfig(events=$events)"
}

/** What the deliveries of a repository call it and the person. Azure DevOps only. */
data class CodeWebhookTarget(
    val repositoryId: String,
    val projectId: String,
    val defaultBranch: String? = null,
    /** The identity ids of the person, in lowercase; empty when unknown. */
    val actorIds: List<String> = emptyList(),
    /** The names the person signs in with, in lowercase; empty when unknown. `toString` hides them. */
    val actorLogins: List<String> = emptyList(),
) {
    override fun toString(): String = "CodeWebhookTarget($repositoryId, $projectId)"
}

/** Which webhooks of a project are left over from a relay that forgot them. `toString` hides the addresses. */
data class CodeProjectWebhookCleanup(
    /** The relay: those the person made that deliver to it are left over too. `null` for only those at [previousUrls]. */
    val relayUrl: String? = null,
    /** The addresses the webhook of the project is known to have had. */
    val previousUrls: List<String> = emptyList(),
    /** The addresses in use now: never deleted. */
    val keeping: List<String> = emptyList(),
) {
    override fun toString(): String = "CodeProjectWebhookCleanup"
}

/** Something an app can alert about from a webhook's deliveries. */
enum class CodeWebhookAlert {
    REVIEW_REQUESTED,
    PULL_REQUEST_REVIEW,
    PULL_REQUEST_COMMENT,
    PULL_REQUEST_MERGED,
    PULL_REQUEST_CHECK_FAILED,
    DEFAULT_BRANCH_CI_FAILED,
    DEPLOYMENT,
    DEPLOYMENT_APPROVAL,
    RELEASE,

    /** GitHub. */
    SECURITY_ALERT,

    /** GitHub. */
    STAR,
}
