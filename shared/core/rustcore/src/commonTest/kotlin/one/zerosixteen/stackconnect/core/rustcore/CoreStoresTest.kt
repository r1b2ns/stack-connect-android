package one.zerosixteen.stackconnect.core.rustcore

import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class CoreStoresTest {
    private val secrets = FakeSecretStore()
    private val sessions = AppleSessionStore(secrets)

    @Test
    fun credentialsNeverShowTheirValues() {
        val store = ConnectionCredentials(mapOf("privateKey" to "hidden"))
        assertEquals("hidden", store.secret("any", "privateKey"))
        assertNull(store.secret("any", "other"))
        assertFalse("hidden" in store.toString())
    }

    @Test
    fun aSessionIsKeptPerAppleId() = runTest {
        val blob = byteArrayOf(1, 2, -1)
        sessions.save("Dana@Example.com ", blob)
        assertContentEquals(blob, sessions.load("dana@example.com"))
        assertEquals(setOf(SecretKeys.appleSession("dana@example.com")), secrets.keys())
        sessions.delete("dana@example.com")
        assertNull(sessions.load("dana@example.com"))
    }

    @Test
    fun aLockedStoreDoesNotBreakTheCore() {
        sessions.save("dana@example.com", byteArrayOf(1))
        secrets.unreadable = SecretRead.Reason.LOCKED
        assertNull(sessions.load("dana@example.com"))
        sessions.save("dana@example.com", byteArrayOf(2))
    }
}
