package one.zerosixteen.stackconnect.desktop

import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.common.commonModule
import one.zerosixteen.stackconnect.feature.shell.link.LinkInbox
import one.zerosixteen.stackconnect.feature.shell.shellModule
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import kotlin.test.AfterTest
import kotlin.test.Test

class DesktopModuleTest {
    @AfterTest
    fun stop() = stopKoin()

    @Test
    fun theShellFindsEverythingItNeeds() {
        val koin = startKoin { modules(commonModule, desktopModule, shellModule) }.koin

        koin.get<LinkInbox>()
        koin.get<AnalyticsTracker>()
    }
}
