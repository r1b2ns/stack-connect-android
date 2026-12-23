package one.zerosixteen.stackconnect.feature.googleplay.tracks

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.model.GooglePlayLocalizedTextModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseKey
import one.zerosixteen.stackconnect.core.model.key
import one.zerosixteen.stackconnect.core.navigation.GooglePlayReleaseRoute
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayAccess
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayViewModel
import one.zerosixteen.stackconnect.feature.googleplay.common.ReleaseRights
import one.zerosixteen.stackconnect.feature.googleplay.common.versionCodes
import one.zerosixteen.stackconnect.feature.googleplay.writes.WriteRequest

/** The release notes of one language and what the user made of them. */
@Stable
internal class NoteDraft(val language: String, saved: String) {
    val field = DraftField(saved)
}

@Immutable
internal data class ReleaseState(
    val isLoading: Boolean = true,
    /** The last state the app knows when it [isGone]. */
    val row: ReleaseRow? = null,
    val isGone: Boolean = false,
    val canEdit: Boolean = false,
    val notes: List<NoteDraft> = emptyList(),
)

/** One release, from what is stored: it changes as soon as something is published. */
internal class ReleaseViewModel(
    private val route: GooglePlayReleaseRoute,
    apps: PlayAppRepository,
    access: PlayAccess,
    tracker: AnalyticsTracker,
) : PlayViewModel(route.accountId, access, tracker, AnalyticsScreen.GOOGLE_PLAY_RELEASE_DETAIL) {
    private val key = GooglePlayReleaseKey.of(route.track, route.versionCodes.split(',').filter(String::isNotEmpty))
    private val current = MutableStateFlow(ReleaseState())
    val state: StateFlow<ReleaseState> = current.asStateFlow()

    val name = DraftField()
    var savedPriority: Int? by mutableStateOf(null)
        private set
    var priority: Int? by mutableStateOf(null)

    val hasChanges: Boolean
        get() = name.isChanged || priority != savedPriority || current.value.notes.any { it.field.isChanged }

    init {
        combine(
            apps.observeTracks(route.accountId, route.packageName),
            apps.observeReleases(route.accountId, route.packageName),
            access.observeRights(route.accountId, route.packageName),
        ) { tracks, releases, rights ->
            val found = trackBlocks(tracks?.tracks.orEmpty(), releases?.summaries.orEmpty(), rights)
                .flatMap { it.releases }
                .firstOrNull { it.release.key(it.track) == key }
            found to rights
        }.onEach { (row, rights) -> show(row, rights) }.launchIn(viewModelScope)
    }

    private fun show(row: ReleaseRow?, rights: ReleaseRights) = if (row == null) {
        current.update { old ->
            old.copy(isLoading = false, row = old.row?.copy(actions = emptyList()), isGone = true, canEdit = false)
        }
    } else {
        name.load(row.release.name)
        if (priority == savedPriority) priority = row.release.inAppUpdatePriority
        savedPriority = row.release.inAppUpdatePriority
        val drafts = current.value.notes.associateBy { it.language }
        val notes = row.release.releaseNotes.map { note ->
            drafts[note.language]?.also { it.field.load(note.text) } ?: NoteDraft(note.language, note.text)
        }
        current.value = ReleaseState(isLoading = false, row = row, canEdit = rights.canEdit, notes = notes)
    }

    fun discard() {
        tap(AnalyticsButton.DISCARD)
        name.discard()
        priority = savedPriority
        current.value.notes.forEach { it.field.discard() }
    }

    /** What changed. The notes go all together: Google replaces them. */
    fun changes(): WriteRequest.Metadata {
        tap(AnalyticsButton.SAVE)
        val notes = current.value.notes
        val texts = notes.mapNotNull { note ->
            note.field.text
                .trim()
                .ifEmpty { null }
                ?.let { GooglePlayLocalizedTextModel(note.language, it) }
        }
        return WriteRequest.Metadata(
            route.track,
            key.versionCodes,
            name = name.change?.trim(),
            notes = texts.takeIf { notes.any { it.field.isChanged } },
            priority = priority.takeIf { it != savedPriority },
        )
    }
}
