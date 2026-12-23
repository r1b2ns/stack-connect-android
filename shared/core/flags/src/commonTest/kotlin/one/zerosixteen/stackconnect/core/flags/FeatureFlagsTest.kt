package one.zerosixteen.stackconnect.core.flags

import app.cash.turbine.test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FeatureFlagsTest {
    private val overrides = object : FlagOverrides {
        override val values = MutableStateFlow<Map<FeatureFlag, Boolean>>(emptyMap())
    }
    private val remote = object : RemoteFlagSource {
        override val values = MutableStateFlow<Map<String, Boolean>>(emptyMap())

        override fun start() = Unit

        override fun refresh() = Unit
    }

    private fun TestScope.scope() = TestScope(UnconfinedTestDispatcher(testScheduler)).backgroundScope

    private fun TestScope.flags(isDebug: Boolean, session: Map<FeatureFlag, Boolean> = emptyMap()) =
        DefaultFeatureFlags(isDebug, overrides, remote, scope(), session)

    @Test
    fun everyFlagFollowsDefaultThenRemoteThenOverride() = runTest {
        val flags = flags(isDebug = true)
        FeatureFlag.entries.forEach { flag ->
            assertEquals(ResolvedFlag(flag.debugDefault, FlagSource.DEFAULT), flags.changes.value.flags[flag])
            for (published in listOf(true, false)) {
                remote.values.value = mapOf(flag.remoteKey to published)
                assertEquals(ResolvedFlag(published, FlagSource.REMOTE), flags.changes.value.flags[flag])
            }
            overrides.values.value = mapOf(flag to true)
            assertEquals(ResolvedFlag(true, FlagSource.OVERRIDE), flags.changes.value.flags[flag])
            overrides.values.value = emptyMap()
            remote.values.value = emptyMap()
        }
    }

    @Test
    fun releaseBuildsIgnoreOverrides() = runTest {
        overrides.values.value = mapOf(FeatureFlag.APPLE_ID_SIGN_IN to true)

        assertFalse(flags(isDebug = false).isEnabled(FeatureFlag.APPLE_ID_SIGN_IN))
    }

    @Test
    fun sessionDefaultsLoseToRemote() = runTest {
        val flags = flags(isDebug = true, session = mapOf(FeatureFlag.GOOGLE_PLAY_RELEASE_WRITES to true))
        assertTrue(flags.isEnabled(FeatureFlag.GOOGLE_PLAY_RELEASE_WRITES))

        remote.values.value = mapOf(FeatureFlag.GOOGLE_PLAY_RELEASE_WRITES.remoteKey to false)

        assertFalse(flags.isEnabled(FeatureFlag.GOOGLE_PLAY_RELEASE_WRITES))
    }

    @Test
    fun changesArePublishedOnlyWhenAValueChanges() = runTest {
        val flags = flags(isDebug = false)

        flags.changes.test {
            awaitItem()
            remote.values.value = mapOf("something_else_enabled" to true)
            expectNoEvents()
            remote.values.value = mapOf(FeatureFlag.CODE_FEED.remoteKey to false)
            assertFalse(awaitItem().isEnabled(FeatureFlag.CODE_FEED))
        }
    }

    @Test
    fun androidDefaults() {
        val on = FeatureFlag.entries
            .filter { it.releaseDefault }
            .map { it.key }
            .toSet()

        assertEquals(
            setOf(
                "googlePlayAccounts",
                "googleSignIn",
                "googlePlaySignIn",
                "accountConnectionGuide",
                "networkAudit",
                "codeFeed",
                "supportSheets",
                "tipJar",
                "fullBackup",
            ),
            on,
        )
        FeatureFlag.entries.forEach { assertTrue(it.remoteKey.endsWith("_enabled")) }
    }

    @Test
    fun storedAndLaunchOverridesCombine() = runTest {
        val stored = StoredFlagOverrides(FakePreferenceStore(), scope())
        val combined = DebugFlagOverrides(stored.values, scope())

        stored.set(FeatureFlag.CODE_FEED, false)
        stored.set(FeatureFlag.FULL_BACKUP, false)
        combined.setForThisLaunch(mapOf(FeatureFlag.CODE_FEED to true))
        assertEquals(mapOf(FeatureFlag.CODE_FEED to true, FeatureFlag.FULL_BACKUP to false), combined.values.value)

        stored.reset()
        assertEquals(mapOf(FeatureFlag.CODE_FEED to true), combined.values.value)
    }
}
