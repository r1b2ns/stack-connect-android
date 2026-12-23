package one.zerosixteen.stackconnect.core.fakedata

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.database.createInMemoryDatabase
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.FirebaseCredentials
import one.zerosixteen.stackconnect.core.model.GoogleLoginGrant
import one.zerosixteen.stackconnect.core.providers.google.GoogleScopes
import one.zerosixteen.stackconnect.core.secrets.InMemorySecretStore
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.secrets.readObject
import one.zerosixteen.stackconnect.core.testing.FixedClock
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days

class FakeDataSeederTest {
    private val database = createInMemoryDatabase(Dispatchers.IO)
    private val clock = FixedClock()
    private val mode = FakeDataMode(isEnabled = true)

    @AfterTest
    fun close() = database.close()

    private suspend fun seed(mode: FakeDataMode = this.mode, secrets: InMemorySecretStore = InMemorySecretStore()) =
        FakeDataSeeder(database, secrets, mode, clock).seed()

    @Test
    fun fillsEveryAccount() = runTest {
        val secrets = InMemorySecretStore()
        seed(secrets = secrets)

        val accounts = database.accountDao().all()
        assertEquals(7, accounts.size)
        assertEquals(accounts.map { SecretKeys.credentials(it.id) }.toSet(), secrets.keys("credentials."))
        assertIs<SecretRead.Found<AppleCredentials>>(
            secrets.readObject<AppleCredentials>(SecretKeys.credentials(FakeAccountIds.APP_STORE)),
        )
        assertEquals(6, secrets.keys(SecretKeys.AUTHENTICATOR_PREFIX).size)
        assertEquals(7, database.appStoreDao().apps(FakeAccountIds.APP_STORE).size)
        assertEquals(4, database.playAppDao().apps(FakeAccountIds.GOOGLE_PLAY).size)
        assertEquals(
            8,
            database
                .codeRepositoryDao()
                .observeAll()
                .first()
                .size,
        )
        assertEquals(
            1,
            database
                .projectDao()
                .observeAll()
                .first()
                .size,
        )
        assertTrue(
            database
                .revenueEventDao()
                .observeSince(0)
                .first()
                .size > 100,
        )
        assertNotNull(
            CacheStore(database.cacheBlobDao(), clock)
                .find(CacheTypes.playTracks, CacheIds.playTracks(FakeAccountIds.GOOGLE_PLAY, "com.northwind.trailhead")),
        )
    }

    @Test
    fun aDeletedAccountStaysDeletedUntilTheReset() = runTest {
        seed()
        database.accountDao().delete(FakeAccountIds.PERSONAL_APP_STORE)

        seed()
        assertEquals(6, database.accountDao().all().size)

        seed(mode.copy(shouldReset = true))
        assertEquals(7, database.accountDao().all().size)
    }

    @Test
    fun datesFollowTheDayOfTheStart() = runTest {
        seed()
        clock.advanceBy(3.days)
        seed()

        val newest = database
            .revenueEventDao()
            .observeSince(0)
            .first()
            .maxOf { it.date }
        assertTrue(clock.now().toEpochMilliseconds() - newest < 1.days.inWholeMilliseconds)
        val review = database
            .customerReviewDao()
            .observeNewest(1)
            .first()
            .single()
        assertTrue(clock.now().toEpochMilliseconds() - assertNotNull(review.createdDate) < 1.days.inWholeMilliseconds)
    }

    @Test
    fun theGoogleAccountsCanUseALogin() = runTest {
        val secrets = InMemorySecretStore()
        seed(mode.copy(seedsGoogleLogin = true), secrets)

        val stored = secrets.readObject<FirebaseCredentials>(SecretKeys.credentials(FakeAccountIds.FIREBASE))
        assertEquals(FirebaseCredentials("", FAKE_GOOGLE_LOGIN_ID), assertIs<SecretRead.Found<FirebaseCredentials>>(stored).value)
        val login = secrets.readObject<GoogleLoginGrant>(SecretKeys.googleLogin(FAKE_GOOGLE_LOGIN_ID))
        val scopes = assertIs<SecretRead.Found<GoogleLoginGrant>>(login).value.grantedScopes
        assertEquals(GoogleScopes.signIn.sorted(), scopes)
        val methods = listOf(FakeAccountIds.FIREBASE, FakeAccountIds.GOOGLE_PLAY).map { database.accountDao().find(it)?.authMethod }
        assertEquals(1, methods.toSet().size)
    }

    @Test
    fun startsEmptyOnRequest() = runTest {
        seed()
        val secrets = InMemorySecretStore()
        seed(mode.copy(startsEmpty = true), secrets)

        assertEquals(emptyList(), database.accountDao().all())
        assertEquals(emptySet(), secrets.keys())
    }
}
