package one.zerosixteen.stackconnect.core.sync.appstore

import kotlinx.coroutines.sync.withLock
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.ReviewSubmissionModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import one.zerosixteen.stackconnect.core.resources.done
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome

/** The App Review submissions of an app. Nothing is stored: only the service knows how many are in progress. */
class AppStoreSubmissionRepository(private val connections: AccountConnections, private val apps: AppStoreAppRepository) {
    private val locks = WriteLocks()

    /** Drafts first, then the newest. */
    suspend fun load(accountId: String, appId: String): Outcome<List<ReviewSubmissionModel>> = outcomeOf {
        connections
            .appStore(accountId)
            .getOrThrow()
            .reviewSubmissions(appId)
            .getOrThrow()
            .sortedWith(compareByDescending<ReviewSubmissionModel> { it.state == DRAFT }.thenByDescending { it.submittedDate })
    }

    suspend fun submit(account: AccountModel, submission: ReviewSubmissionModel): Outcome<Unit> = storageOutcome {
        account.require(AccountModel::canEdit, AccountRuleResource.VERSION)
        change(account, submission, Goal(done = setOf("WAITING_FOR_REVIEW", "IN_REVIEW"), from = setOf(DRAFT))) {
            submitReviewSubmission(submission.id)
        }
    }

    /** An empty draft cannot be removed: `Refused(SUBMISSION_NOT_REMOVABLE)`. The next submission uses it again. */
    suspend fun discard(account: AccountModel, submission: ReviewSubmissionModel): Outcome<Unit> = storageOutcome {
        account.require(AccountModel::canDelete, AccountRuleResource.VERSION)
        // A draft that was emptied can leave the answer.
        change(account, submission, Goal(done = setOf(null, "CANCELING", "COMPLETING", "COMPLETE"), from = discardable)) {
            discardReviewSubmission(submission.id)
        }
    }

    private suspend fun change(
        account: AccountModel,
        submission: ReviewSubmissionModel,
        goal: Goal,
        write: suspend AppStoreConnection.() -> Outcome<Unit>,
    ) = locks.withLock(account.id, submission.id) {
        val connection = connections.appStore(account.id).getOrThrow()
        val current = connection.state(submission).getOrThrow()
        if (current !in goal.done) {
            if (current !in goal.from) throw AppError.Refused(AppError.Refused.Reason.CHANGED_ELSEWHERE)
            val error = connection.write().errorOrNull()
            if (error != null && !(error.isAmbiguous && connection.isAt(goal, submission))) throw error
        }
        // The versions show the change too; the list of submissions already says how it went.
        apps.refreshVersions(account.id, submission.appId).onFailure {
            log.w { "The versions were not read after a change of a submission: ${it::class.simpleName}" }
        }
    }

    private suspend fun AppStoreConnection.isAt(goal: Goal, submission: ReviewSubmissionModel): Boolean =
        when (val answer = state(submission)) {
            is Outcome.Success -> answer.value in goal.done
            is Outcome.Failure -> false
        }

    private suspend fun AppStoreConnection.state(submission: ReviewSubmissionModel): Outcome<String?> =
        reviewSubmissions(submission.appId).map { all -> all.firstOrNull { it.id == submission.id }?.state }

    /** States by raw value; `null` is a submission that is gone. */
    private class Goal(val done: Set<String?>, val from: Set<String>)

    companion object {
        const val DRAFT: String = "READY_FOR_REVIEW"

        /** The rest is over, or about to be. */
        val discardable: Set<String> = setOf(DRAFT, "WAITING_FOR_REVIEW", "IN_REVIEW", "UNRESOLVED_ISSUES")
        private val log = StackLog.tag("AppStore")
    }
}
