package one.zerosixteen.stackconnect.feature.push

import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.fakedata.push.FakePushPlan
import one.zerosixteen.stackconnect.core.model.BackupPendingPush
import one.zerosixteen.stackconnect.core.model.BackupPushAppDTO
import one.zerosixteen.stackconnect.core.model.BackupWatchedRepositoryDTO
import one.zerosixteen.stackconnect.core.model.CIPushScope
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.push.hooks.PushReconnected
import one.zerosixteen.stackconnect.core.push.hooks.PushSources
import one.zerosixteen.stackconnect.feature.push.restore.RestoredAlertsViewModel
import one.zerosixteen.stackconnect.feature.push.restore.RestoredState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The alerts of a backup are turned on again on this device. */
class RestoredAlertsTest {
    private suspend fun Demo.restored() {
        val repository = repository(GITHUB, "northwind-labs/trailhead-ios")
        val pending = BackupPendingPush(
            watchedRepositories = listOf(
                BackupWatchedRepositoryDTO(GITHUB, CodeHostKind.GITHUB, repository.id, repository.fullPath, CIPushScope.ALL),
                BackupWatchedRepositoryDTO("gone", CodeHostKind.GITHUB, repository.id, repository.fullPath, CIPushScope.ALL),
            ),
            appStoreApps = listOf(BackupPushAppDTO(APP_STORE, "6479201102"), BackupPushAppDTO(APP_STORE, "not synced yet")),
        )
        val _ = koin.get<CacheStore>().save(CacheTypes.backupPendingPush, CacheIds.BACKUP_PENDING_PUSH, pending, accountId = null)
    }

    private suspend fun Demo.pending() = koin.get<CacheStore>().find(CacheTypes.backupPendingPush, CacheIds.BACKUP_PENDING_PUSH)

    private suspend fun Demo.reconnected(): PushReconnected {
        val model = keep(RestoredAlertsViewModel(koin.get(), koin.get()))
        model.reconnect()
        return (model.state.until { it is RestoredState.Ended } as RestoredState.Ended).result
    }

    @Test
    fun whatWasOnIsOnAgainAndTheRestWaits() = demoTest {
        restored()
        assertEquals(PushReconnected.Done(remaining = 1), reconnected())
        val sources = koin.get<PushSources>()
        val followed = sources.code.subscriptions
            .first()
            .single()
        assertEquals(GITHUB to CIPushScope.ALL, followed.accountId to followed.scope)
        assertEquals(
            listOf("6479201102"),
            sources.appStore.apps
                .first()
                .map { it.app.appId },
        )
        val left = assertNotNull(pending())
        assertEquals(listOf("not synced yet"), left.appStoreApps.map { it.appId })
        assertEquals(0, left.watchedRepositories.size, "the account of the other is gone")
        // Nothing is made twice.
        assertEquals(PushReconnected.Done(remaining = 1), reconnected())
        assertEquals(1, relay.paths.count { it == "POST /v1/hooks" })
    }

    @Test
    fun nothingIsLostWhileSomethingIsMissing() {
        demoTest(plan = FakePushPlan.NONE) {
            restored()
            assertEquals(PushReconnected.NeedsPermission, reconnected())
            assertEquals(2, pending()?.watchedRepositories?.size)
        }
        demoTest {
            restored()
            service.plan = FakePushPlan.LAPSED
            assertEquals(PushReconnected.NeedsSubscription, reconnected())
            service.isReachable = false
            assertEquals(PushReconnected.NeedsService, reconnected())
            assertEquals(2, pending()?.appStoreApps?.size)
        }
    }

    @Test
    fun aBackupWithoutAlertsHasNothingToDo() = demoTest {
        assertEquals(PushReconnected.NothingPending, reconnected())
        assertNull(pending())
    }
}
