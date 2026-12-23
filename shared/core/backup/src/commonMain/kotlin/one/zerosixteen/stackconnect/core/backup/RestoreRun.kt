package one.zerosixteen.stackconnect.core.backup

import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome

/** What an import did so far. */
internal class RestoreRun {
    var report = BackupImportReport()

    /** From the ids of the file to those of this device. */
    val accountIds = mutableMapOf<String, String>()

    /** The accounts here once those of the file were written. */
    var localAccountIds: Set<String> = emptySet()
    var writes = 0
        private set
    var storageFailures = 0
        private set

    suspend fun write(block: suspend () -> Unit): Boolean = count(storageOutcome(block))

    fun count(outcome: Outcome<*>): Boolean {
        val hasSucceeded = outcome is Outcome.Success
        if (hasSucceeded) writes++ else storageFailures++
        return hasSucceeded
    }

    /** The account here, `null` when it is not. */
    fun accountId(fileId: String): String? = (accountIds[fileId] ?: fileId).takeIf { it in localAccountIds }

    /** An item of an account that is not here is kept as it is. */
    fun item(item: StackProjectItem): StackProjectItem {
        val account = item.accountId?.let { accountIds[it] } ?: return item
        return when (item) {
            is StackProjectItem.AppStoreApp -> item.copy(accountId = account)
            is StackProjectItem.GooglePlayApp -> item.copy(accountId = account)
            is StackProjectItem.FirebaseProject -> item.copy(accountId = account)
            is StackProjectItem.Repository -> item.copy(accountId = account)
            is StackProjectItem.Unknown -> item
        }
    }
}
