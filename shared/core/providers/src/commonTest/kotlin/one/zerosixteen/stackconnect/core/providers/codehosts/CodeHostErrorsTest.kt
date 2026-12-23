package one.zerosixteen.stackconnect.core.providers.codehosts

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors.Operation
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_code_host_not_available
import one.zerosixteen.stackconnect.core.resources.android_code_host_single_sign_on
import one.zerosixteen.stackconnect.core.resources.code_merge_error_bypass_unsupported
import one.zerosixteen.stackconnect.core.resources.code_merge_error_head_changed
import one.zerosixteen.stackconnect.core.resources.code_merge_error_queued
import one.zerosixteen.stackconnect.core.resources.code_new_tag_already_exists
import one.zerosixteen.stackconnect.core.resources.code_new_tag_blocked_azure
import one.zerosixteen.stackconnect.core.resources.code_new_tag_blocked_github
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_error_plan
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_error_rejected
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_error_rejected_message
import one.zerosixteen.stackconnect.core.resources.code_review_error_head_changed
import one.zerosixteen.stackconnect.core.resources.code_review_error_own_pull_request
import one.zerosixteen.stackconnect.core.resources.code_review_error_rejected_with_message
import one.zerosixteen.stackconnect.core.resources.code_write_error_rejected
import one.zerosixteen.stackconnect.core.resources.no_azure_devops_organization_with_this
import one.zerosixteen.stackconnect.core.resources.no_gitlab_instance_answered_at_this
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class CodeHostErrorsTest {
    private val github = CodeHostErrors(CodeHostKind.GITHUB)
    private val gitlab = CodeHostErrors(CodeHostKind.GITLAB)
    private val azure = CodeHostErrors(CodeHostKind.AZURE_DEV_OPS)

    private fun CodeHostErrors.check(
        expected: StringResource,
        reason: Reason,
        operation: Operation,
        vararg arguments: Any,
        detail: String? = null,
    ) = assertEquals(UiText.of(expected, *arguments), text(AppError.Refused(reason, detail), operation).title)

    @Test
    fun aRefusalSaysWhatToDo() {
        azure.check(Res.string.android_code_host_not_available, Reason.HOST_NOT_AVAILABLE, Operation.CONNECT, "Azure DevOps")
        azure.check(Res.string.no_azure_devops_organization_with_this, Reason.HOST_NOT_FOUND, Operation.READ)
        gitlab.check(Res.string.no_gitlab_instance_answered_at_this, Reason.HOST_NOT_FOUND, Operation.CONNECT)
        github.check(Res.string.android_code_host_single_sign_on, Reason.SINGLE_SIGN_ON_REQUIRED, Operation.READ)
        github.check(Res.string.code_new_tag_already_exists, Reason.DUPLICATE_NAME, Operation.CREATE_TAG)
        github.check(Res.string.code_new_tag_blocked_github, Reason.BLOCKED_BY_RULE, Operation.CREATE_TAG)
        azure.check(Res.string.code_new_tag_blocked_azure, Reason.BLOCKED_BY_RULE, Operation.CREATE_TAG)
        github.check(Res.string.code_review_error_own_pull_request, Reason.OWN_PULL_REQUEST, Operation.REVIEW)
        github.check(Res.string.code_review_error_head_changed, Reason.HEAD_CHANGED, Operation.REVIEW)
        github.check(Res.string.code_merge_error_head_changed, Reason.HEAD_CHANGED, Operation.MERGE)
        github.check(Res.string.code_merge_error_queued, Reason.MERGE_QUEUED, Operation.MERGE, "GitHub")
        github.check(Res.string.code_merge_error_bypass_unsupported, Reason.BYPASS_UNSUPPORTED, Operation.MERGE)
        github.check(Res.string.code_repo_settings_error_plan, Reason.PLAN_REQUIRED, Operation.SETTINGS)
    }

    @Test
    fun whatTheHostSaidIsShown() {
        github.check(
            Res.string.code_repo_settings_error_rejected_message,
            Reason.REJECTED,
            Operation.SETTINGS,
            "GitHub",
            "Too long",
            detail = "Too long",
        )
        github.check(Res.string.code_repo_settings_error_rejected, Reason.REJECTED, Operation.SETTINGS, "GitHub", detail = " ")
        github.check(Res.string.code_review_error_rejected_with_message, Reason.REJECTED, Operation.MERGE, "GitHub", "No", detail = "No")
        // On a run the message is about the API, not about the person.
        github.check(Res.string.code_write_error_rejected, Reason.REJECTED, Operation.CHANGE_RUN, "GitHub", detail = "No")
    }

    @Test
    fun everyReasonHasATextInEveryOperation() {
        for (reason in Reason.entries) {
            for (operation in Operation.entries) assertIs<UiText.Resource>(github.text(AppError.Refused(reason), operation).title)
        }
    }
}
