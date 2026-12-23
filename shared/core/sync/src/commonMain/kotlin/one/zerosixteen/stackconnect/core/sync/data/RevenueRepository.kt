package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.database.PushDao
import one.zerosixteen.stackconnect.core.database.RevenueEventDao
import one.zerosixteen.stackconnect.core.database.RevenueEventEntity
import one.zerosixteen.stackconnect.core.database.toEntity
import one.zerosixteen.stackconnect.core.database.toModel
import one.zerosixteen.stackconnect.core.database.unlessAccountIsGone
import one.zerosixteen.stackconnect.core.model.PushHookKind
import one.zerosixteen.stackconnect.core.model.RevenueEvent
import one.zerosixteen.stackconnect.core.model.RevenueEventProvider
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/**
 * Keeps the sales a push alert brings. Record before the notification shows: the push service keeps no copy, so an alert that
 * is lost here is lost for good. An event that is already there, or whose account is gone, changes nothing.
 */
fun interface RevenueRecorder {
    suspend fun record(events: List<RevenueEvent>): Outcome<Unit>
}

/** The revenue alerts this device received. No store is asked for anything. */
class RevenueRepository(private val dao: RevenueEventDao, private val push: PushDao, private val clock: Clock) : RevenueRecorder {
    override suspend fun record(events: List<RevenueEvent>): Outcome<Unit> = storageOutcome {
        val since = (clock.now() - KEPT).toEpochMilliseconds()
        unlessAccountIsGone { dao.record(events.map(RevenueEvent::toEntity), since, MAX_EVENTS) }
    }.map { }

    /** The newest first. */
    fun observe(accountId: String, appId: String): Flow<List<RevenueEvent>> =
        dao.observeOfApp(accountId, appId, (clock.now() - KEPT).toEpochMilliseconds()).map { it.map(RevenueEventEntity::toModel) }

    /** App Store alerts are turned on for one app, those of Google Play for the account. */
    fun observeAlertsOn(provider: RevenueEventProvider, accountId: String, appId: String): Flow<Boolean> = push
        .observeHooks()
        .map { hooks ->
            hooks.map { it.toModel() }.any { hook ->
                hook.accountId == accountId && when (provider) {
                    RevenueEventProvider.APP_STORE -> hook.kind == PushHookKind.APP_STORE_REVENUE && hook.apps.any { it.appId == appId }
                    RevenueEventProvider.GOOGLE_PLAY -> hook.kind == PushHookKind.GOOGLE_PLAY_REVENUE
                    RevenueEventProvider.UNKNOWN -> false
                }
            }
        }.distinctUntilChanged()

    private companion object {
        val KEPT = 30.days
        const val MAX_EVENTS = 2_000
    }
}
