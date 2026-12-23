package one.zerosixteen.stackconnect.core.database

import androidx.room3.AutoMigration
import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.useWriterConnection
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlin.coroutines.CoroutineContext

@Database(
    version = 2,
    entities = [
        AccountEntity::class,
        SyncMetadataEntity::class,
        ReplyTemplateEntity::class,
        AppEntity::class,
        AppStoreVersionEntity::class,
        VersionBuildEntity::class,
        PhasedReleaseEntity::class,
        CustomerReviewEntity::class,
        PlayAppEntity::class,
        FcmCampaignEntity::class,
        CodeRepositoryEntity::class,
        CodeReviewDraftEntity::class,
        CodeReviewViewedEntity::class,
        NowCardStateEntity::class,
        StackProjectGroupEntity::class,
        StackProjectEntity::class,
        StackProjectItemEntity::class,
        CiPushSubscriptionEntity::class,
        AzureProjectHookEntity::class,
        PushHookEntity::class,
        RevenueEventEntity::class,
        RecordAnnotationEntity::class,
        CacheBlobEntity::class,
    ],
    // 2: the date of a scheduled release.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@ConstructedBy(StackDatabaseConstructor::class)
abstract class StackDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao

    abstract fun accountCleanupDao(): AccountCleanupDao

    abstract fun replyTemplateDao(): ReplyTemplateDao

    abstract fun appStoreDao(): AppStoreDao

    abstract fun customerReviewDao(): CustomerReviewDao

    abstract fun playAppDao(): PlayAppDao

    abstract fun campaignDao(): CampaignDao

    abstract fun codeRepositoryDao(): CodeRepositoryDao

    abstract fun codeReviewDao(): CodeReviewDao

    abstract fun nowCardDao(): NowCardDao

    abstract fun projectDao(): ProjectDao

    abstract fun pushDao(): PushDao

    abstract fun revenueEventDao(): RevenueEventDao

    abstract fun recordAnnotationDao(): RecordAnnotationDao

    abstract fun cacheBlobDao(): CacheBlobDao

    abstract fun maintenanceDao(): MaintenanceDao
}

/** Implemented by Room's compiler on each target. */
@Suppress("KotlinNoActualForExpect")
expect object StackDatabaseConstructor : RoomDatabaseConstructor<StackDatabase> {
    override fun initialize(): StackDatabase
}

const val DATABASE_FILE_NAME = "stackconnect.db"

/** The same SQLite on every target and Android version. */
fun RoomDatabase.Builder<StackDatabase>.buildStackDatabase(queryContext: CoroutineContext): StackDatabase =
    setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(queryContext)
        .build()

/**
 * Runs a write that can lose a race with an account deletion, like a sync that finishes late. The foreign key
 * refuses rows of an account that is gone: that write is dropped and `false` returned.
 */
suspend fun unlessAccountIsGone(write: suspend () -> Unit): Boolean = try {
    write()
    true
} catch (error: SQLiteException) {
    if (error.message?.contains("FOREIGN KEY constraint failed") != true) throw error
    false
}

/** Gives the space of deleted rows back; for after a factory reset. */
suspend fun StackDatabase.compact() = useWriterConnection { connection ->
    connection.usePrepared("VACUUM") { it.step() }
    Unit
}
