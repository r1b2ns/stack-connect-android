package one.zerosixteen.stackconnect.core.sync.appstore

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.AppleSigningAssetsSnapshot
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

/** Keeps the certificates that are about to end known. They change rarely, so they are read at most every 6 hours. */
class SigningAssetsSync(private val caches: CacheStore, private val clock: Clock) {
    suspend fun run(accountId: String, source: SigningSource) {
        val id = CacheIds.signingAssets(accountId)
        val now = clock.now()
        val previous = caches.find(CacheTypes.signingAssets, id)
        if (previous != null && now - previous.attemptedAt < interval) return
        val attempted = previous?.copy(attemptedAt = now) ?: AppleSigningAssetsSnapshot(accountId, attemptedAt = now)
        var snapshot = attempted
        outcomeOf {
            coroutineScope {
                val certificates = async { source.certificates() }
                val profiles = async { source.profiles() }
                snapshot = attempted.copy(
                    certificates = certificates.await().getOrThrow(),
                    profiles = profiles.await().getOrThrow(),
                    fetchedAt = now,
                )
            }
        }.onFailure { StackLog.tag("Sync").w { "Certificates not read, the known ones are kept: ${it::class.simpleName}" } }
        caches.save(CacheTypes.signingAssets, id, snapshot, accountId)
    }

    private companion object {
        val interval = 6.hours
    }
}
