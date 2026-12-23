package one.zerosixteen.stackconnect.core.push.hooks

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.deliveries.repositoryId
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.push.live.LiveNotifications
import one.zerosixteen.stackconnect.core.push.relay.PushRelay
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryHooks
import one.zerosixteen.stackconnect.core.sync.deletion.AccountHooks
import one.zerosixteen.stackconnect.core.sync.deletion.RemovedHooks
import one.zerosixteen.stackconnect.core.sync.deletion.ResetStep

/** Everything push made for an account, for its deletion and for the end of a subscription. */
class PushAccountHooks(private val sources: PushSources, private val live: LiveNotifications) : AccountHooks {
    override suspend fun count(account: AccountModel): Int = when {
        account.providerType.codeHost != null -> {
            sources.code.subscriptions
                .first()
                .count { it.accountId == account.id }
        }

        account.providerType == ProviderType.APPLE -> {
            val alerts = sources.appStore.apps
                .first()
                .map { it.hook }
            val sales = sources.appStoreRevenue.hooks.first()
            (alerts + sales).filter { it.accountId == account.id }.distinctBy { it.apps.first().appId }.size
        }

        account.providerType == ProviderType.GOOGLE_PLAY -> {
            sources.playRevenue.hooks
                .first()
                .count { it.accountId == account.id }
        }

        else -> {
            0
        }
    }

    override suspend fun removeAll(account: AccountModel, repositories: List<CodeRepository>): RemovedHooks {
        live.endAll(account.id)
        return remove(account, repositories)
    }

    private suspend fun remove(account: AccountModel, repositories: List<CodeRepository>): RemovedHooks = when {
        account.providerType.codeHost != null -> {
            sources.code.removeAll(account, repositories)
        }

        account.providerType == ProviderType.APPLE -> {
            sources.appStoreRevenue.removeAll(account)
            sources.appStore.removeAll(account)
        }

        account.providerType == ProviderType.GOOGLE_PLAY -> {
            sources.playRevenue.removeAll(account)
        }

        else -> {
            RemovedHooks()
        }
    }
}

/** A repository that is no longer imported sends no alerts. */
class RepositoryPushRemoval(private val push: CodePush) : CodeRepositoryHooks {
    override suspend fun remove(account: AccountModel, repository: CodeRepository) {
        val subscription = push.subscriptions.first().find {
            it.accountId == account.id && comparableRepositoryId(it.repositoryId) == comparableRepositoryId(repository.id)
        } ?: return
        val _ = attempt({ StackLog.tag("CodePush").w { "Webhook of a repository no longer imported stays: $it" } }) {
            val _ = push.disable(subscription)
        }
    }
}

/** "Delete All Accounts": the device stays on the push service, because its subscription does. */
class PushReset(private val relay: PushRelay, private val live: LiveNotifications) : ResetStep {
    override val phase = ResetStep.Phase.REMOTE

    override suspend fun run() {
        live.endAll()
        if (relay.isConfigured && relay.identity() != null) relay.deleteAllHooks()
    }
}
