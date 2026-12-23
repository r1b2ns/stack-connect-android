package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.database.RecordAnnotationDao
import one.zerosixteen.stackconnect.core.database.RecordAnnotationEntity
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.database.unlessAccountIsGone
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem
import one.zerosixteen.stackconnect.core.model.RecordAnnotation
import one.zerosixteen.stackconnect.core.model.RecordStorageKey
import kotlin.time.Clock

/** Favorites and archived records. They live apart from the caches, so no sync can lose them. */
class AppAnnotations(private val dao: RecordAnnotationDao, private val clock: Clock) {
    fun observe(storageKey: String = RecordStorageKey.STORE_APP): Flow<Map<String, RecordAnnotation>> =
        dao.observe(storageKey).map { rows -> rows.map(RecordAnnotationEntity::toModel).associateBy { it.recordId } }

    suspend fun all(storageKey: String = RecordStorageKey.STORE_APP): Map<String, RecordAnnotation> = observe(storageKey).first()

    /** [externalId] is the id of the app at App Store Connect, its package at Google Play or the id of a repository. */
    suspend fun change(
        accountId: String,
        externalId: String,
        storageKey: String = RecordStorageKey.STORE_APP,
        change: (RecordAnnotation) -> RecordAnnotation,
    ): Boolean {
        val id = recordId(accountId, externalId)
        val stored = dao.find(storageKey, id)?.toModel() ?: RecordAnnotation(storageKey, id, accountId, updatedAt = clock.now())
        return unlessAccountIsGone { dao.save(listOf(change(stored).copy(updatedAt = clock.now()).toEntity())) }
    }

    suspend fun setFavorite(accountId: String, externalId: String, isFavorite: Boolean) =
        change(accountId, externalId) { it.copy(isFavorite = isFavorite) }

    suspend fun setArchived(accountId: String, externalId: String, isArchived: Boolean) =
        change(accountId, externalId) { it.copy(isArchived = isArchived) }

    companion object {
        /** The same as on iOS: a backup carries it. */
        fun recordId(accountId: String, externalId: String): String = "$accountId.$externalId"
    }
}

internal fun AppModel.annotated(annotations: Map<String, RecordAnnotation>): AppModel {
    val own = annotations[AppAnnotations.recordId(accountId, id)] ?: return copy(isFavorite = false, isArchived = false)
    return copy(isFavorite = own.isFavorite, isArchived = own.isArchived)
}

internal fun GooglePlayAppItem.annotated(accountId: String, annotations: Map<String, RecordAnnotation>): GooglePlayAppItem {
    val own = annotations[AppAnnotations.recordId(accountId, packageName)] ?: return copy(isFavorite = false, isArchived = false)
    return copy(isFavorite = own.isFavorite, isArchived = own.isArchived)
}
