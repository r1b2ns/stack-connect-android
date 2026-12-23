package one.zerosixteen.stackconnect.core.secrets

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.AuthenticatorAccount
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class AuthenticatorRepositoryTest {
    private val store = BreakableStore()
    private val now = Instant.parse("2026-01-15T12:00:00Z")
    private val repository = SecretAuthenticatorRepository(
        store,
        object : Clock {
            override fun now() = now
        },
    )

    private class BreakableStore(private val memory: InMemorySecretStore = InMemorySecretStore()) : SecretStore by memory {
        var reason: SecretRead.Reason? = null
        val reads = mutableListOf<String>()

        override suspend fun read(key: String): SecretRead<String> {
            reads += key
            return reason?.let { SecretRead.Unreadable(it) } ?: memory.read(key)
        }

        override suspend fun write(key: String, value: String, protection: SecretProtection) {
            if (reason != null) throw AppError.Storage()
            memory.write(key, value, protection)
        }
    }

    private fun code(issuer: String) = NewAuthenticatorCode(issuer, "dana@northwind.example", KEY)

    private fun account(id: String, order: Int, age: Int = 0) =
        AuthenticatorAccount(id, id, "", KEY, sortOrder = order, createdAt = now - age.days)

    private suspend fun issuers() = repository.all().getOrThrow().map { it.issuer }

    @Test
    fun newCodesGoToTheEndWithTheDateOfToday() = runTest {
        repository.add(listOf(code("Repovale"))).getOrThrow()
        repository.add(listOf(code("Basalt Cloud"), code("Sparkhollow"))).getOrThrow()

        val all = repository.all().getOrThrow()
        assertEquals(listOf("Repovale", "Basalt Cloud", "Sparkhollow"), all.map { it.issuer })
        assertEquals(listOf(0, 1, 2), all.map { it.sortOrder })
        assertTrue(all.all { it.createdAt == now })
        assertEquals(3, all.map { it.id }.toSet().size)
    }

    @Test
    fun theOrderIsThePositionThenTheAge() = runTest {
        repository.save(listOf(account("new", 1), account("old", 1, age = 3), account("first", 0))).getOrThrow()
        assertEquals(listOf("first", "old", "new"), issuers())
    }

    @Test
    fun savingAnIdAgainReplacesIt() = runTest {
        repository.save(listOf(account("a", 0))).getOrThrow()
        repository.save(listOf(account("a", 0).copy(issuer = "Renamed"))).getOrThrow()
        assertEquals(listOf("Renamed"), issuers())
        repository.delete("a").getOrThrow()
        assertTrue(issuers().isEmpty())
    }

    @Test
    fun everyChangeArrivesAlsoFromOutside() = runTest {
        repository.accounts.test {
            assertEquals(Outcome.Success(emptyList()), awaitItem())
            repository.add(listOf(code("Repovale")))
            assertEquals(1, awaitItem().getOrThrow().size)
            store.clear()
            assertEquals(Outcome.Success(emptyList()), awaitItem())
        }
    }

    @Test
    fun onlyWhatChangedIsReadAgain() = runTest {
        repository.save(listOf(account("a", 0), account("b", 1)))
        repository.accounts.test {
            awaitItem()
            store.reads.clear()
            repository.save(listOf(account("b", 5)))
            awaitItem()
            assertEquals(listOf(SecretKeys.authenticator("b")), store.reads)
        }
    }

    @Test
    fun aDamagedCodeIsLeftOut() = runTest {
        repository.save(listOf(account("a", 0)))
        store.write(SecretKeys.authenticator("b"), "not a code")
        store.write("credentials.x", "something else")
        assertEquals(listOf("a"), issuers())
    }

    @Test
    fun aStoreThatCannotBeReadIsNotAnEmptyList() = runTest {
        repository.save(listOf(account("a", 0)))
        store.reason = SecretRead.Reason.LOCKED
        assertIs<AppError.Storage>(assertIs<Outcome.Failure>(repository.all()).error)
        assertIs<Outcome.Failure>(repository.add(listOf(code("Repovale"))))
        assertIs<Outcome.Failure>(repository.save(listOf(account("a", 0))))
    }

    @Test
    fun aNewCodeDoesNotPrintItsKey() = assertFalse(KEY in code("Repovale").toString())

    private companion object {
        const val KEY = "YCYBBHMUHHPFP7R46A5L5TF4KL2MTALQ"
    }
}
