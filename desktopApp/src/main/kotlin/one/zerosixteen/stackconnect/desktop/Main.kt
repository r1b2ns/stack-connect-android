package one.zerosixteen.stackconnect.desktop

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.singleWindowApplication
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.common.commonModule
import one.zerosixteen.stackconnect.feature.shell.StackConnectApp
import one.zerosixteen.stackconnect.feature.shell.shellModule
import org.koin.core.context.startKoin

/** The same shell as on Android. It stores nothing yet. */
fun main() {
    StackLog.configure(isDebug = true)
    startKoin { modules(commonModule, desktopModule, shellModule) }
    singleWindowApplication(title = "StackConnect", state = WindowState(size = DpSize(1_100.dp, 760.dp))) { StackConnectApp() }
}
