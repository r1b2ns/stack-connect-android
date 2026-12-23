package one.zerosixteen.stackconnect.feature.push.common

import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.model.codeHost

/** What the screen of a provider shows: everything, one account, one app or repository, or the items of a project. */
@Serializable
data class PushTarget(
    val providerName: String,
    val accountId: String? = null,
    /** The id of an app of App Store Connect, a package name or the id of a repository. */
    val itemId: String? = null,
    val projectId: String? = null,
) {
    val provider: ProviderType get() = ProviderType.fromRaw(providerName)
    val host: CodeHostKind get() = provider.codeHost ?: CodeHostKind.UNKNOWN

    /** Only one item or those of a project, not all of an account. */
    val isLimited: Boolean get() = itemId != null || projectId != null

    companion object {
        fun of(provider: ProviderType) = PushTarget(provider.raw)
    }
}

/** The providers that can send alerts, in the order of the screen. */
val storeProviders = listOf(ProviderType.APPLE, ProviderType.GOOGLE_PLAY)
val hostProviders = listOf(ProviderType.GITHUB, ProviderType.GITLAB, ProviderType.AZURE_DEV_OPS)

/** An item of a project as the screens compare it: hosts write a path in more than one case. */
data class ItemKey(val provider: ProviderType, val accountId: String, val ref: String) {
    companion object {
        fun of(provider: ProviderType, accountId: String, ref: String) = ItemKey(provider, accountId, ref.lowercase())
    }
}

/** What of the project can send alerts. */
fun StackProject.pushItems(): Set<ItemKey> = items.mapNotNullTo(mutableSetOf()) { item ->
    when (item) {
        is StackProjectItem.AppStoreApp -> {
            ItemKey.of(ProviderType.APPLE, item.accountId, item.appId)
        }

        is StackProjectItem.GooglePlayApp -> {
            ItemKey.of(ProviderType.GOOGLE_PLAY, item.accountId, item.packageName)
        }

        is StackProjectItem.Repository -> {
            val provider = hostProviders.find { it.codeHost == item.host } ?: return@mapNotNullTo null
            ItemKey.of(provider, item.accountId, item.path)
        }

        is StackProjectItem.FirebaseProject, is StackProjectItem.Unknown -> {
            null
        }
    }
}
