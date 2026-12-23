package one.zerosixteen.stackconnect.feature.onboarding.release

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

/** @param flag the feature it is about: hidden while that is off */
@Immutable
data class Highlight(
    val icon: DrawableResource,
    val color: Color,
    val title: StringResource,
    val text: StringResource,
    val flag: FeatureFlag? = null,
)

/** What changed in a version, told once to who already used the app. */
@Immutable
data class ReleaseNotes(val version: String, val highlights: List<Highlight>)

/** The notes this build shows. The first version has none: nobody used the app before it. */
internal val currentReleaseNotes: ReleaseNotes? = null

/** Whether the user has seen the notes of the installed version. The onboarding counts: a new user has nothing to compare. */
class ReleaseNotesStatus(
    private val notes: ReleaseNotes?,
    private val installedVersion: String,
    private val preferences: PreferenceStore,
    private val flags: FeatureFlags,
) {
    val changes: Flow<Unit> = combine(
        preferences.observe(PreferenceKeys.hasSeenWelcome),
        preferences.observe(PreferenceKeys.lastSeenReleaseNotesVersion),
        flags.changes,
    ) { _, _, _ -> }

    /** `null` when there is nothing to tell. */
    suspend fun due(): ReleaseNotes? {
        if (!preferences.get(PreferenceKeys.hasSeenWelcome)) return null
        if (preferences.get(PreferenceKeys.lastSeenReleaseNotesVersion) == installedVersion) return null
        val visible = notes?.highlights.orEmpty().filter { it.flag == null || flags.isEnabled(it.flag) }
        return notes?.takeIf { visible.isNotEmpty() }?.copy(highlights = visible)
    }

    suspend fun markSeen() = preferences.set(PreferenceKeys.lastSeenReleaseNotesVersion, installedVersion)
}
