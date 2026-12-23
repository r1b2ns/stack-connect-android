package one.zerosixteen.stackconnect.core.backup

import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.secrets.AuthenticatorRepository
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.ProjectPhotoStore

/** Everything a backup reads and writes. */
class BackupStores(
    val database: StackDatabase,
    val accounts: AccountRepository,
    val caches: CacheStore,
    val preferences: PreferenceStore,
    val photos: ProjectPhotoStore,
    val authenticator: AuthenticatorRepository,
)
