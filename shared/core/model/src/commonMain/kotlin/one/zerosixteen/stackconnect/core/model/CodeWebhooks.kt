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
