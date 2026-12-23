package one.zerosixteen.stackconnect.feature.authenticator

import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.security.AppLock
import one.zerosixteen.stackconnect.core.security.securityModule
import one.zerosixteen.stackconnect.feature.authenticator.add.AddCodeViewModel
import one.zerosixteen.stackconnect.feature.authenticator.add.CodeFormViewModel
import one.zerosixteen.stackconnect.feature.authenticator.add.FormMode
import one.zerosixteen.stackconnect.feature.authenticator.add.ImportPreviewViewModel
import one.zerosixteen.stackconnect.feature.authenticator.data.LinkableAccounts
import one.zerosixteen.stackconnect.feature.authenticator.data.StoredLinkableAccounts
import one.zerosixteen.stackconnect.feature.authenticator.detail.CodeDetailViewModel
import one.zerosixteen.stackconnect.feature.authenticator.imports.ImportSource
import one.zerosixteen.stackconnect.feature.authenticator.imports.ImportedCodes
import one.zerosixteen.stackconnect.feature.authenticator.list.CodesViewModel
import one.zerosixteen.stackconnect.feature.authenticator.settings.AuthenticatorSettingsViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

/** Needs the `AuthenticatorRepository`, which the app binds because backups use it too, and the app lock. */
val authenticatorModule: Module = module {
    includes(securityModule)
    single { AuthenticatorEntry() } bind FeatureEntry::class
    single<LinkableAccounts> { StoredLinkableAccounts(get<StackDatabase>().accountDao()) }
    viewModel { CodesViewModel(get(), get(), get(), get(), get<AppLock>().isLocked, get(), get()) }
    viewModel { (id: String) -> CodeDetailViewModel(id, get(), get(), get(), get<AppLock>().isLocked, get(), get()) }
    viewModel { AuthenticatorSettingsViewModel(get()) }
    viewModel { AddCodeViewModel(get(), get()) }
    viewModel { (mode: FormMode) -> CodeFormViewModel(mode, get(), get()) }
    viewModel { (source: ImportSource, codes: ImportedCodes) -> ImportPreviewViewModel(source, codes, get(), get()) }
}
