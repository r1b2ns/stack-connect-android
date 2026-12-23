package one.zerosixteen.stackconnect.core.providers.codehosts.core

import one.zerosixteen.stackconnect.core.model.CodeProjectWebhookCleanup
import one.zerosixteen.stackconnect.core.model.CodeWebhook
import one.zerosixteen.stackconnect.core.model.CodeWebhookAlert
import one.zerosixteen.stackconnect.core.model.CodeWebhookConfig
import one.zerosixteen.stackconnect.core.model.CodeWebhookTarget
import io.github.r1b2ns.stackcore.CodeProjectWebhookCleanup as CoreCodeProjectWebhookCleanup
import io.github.r1b2ns.stackcore.CodeWebhook as CoreCodeWebhook
import io.github.r1b2ns.stackcore.CodeWebhookAlert as CoreCodeWebhookAlert
import io.github.r1b2ns.stackcore.CodeWebhookConfig as CoreCodeWebhookConfig
import io.github.r1b2ns.stackcore.CodeWebhookTarget as CoreCodeWebhookTarget

fun CoreCodeWebhook.toModel() = CodeWebhook(
    id = id,
    url = url,
    events = events,
    isActive = isActive,
)

fun CodeWebhookConfig.toCore() = CoreCodeWebhookConfig(url, secret, events)

fun CoreCodeWebhookTarget.toModel() = CodeWebhookTarget(repositoryId, projectId, defaultBranch, actorIds, actorLogins)

fun CodeProjectWebhookCleanup.toCore() = CoreCodeProjectWebhookCleanup(relayUrl, previousUrls, keeping)

fun CodeWebhookAlert.toCore(): CoreCodeWebhookAlert = when (this) {
    CodeWebhookAlert.REVIEW_REQUESTED -> CoreCodeWebhookAlert.REVIEW_REQUESTED
    CodeWebhookAlert.PULL_REQUEST_REVIEW -> CoreCodeWebhookAlert.PULL_REQUEST_REVIEW
    CodeWebhookAlert.PULL_REQUEST_COMMENT -> CoreCodeWebhookAlert.PULL_REQUEST_COMMENT
    CodeWebhookAlert.PULL_REQUEST_MERGED -> CoreCodeWebhookAlert.PULL_REQUEST_MERGED
    CodeWebhookAlert.PULL_REQUEST_CHECK_FAILED -> CoreCodeWebhookAlert.PULL_REQUEST_CHECK_FAILED
    CodeWebhookAlert.DEFAULT_BRANCH_CI_FAILED -> CoreCodeWebhookAlert.DEFAULT_BRANCH_CI_FAILED
    CodeWebhookAlert.DEPLOYMENT -> CoreCodeWebhookAlert.DEPLOYMENT
    CodeWebhookAlert.DEPLOYMENT_APPROVAL -> CoreCodeWebhookAlert.DEPLOYMENT_APPROVAL
    CodeWebhookAlert.RELEASE -> CoreCodeWebhookAlert.RELEASE
    CodeWebhookAlert.SECURITY_ALERT -> CoreCodeWebhookAlert.SECURITY_ALERT
    CodeWebhookAlert.STAR -> CoreCodeWebhookAlert.STAR
}
