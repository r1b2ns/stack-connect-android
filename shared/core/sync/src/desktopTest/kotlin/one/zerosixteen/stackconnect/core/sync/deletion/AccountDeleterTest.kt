package one.zerosixteen.stackconnect.core.sync.deletion

import androidx.sqlite.SQLiteException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.database.AccountCleanupDao
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountDeleterTest {
    private fun test(body: suspend DeletionFixture.() -> Unit) = runTest {
        withFixture(body)
    }

    private suspend fun TestScope.withFixture(body: suspend DeletionFixture.() -> Unit) =
        DeletionFixture(coroutineContext).use { it.body() }

    private fun states(events: List<AccountDeletionEvent>) =
        events.filterIsInstance<AccountDeletionEvent.Step>().map { it.step to it.state }

    private fun plan(events: List<AccountDeletionEvent>) = events.filterIsInstance<AccountDeletionEvent.Planned>().single().plan

    @Test
    fun removesWhatBelongsToTheAccountAndNothingElse() = test {
        val account = apple("a")
        apple("b")
        project("p", "a", "b")

        val result = deleter().delete(account).getOrThrow()

        assertEquals(AccountDeletionResult(itemCount = 2, versionCount = 3, projectLinksRemoved = 1), result)
        assertEquals(listOf("b"), database.accountDao().all().map { it.id })
        assertEquals(0, database.accountCleanupDao().appCount("a"))
        assertEquals(2, database.accountCleanupDao().appCount("b"))
        assertEquals(3, database.accountCleanupDao().versionCount("b"))
        assertEquals(listOf("template-b"), database.replyTemplateDao().all().map { it.id })
        assertEquals(setOf(SecretKeys.credentials("b")), secrets.keys())
        assertEquals(
            listOf("b"),
            database
                .projectDao()
                .observe("p")
                .first()
                ?.items
                ?.map { it.accountId },
        )
    }

    @Test
    fun aProjectLeftEmptyStays() = test {
        val account = apple("a")
        project("p", "a")
        deleter().delete(account).getOrThrow()
        assertEquals(emptyList(), assertNotNull(database.projectDao().observe("p").first()).items)
    }

    @Test
    fun removesTheCachesOfAGooglePlayAccount() = test {
        val account = play("a")
        play("b")
        deleter().delete(account).getOrThrow()
        assertNull(caches.find(CacheTypes.playQuotaCooldown, CacheIds.playQuotaCooldown("a")))
        assertNotNull(caches.find(CacheTypes.playQuotaCooldown, CacheIds.playQuotaCooldown("b")))
    }

    @Test
    fun aFailedReadDeletesNothing() = test {
        val account = apple("a")
        val broken = object : AccountCleanupDao by database.accountCleanupDao() {
            override suspend fun versionCount(accountId: String): Int = throw SQLiteException("damaged")
        }
        val events = mutableListOf<AccountDeletionEvent>()

        assertIs<AppError.Storage>(deleter(broken).delete(account, events::add).errorOrNull())

        assertEquals(
            listOf(
                AccountDeletionStep.PREPARING to AccountDeletionStepState.ACTIVE,
                AccountDeletionStep.PREPARING to AccountDeletionStepState.FAILED,
            ),
            states(events),
        )
        assertEquals(2, database.accountCleanupDao().appCount("a"))
        assertEquals(setOf(SecretKeys.credentials("a")), secrets.keys())
    }

    @Test
    fun aPartThatCannotBeRemovedDoesNotStopTheRest() = test {
        val account = apple("a")
        val broken = object : AccountCleanupDao by database.accountCleanupDao() {
            override suspend fun deleteItems(accountId: String) = throw SQLiteException("busy")

            override suspend fun unlinkFromProjects(accountId: String): Int = throw SQLiteException("busy")
        }
        val events = mutableListOf<AccountDeletionEvent>()
        deleter(broken).delete(account, events::add).getOrThrow()
        // The row of the account takes with it what is left.
        assertEquals(0, database.accountCleanupDao().appCount("a"))
        assertTrue(AccountDeletionStep.UNLINKING_PROJECTS to AccountDeletionStepState.WARNING in states(events))
    }

    @Test
    fun anAccountThatCannotBeDeletedKeepsItsCredentials() = test {
        val account = apple("a")
        refuseToDeleteAccounts()
        val events = mutableListOf<AccountDeletionEvent>()

        assertIs<AppError.Storage>(deleter().delete(account, events::add).errorOrNull())

        assertEquals(AccountDeletionStep.REMOVING_ACCOUNT to AccountDeletionStepState.FAILED, states(events).last())
        assertEquals(setOf(SecretKeys.credentials("a")), secrets.keys())
    }

    @Test
    fun tellsTheStepsInOrder() = test {
        val events = mutableListOf<AccountDeletionEvent>()
        deleter().delete(apple("a"), events::add).getOrThrow()
        val steps = listOf(
            AccountDeletionStep.PREPARING,
            AccountDeletionStep.REMOVING_ITEMS,
            AccountDeletionStep.CLEARING_CACHE,
            AccountDeletionStep.UNLINKING_PROJECTS,
            AccountDeletionStep.REMOVING_ACCOUNT,
            AccountDeletionStep.DELETING_CREDENTIALS,
        )
        assertEquals(AccountDeletionPlan(steps, itemCount = 2, versionCount = 3), plan(events))
        assertEquals(
            steps.flatMap { listOf(it to AccountDeletionStepState.ACTIVE, it to AccountDeletionStepState.DONE) },
            states(events),
        )
    }

    @Test
    fun aFirebaseAccountHasNoItems() = test {
        val events = mutableListOf<AccountDeletionEvent>()
        deleter().delete(account("f", ProviderType.FIREBASE), events::add).getOrThrow()
        assertTrue(AccountDeletionStep.REMOVING_ITEMS !in plan(events).steps)
        assertTrue(states(events).none { it.first == AccountDeletionStep.REMOVING_ITEMS })
    }

    @Test
    fun aWebhookLeftBehindIsAWarning() = test {
        val leftover = WebhookLeftover("northwind/trailhead", "https://github.com/northwind/trailhead/settings/hooks")
        hooks.targets = 2
        hooks.removed = RemovedHooks(2, listOf(leftover))
        val events = mutableListOf<AccountDeletionEvent>()

        val result = deleter().delete(account("g", ProviderType.GITHUB), events::add).getOrThrow()

        assertEquals(2, plan(events).pushTargetCount)
        assertTrue(AccountDeletionStep.TURNING_OFF_PUSH to AccountDeletionStepState.WARNING in states(events))
        assertEquals(listOf(leftover), result.leftovers)
        assertEquals(1, result.webhooksRemoved)
        assertEquals(listOf("g"), hooks.accounts)
    }

    @Test
    fun theLastAccountOfAGoogleLoginSignsItOut() = test {
        val first = play("a", googleLogin = "login")
        val second = play("b", googleLogin = "login")
        val events = mutableListOf<AccountDeletionEvent>()

        deleter().delete(first, events::add).getOrThrow()
        assertNull(plan(events).signOut)
        assertEquals(emptyList(), signedOut)

        events.clear()
        deleter().delete(second, events::add).getOrThrow()
        assertEquals(AccountDeletionPlan.SignOut.GOOGLE, plan(events).signOut)
        assertEquals(listOf("login"), signedOut)
    }

    @Test
    fun theLastAccountOfAnAppleIdForgetsItsSessionAndPassword() = test {
        val first = apple("a", appleId = "ada@example.com")
        val second = apple("b", appleId = "ada@example.com")
        secrets.write(SecretKeys.appleSession("ada@example.com"), "session")
        secrets.write(SecretKeys.applePassword("ada@example.com"), "password")
        sessionStatus.markExpired("ada@example.com")

        deleter().delete(first).getOrThrow()
        assertEquals(3, secrets.keys().size)

        val events = mutableListOf<AccountDeletionEvent>()
        deleter().delete(second, events::add).getOrThrow()
        assertEquals(AccountDeletionPlan.SignOut.APPLE_ID, plan(events).signOut)
        assertEquals(emptySet(), secrets.keys())
        assertEquals(emptySet(), sessionStatus.currentlyExpired())
    }

    @Test
    fun findsTheWebhookPageOfEachHost() {
        fun page(host: CodeHostKind, url: String?) =
            CodeRepository(host, "1", "a/b", "b", webUrl = url, visibility = CodeRepositoryVisibility.PRIVATE).webhookSettingsUrl()
        assertEquals("https://github.com/a/b/settings/hooks", page(CodeHostKind.GITHUB, "https://github.com/a/b"))
        assertEquals("https://gitlab.com/a/b/-/hooks", page(CodeHostKind.GITLAB, "https://gitlab.com/a/b"))
        assertEquals(
            "https://dev.azure.com/org/My%20Project/_settings/serviceHooks",
            page(CodeHostKind.AZURE_DEV_OPS, "https://dev.azure.com/org/My%20Project/_git/b"),
        )
        assertNull(page(CodeHostKind.AZURE_DEV_OPS, "https://dev.azure.com/org"))
        assertNull(page(CodeHostKind.GITHUB, null))
    }
}
