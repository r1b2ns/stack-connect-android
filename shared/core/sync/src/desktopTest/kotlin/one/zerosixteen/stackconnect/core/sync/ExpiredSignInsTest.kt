package one.zerosixteen.stackconnect.core.sync

import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.FirebaseCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.providers.google.GoogleLoginStatus
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.writeObject
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import one.zerosixteen.stackconnect.core.testing.FixedClock
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExpiredSignInsTest {
    @Test
    fun aBackgroundSyncLeavesTheAccountsOfAnExpiredGoogleLoginAlone() = runTest {
        val preferences = FakePreferenceStore()
        val secrets = FakeSecretStore()
        val logins = GoogleLoginStatus(preferences)
        val expired = ExpiredSignIns(secrets, AppleSessionStatus(preferences), logins)

        fun account(id: String, provider: ProviderType, method: AccountAuthMethod = AccountAuthMethod.GOOGLE_SIGN_IN) =
            AccountModel(id, id, provider, FixedClock().now()).copy(authMethod = method)
        secrets.writeObject(SecretKeys.credentials("play"), GooglePlayCredentials("", "login"))
        secrets.writeObject(SecretKeys.credentials("firebase"), FirebaseCredentials("", "login"))
        secrets.writeObject(SecretKeys.credentials("other"), FirebaseCredentials("", "other"))
        logins.markExpired("login")

        assertTrue(expired.isExpired(account("play", ProviderType.GOOGLE_PLAY)))
        assertTrue(expired.isExpired(account("firebase", ProviderType.FIREBASE)))
        assertFalse(expired.isExpired(account("other", ProviderType.FIREBASE)))
        assertFalse(expired.isExpired(account("key", ProviderType.FIREBASE, AccountAuthMethod.KEY_FILE)))
    }
}
