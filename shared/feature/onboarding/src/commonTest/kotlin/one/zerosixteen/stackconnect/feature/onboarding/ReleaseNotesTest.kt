package one.zerosixteen.stackconnect.feature.onboarding

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.projects_04e2
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.feature.onboarding.release.Highlight
import one.zerosixteen.stackconnect.feature.onboarding.release.ReleaseNotes
import one.zerosixteen.stackconnect.feature.onboarding.release.ReleaseNotesStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReleaseNotesTest {
    private val preferences = FakePreferenceStore()
    private val flags = SwitchedFlags()

    private fun highlight(flag: FeatureFlag? = null) =
        Highlight(StackIcons.FolderFilled, Color.Black, Res.string.projects_04e2, Res.string.projects_04e2, flag)

    private fun status(vararg highlights: Highlight) =
        ReleaseNotesStatus(ReleaseNotes("1.1.0", highlights.toList()), "1.1.0", preferences, flags)

    @Test
    fun whoUsedAnotherVersionSeesThemOnce() = runTest {
        val status = status(highlight())
        assertNull(status.due(), "a new user has nothing to compare")
        preferences.set(PreferenceKeys.hasSeenWelcome, true)
        preferences.set(PreferenceKeys.lastSeenReleaseNotesVersion, "1.0.0")
        assertEquals("1.1.0", status.due()?.version)
        status.markSeen()
        assertNull(status.due())
    }

    @Test
    fun aFeatureThatIsOffIsNotTold() = runTest {
        preferences.set(PreferenceKeys.hasSeenWelcome, true)
        flags.set(FeatureFlag.FULL_BACKUP, false)
        assertEquals(1, status(highlight(), highlight(FeatureFlag.FULL_BACKUP)).due()?.highlights?.size)
        assertNull(status(highlight(FeatureFlag.FULL_BACKUP)).due())
    }

    @Test
    fun theFirstVersionHasNone() = runTest {
        preferences.set(PreferenceKeys.hasSeenWelcome, true)
        assertNull(ReleaseNotesStatus(null, "1.0.0", preferences, flags).due())
    }
}
