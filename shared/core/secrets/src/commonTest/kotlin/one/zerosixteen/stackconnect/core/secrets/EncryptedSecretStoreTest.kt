package one.zerosixteen.stackconnect.core.secrets

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs

class EncryptedSecretStoreTest {
    private val cipher = FakeCipher()

    private fun TestScope.file() = PreferenceDataStoreFactory.createWithPath(scope = backgroundScope) {
        FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "secrets-${Random.nextLong()}.preferences_pb"
    }

    @Test
    fun roundTripsAndNeverStoresThePlainValue() = runTest {
        val file = file()
        val store = EncryptedSecretStore(file, EmptyCoroutineContext) { cipher }

        store.write("credentials.a", "top-secret")

        assertEquals(SecretRead.Found("top-secret"), store.read("credentials.a"))
        assertFalse(
            file.data
                .first()
                .asMap()
                .values
                .any { "top-secret" in it.toString() },
        )
        assertEquals(SecretRead.Missing, store.read("credentials.b"))
    }

    @Test
    fun theVersionOfAValueChangesWhenItIsWrittenAgain() = runTest {
        val store = EncryptedSecretStore(file(), EmptyCoroutineContext) { cipher }
        store.write("otp.a", "one")
        store.write("credentials.a", "v")
        val before = store.versions("otp.").first()
        store.write("otp.a", "two")

        assertEquals(setOf("otp.a"), before.keys)
        assertFalse(before == store.versions("otp.").first())
    }

    @Test
    fun aLockedDeviceIsNotAMissingValue() = runTest {
        val store = EncryptedSecretStore(file(), EmptyCoroutineContext) { cipher }
        store.write("applePassword.x", "pw", SecretProtection.WHEN_UNLOCKED)
        cipher.failure = SecretLockedException(null)

        assertEquals(SecretRead.Reason.LOCKED, assertIs<SecretRead.Unreadable>(store.read("applePassword.x")).reason)
        assertFailsWith<AppError.Storage> { store.write("k", "v") }
    }

    @Test
    fun aLostKeyIsReportedAndTheEntryKept() = runTest {
        val store = EncryptedSecretStore(file(), EmptyCoroutineContext) { cipher }
        store.write("credentials.a", "v")
        cipher.failure = IllegalStateException("key gone")

        assertEquals(SecretRead.Reason.LOST, assertIs<SecretRead.Unreadable>(store.read("credentials.a")).reason)
        assertEquals(setOf("credentials.a"), store.keys("credentials."))
    }

    @Test
    fun aValueMovedToAnotherNameDoesNotOpen() = runTest {
        val file = file()
        val store = EncryptedSecretStore(file, EmptyCoroutineContext) { cipher }
        store.write("credentials.a", "v")
        file.edit { it[stringPreferencesKey("credentials.b")] = it[stringPreferencesKey("credentials.a")].orEmpty() }

        assertIs<SecretRead.Unreadable>(store.read("credentials.b"))
    }

    @Test
    fun factoryResetKeepsOnlyTheRelayIdentity() = runTest {
        val store = EncryptedSecretStore(file(), EmptyCoroutineContext) { cipher }
        listOf(SecretKeys.PUSH_RELAY_IDENTITY, SecretKeys.credentials("a"), SecretKeys.PUSH_RELAY_LAST_TOKEN).forEach {
            store.write(it, "v")
        }

        store.clear(keep = SecretKeys::survivesFactoryReset)

        assertEquals(setOf(SecretKeys.PUSH_RELAY_IDENTITY), store.keys())
    }

    @Test
    fun objectsAreStoredAsJsonAndDamageIsReported() = runTest {
        val store: SecretStore = InMemorySecretStore()
        val credentials = GooglePlayCredentials(serviceAccountJson = "{}")

        store.writeObject("credentials.a", credentials)
        store.write("credentials.b", "not json")

        assertEquals(SecretRead.Found(credentials), store.readObject<GooglePlayCredentials>("credentials.a"))
        assertIs<SecretRead.Unreadable>(store.readObject<GooglePlayCredentials>("credentials.b"))
    }

    @Test
    fun theErrorOfADamagedValueDoesNotQuoteIt() = runTest {
        val store: SecretStore = InMemorySecretStore()
        store.write("credentials.a", """{"serviceAccountJson":hidden-value}""")

        val read = assertIs<SecretRead.Unreadable>(store.readObject<GooglePlayCredentials>("credentials.a"))

        assertFalse("hidden-value" in read.cause?.stackTraceToString().orEmpty())
    }

    @Test
    fun appleIdsAreNormalized() = assertEquals("appleSession.dana@example.com", SecretKeys.appleSession(" Dana@Example.com "))
}

/** Reverses the bytes behind the name: enough to see that the store calls it right. */
private class FakeCipher : SecretCipher {
    var failure: Exception? = null

    override fun encrypt(name: String, plain: ByteArray): ByteArray {
        failure?.let { throw it }
        return "$name|".encodeToByteArray() + plain.reversedArray()
    }

    override fun decrypt(name: String, sealed: ByteArray): ByteArray {
        failure?.let { throw it }
        val header = "$name|".encodeToByteArray()
        check(sealed.size >= header.size && sealed.copyOf(header.size).contentEquals(header)) { "wrong name" }
        return sealed.copyOfRange(header.size, sealed.size).reversedArray()
    }
}
