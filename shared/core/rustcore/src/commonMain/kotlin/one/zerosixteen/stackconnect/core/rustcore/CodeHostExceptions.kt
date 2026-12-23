package one.zerosixteen.stackconnect.core.rustcore

import io.github.r1b2ns.stackcore.CodeHostException
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import kotlin.time.Duration.Companion.seconds

/** What the host said can name a private repository: it is for the screen, never for a log. */
@Suppress("CyclomaticComplexMethod")
fun CodeHostException.toAppError(): AppError = when (this) {
    is CodeHostException.InvalidToken -> AppError.Unauthorized()
    is CodeHostException.MissingScope -> AppError.Forbidden()
    is CodeHostException.SsoRequired -> AppError.Refused(Reason.SINGLE_SIGN_ON_REQUIRED, link = authorizationUrl)
    is CodeHostException.OrganizationNotFound, is CodeHostException.InstanceNotFound -> AppError.Refused(Reason.HOST_NOT_FOUND)
    is CodeHostException.NotFound -> AppError.NotFound()
    is CodeHostException.RateLimited -> AppError.RateLimited(retryAfterSecs?.seconds)
    is CodeHostException.Offline -> AppError.Offline()
    is CodeHostException.Network -> AppError.Network(this)
    is CodeHostException.Server -> AppError.Server(status.toInt())
    is CodeHostException.InvalidResponse -> AppError.InvalidResponse(detail, this)
    is CodeHostException.Rejected -> AppError.Refused(Reason.REJECTED, hostMessage)
    is CodeHostException.AlreadyExists -> AppError.Refused(Reason.DUPLICATE_NAME)
    is CodeHostException.BlockedByRule -> AppError.Refused(Reason.BLOCKED_BY_RULE, hostMessage)
    is CodeHostException.OwnPullRequest -> AppError.Refused(Reason.OWN_PULL_REQUEST)
    is CodeHostException.HeadChanged -> AppError.Refused(Reason.HEAD_CHANGED)
    is CodeHostException.BypassUnsupported -> AppError.Refused(Reason.BYPASS_UNSUPPORTED)
    is CodeHostException.MergeStillProcessing -> AppError.Refused(Reason.MERGE_STILL_PROCESSING)
    is CodeHostException.MergeQueued -> AppError.Refused(Reason.MERGE_QUEUED)
    is CodeHostException.NotAdmin -> AppError.Refused(Reason.NOT_ADMIN)
    is CodeHostException.PlanRequired -> AppError.Refused(Reason.PLAN_REQUIRED)
    is CodeHostException.NotApplied -> AppError.Refused(Reason.NOT_APPLIED)
    is CodeHostException.SelfApprovalNotAllowed -> AppError.Refused(Reason.SELF_APPROVAL_NOT_ALLOWED)
    is CodeHostException.NotAnApprover -> AppError.Refused(Reason.NOT_AN_APPROVER)
    is CodeHostException.Unsupported -> AppError.Unsupported(capability.name)
    is CodeHostException.InvalidArgument -> AppError.Validation(detail = detail)
}
