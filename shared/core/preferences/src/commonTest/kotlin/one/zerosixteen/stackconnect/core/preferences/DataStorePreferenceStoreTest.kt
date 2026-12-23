package one.zerosixteen.stackconnect.core.preferences

import app.cash.turbine.test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DataStorePreferenceStoreTest {
    private fun TestScope.store(): PreferenceStore {
        val file = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "stack-${Random.nextLong()}.preferences_pb"
        return DataStorePreferenceStore(createPreferencesDataStore(backgroundScope) { file.toString() })
    }

    @Test
    fun readsTheDefaultUntilSomethingIsStored() = runTest {
        val store = store()

        assertTrue(store.get(PreferenceKeys.analyticsEnabled))
        assertEquals(15, store.get(PreferenceKeys.networkAuditRetentionDays))
        store.set(PreferenceKeys.analyticsEnabled, false)
        assertFalse(store.get(PreferenceKeys.analyticsEnabled))
        store.remove(PreferenceKeys.analyticsEnabled)
        assertTrue(store.get(PreferenceKeys.analyticsEnabled))
    }

    @Test
    fun observersSeeOnlyRealChanges() = runTest {
        val store = store()

        store.observe(PreferenceKeys.appLockInterval).test {
            assertEquals(0, awaitItem())
            store.set(PreferenceKeys.appLockEnabled, true)
            store.set(PreferenceKeys.appLockInterval, 60)
            assertEquals(60, awaitItem())
        }
    }

    @Test
    fun updateStartsFromTheDefault() = runTest {
        val store = store()

        store.update(PreferenceKeys.expiredAppleIds) { it + "a@example.com" }
        store.update(PreferenceKeys.expiredAppleIds) { it + "b@example.com" }

        assertEquals(setOf("a@example.com", "b@example.com"), store.get(PreferenceKeys.expiredAppleIds))
    }

    @Test
    fun factoryResetKeepsMarkersFlagsAndTheOptOut() = runTest {
        val store = store()
        store.set(PreferenceKeys.appLockEnabled, true)
        store.set(PreferenceKeys.analyticsEnabled, false)
        store.set(PreferenceKeys.hasSeenWelcome, true)
        store.set(PreferenceKeys.supportSheetsShownCount, 3)
        store.set(PreferenceKeys.featureFlagOverride("codeFeed"), "off")

        val introductions = PreferenceKeys.run {
            listOf(
                projectsIntroSeen,
                projectsTipDone,
                authenticatorIntroSeen,
                submissionsIntroSeen,
                connectionGuideShownAutomatically,
                pushUpdatePromptShown,
                hasSeenOnboarding("analytics"),
            )
        }
        introductions.forEach { store.set(it, true) }

        store.clear(keep = PreferenceKeys::survivesFactoryReset)

        assertFalse(store.get(PreferenceKeys.appLockEnabled))
        assertFalse(store.get(PreferenceKeys.analyticsEnabled))
        assertTrue(store.get(PreferenceKeys.hasSeenWelcome))
        introductions.forEach { assertFalse(store.get(it), it.name) }
        assertEquals(3, store.get(PreferenceKeys.supportSheetsShownCount))
        assertEquals("off", store.get(PreferenceKeys.featureFlagOverride("codeFeed")))
    }
}
