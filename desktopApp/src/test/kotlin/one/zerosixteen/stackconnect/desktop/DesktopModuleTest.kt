package one.zerosixteen.stackconnect.desktop

import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.backup.BackupExporter
import one.zerosixteen.stackconnect.core.backup.BackupReader
import one.zerosixteen.stackconnect.core.backup.BackupRestorer
import one.zerosixteen.stackconnect.core.backup.transfer.AccountExporter
import one.zerosixteen.stackconnect.core.backup.transfer.AccountImporter
import one.zerosixteen.stackconnect.core.navigation.AppOverlay
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.SupportOffer
import one.zerosixteen.stackconnect.core.navigation.TopLevelDestination
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.data.AccountAttention
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.core.sync.deletion.FactoryReset
import one.zerosixteen.stackconnect.feature.shell.link.LinkInbox
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

class DesktopModuleTest {
    @AfterTest
    fun stop() = stopKoin()

    @Test
    fun theShellFindsEverythingItNeeds() {
        val koin = startKoin { modules(desktopModules) }.koin

        koin.get<LinkInbox>()
        koin.get<AnalyticsTracker>()
        koin.get<SyncService>()
        koin.get<FactoryReset>()
        koin.get<BackupRestorer>()
        koin.get<BackupExporter>()
        koin.get<BackupReader>()
        koin.get<AccountImporter>()
        koin.get<AccountExporter>()
        koin.get<PlayAppRepository>()
        koin.get<AppStoreAppRepository>()
        assertTrue(koin.getAll<FeatureEntry>().any { TopLevelDestination.AUTHENTICATOR in it.roots })
        // The screen of a deletion.
        assertTrue(koin.getAll<AppOverlay>().isNotEmpty())
        koin.get<AccountAttention>()
        // Nothing is for sale here, and the screens that sell say so.
        assertTrue(koin.getAll<SupportOffer>().size == 2)
    }
}
