package one.zerosixteen.stackconnect.core.backup

import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OnboardingBackupStoreTest {
    private val preferences = FakePreferenceStore()
    private val store = OnboardingBackupStore(preferences)

    @Test
    fun aSecondBackupAddsToTheFirst() = runTest {
        store.add(BackupImportReport(importedProjectIds = listOf("a"), restoredProfile = "developer", turnedOnAppLock = true))
        store.add(BackupImportReport(importedProjectIds = listOf("a", "b")))
        val expected = OnboardingBackup(projectIds = listOf("a", "b"), profile = "developer", turnedOnAppLock = true)
        assertEquals(expected, store.read())
        store.clear()
        assertTrue(store.read().isEmpty)
    }

    @Test
    fun afterTheOnboardingNothingIsKept() = runTest {
        preferences.set(PreferenceKeys.hasSeenWelcome, true)
        store.add(BackupImportReport(importedProjectIds = listOf("a")))
        assertEquals("", preferences.get(PreferenceKeys.onboardingImportedBackup))
    }

    @Test
    fun aDamagedTextIsNothing() = runTest {
        preferences.set(PreferenceKeys.onboardingImportedBackup, "{")
        assertTrue(store.read().isEmpty)
    }
}
