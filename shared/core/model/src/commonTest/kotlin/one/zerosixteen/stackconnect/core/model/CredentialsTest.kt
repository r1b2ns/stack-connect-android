package one.zerosixteen.stackconnect.core.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.time.Instant

class CredentialsTest {
    @Test
    fun noneOfThemPrintsWhatItHolds() {
        val date = Instant.fromEpochSeconds(0)
        val all = listOf(
            AppleCredentials(HIDDEN, HIDDEN, HIDDEN, AppleWebSessionReference(HIDDEN, 1, HIDDEN)),
            FirebaseCredentials(HIDDEN, HIDDEN),
            GooglePlayCredentials(HIDDEN, HIDDEN),
            CodeHostCredentials(CodeHostKind.GITLAB, HIDDEN, HIDDEN, HIDDEN),
            GoogleLoginGrant(HIDDEN, HIDDEN, HIDDEN, updatedAt = date),
            PushRelayIdentity(HIDDEN, HIDDEN, HIDDEN, PushRelayEnvironment.SANDBOX),
            AuthenticatorAccount(HIDDEN, HIDDEN, HIDDEN, HIDDEN, sortOrder = 0, createdAt = date),
        )
        all.forEach { assertFalse(HIDDEN in it.toString(), it::class.simpleName) }
    }

    private companion object {
        const val HIDDEN = "hidden-value"
    }
}
