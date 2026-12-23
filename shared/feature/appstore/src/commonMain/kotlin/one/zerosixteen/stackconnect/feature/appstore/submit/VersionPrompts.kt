package one.zerosixteen.stackconnect.feature.appstore.submit

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.WaitDialog
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.shortTitle
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.CheckMark
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackChecklistRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_filled
import one.zerosixteen.stackconnect.core.resources.android_status_success
import one.zerosixteen.stackconnect.core.resources.app_store_release
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_cancel_the
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_cancel_the_2241
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_delete_version
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_reject_version
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_release_version
import one.zerosixteen.stackconnect.core.resources.are_you_sure_you_want_to_submit_version
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.build
import one.zerosixteen.stackconnect.core.resources.cancel
import one.zerosixteen.stackconnect.core.resources.cancel_review
import one.zerosixteen.stackconnect.core.resources.cancel_submission
import one.zerosixteen.stackconnect.core.resources.checking_submission
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delete_version
import one.zerosixteen.stackconnect.core.resources.demo_account
import one.zerosixteen.stackconnect.core.resources.disabled
import one.zerosixteen.stackconnect.core.resources.enabled
import one.zerosixteen.stackconnect.core.resources.error
import one.zerosixteen.stackconnect.core.resources.manage_submissions
import one.zerosixteen.stackconnect.core.resources.none
import one.zerosixteen.stackconnect.core.resources.not_required
import one.zerosixteen.stackconnect.core.resources.phased_release
import one.zerosixteen.stackconnect.core.resources.reject
import one.zerosixteen.stackconnect.core.resources.reject_version
import one.zerosixteen.stackconnect.core.resources.release
import one.zerosixteen.stackconnect.core.resources.release_to_all
import one.zerosixteen.stackconnect.core.resources.release_to_all_users
import one.zerosixteen.stackconnect.core.resources.release_version
import one.zerosixteen.stackconnect.core.resources.release_version_to_all_users_now_this
import one.zerosixteen.stackconnect.core.resources.review_checklist
import one.zerosixteen.stackconnect.core.resources.review_the_details_below_before
import one.zerosixteen.stackconnect.core.resources.screenshots_0673
import one.zerosixteen.stackconnect.core.resources.submission_limit_reached
import one.zerosixteen.stackconnect.core.resources.submit
import one.zerosixteen.stackconnect.core.resources.submit_for_review
import one.zerosixteen.stackconnect.core.resources.this_version_cant_be_submitted_for
import one.zerosixteen.stackconnect.core.resources.version
import one.zerosixteen.stackconnect.core.resources.whats_new
import one.zerosixteen.stackconnect.core.resources.youve_reached_apples_limit_of_review
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The dialogs and the checklist of [viewModel]. */
@Composable
internal fun VersionPrompts(viewModel: VersionActionsViewModel, onManageSubmissions: () -> Unit) {
    val prompt by viewModel.prompt.collectAsStateWithLifecycle()
    val isWriting by viewModel.isWriting.collectAsStateWithLifecycle()
    VersionPromptView(prompt, isWriting, viewModel::confirm, viewModel::closePrompt) {
        viewModel.manageSubmissions()
        onManageSubmissions()
    }
}

@Composable
internal fun VersionPromptView(
    prompt: VersionPrompt?,
    isWriting: Boolean,
    onConfirm: () -> Unit,
    onClose: () -> Unit,
    onManageSubmissions: () -> Unit,
) {
    when (prompt) {
        null -> {}

        VersionPrompt.Checking -> {
            WaitDialog(stringResource(Res.string.checking_submission))
        }

        is VersionPrompt.Missing -> {
            val pieces = prompt.pieces.map { "• " + stringResource(it.text) }
            StackErrorDialog(
                stringResource(Res.string.error),
                (listOf(stringResource(Res.string.this_version_cant_be_submitted_for)) + pieces).joinToString("\n"),
                onClose,
            )
        }

        is VersionPrompt.Checklist -> {
            TrackedScreen(AnalyticsScreen.PRE_SUBMIT_CHECKLIST) {
                ReviewChecklistSheet(prompt.checklist, isWriting, onConfirm, onClose)
            }
        }

        is VersionPrompt.Confirm -> {
            val words = prompt.action.question ?: return
            StackConfirmDialog(
                title = stringResource(words.title),
                message = stringResource(words.message, prompt.version.versionString ?: MISSING),
                confirmText = stringResource(words.confirm),
                onConfirm = onConfirm,
                onDismiss = onClose,
                isDestructive = prompt.action.isDestructive,
            )
        }

        VersionPrompt.LimitReached -> {
            StackConfirmDialog(
                title = stringResource(Res.string.submission_limit_reached),
                message = stringResource(Res.string.youve_reached_apples_limit_of_review, AppStoreErrors.CONCURRENT_SUBMISSIONS),
                confirmText = stringResource(Res.string.manage_submissions),
                onConfirm = onManageSubmissions,
                onDismiss = onClose,
            )
        }
    }
}

private class Question(val title: StringResource, val message: StringResource, val confirm: StringResource)

private val VersionAction.question: Question?
    get() = when (this) {
        VersionAction.SUBMIT -> {
            Question(Res.string.submit_for_review, Res.string.are_you_sure_you_want_to_submit_version, Res.string.submit)
        }

        VersionAction.CANCEL_REVIEW -> {
            Question(Res.string.cancel_review, Res.string.are_you_sure_you_want_to_cancel_the, Res.string.cancel_review)
        }

        VersionAction.CANCEL_SUBMISSION -> {
            Question(Res.string.cancel_submission, Res.string.are_you_sure_you_want_to_cancel_the_2241, Res.string.cancel_submission)
        }

        VersionAction.RELEASE -> {
            Question(Res.string.release_version, Res.string.are_you_sure_you_want_to_release_version, Res.string.release)
        }

        VersionAction.REJECT -> {
            Question(Res.string.reject_version, Res.string.are_you_sure_you_want_to_reject_version, Res.string.reject)
        }

        VersionAction.DELETE -> {
            Question(Res.string.delete_version, Res.string.are_you_sure_you_want_to_delete_version, Res.string.delete)
        }

        VersionAction.RELEASE_TO_ALL -> {
            Question(Res.string.release_to_all_users, Res.string.release_version_to_all_users_now_this, Res.string.release_to_all)
        }

        VersionAction.PAUSE, VersionAction.RESUME -> {
            null
        }
    }

/** A last look before a version goes to Apple. "Submit" sends it: there is no other question. */
@Composable
internal fun ReviewChecklistSheet(checklist: ReviewChecklist, isSubmitting: Boolean, onSubmit: () -> Unit, onClose: () -> Unit) =
    StackBottomSheet(onClose, title = stringResource(Res.string.review_checklist), opensFully = true) {
        Text(
            stringResource(Res.string.review_the_details_below_before),
            Modifier.padding(horizontal = Spacing.l).padding(bottom = Spacing.s),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val filled = stringResource(Res.string.android_filled)
        val notRequired = stringResource(Res.string.not_required)
        val rows = listOf(
            Res.string.build to (checklist.build ?: stringResource(Res.string.none)),
            Res.string.whats_new to if (checklist.whatsNew == ReviewChecklist.WhatsNew.NOT_REQUIRED) notRequired else filled,
            Res.string.version to (checklist.version ?: MISSING),
            Res.string.demo_account to if (checklist.demoAccount == ReviewChecklist.DemoAccount.NOT_REQUIRED) notRequired else filled,
            Res.string.screenshots_0673 to filled,
            Res.string.app_store_release to checklist.releaseType.shortTitle.asString(),
            Res.string.phased_release to stringResource(if (checklist.isPhased) Res.string.enabled else Res.string.disabled),
        )
        rows.forEach { (title, value) ->
            StackChecklistRow(stringResource(title), CheckMark.DONE, stringResource(Res.string.android_status_success), value = value)
        }
        StackFlowActions(
            stringResource(Res.string.submit),
            onSubmit,
            Modifier.padding(horizontal = Spacing.l).padding(top = Spacing.l),
            isPrimaryBusy = isSubmitting,
            secondaryText = stringResource(Res.string.cancel),
            onSecondary = onClose,
        )
    }

private val previewVersion =
    AppStoreVersionModel("v", AppPlatform.IOS, AppStoreState.PREPARE_FOR_SUBMISSION, versionString = "4.3.0", appId = "1")

@Composable
private fun PreviewPrompt(prompt: VersionPrompt) = PreviewTheme { VersionPromptView(prompt, isWriting = false, {}, {}, {}) }

@StackScreenPreview
@Composable
private fun ChecklistPreview() = PreviewPrompt(
    VersionPrompt.Checklist(previewVersion, ReviewChecklist("345", ReviewChecklist.WhatsNew.FILLED, "4.3.0", hasScreenshots = true)),
)

@StackScreenPreview
@Composable
private fun MissingPreview() = PreviewPrompt(VersionPrompt.Missing(MissingPiece.entries))

@StackScreenPreview
@Composable
private fun ConfirmPreview() = PreviewPrompt(VersionPrompt.Confirm(VersionAction.REJECT, previewVersion))

@StackScreenPreview
@Composable
private fun CheckingPreview() = PreviewPrompt(VersionPrompt.Checking)
