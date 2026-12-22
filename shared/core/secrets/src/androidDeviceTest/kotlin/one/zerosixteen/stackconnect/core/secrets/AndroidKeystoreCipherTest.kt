package one.zerosixteen.stackconnect.core.secrets

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import java.security.GeneralSecurityException
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class AndroidKeystoreCipherTest {
    private val cipher = AndroidKeystoreCipher(SecretProtection.BACKGROUND, { false }, alias = "test.${UUID.randomUUID()}")

    @Test
    fun roundTripsWithARandomIv() {
        val plain = "value".encodeToByteArray()
        val first = cipher.encrypt("a", plain)

        assertContentEquals(plain, cipher.decrypt("a", first))
        assertFalse(first.contentEquals(cipher.encrypt("a", plain)))
    }

    @Test
    fun theNameIsAuthenticated() {
        val sealed = cipher.encrypt("a", "value".encodeToByteArray())

        assertFailsWith<GeneralSecurityException> { cipher.decrypt("b", sealed) }
    }

    @Test
    fun theStoreWorksOnTheRealKeystore() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = createAndroidSecretStore(context, backgroundScope, Dispatchers.IO, "test-${UUID.randomUUID()}.preferences_pb")

        store.write("credentials.a", "background")
        assertEquals(SecretRead.Found("background"), store.read("credentials.a"))
    }
}
