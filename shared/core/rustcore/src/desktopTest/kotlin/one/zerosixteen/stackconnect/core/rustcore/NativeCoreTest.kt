package one.zerosixteen.stackconnect.core.rustcore

import io.github.r1b2ns.stackcore.ServiceKind
import io.github.r1b2ns.stackcore.availableServices
import kotlin.test.Test
import kotlin.test.assertTrue

/** Loads the native library of this machine and calls it. */
class NativeCoreTest {
    @Test
    fun theCoreAnswers() {
        installCoreLogger(isDebug = true)

        assertTrue(ServiceKind.GOOGLE_PLAY in availableServices())
    }
}
