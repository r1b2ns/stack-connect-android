package one.zerosixteen.stackconnect.feature.googleplay.tracks

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseAction
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackKind
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.model.key
import one.zerosixteen.stackconnect.core.model.kind
import one.zerosixteen.stackconnect.core.model.sortedByTrack
import one.zerosixteen.stackconnect.core.model.supportsStagedRollout
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayAccess
import one.zerosixteen.stackconnect.feature.googleplay.common.ReleaseRights
import one.zerosixteen.stackconnect.feature.googleplay.sections.EditReads
import one.zerosixteen.stackconnect.feature.googleplay.sections.SectionViewModel

/** A release on its track, with what the account may do with it. */
@Immutable
internal data class ReleaseRow(
    val track: String,
    val release: GooglePlayReleaseModel,
    val lifecycle: GooglePlayReleaseLifecycleState? = null,
    val actions: List<GooglePlayReleaseAction> = emptyList(),
) {
    val key: String get() = release.key(track).toString()
    val kind: GooglePlayTrackKind get() = GooglePlayTrackKind.of(track)

    /** `true` when the form of the rollout has something to do. */
    val canChangeRollout: Boolean
        get() = kind.supportsStagedRollout &&
            actions.any { it != GooglePlayReleaseAction.PROMOTE && it != GooglePlayReleaseAction.RELEASE_TO_ALL }
}

@Immutable
internal data class TrackBlock(val track: String, val releases: List<ReleaseRow>, val canAdd: Boolean = false) {
    val kind: GooglePlayTrackKind get() = GooglePlayTrackKind.of(track)
}

/** Every track with its releases, in Play Console's order. */
internal fun trackBlocks(
    tracks: List<GooglePlayTrackModel>,
    summaries: List<GooglePlayReleaseSummaryModel>,
    rights: ReleaseRights,
): List<TrackBlock> {
    val lifecycles = summaries.associate { it.key to it.lifecycleState }
    return tracks.sortedByTrack().map { track ->
        TrackBlock(
            track.track,
            track.releases.map { release ->
                val lifecycle = lifecycles[release.key(track.track)]
                ReleaseRow(
                    track.track,
                    release,
                    lifecycle,
                    GooglePlayReleaseAction.of(track.kind, release, lifecycle).filter(rights::allows),
                )
            },
            canAdd = rights.canAdd,
        )
    }
}

/** On the board a release moves from the left to the right on its way to everyone. */
internal fun List<TrackBlock>.asBoard(): List<TrackBlock> = sortedWith(
    compareBy<TrackBlock> { block -> boardOrder.indexOfFirst { it(block.kind) } }.thenBy { it.track.lowercase() },
)

private val boardOrder: List<(GooglePlayTrackKind) -> Boolean> = listOf(
    { it == GooglePlayTrackKind.InternalTesting },
    { it == GooglePlayTrackKind.ClosedTesting },
    { it is GooglePlayTrackKind.Custom },
    { it == GooglePlayTrackKind.OpenTesting },
    { it == GooglePlayTrackKind.Production },
)

internal class TracksViewModel(
    accountId: String,
    packageName: String,
    private val apps: PlayAppRepository,
    access: PlayAccess,
    reads: EditReads,
    tracker: AnalyticsTracker,
) : SectionViewModel<List<TrackBlock>>(
        accountId,
        packageName,
        access,
        reads,
        tracker,
        AnalyticsScreen.GOOGLE_PLAY_TRACKS,
        AccountRuleResource.VERSION,
    ) {
    override val stored: Flow<List<TrackBlock>?> = combine(
        apps.observeTracks(accountId, packageName),
        apps.observeReleases(accountId, packageName),
        access.observeRights(accountId, packageName),
    ) { tracks, releases, rights -> tracks?.let { trackBlocks(it.tracks, releases?.summaries.orEmpty(), rights) } }

    init {
        load()
    }

    override suspend fun read(account: AccountModel): Outcome<Unit> = apps.refreshTracks(account, packageName)
}
