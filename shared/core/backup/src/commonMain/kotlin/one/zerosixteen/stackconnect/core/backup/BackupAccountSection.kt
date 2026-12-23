package one.zerosixteen.stackconnect.core.backup

import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountOrigin
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AccountRules
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.get
import kotlin.time.Instant

@Serializable
data class BackupAccountEntry(
    val account: BackupAccount,
    /** Absent for a person who signed in. */
    val credentials: Map<String, String>? = null,
    /** The account comes without its sign-in, and asks for it. */
    val needsSignIn: Boolean,
) {
    override fun toString(): String = "BackupAccountEntry(needsSignIn=$needsSignIn)"
}

/** An account of a service, or with a permission, that this version does not know cannot be read: the entry is dropped. */
@Serializable
data class BackupAccount(
    val id: String,
    val name: String,
    val providerType: ProviderType,
    @Serializable(with = BackupDateSerializer::class) val createdAt: Instant,
    val rules: AccountRules = AccountRules(),
    val origin: AccountOrigin = AccountOrigin.CREATED,
    val role: AccountRole = AccountRole.UNSPECIFIED,
    @Serializable(with = BackupDateSerializer::class) val expirationDate: Instant? = null,
    val appsBundles: List<String>? = null,
    val googlePlayDeveloperId: String? = null,
    val authMethod: AccountAuthMethod = AccountAuthMethod.KEY_FILE,
) {
    init {
        require(providerType != ProviderType.UNKNOWN)
        require(AccountRuleResource.entries.none { AccountPermission.UNKNOWN in rules[it] })
    }

    constructor(account: AccountModel) : this(
        id = account.id,
        name = account.name,
        providerType = account.providerType,
        createdAt = account.createdAt,
        rules = account.rules,
        origin = account.origin,
        role = account.role,
        expirationDate = account.expirationDate,
        appsBundles = account.appsBundles,
        googlePlayDeveloperId = account.googlePlayDeveloperId,
        authMethod = account.authMethod,
    )
}
