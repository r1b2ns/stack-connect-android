package one.zerosixteen.stackconnect.core.security

import androidx.compose.runtime.Composable
import org.koin.core.module.Module
import org.koin.dsl.module
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds

internal actual val platformSecurityModule: Module = module {
    single<OwnerAuthenticator> { NoOwnerAuthenticator }
    single { ElapsedTime { System.nanoTime().nanoseconds } }
    single<SecretClipboard> { DesktopSecretClipboard() }
}

/** Plain copying: the clipboard is not emptied, and nothing marks the text as a secret. */
private class DesktopSecretClipboard : SecretClipboard {
    override val confirmsCopies = false

    override fun copy(text: String, clearAfter: Duration) =
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
}

/** A desktop window cannot be protected from Compose. */
@Composable
actual fun ProtectedWindow() = Unit

@Composable
actual fun rememberSendToBackground(): (() -> Unit)? = null
