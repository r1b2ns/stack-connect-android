package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.model.BetaFeedbackModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.sync.appstore.WriteLocks
import one.zerosixteen.stackconnect.core.sync.appstore.require

/** What testers sent from TestFlight. Never stored: it is about people, and the addresses of the screenshots expire. */
class AppStoreFeedbackRepository(private val connections: AccountConnections) {
    private val locks = WriteLocks()
    private val lists = LastAnswers<List<BetaFeedbackModel>>()
    private val deletions = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** The ids of what was deleted, from the list or from a detail over it. */
    val deleted: Flow<String> = deletions.asSharedFlow()

    /** The newest first. `null` until it was read once. */
    fun observe(accountId: String, appId: String, kind: BetaFeedbackKind): Flow<List<BetaFeedbackModel>?> =
        lists.observe(key(accountId, appId, kind))

    suspend fun refresh(accountId: String, appId: String, kind: BetaFeedbackKind): Outcome<Unit> = outcomeOf {
        val read = connections
            .appStore(accountId)
            .getOrThrow()
            .feedback(kind, appId, LIMIT)
            .getOrThrow()
        lists.save(key(accountId, appId, kind), read.sortedByDescending { it.createdDate })
    }

    /** `null` when the tester sent the crash without one. */
    suspend fun crashLog(accountId: String, feedbackId: String): Outcome<String?> = outcomeOf {
        connections
            .appStore(accountId)
            .getOrThrow()
            .crashLog(feedbackId)
            .getOrThrow()
            ?.ifBlank { null }
    }

    /** For everybody of the team. It cannot be undone. */
    suspend fun delete(account: AccountModel, feedback: BetaFeedbackModel): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canDelete, AccountRuleResource.TEST_FLIGHT)
        locks.withLock(account.id, feedback.id) {
            connections
                .appStore(account.id)
                .getOrThrow()
                .deleteFeedback(feedback)
                .orGone()
            lists.changeAll { all -> all.filter { it.id != feedback.id } }
            deletions.emit(feedback.id)
        }
    }

    private fun key(accountId: String, appId: String, kind: BetaFeedbackKind) = "$accountId/$appId/$kind"

    private companion object {
        /** As much as App Store Connect gives. */
        const val LIMIT = 200
    }
}
