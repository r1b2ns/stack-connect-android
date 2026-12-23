package one.zerosixteen.stackconnect.core.backup

import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.model.FirebaseProjectMenuOrder
import one.zerosixteen.stackconnect.core.model.RecordAnnotation
import one.zerosixteen.stackconnect.core.model.RecordStorageKey
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.sync.data.AppAnnotations
import kotlin.time.Clock

/**
 * Favorites, archived records and orders. They live apart from what a sync writes, so those of apps that were never read
 * on this device apply at once.
 */
internal class MarksRestorer(private val stores: BackupStores, private val clock: Clock) {
    suspend fun restore(sections: BackupSections, run: RestoreRun): Boolean {
        val annotations = sections.annotations ?: BackupAnnotations()
        val records = (
            sections.codeRepositories.orEmpty().mapNotNull { it.toRecord(run) } +
                annotations.records.mapNotNull { it.toRecord(run) }
        ).associateByTo(LinkedHashMap()) { it.storageKey to it.recordId }
        for (flags in annotations.appFlags) {
            val accountId = run.accountId(flags.accountId) ?: continue
            val id = AppAnnotations.recordId(accountId, flags.appId)
            val record = records[RecordStorageKey.STORE_APP to id]
                ?: RecordAnnotation(RecordStorageKey.STORE_APP, id, accountId, updatedAt = clock.now())
            records[RecordStorageKey.STORE_APP to id] = record.copy(isFavorite = flags.isFavorite, isArchived = flags.isArchived)
        }
        val areSaved = records.isEmpty() || run.write {
            stores.database.recordAnnotationDao().save(records.values.map(RecordAnnotation::toEntity))
        }
        val areOrdersSaved = annotations.firebaseMenuOrders.isEmpty() || run.write {
            annotations.firebaseMenuOrders.forEach {
                val order = FirebaseProjectMenuOrder(it.projectId, it.orderedItems)
                stores.caches.save(CacheTypes.firebaseMenuOrder, CacheIds.firebaseMenuOrder(it.projectId), order, accountId = null)
            }
        }
        val areReportsSaved = annotations.analyticsReports.isEmpty() || run.write {
            annotations.analyticsReports.forEach {
                stores.preferences.set(PreferenceKeys.analyticsFavorites(it.appId), it.favorites.toSet())
                stores.preferences.set(PreferenceKeys.analyticsHidden(it.appId), it.hidden.toSet())
            }
        }
        return areSaved && areOrdersSaved && areReportsSaved
    }

    private fun BackupRecord.toRecord(run: RestoreRun): RecordAnnotation? = run.accountId(accountId)?.let { local ->
        RecordAnnotation(storageKey, recordId(recordId, accountId, local), local, isFavorite, isArchived, sortIndex, menuOrder, clock.now())
    }

    private fun BackupCodeRepository.toRecord(run: RestoreRun): RecordAnnotation? = run.accountId(accountId)?.let { local ->
        RecordAnnotation(
            storageKey = RecordStorageKey.CODE_REPOSITORY,
            recordId = AppAnnotations.recordId(local, repositoryId),
            accountId = local,
            isFavorite = isFavorite,
            isArchived = isArchived,
            sortIndex = sortIndex,
            updatedAt = clock.now(),
        )
    }

    companion object {
        /** An id that starts with its account follows it; any other stays. */
        fun recordId(recordId: String, fileAccountId: String, accountId: String): String =
            if (recordId.startsWith("$fileAccountId.")) accountId + recordId.removePrefix(fileAccountId) else recordId
    }
}
