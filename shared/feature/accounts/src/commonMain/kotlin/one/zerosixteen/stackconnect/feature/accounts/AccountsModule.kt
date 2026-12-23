package one.zerosixteen.stackconnect.feature.accounts

import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.navigation.AppOverlay
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.LaunchNotice
import one.zerosixteen.stackconnect.core.networkaudit.AuditRecorder
import one.zerosixteen.stackconnect.core.providers.ConnectionFactory
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignIn
import one.zerosixteen.stackconnect.core.security.securityModule
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.data.AccountAttention
import one.zerosixteen.stackconnect.feature.accounts.data.AccountStatuses
import one.zerosixteen.stackconnect.feature.accounts.data.CurrentPolicies
import one.zerosixteen.stackconnect.feature.accounts.deletion.DeletionOverlay
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountCredentialsViewModel
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountDetailViewModel
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountSettingsViewModel
import one.zerosixteen.stackconnect.feature.accounts.export.ExportAccountViewModel
import one.zerosixteen.stackconnect.feature.accounts.export.ExportableApps
import one.zerosixteen.stackconnect.feature.accounts.list.AccountsViewModel
import one.zerosixteen.stackconnect.feature.accounts.session.ExpiredSessions
import one.zerosixteen.stackconnect.feature.accounts.session.SessionPromptNotice
import one.zerosixteen.stackconnect.feature.accounts.session.SessionPromptViewModel
import one.zerosixteen.stackconnect.feature.accounts.wizard.AppStoreKeyConnector
import one.zerosixteen.stackconnect.feature.accounts.wizard.AppleIdConnector
import one.zerosixteen.stackconnect.feature.accounts.wizard.AppleIdDependencies
import one.zerosixteen.stackconnect.feature.accounts.wizard.CodeHostGateway
import one.zerosixteen.stackconnect.feature.accounts.wizard.ConnectionGateway
import one.zerosixteen.stackconnect.feature.accounts.wizard.FileConnector
import one.zerosixteen.stackconnect.feature.accounts.wizard.GoogleConnector
import one.zerosixteen.stackconnect.feature.accounts.wizard.ServiceAccountConnector
import one.zerosixteen.stackconnect.feature.accounts.wizard.TokenConnector
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardConnectors
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardDependencies
import one.zerosixteen.stackconnect.feature.accounts.wizard.WizardViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.scope.Scope
import org.koin.dsl.bind
import org.koin.dsl.module

/** Needs the core modules. The app gives nothing of its own. */
val accountsModule: Module = module {
    includes(securityModule, platformAccountsModule)
    single { AccountsEntry() } bind FeatureEntry::class
    single { DeletionOverlay(get(), get()) } bind AppOverlay::class
    single { ExpiredSessions(get(), get(), get(), get(), get()) }
    single { SessionPromptNotice(get()) } bind LaunchNotice::class

    single { AccountStatuses(get(), get(), get(), get<AppleAutoSignIn>().states, get()) } bind AccountAttention::class
    single { ExportableApps(get(), get()) }
    single { CurrentPolicies(get(), get()) }
    single<CodeHostGateway> { ConnectionGateway(get<ConnectionFactory>()) }
    factory { wizardConnectors() }
    factory {
        val sync = get<SyncService>()
        val flags = get<FeatureFlags>()
        val audit = get<AuditRecorder>()
        WizardDependencies(
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(ApplicationScope),
            onKeyFileRead = { name, size -> if (flags.isEnabled(FeatureFlag.NETWORK_AUDIT)) audit.recordFileImport(name, size) },
        ) { sync.syncAgain() }
    }

    viewModel { (reimportAccountId: String?) -> AccountsViewModel(reimportAccountId, get(), get(), get(), get(), get()) }
    viewModel { (id: String) -> AccountDetailViewModel(id, get(), get(), get()) }
    viewModel { (id: String) -> AccountSettingsViewModel(id, get(), get(), get()) }
    viewModel { (id: String) -> AccountCredentialsViewModel(id, get(), get(), get(), get()) }
    viewModel { (id: String) -> ExportAccountViewModel(id, get(), get(), get(), get(), get(), get()) }
    viewModel { SessionPromptViewModel(get(), get()) }
    viewModel { (route: ConnectAccountRoute) -> WizardViewModel(route, get(), get()) }
}

private fun Scope.wizardConnectors(): WizardConnectors {
    val scope = this
    return WizardConnectors(
        appStoreKey = AppStoreKeyConnector(get(), get(), get(), get()),
        appleId = {
            AppleIdConnector(
                AppleIdDependencies(scope.get(), scope.get(), scope.get(), scope.get(), scope.get(), scope.get()),
                it,
            )
        },
        serviceAccount = { ServiceAccountConnector(it, scope.get(), scope.get(), scope.get(), scope.get(), scope.get()) },
        google = { provider, account -> GoogleConnector(provider, scope.get(), scope.get(), scope.get(), scope.get(), account) },
        token = { provider, account -> TokenConnector(provider, scope.get(), scope.get(), scope.get(), scope.get(), account) },
        file = { FileConnector(scope.get(), it) },
    )
}

internal expect val platformAccountsModule: Module
