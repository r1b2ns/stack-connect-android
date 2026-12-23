package one.zerosixteen.stackconnect.core.backup

import one.zerosixteen.stackconnect.core.backup.transfer.AccountAvailability
import one.zerosixteen.stackconnect.core.backup.transfer.AccountExporter
import one.zerosixteen.stackconnect.core.backup.transfer.AccountImporter
import one.zerosixteen.stackconnect.core.backup.transfer.CredentialValidator
import one.zerosixteen.stackconnect.core.backup.transfer.TransferCredentialReader
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.flags.AccountPolicies
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import org.koin.core.module.Module
import org.koin.dsl.module

/** The app gives a `ProjectPhotoStore`, an `AuthenticatorRepository` and a [BackupHost]. */
val backupModule: Module = module {
    single<ExportContainer> { CoreExportContainer(get<AppDispatchers>().default) }
    single<AccountAvailability> {
        val flags = get<FeatureFlags>()
        // Google sign-in has no part in who can be added.
        AccountAvailability { AccountPolicies(flags.changes.value, hasGoogleOAuthClient = false).canAddAccounts(it) }
    }
    single { TransferCredentialReader(get()) }
    single { CredentialValidator(get()) }
    single { AccountExporter(get(), get()) }
    single { AccountImporter(get(), get(), get(), get(), get()) }

    single { BackupStores(get(), get(), get(), get(), get(), get()) }
    single { RestoredAccounts(get(), get()) }
    single { BackupSnapshotBuilder(get(), get(), get<AppInfo>().versionName, get()) }
    single { BackupExporter(get(), get(), get()) }
    single { OnboardingBackupStore(get()) }
    single { BackupReader(get(), get(), get(), get()) }
    single { BackupRestorer(get(), get(), get(), get(), get()) }
}
