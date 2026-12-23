package one.zerosixteen.stackconnect.core.now.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.transform
import one.zerosixteen.stackconnect.core.model.SyncMetadata
import one.zerosixteen.stackconnect.core.now.NowBoard
import one.zerosixteen.stackconnect.core.now.NowFeed
import one.zerosixteen.stackconnect.core.now.NowReadState
import one.zerosixteen.stackconnect.core.now.NowSyncState
import one.zerosixteen.stackconnect.core.sync.SyncState
import java.time.ZoneId
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** A reading of Now. @param updatedAt when an account last synced, `null` when none did */
class NowSnapshot(val board: NowBoard, val updatedAt: Instant?)

/** @param syncMetadata by account id */
class NowRepositoryDependencies(
    val reader: NowDataReader,
    val readStates: NowReadStates,
    val syncMetadata: Flow<Map<String, SyncMetadata>>,
    val syncState: Flow<SyncState>,
    val clock: Clock,
    val zone: () -> ZoneId = ZoneId::systemDefault,
)

/**
 * What Now shows, from stored data only. The board, its gallery, its lists, "All apps and accounts" and the widgets of the
 * home screen read the same one, so nothing is built twice.
 */
class NowRepository(private val dependencies: NowRepositoryDependencies, scope: CoroutineScope) {
    /** Again when something changed, no more than every [PAUSE], and each minute because cards age. Only while somebody looks. */
    val snapshots: Flow<NowSnapshot> = combine(
        dependencies.reader.sources,
        dependencies.readStates.state,
        dependencies.syncMetadata,
        dependencies.syncState.map { SyncProgress(it.isSyncing, it.accountsInProgress) }.distinctUntilChanged(),
        minutes(),
    ) { sources, readState, metadata, progress, _ -> Input(sources, readState, metadata, progress) }
        .conflate()
        .transform { input ->
            emit(build(input))
            delay(PAUSE)
        }.shareIn(scope, SharingStarted.WhileSubscribed(LINGER), replay = 1)

    private class Input(
        val sources: NowSources,
        val readState: NowReadState,
        val metadata: Map<String, SyncMetadata>,
        val progress: SyncProgress,
    )

    private data class SyncProgress(val isSyncing: Boolean, val accountsInProgress: Set<String>)

    private suspend fun build(input: Input): NowSnapshot {
        val zone = dependencies.zone()
        val data = dependencies.reader.read(input.sources, dependencies.clock.now(), input.readState.seenCardIds)
        val metadata = input.metadata.filterKeys { it in data.accounts }
        val sync = NowSyncState(
            isSyncing = input.progress.isSyncing,
            syncedAccountIds = metadata.keys,
            failedAccountIds = metadata.values
                .filter { it.lastError != null && it.accountId !in input.progress.accountsInProgress }
                .mapTo(mutableSetOf()) { it.accountId },
        )
        val feed = NowFeed.of(data, input.readState, sync, zone)
        return NowSnapshot(NowBoard(data, feed, zone), metadata.values.maxOfOrNull { it.lastSyncedAt })
    }

    private fun minutes(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(1.minutes)
        }
    }

    private companion object {
        val PAUSE = 400.milliseconds

        /** Between two screens nothing is read again. */
        val LINGER = 5.seconds
    }
}
