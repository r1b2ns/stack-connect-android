package one.zerosixteen.stackconnect.desktop

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.singleWindowApplication
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.commonModule
import org.koin.core.context.startKoin

/** A stub that keeps the shared code compiling for the desktop. It stores nothing. */
fun main() {
    StackLog.configure(isDebug = true)
    startKoin { modules(commonModule, desktopModule) }
    singleWindowApplication(title = "StackConnect") {
        Surface(Modifier.fillMaxSize()) {}
    }
}
