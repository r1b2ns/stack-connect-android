package one.zerosixteen.stackconnect.feature.settings

import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.analytics.AnalyticsService
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.navigation.AppOverlay
import one.zerosixteen.stackconnect.core.navigation.BackupSource
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.security.securityModule
import one.zerosixteen.stackconnect.core.sync.data.AccountAttention
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.deletion.DeletionRunner
import one.zerosixteen.stackconnect.feature.settings.audit.AuditFilter
import one.zerosixteen.stackconnect.feature.settings.audit.AuditViewModel
import one.zerosixteen.stackconnect.feature.settings.audit.EventExportViewModel
import one.zerosixteen.stackconnect.feature.settings.audit.EventViewModel
import one.zerosixteen.stackconnect.feature.settings.audit.ExportSource
import one.zerosixteen.stackconnect.feature.settings.audit.RecordsExportViewModel
import one.zerosixteen.stackconnect.feature.settings.audit.RetentionViewModel
import one.zerosixteen.stackconnect.feature.settings.backup.BackupExportViewModel
import one.zerosixteen.stackconnect.feature.settings.backup.BackupFileOpener
import one.zerosixteen.stackconnect.feature.settings.backup.BackupImportDependencies
import one.zerosixteen.stackconnect.feature.settings.backup.BackupImportViewModel
import one.zerosixteen.stackconnect.feature.settings.backup.BackupInbox
import one.zerosixteen.stackconnect.feature.settings.root.SettingsViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

/** Needs the core modules, the accounts feature for what needs the user, and the app lock. */
val settingsModule: Module = module {
    includes(securityModule)
    single { SettingsEntry() } bind FeatureEntry::class
    single { BackupInbox() }
    single { BackupFileOpener(get(), get()) } bind AppOverlay::class
    viewModel { BackupExportViewModel(get(), get(), get(), get(), get(), get(), get()) }
    viewModel { (source: BackupSource) ->
        val dependencies =
            BackupImportDependencies(get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(ApplicationScope))
        BackupImportViewModel(source, dependencies, get())
    }
    viewModel { (filter: AuditFilter) -> AuditViewModel(filter, get(), get(), get(), get(), get()) }
    viewModel { (id: String) -> EventViewModel(id, get(), get(), get(), get(), get(), get(), get()) }
    viewModel { RetentionViewModel(get(), get(), get(), get()) }
    viewModel { (source: ExportSource) ->
        RecordsExportViewModel(source, get(), get(), get(), get(), get(), get(), UiText::resolve)
    }
    viewModel { (id: String) ->
        EventExportViewModel(id, get(), get(), get(), get(), get(), get(), get(), get(), UiText::resolve)
    }
    viewModel {
        val analytics = get<AnalyticsService>()
        val runner = get<DeletionRunner>()
        SettingsViewModel(
            get<AccountRepository>().accounts,
            // Also the ones that the app is signing in again right now, as everywhere a badge shows.
            get<AccountAttention>().issues.map { it.keys },
            get(),
            get(),
            get(),
            get(),
            analytics::setEnabled,
            deleteEverything = { runner.deleteAll(AnalyticsScreen.SETTINGS) },
            get(),
            get(),
        )
    }
}
