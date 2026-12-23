package one.zerosixteen.stackconnect.feature.googleplay.app

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.catalog.untitledRelease
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackKind
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.model.key
import one.zerosixteen.stackconnect.core.model.releasesByTrack
import one.zerosixteen.stackconnect.core.model.shortName
import one.zerosixteen.stackconnect.core.providers.errors.PlayCaller
import one.zerosixteen.stackconnect.core.providers.googleplay.playSectionDenial
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.hide_item_state_hidden
import one.zerosixteen.stackconnect.core.resources.hide_item_state_visible
import one.zerosixteen.stackconnect.core.resources.permission_denied
import one.zerosixteen.stackconnect.core.resources.pin_item_state_pinned
import one.zerosixteen.stackconnect.core.resources.pin_item_state_unpinned
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayAccess
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayViewModel
import one.zerosixteen.stackconnect.feature.googleplay.common.ReleaseRights
import one.zerosixteen.stackconnect.feature.googleplay.list.AppRow
import one.zerosixteen.stackconnect.feature.googleplay.list.toRow
import one.zerosixteen.stackconnect.feature.googleplay.tracks.ReleaseRow
import one.zerosixteen.stackconnect.feature.googleplay.tracks.TrackBlock
import one.zerosixteen.stackconnect.feature.googleplay.tracks.trackBlocks

/** A release of the app. The state of the review is newer than [known], which comes from the last visit to the tracks. */
@Immutable
internal data class AppRelease(
    val summary: GooglePlayReleaseSummaryModel,
    val title: UiText,
    /** How far it is and what can be done with it. `null` before the tracks were read once. */
    val known: ReleaseRow? = null,
)

@Immutable
internal data class AppTrack(val track: String, val releases: List<AppRelease>) {
    val kind: GooglePlayTrackKind get() = GooglePlayTrackKind.of(track)
}

@Immutable
internal data class AppState(
    val isLoading: Boolean = true,
    /** `null` when it is not in the list of the account anymore. */
    val app: AppRow? = null,
    val isHidden: Boolean = false,
    /** Not among the apps this account was shared for. */
    val isOutOfScope: Boolean = false,
    val defaultLanguage: String? = null,
    val tracks: List<AppTrack> = emptyList(),
    val canAdd: Boolean = false,
    val canAct: Boolean = false,
    val isGoogleLogin: Boolean = false,
)

/** What a row of the app opens, and what the account needs to see for it. */
internal enum class AppSection(val button: AnalyticsButton, val resource: AccountRuleResource?) {
    TRACKS(AnalyticsButton.TRACKS, AccountRuleResource.VERSION),
    LISTINGS(AnalyticsButton.STORE_LISTINGS, AccountRuleResource.APPS),
    DETAILS(AnalyticsButton.APP_DETAILS, AccountRuleResource.APPS),
    REVIEWS(AnalyticsButton.RATINGS_REVIEWS, AccountRuleResource.REVIEW),
    REVENUE(AnalyticsButton.REVENUE, null),
}

/** One app, only from what is stored: opening it never disturbs an upload that is on its way. */
internal class AppViewModel(
    accountId: String,
    private val packageName: String,
    private val apps: PlayAppRepository,
    access: PlayAccess,
    tracker: AnalyticsTracker,
) : PlayViewModel(accountId, access, tracker, AnalyticsScreen.GOOGLE_PLAY_APP_DETAIL) {
    private class Releases(val tracks: List<AppTrack>, val rights: ReleaseRights)

    private val releases = combine(
        apps.observeReleases(accountId, packageName),
        apps.observeTracks(accountId, packageName),
        access.observeRights(accountId, packageName),
    ) { summaries, tracks, rights ->
        val stored = summaries?.summaries.orEmpty()
        Releases(appTracks(stored, trackBlocks(tracks?.tracks.orEmpty(), stored, rights)), rights)
    }

    val state: StateFlow<AppState> = combine(
        account,
        apps.observeApps(accountId),
        apps.observeDetails(accountId, packageName),
        releases,
    ) { account, items, details, releases ->
        val item = items.firstOrNull { it.packageName == packageName }
        AppState(
            isLoading = false,
            app = item?.toRow(),
            isHidden = item?.isArchived == true,
            isOutOfScope = account?.allowsApp(packageName) == false,
            defaultLanguage = details?.defaultLanguage,
            tracks = releases.tracks,
            canAdd = releases.rights.canAdd,
            canAct = releases.rights.canAny,
            isGoogleLogin = account != null && access.caller.of(account) is PlayCaller.GoogleLogin,
        )
    }.stateIn(viewModelScope, whileShown, AppState())

    /** Opens it, or says why this account may not. */
    fun open(section: AppSection, onAllowed: () -> Unit) {
        tap(section.button)
        viewModelScope.launch {
            val account = access.accounts.find(accountId)
            val denial = section.resource?.let { resource -> account?.let { playSectionDenial(it, packageName, resource) } }
            if (denial == null) onAllowed() else show(Problem(denial, title = UiText.of(Res.string.permission_denied)))
        }
    }

    fun togglePin() {
        tap(AnalyticsButton.FAVORITE)
        val isPinned = state.value.app?.isPinned != true
        viewModelScope.launch {
            if (apps.setFavorite(accountId, packageName, isPinned)) {
                trackToggle(AnalyticsAction.TOGGLE_FAVORITE, isPinned)
                tell(if (isPinned) Res.string.pin_item_state_pinned else Res.string.pin_item_state_unpinned)
            }
        }
    }

    fun toggleHidden() {
        val isHidden = !state.value.isHidden
        tap(if (isHidden) AnalyticsButton.ARCHIVE else AnalyticsButton.UNARCHIVE)
        viewModelScope.launch {
            if (apps.setArchived(accountId, packageName, isHidden)) {
                trackToggle(AnalyticsAction.TOGGLE_ARCHIVE, isHidden)
                tell(if (isHidden) Res.string.hide_item_state_hidden else Res.string.hide_item_state_visible)
            }
        }
    }
}

/** The tracks that have a release. Two releases that would read the same show their full name. */
internal fun appTracks(summaries: List<GooglePlayReleaseSummaryModel>, blocks: List<TrackBlock>): List<AppTrack> {
    val known = blocks.flatMap { it.releases }.associateBy { it.key }
    return summaries.releasesByTrack().map { (track, releases) ->
        val names = releases.groupingBy { it.shortName }.eachCount()
        AppTrack(
            track,
            releases.map { release ->
                val name = if (names.getValue(release.shortName) >
                    1
                ) {
                    release.name?.ifBlank { null } ?: release.shortName
                } else {
                    release.shortName
                }
                AppRelease(release, name?.let(UiText::Plain) ?: untitledRelease, known[release.key.toString()])
            },
        )
    }
}
