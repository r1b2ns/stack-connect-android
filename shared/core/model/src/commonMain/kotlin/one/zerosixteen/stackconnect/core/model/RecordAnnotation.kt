package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * The user's own data about a normalized record: favorite, archived, order. Kept apart from the caches (own type
 * name `"annotation.record"`), so sync never writes it and a cache purge (schema change, stale deletion) leaves
 * it intact.
 */
@Serializable
data class RecordAnnotation(
    /** `NormalizedRecord.storageKey` of the annotated record's type. */
    val storageKey: String,
    val recordId: String,
    val accountId: String,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val sortIndex: Int? = null,
    /** The user's order of the record's menu (e.g. a Growth project's sections, by `GrowthCapability` raw value). */
    val menuOrder: List<String>? = null,
    val updatedAt: Instant,
)

/** What a [RecordAnnotation] is about. The values are shared with iOS backups: never rename one. */
object RecordStorageKey {
    const val STORE_APP = "stores.app"
    const val GROWTH_PROJECT = "growth.project"
    const val CODE_REPOSITORY = "code.repository"
}
