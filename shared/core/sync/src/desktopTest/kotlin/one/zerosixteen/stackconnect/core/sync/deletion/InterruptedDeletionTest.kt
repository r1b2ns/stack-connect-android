package one.zerosixteen.stackconnect.core.sync.deletion

import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import kotlin.test.Test
import kotlin.test.assertEquals

class InterruptedDeletionTest {
    private fun test(body: suspend DeletionFixture.() -> Unit) = runTest { DeletionFixture(coroutineContext).use { it.body() } }

    private suspend fun DeletionFixture.accountIds() = database.accountDao().all().map { it.id }

    private suspend fun DeletionFixture.record() = preferences.get(PreferenceKeys.pendingAccountDeletion)

    @Test
    fun finishesTheDeletionOfAnAccount() = test {
        apple("a")
        apple("b")
        preferences.set(PreferenceKeys.pendingAccountDeletion, "a")

        interrupted().finish()

        assertEquals(listOf("b"), accountIds())
        assertEquals(setOf(SecretKeys.credentials("b")), secrets.keys())
        assertEquals("", record())
    }

    @Test
    fun deletesTheCredentialsAndTheLoginOfAnAccountThatIsGone() = test {
        play("b", googleLogin = "used")
        apple("c", appleId = "ada@example.com")
        secrets.write(SecretKeys.credentials("a"), "{}")
        listOf(
            SecretKeys.googleLogin("used"),
            SecretKeys.googleLogin("unused"),
            SecretKeys.appleSession("ada@example.com"),
            SecretKeys.applePassword("ada@example.com"),
            SecretKeys.appleSession("grace@example.com"),
            SecretKeys.applePassword("grace@example.com"),
            SecretKeys.authenticator("1"),
        ).forEach { secrets.write(it, "secret") }
        preferences.set(PreferenceKeys.pendingAccountDeletion, "a")

        interrupted().finish()

        val left = setOf(
            SecretKeys.credentials("b"),
            SecretKeys.credentials("c"),
            SecretKeys.googleLogin("used"),
            SecretKeys.appleSession("ada@example.com"),
            SecretKeys.applePassword("ada@example.com"),
            SecretKeys.authenticator("1"),
        )
        assertEquals(left, secrets.keys())
        // Google is told as well.
        assertEquals(listOf("unused"), signedOut)
    }

    @Test
    fun keepsEveryLoginWhileTheCredentialsCannotBeRead() = test {
        play("b", googleLogin = "used")
        secrets.write(SecretKeys.googleLogin("used"), "secret")
        secrets.unreadable = SecretRead.Reason.LOCKED
        preferences.set(PreferenceKeys.pendingAccountDeletion, "a")

        interrupted().finish()

        assertEquals(setOf(SecretKeys.credentials("b"), SecretKeys.googleLogin("used")), secrets.keys())
    }

    @Test
    fun finishesTheReset() = test {
        apple("a")
        preferences.set(PreferenceKeys.appLockEnabled, true)
        preferences.set(PreferenceKeys.pendingAccountDeletion, InterruptedDeletion.ALL)

        interrupted().finish()

        assertEquals(emptyList(), accountIds())
        assertEquals(emptySet(), secrets.keys())
        assertEquals(emptySet(), preferences.names)
    }

    @Test
    fun doesNothingWithoutARecord() = test {
        apple("a")
        interrupted().finish()
        assertEquals(listOf("a"), accountIds())
    }

    @Test
    fun aDeletionThatFailsIsNotRepeatedAtTheNextLaunch() = test {
        apple("a")
        refuseToDeleteAccounts()
        preferences.set(PreferenceKeys.pendingAccountDeletion, "a")
        interrupted().finish()
        assertEquals(listOf("a"), accountIds())
        assertEquals("", record())
    }

    @Test
    fun theRecordIsThereWhileItRuns() = test {
        var during = ""
        interrupted().guard("a") {
            during = record()
            Outcome.Failure(AppError.Storage())
        }
        assertEquals("a", during)
        assertEquals("", record())
    }
}
