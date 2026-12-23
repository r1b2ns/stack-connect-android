package one.zerosixteen.stackconnect.core.sync.deletion

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FactoryResetTest {
    private fun test(body: suspend DeletionFixture.() -> Unit) = runTest { DeletionFixture(coroutineContext).use { it.body() } }

    private class RecordingStep(override val phase: ResetStep.Phase, private val action: suspend () -> Unit) : ResetStep {
        override suspend fun run() = action()
    }

    private fun DeletionFixture.reset(vararg steps: ResetStep) = FactoryReset(deleter(), database, secrets, preferences, steps.toList())

    @Test
    fun leavesTheAppAsJustInstalled() = test {
        apple("a")
        play("b")
        project("p", "a")
        secrets.write(SecretKeys.PUSH_RELAY_IDENTITY, "identity")
        secrets.write(SecretKeys.authenticator("1"), "code")
        preferences.set(PreferenceKeys.appLockEnabled, true)
        preferences.set(PreferenceKeys.analyticsEnabled, false)
        val order = mutableListOf<String>()
        val events = mutableListOf<FactoryResetEvent>()

        val result = reset(
            RecordingStep(ResetStep.Phase.LOCAL) { order += "local ${database.accountDao().all().size}" },
            RecordingStep(ResetStep.Phase.REMOTE) { order += "remote ${secrets.keys(SecretKeys.PUSH_RELAY_IDENTITY).size}" },
        ).run(events::add).getOrThrow()

        assertEquals(FactoryResetResult(accountCount = 2, failedAccountCount = 0), result)
        assertEquals(listOf("remote 1", "local 0"), order)
        assertEquals(setOf(SecretKeys.PUSH_RELAY_IDENTITY), secrets.keys())
        assertEquals(false, preferences.get(PreferenceKeys.appLockEnabled))
        assertEquals(false, preferences.get(PreferenceKeys.analyticsEnabled), "The choice of the user stays")
        assertEquals(listOf("a", "b"), hooks.accounts)
        assertEquals(2, events.filterIsInstance<FactoryResetEvent.AccountFinished>().count { it.result != null })
        assertEquals(FactoryResetEvent.WipeStarted, events.last())
    }

    @Test
    fun aGoogleLoginWithoutAnAccountEndsAtGoogleToo() = test {
        play("a", googleLogin = "used")
        listOf("used", "left").forEach { secrets.write(SecretKeys.googleLogin(it), "{}") }
        assertEquals(1, reset(LeftoverGoogleLogins(secrets, googleSignOut)).run().getOrThrow().accountCount)
        assertEquals(listOf("used", "left"), signedOut)
        assertEquals(emptySet(), secrets.keys())
    }

    @Test
    fun anAccountThatTakesTooLongIsWipedAnyway() = test {
        apple("a")
        val stuck = object : AccountHooks {
            override suspend fun count(account: AccountModel): Int = 1

            override suspend fun removeAll(account: AccountModel, repositories: List<CodeRepository>): RemovedHooks = awaitCancellation()
        }
        val events = mutableListOf<FactoryResetEvent>()
        val result = FactoryReset(deleter(hooks = listOf(stuck)), database, secrets, preferences, emptyList()).run(events::add)
        assertEquals(FactoryResetResult(1, 1), result.getOrThrow())
        assertNull(events.filterIsInstance<FactoryResetEvent.AccountFinished>().single().result)
        assertTrue(database.accountDao().all().isEmpty() && secrets.keys().isEmpty())
    }

    @Test
    fun aStepThatFailsOrHangsDoesNotStopTheReset() = test {
        var ran = false
        val result = reset(
            RecordingStep(ResetStep.Phase.REMOTE) { awaitCancellation() },
            RecordingStep(ResetStep.Phase.LOCAL) { error("broken") },
            RecordingStep(ResetStep.Phase.LOCAL) { ran = true },
        ).run()
        assertEquals(FactoryResetResult(0, 0), result.getOrThrow())
        assertTrue(ran)
    }

    @Test
    fun aDatabaseThatCannotBeEmptiedIsReportedAfterTheRest() = test {
        apple("a")
        refuseToDeleteAccounts()
        var ran = false
        val result = reset(RecordingStep(ResetStep.Phase.LOCAL) { ran = true }).run()
        assertIs<AppError.Storage>(result.errorOrNull())
        assertTrue(ran)
        assertEquals(emptySet(), secrets.keys())
    }
}
