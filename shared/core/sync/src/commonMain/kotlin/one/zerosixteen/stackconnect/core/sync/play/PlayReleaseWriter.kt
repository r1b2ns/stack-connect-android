package one.zerosixteen.stackconnect.core.sync.play

import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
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
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayReleaseWrite
import one.zerosixteen.stackconnect.core.providers.googleplay.playReleaseWriteDenial
import one.zerosixteen.stackconnect.core.sync.data.saveUnlessGone
import one.zerosixteen.stackconnect.core.sync.data.storageOutcome
import kotlin.time.Clock

/** Changes the releases of a Google Play app and keeps the stored tracks and release states right afterwards. */
class PlayReleaseWriter(
    private val connections: AccountConnections,
    private val caches: CacheStore,
    private val flags: FeatureFlags,
    private val clock: Clock,
) {
    suspend fun apply(
        account: AccountModel,
        packageName: String,
        track: String,
        change: GooglePlayReleaseChange,
        options: GooglePlayCommitOptions = GooglePlayCommitOptions(),
    ): Outcome<GooglePlayTrackModel> = storageOutcome {
        requireAllowed(PlayReleaseWrite.of(change), account, packageName)
        val connection = connections.play(account.id).getOrThrow()
        val committed = connection.applyReleaseChange(packageName, track, change, options).getOrThrow()
        saveTrack(account.id, packageName, committed)
        // The change is made: not knowing its new state yet is no failure.
        connection.releaseSummaries(packageName, track).onSuccess { saveSummaries(account.id, packageName, track, it) }
        committed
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
            stored.map {
                if (it.track ==
                    track.track
                ) {
                    track
                } else {
                    it
                }
            }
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
