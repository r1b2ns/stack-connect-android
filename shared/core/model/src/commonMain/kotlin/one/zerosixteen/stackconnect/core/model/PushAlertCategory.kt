package one.zerosixteen.stackconnect.core.model

/** What the user can be alerted about. [raw] is the contract with the push service and the backups. */
enum class PushAlertCategory(override val raw: String, val isOnByDefault: Boolean = true) : RawValued {
    REVIEW_REQUESTED("review_requested"),
    PULL_REQUEST_REVIEW("pr_review"),
    PULL_REQUEST_MERGED("pr_merged"),
    PULL_REQUEST_COMMENT("pr_comment"),
    PULL_REQUEST_CHECK_FAILED("pr_check_failed"),
    CI_FAILED_ON_DEFAULT_BRANCH("ci_failed_default"),
    DEPLOYMENT("deployment"),
    DEPLOYMENT_APPROVAL("deployment_approval"),
    RELEASE("release"),
    SECURITY_ALERT("security_alert"),
    STAR("star", isOnByDefault = false),
    APP_VERSION_STATUS("app_version_status"),
    BUILD_PROCESSING("build_processing"),
    TESTFLIGHT_REVIEW("testflight_review"),
    TESTFLIGHT_FEEDBACK("testflight_feedback"),
    REVENUE("revenue"),
    REVENUE_RENEWALS("revenue_renewals", isOnByDefault = false),
    BACKGROUND_SYNC("background_sync"),
}
