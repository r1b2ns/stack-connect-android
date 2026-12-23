package one.zerosixteen.stackconnect.core.sync.play

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.GooglePlayBundleModel
import one.zerosixteen.stackconnect.core.model.GooglePlayCommitOptions
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChange
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummariesCache
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTracksCache
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayConnection
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayReleaseWrite
import one.zerosixteen.stackconnect.core.providers.googleplay.playReleaseWriteDenial
import one.zerosixteen.stackconnect.core.sync.appstore.WriteLocks
import one.zerosixteen.stackconnect.core.sync.data.saveUnlessGone
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Changes the releases of a Google Play app and keeps the stored tracks and release states right afterwards.
 *
 * One change of an app at a time. When the answer of a change gets lost the tracks are read again: the change is either
 * found there or the result is `RESULT_UNKNOWN`. It is never sent a second time.
 */
class PlayReleaseWriter(
    private val connections: AccountConnections,
    private val caches: CacheStore,
    private val flags: FeatureFlags,
    private val clock: Clock,
) {
    private val locks = WriteLocks()

    suspend fun apply(
        account: AccountModel,
        packageName: String,
        track: String,
        change: GooglePlayReleaseChange,
        options: GooglePlayCommitOptions = GooglePlayCommitOptions(),
    ): Outcome<GooglePlayTrackModel> = storageOutcome {
        val askedAt = clock.now()
        locks.withLock(account.id, packageName) {
            requireAllowed(PlayReleaseWrite.of(change), account, packageName)
            // A second tap waited for the first one, which did it.
            madeSince(askedAt, account.id, packageName, track, change)?.let { return@withLock it }
            val connection = connections.play(account.id).getOrThrow()
            val committed = when (val answer = connection.applyReleaseChange(packageName, track, change, options)) {
                is Outcome.Success -> answer.value
                is Outcome.Failure -> connection.afterLostAnswer(packageName, track, change, answer.error)
            }
            saveTrack(account.id, packageName, committed)
            // The change is made: not knowing its new state yet is no failure.
            connection.releaseSummaries(packageName, track).onSuccess { saveSummaries(account.id, packageName, track, it) }
            committed
        }
    }

    private suspend fun madeSince(
        askedAt: Instant,
        accountId: String,
        packageName: String,
        track: String,
        change: GooglePlayReleaseChange,
    ) =
        caches
            .find(CacheTypes.playTracks, CacheIds.playTracks(accountId, packageName))
            ?.takeIf { stored -> stored.fetchedAt?.let { it >= askedAt } == true }
            ?.tracks
            ?.firstOrNull { it.track == track }
            ?.takeIf(change::isMadeIn)

    private suspend fun PlayConnection.afterLostAnswer(
        packageName: String,
        track: String,
        change: GooglePlayReleaseChange,
        error: AppError,
    ): GooglePlayTrackModel {
        if (!error.mayHaveBeenMade) throw error
        return tracks(packageName).getOrNull()?.firstOrNull { it.track == track }?.takeIf(change::isMadeIn)
            ?: throw AppError.Refused(AppError.Refused.Reason.RESULT_UNKNOWN)
    }

    /** The app bundles a new release can use, newest first. */
    suspend fun bundles(account: AccountModel, packageName: String): Outcome<List<GooglePlayBundleModel>> = storageOutcome {
        requireAllowed(PlayReleaseWrite.ADD, account, packageName)
        connections
            .play(account.id)
            .getOrThrow()
            .bundles(packageName)
            .map { bundles -> bundles.sortedByDescending { it.versionCodeValue } }
            .getOrThrow()
    }

    /** The languages of the store listing, the default one first: those release notes are written in. */
    suspend fun listingLanguages(accountId: String, packageName: String): List<String> {
        val listings = caches.find(CacheTypes.playListings, CacheIds.playListings(accountId, packageName))
        val default = caches
            .find(CacheTypes.playDetails, CacheIds.playDetails(accountId, packageName))
            ?.details
            ?.defaultLanguage
        return listings
            ?.listings
            .orEmpty()
            .map { it.language }
            .sortedByDescending { it == default }
    }

    /** The texts come from `playReleaseWriteDenial`, which the screens ask before they offer the action. */
    private fun requireAllowed(write: PlayReleaseWrite, account: AccountModel, packageName: String) {
        if (playReleaseWriteDenial(write, account, packageName, flags.changes.value) != null) {
            throw AppError.Refused(AppError.Refused.Reason.NOT_ALLOWED_BY_ACCOUNT)
        }
    }

    private suspend fun saveTrack(accountId: String, packageName: String, track: GooglePlayTrackModel) {
        val id = CacheIds.playTracks(accountId, packageName)
        val stored = caches.find(CacheTypes.playTracks, id)?.tracks.orEmpty()
        val tracks = if (stored.any { it.track == track.track }) {
            stored.map { if (it.track == track.track) track else it }
        } else {
            stored + track
        }
        saveUnlessGone {
            caches.save(CacheTypes.playTracks, id, GooglePlayTracksCache(accountId, packageName, tracks, clock.now()), accountId)
        }
    }

    private suspend fun saveSummaries(accountId: String, packageName: String, track: String, fresh: List<GooglePlayReleaseSummaryModel>) {
        val id = CacheIds.playReleaseSummaries(accountId, packageName)
        val stored = caches.find(CacheTypes.playReleaseSummaries, id)
        val summaries = stored?.summaries.orEmpty().filter { it.track != track } + fresh
        val entry = GooglePlayReleaseSummariesCache(accountId, packageName, summaries, clock.now(), stored?.tracksDiscoveredAt)
        saveUnlessGone { caches.save(CacheTypes.playReleaseSummaries, id, entry, accountId) }
    }
}
