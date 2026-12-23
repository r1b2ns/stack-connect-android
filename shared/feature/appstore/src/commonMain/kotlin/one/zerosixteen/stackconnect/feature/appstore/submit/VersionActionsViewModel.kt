package one.zerosixteen.stackconnect.feature.appstore.submit

import androidx.compose.ui.semantics.error
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.appstoreui.StoreAccess
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_phased_release_paused
import one.zerosixteen.stackconnect.core.resources.android_phased_release_resumed
import one.zerosixteen.stackconnect.core.resources.released_to_all_users
import one.zerosixteen.stackconnect.core.resources.review_cancelled
import one.zerosixteen.stackconnect.core.resources.submission_cancelled
import one.zerosixteen.stackconnect.core.resources.submitted_for_review
import one.zerosixteen.stackconnect.core.resources.version_deleted
import one.zerosixteen.stackconnect.core.resources.version_rejected
import one.zerosixteen.stackconnect.core.resources.version_released
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreVersionWriter
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.feature.appstore.common.toProblem
import one.zerosixteen.stackconnect.feature.appstore.submissions.event
import org.jetbrains.compose.resources.StringResource

/** What can be done with a version. Only what its state and the account allow is ever offered. */
enum class VersionAction(val button: AnalyticsButton, val confirmButton: AnalyticsButton?, val event: AnalyticsAction) {
    SUBMIT(AnalyticsButton.SUBMIT_FOR_REVIEW, AnalyticsButton.CONFIRM_SUBMIT, AnalyticsAction.SUBMIT_FOR_REVIEW),
    CANCEL_REVIEW(AnalyticsButton.CANCEL_REVIEW, AnalyticsButton.CONFIRM_CANCEL_REVIEW, AnalyticsAction.CANCEL_REVIEW),
    CANCEL_SUBMISSION(AnalyticsButton.CANCEL_SUBMISSION, AnalyticsButton.CONFIRM_CANCEL_SUBMISSION, AnalyticsAction.CANCEL_SUBMISSION),
    RELEASE(AnalyticsButton.RELEASE, AnalyticsButton.CONFIRM_RELEASE, AnalyticsAction.RELEASE_VERSION),
    REJECT(AnalyticsButton.REJECT, AnalyticsButton.CONFIRM_REJECT, AnalyticsAction.REJECT_VERSION),
    DELETE(AnalyticsButton.DELETE, AnalyticsButton.CONFIRM_DELETE, AnalyticsAction.DELETE_VERSION),
    RELEASE_TO_ALL(
        AnalyticsButton.COMPLETE_PHASED_RELEASE,
        AnalyticsButton.CONFIRM_COMPLETE_PHASED_RELEASE,
        AnalyticsAction.COMPLETE_PHASED_RELEASE,
    ),
    PAUSE(AnalyticsButton.PAUSE_PHASED_RELEASE, null, AnalyticsAction.PAUSE_PHASED_RELEASE),
    RESUME(AnalyticsButton.RESUME_PHASED_RELEASE, null, AnalyticsAction.PAUSE_PHASED_RELEASE),
    ;

    val isDestructive: Boolean get() = this in setOf(CANCEL_REVIEW, CANCEL_SUBMISSION, REJECT, DELETE)
}

/** The actions of a version in the order they are shown, the main one last. */
internal fun versionActions(state: AppStoreState?, phased: PhasedReleaseStatus?, account: AccountModel?): List<VersionAction> {
    if (account == null) return emptyList()
    val all = when (state) {
        AppStoreState.PREPARE_FOR_SUBMISSION -> listOf(VersionAction.DELETE, VersionAction.SUBMIT)

        AppStoreState.DEVELOPER_REJECTED -> listOf(VersionAction.SUBMIT)

        AppStoreState.PENDING_DEVELOPER_RELEASE -> listOf(VersionAction.REJECT, VersionAction.RELEASE)

        AppStoreState.WAITING_FOR_REVIEW, AppStoreState.IN_REVIEW -> listOf(VersionAction.CANCEL_REVIEW)

        AppStoreState.READY_FOR_REVIEW -> listOf(VersionAction.CANCEL_SUBMISSION)

        AppStoreState.READY_FOR_SALE -> when (phased) {
            PhasedReleaseStatus.ACTIVE -> listOf(VersionAction.PAUSE, VersionAction.RELEASE_TO_ALL)
            PhasedReleaseStatus.PAUSED -> listOf(VersionAction.RESUME, VersionAction.RELEASE_TO_ALL)
            else -> emptyList()
        }

        else -> emptyList()
    }
    return all.filter {
        if (it == VersionAction.REJECT || it == VersionAction.DELETE) {
            account.canDelete(AccountRuleResource.VERSION)
        } else {
            account.canEdit(AccountRuleResource.VERSION)
        }
    }
}

/** What covers the screen while the user decides about a version. */
sealed interface VersionPrompt {
    /** The pieces of a submission are being read. */
    data object Checking : VersionPrompt

    data class Missing(val pieces: List<MissingPiece>) : VersionPrompt

    data class Checklist(val version: AppStoreVersionModel, val checklist: ReviewChecklist) : VersionPrompt

    data class Confirm(val action: VersionAction, val version: AppStoreVersionModel) : VersionPrompt

    /** Apple refused one more submission. */
    data object LimitReached : VersionPrompt
}

class VersionActionDependencies(
    val access: StoreAccess,
    val apps: AppStoreAppRepository,
    val writer: AppStoreVersionWriter,
    val checklist: ReviewChecklistLoader,
    val preferences: PreferenceStore,
)

/** Asks, checks and runs the actions of a version, for the two screens that have them. */
abstract class VersionActionsViewModel(
    protected val accountId: String,
    protected val actions: VersionActionDependencies,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
) : FeatureViewModel(tracker, screen) {
    private val currentPrompt = MutableStateFlow<VersionPrompt?>(null)

    val prompt: StateFlow<VersionPrompt?> = currentPrompt.asStateFlow()

    /** Something changed that is not in the stored version. */
    protected abstract suspend fun onActionDone(action: VersionAction)

    fun ask(action: VersionAction, version: AppStoreVersionModel) {
        if (isWriting.value || currentPrompt.value != null) return
        tap(action.button)
        when {
            action == VersionAction.SUBMIT -> check(version)
            action.confirmButton == null -> run(action, version)
            else -> currentPrompt.value = VersionPrompt.Confirm(action, version)
        }
    }

    fun confirm() {
        when (val prompt = currentPrompt.value) {
            is VersionPrompt.Confirm -> {
                prompt.action.confirmButton?.let(::tap)
                currentPrompt.value = null
                run(prompt.action, prompt.version)
            }

            // The list stays until the version is on its way.
            is VersionPrompt.Checklist -> {
                tap(AnalyticsButton.CONFIRM_SUBMIT, AnalyticsScreen.PRE_SUBMIT_CHECKLIST)
                run(VersionAction.SUBMIT, prompt.version)
            }

            else -> {}
        }
    }

    fun closePrompt() {
        when (currentPrompt.value) {
            null -> {
                return
            }

            VersionPrompt.Checking -> {
                return
            }

            is VersionPrompt.Checklist -> {
                if (isWriting.value) return
                tap(AnalyticsButton.CANCEL, AnalyticsScreen.PRE_SUBMIT_CHECKLIST)
            }

            is VersionPrompt.Missing -> {
                tap(AnalyticsButton.OK)
            }

            else -> {
                tap(AnalyticsButton.CANCEL)
            }
        }
        currentPrompt.value = null
    }

    fun manageSubmissions() {
        tap(AnalyticsButton.MANAGE_SUBMISSIONS)
        currentPrompt.value = null
    }

    private fun check(version: AppStoreVersionModel) {
        currentPrompt.value = VersionPrompt.Checking
        viewModelScope.launch {
            val outcome = actions.checklist.load(accountId, version)
            val missing = outcome.getOrNull()?.missing.orEmpty()
            track(
                AnalyticsAction.PRE_SUBMIT_VALIDATION,
                outcome,
                mapOf(AnalyticsParameterKey.COUNT to missing.size.analytics),
            )
            currentPrompt.value = when (outcome) {
                is Outcome.Failure -> {
                    show(outcome.error.toProblem())
                    null
                }

                is Outcome.Success -> {
                    when {
                        missing.isNotEmpty() -> {
                            VersionPrompt.Missing(missing)
                        }

                        actions.preferences.get(PreferenceKeys.preReviewChecklistEnabled) -> {
                            VersionPrompt.Checklist(version, outcome.value)
                        }

                        else -> {
                            VersionPrompt.Confirm(VersionAction.SUBMIT, version)
                        }
                    }
                }
            }
        }
    }

    private fun run(action: VersionAction, version: AppStoreVersionModel) = write(
        action.event,
        details = when (action) {
            VersionAction.PAUSE -> mapOf(AnalyticsParameterKey.ENABLED to true.analytics)
            VersionAction.RESUME -> mapOf(AnalyticsParameterKey.ENABLED to false.analytics)
            else -> emptyMap()
        },
        onFailure = { error ->
            currentPrompt.value = VersionPrompt.LimitReached.takeIf { AppStoreErrors.isConcurrentSubmissionLimit(error) }
            if (currentPrompt.value == null) show(error.toProblem(version.appId))
        },
        change = { actions.access.withAccount(accountId) { perform(it, action, version) } },
    ) {
        currentPrompt.value = null
        tell(action.done)
        onActionDone(action)
    }

    private suspend fun perform(account: AccountModel, action: VersionAction, version: AppStoreVersionModel): Outcome<*> {
        val writer = actions.writer
        return when (action) {
            VersionAction.SUBMIT -> writer.submit(account, version)
            VersionAction.CANCEL_REVIEW, VersionAction.CANCEL_SUBMISSION -> writer.withdraw(account, version)
            VersionAction.RELEASE -> writer.release(account, version)
            VersionAction.REJECT -> writer.reject(account, version)
            VersionAction.DELETE -> writer.delete(account, version)
            VersionAction.RELEASE_TO_ALL -> writer.setPhasedRelease(account, version.id, PhasedReleaseStatus.COMPLETE)
            VersionAction.PAUSE -> writer.setPhasedRelease(account, version.id, PhasedReleaseStatus.PAUSED)
            VersionAction.RESUME -> writer.setPhasedRelease(account, version.id, PhasedReleaseStatus.ACTIVE)
        }
    }

    private val VersionAction.done: StringResource
        get() = when (this) {
            VersionAction.SUBMIT -> Res.string.submitted_for_review
            VersionAction.CANCEL_REVIEW -> Res.string.review_cancelled
            VersionAction.CANCEL_SUBMISSION -> Res.string.submission_cancelled
            VersionAction.RELEASE -> Res.string.version_released
            VersionAction.REJECT -> Res.string.version_rejected
            VersionAction.DELETE -> Res.string.version_deleted
            VersionAction.RELEASE_TO_ALL -> Res.string.released_to_all_users
            VersionAction.PAUSE -> Res.string.android_phased_release_paused
            VersionAction.RESUME -> Res.string.android_phased_release_resumed
        }
}
