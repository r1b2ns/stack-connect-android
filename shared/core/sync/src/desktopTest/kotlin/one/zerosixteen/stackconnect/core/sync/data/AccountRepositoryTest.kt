package one.zerosixteen.stackconnect.core.sync.data

import androidx.room3.useWriterConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.sync.SyncFixture
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class AccountRepositoryTest {
    @Test
    fun aFailedSavePutsTheCredentialsBack() = runTest {
        SyncFixture(coroutineContext).use { fixture ->
            val secrets = FakeSecretStore()
            val repository = AccountRepository(fixture.database.accountDao(), secrets)

            fun account(id: String) = AccountModel(id, "Northwind", ProviderType.APPLE, fixture.clock.now())
            repository.add(account("a"), AppleCredentials("i", "K", "first")).getOrThrow()
            val before = secrets.read(SecretKeys.credentials("a"))
            fixture.database.useWriterConnection { connection ->
                listOf("INSERT", "UPDATE").forEach { event ->
                    connection.usePrepared(
                        "CREATE TRIGGER refuse_$event BEFORE $event ON account BEGIN SELECT RAISE(ABORT, 'disk full'); END",
                    ) { it.step() }
                }
            }
            assertIs<AppError.Storage>(repository.add(account("a"), AppleCredentials("i", "K", "second")).errorOrNull())
            assertIs<AppError.Storage>(repository.add(account("b"), AppleCredentials("i", "K", "third")).errorOrNull())
            assertEquals(before, secrets.read(SecretKeys.credentials("a")))
            assertIs<SecretRead.Missing>(secrets.read(SecretKeys.credentials("b")))
        }
    }

    @Test
    fun photosStayInTheirFolder() = runTest {
        val folder = Files.createTempDirectory("photos").toFile()
        val store = ProjectPhotoStore({ folder.resolve("icons") }, Dispatchers.Unconfined)
        folder.resolve("secret.txt").writeText("x")
        val name = store.save(byteArrayOf(1, 2)).getOrThrow()
        assertContentEquals(byteArrayOf(1, 2), store.read(name))
        assertNull(store.read("../secret.txt"))
        store.delete(name)
        assertNull(store.read(name))
        folder.deleteRecursively()
    }
}
