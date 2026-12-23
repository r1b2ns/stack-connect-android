package one.zerosixteen.stackconnect.core.sync.play

import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayConnection

fun interface ReleaseSummariesSource {
    suspend fun releaseSummaries(packageName: String, track: String): Outcome<List<GooglePlayReleaseSummaryModel>>
}

/** All a sync asks Google Play. */
interface PlaySource : ReleaseSummariesSource {
    suspend fun apps(): Outcome<List<GooglePlayAppItem>>

    suspend fun iconUrl(packageName: String): Outcome<String?>

    /** Opens an edit, which cancels one the same credentials have open elsewhere. */
    suspend fun tracks(packageName: String): Outcome<List<GooglePlayTrackModel>>

    suspend fun newestReviews(packageName: String, limit: Int): Outcome<List<CustomerReviewModel>>
}

fun interface PlaySources {
    suspend fun of(accountId: String): Outcome<PlaySource>
}

class ConnectedPlaySources(private val connections: AccountConnections) : PlaySources {
    override suspend fun of(accountId: String): Outcome<PlaySource> = connections.play(accountId).map(::ConnectionSource)

    private class ConnectionSource(private val connection: PlayConnection) : PlaySource {
        override suspend fun apps() = connection.apps()

        override suspend fun iconUrl(packageName: String) = connection.iconUrl(packageName)

        override suspend fun releaseSummaries(packageName: String, track: String) = connection.releaseSummaries(packageName, track)

        override suspend fun tracks(packageName: String) = connection.tracks(packageName)

        override suspend fun newestReviews(packageName: String, limit: Int) =
            connection.reviews(packageName, limit = limit).map { it.items }
    }
}
