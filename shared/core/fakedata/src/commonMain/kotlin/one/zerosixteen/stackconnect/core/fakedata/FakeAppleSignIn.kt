package one.zerosixteen.stackconnect.core.fakedata

import io.github.r1b2ns.stackcore.AppleCodeDelivery
import io.github.r1b2ns.stackcore.AppleCodeMethod
import io.github.r1b2ns.stackcore.AppleIdSignInInterface
import io.github.r1b2ns.stackcore.AppleSignInStep
import io.github.r1b2ns.stackcore.AppleTeam
import io.github.r1b2ns.stackcore.AppleTrustedPhone
import io.github.r1b2ns.stackcore.StackException
import kotlinx.coroutines.delay
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSignInFactory
import kotlin.time.Duration.Companion.milliseconds

/** The Apple ID of the demo account with a session. */
const val FAKE_APPLE_ID = "jordan.avery@mail.example"

/**
 * A sign-in that asks nobody. Any email, password and code go through, except the password `fake-invalid` and the code
 * `000000`. The code can also come to a phone.
 */
class FakeAppleSignIn : AppleIdSignInInterface {
    override suspend fun start(email: String, password: String): AppleSignInStep {
        delay(LATENCY)
        if (password == INVALID_PASSWORD) throw StackException.InvalidCredentials("The demo refuses this password.")
        return codeStep(AppleCodeDelivery.TrustedDevices)
    }

    override suspend fun requestSms(phoneId: ULong): AppleSignInStep {
        delay(LATENCY)
        return codeStep(AppleCodeDelivery.Phone(phoneId))
    }

    override suspend fun submitCode(code: String, method: AppleCodeMethod): AppleSignInStep {
        delay(LATENCY)
        if (code == INVALID_CODE) throw StackException.InvalidCredentials("The demo refuses this code.")
        return AppleSignInStep.Done(teams)
    }

    override suspend fun teams(): List<AppleTeam> = teams

    override suspend fun finish() = byteArrayOf(1)

    private fun codeStep(delivery: AppleCodeDelivery) = AppleSignInStep.NeedsCode(
        listOf(AppleCodeMethod.TrustedDevice, AppleCodeMethod.Phone(1u)),
        listOf(AppleTrustedPhone(1u, "+1 (•••) •••-••42", "sms")),
        CODE_LENGTH,
        delivery,
    )

    companion object {
        const val INVALID_PASSWORD = "fake-invalid"
        const val INVALID_CODE = "000000"
        private const val CODE_LENGTH: UByte = 6u
        private val LATENCY = 600.milliseconds
        private val teams = listOf(
            AppleTeam(1u, "Jordan Avery", "00000000-0000-4000-8000-000000000001", listOf("SOFTWARE")),
            AppleTeam(2u, "Lighthouse Labs", "00000000-0000-4000-8000-000000000002", listOf("SOFTWARE")),
        )
        val factory = AppleSignInFactory { FakeAppleSignIn() }
    }
}
