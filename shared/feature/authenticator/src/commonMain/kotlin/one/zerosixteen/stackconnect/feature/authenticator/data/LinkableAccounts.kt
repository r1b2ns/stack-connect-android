package one.zerosixteen.stackconnect.feature.authenticator.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.database.AccountDao
import one.zerosixteen.stackconnect.core.model.ProviderType

/** A connected account that a code can sign in to. */
data class LinkableAccount(val id: String, val name: String, val provider: ProviderType)

/** The accounts of the app, as the Authenticator sees them: in the order of the choice. */
interface LinkableAccounts {
    val accounts: Flow<List<LinkableAccount>>
}

class StoredLinkableAccounts(dao: AccountDao) : LinkableAccounts {
    override val accounts: Flow<List<LinkableAccount>> = dao
        .observeAll()
        .map { stored ->
            stored
                .map { LinkableAccount(it.id, it.name, ProviderType.fromRaw(it.providerType)) }
                .sortedWith(
                    compareBy({
                        providers.indexOf(it.provider).takeIf { at ->
                            at >= 0
                        } ?: providers.size
                    }, { it.name.lowercase() }),
                )
        }.distinctUntilChanged()

    private companion object {
        val providers = listOf(
            ProviderType.APPLE,
            ProviderType.GOOGLE_PLAY,
            ProviderType.FIREBASE,
            ProviderType.GITHUB,
            ProviderType.GITLAB,
            ProviderType.AZURE_DEV_OPS,
        )
    }
}
