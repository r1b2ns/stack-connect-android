package one.zerosixteen.stackconnect.core.database

import androidx.room3.Dao
import androidx.room3.Embedded
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Relation
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import kotlin.time.Instant

data class ProjectWithItems(
    @Embedded val project: StackProjectEntity,
    @Relation(parentColumns = ["id"], entityColumns = ["project_id"])
    val items: List<StackProjectItemEntity>,
)

@Dao
interface ProjectDao {
    @Transaction
    @Query("SELECT * FROM stack_project ORDER BY sort_index, created_at, id")
    fun observeAll(): Flow<List<ProjectWithItems>>

    @Transaction
    @Query("SELECT * FROM stack_project WHERE id = :id")
    fun observe(id: String): Flow<ProjectWithItems?>

    @Upsert
    suspend fun upsertProject(project: StackProjectEntity)

    @Query("DELETE FROM stack_project_item WHERE project_id = :projectId")
    suspend fun deleteItems(projectId: String)

    @Insert
    suspend fun insertItems(items: List<StackProjectItemEntity>)

    @Transaction
    suspend fun save(project: ProjectWithItems) {
        upsertProject(project.project)
        deleteItems(project.project.id)
        insertItems(project.items)
    }

    @Query("DELETE FROM stack_project WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM stack_project_group ORDER BY sort_index, created_at, id")
    fun observeGroups(): Flow<List<StackProjectGroupEntity>>

    @Upsert
    suspend fun saveGroup(group: StackProjectGroupEntity)

    /** The projects of the group stay, ungrouped. */
    @Query("DELETE FROM stack_project_group WHERE id = :id")
    suspend fun deleteGroup(id: String)
}

fun StackProject.toEntities(): ProjectWithItems = ProjectWithItems(
    project = StackProjectEntity(
        id = id,
        name = name,
        createdAt = createdAt.toEpochMilliseconds(),
        sortIndex = sortIndex,
        color = color?.raw,
        description = description,
        groupId = groupId,
        icon = icon?.let(::toJson),
    ),
    items = items.mapIndexed { position, item ->
        val favoritePosition = favoriteItems.indexOf(item).takeIf { it >= 0 }
        StackProjectItemEntity(
            projectId = id,
            position = position,
            type = item.provider?.raw,
            // An item of an unknown kind is kept whatever its account: it cannot be checked.
            accountId = item.accountId.takeIf { item !is StackProjectItem.Unknown },
            externalRef = item.externalRef,
            isFavorite = favoritePosition != null,
            favoritePosition = favoritePosition,
            rawJson = toJson(item),
        )
    },
)

fun ProjectWithItems.toModel(): StackProject {
    val sorted = items.sortedBy { it.position }
    return StackProject(
        id = project.id,
        name = project.name,
        items = sorted.map { fromJson(it.rawJson) },
        createdAt = Instant.fromEpochMilliseconds(project.createdAt),
        sortIndex = project.sortIndex,
        favoriteItems = sorted.filter { it.isFavorite }.sortedBy { it.favoritePosition }.map { fromJson(it.rawJson) },
        color = project.color?.let(StackProjectColor::fromRaw),
        description = project.description,
        groupId = project.groupId,
        icon = project.icon?.let { fromJson(it) },
    )
}
