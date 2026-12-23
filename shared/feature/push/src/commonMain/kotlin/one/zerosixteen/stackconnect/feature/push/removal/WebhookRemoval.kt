package one.zerosixteen.stackconnect.feature.push.removal

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import one.zerosixteen.stackconnect.core.common.StackLog
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackJson
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.push.hooks.repository
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryRepository
import one.zerosixteen.stackconnect.core.sync.deletion.AccountHooks
import one.zerosixteen.stackconnect.core.sync.deletion.WebhookLeftover

/** How far the removal is. It is stored, so that nothing of what stayed is lost when the system ends the app. */
@Serializable
data class RemovalProgress(
    val phase: Phase = Phase.READING,
    val accounts: List<RemovalAccount> = emptyList(),
    val removed: Int = 0,
    /** Of every try: the services forget a webhook once it was tried, so a later one does not meet it again. */
    val leftovers: List<RemovalLeftover> = emptyList(),
) {
    enum class Phase { READING, RUNNING, FINISHED, FAILED }

    val isRunning: Boolean get() = phase == Phase.READING || phase == Phase.RUNNING
    val doneCount: Int get() = accounts.count { it.state == RemovalAccount.State.DONE || it.state == RemovalAccount.State.ATTENTION }
}

@Serializable
data class RemovalAccount(val id: String, val name: String, val providerName: String, val state: State = State.WAITING) {
    enum class State { WAITING, ACTIVE, DONE, ATTENTION }

    val provider: ProviderType get() = ProviderType.fromRaw(providerName)
}

/** A webhook only its owner can delete now. */
@Serializable
data class RemovalLeftover(
    val providerName: String,
    val name: String,
    val settingsUrl: String? = null,
    /** It no longer reaches the push service. */
    val isDisconnected: Boolean = false,
    val itemId: String? = null,
) {
    val provider: ProviderType get() = ProviderType.fromRaw(providerName)
}

/** Runs the removal also when the app leaves the screen. */
fun interface RemovalRunner {
    fun start()
}

/** Takes back every webhook the app made, account by account, after the subscription ended. */
class WebhookRemoval(
    private val accounts: AccountRepository,
    private val repositories: CodeRepositoryRepository,
    private val hooks: AccountHooks,
    private val preferences: PreferenceStore,
    private val runner: RemovalRunner,
) {
    private val log = StackLog.tag("PushRemoval")
    private val running = Mutex()

    /** `null` before the first try and after the user closed the result. */
    val progress: Flow<RemovalProgress?> = preferences.observe(PreferenceKeys.pushWebhookRemoval).map(::decode)

    private fun decode(text: String): RemovalProgress? = try {
        if (text.isEmpty()) null else StackJson.decodeFromString<RemovalProgress>(text)
    } catch (_: SerializationException) {
        null
    }

    /** From the first account again. What stayed before is kept. */
    suspend fun start() {
        val previous = progress.first()
        if (previous == null ||
            !previous.isRunning
        ) {
            save(RemovalProgress(leftovers = previous?.leftovers.orEmpty(), removed = previous?.removed ?: 0))
        }
        runner.start()
    }

    suspend fun close() = preferences.set(PreferenceKeys.pushWebhookRemoval, "")

    /** Goes on where an earlier process stopped. */
    suspend fun run() = running.withLock {
        var state = progress.first()?.takeIf { it.isRunning } ?: return@withLock
        try {
            val all = accounts.all().filter { it.providerType in sending }
            if (state.phase == RemovalProgress.Phase.READING) {
                state = state.copy(
                    phase = RemovalProgress.Phase.RUNNING,
                    accounts = all.map { RemovalAccount(it.id, it.name, it.providerType.raw) },
                )
                save(state)
            }
            for (row in state.accounts.filter { it.state == RemovalAccount.State.WAITING || it.state == RemovalAccount.State.ACTIVE }) {
                state = state.with(row, RemovalAccount.State.ACTIVE)
                save(state)
                state = all.find { it.id == row.id }?.let { remove(it, row, state) } ?: state.with(row, RemovalAccount.State.DONE)
                save(state)
            }
            save(state.copy(phase = RemovalProgress.Phase.FINISHED))
            log.i { "Webhooks removed: ${state.removed}, ${state.leftovers.size} stay" }
        } catch (canceled: CancellationException) {
            // The system stopped it: the rest runs later.
            throw canceled
        } catch (
            @Suppress("TooGenericExceptionCaught") error: Exception,
        ) {
            log.e { "The accounts could not be read: ${error::class.simpleName}" }
            save(state.copy(phase = RemovalProgress.Phase.FAILED))
        }
    }

    private suspend fun remove(account: AccountModel, row: RemovalAccount, state: RemovalProgress): RemovalProgress {
        val own = repositories.observe(account.id).first().map { it.repository }
        val removed = hooks.removeAll(account, own)
        val left = removed.leftovers.map { it.of(account.providerType) }
        val known = state.leftovers.filter { old -> left.none { it.isSame(old) } }
        return state
            .with(row, if (left.isEmpty()) RemovalAccount.State.DONE else RemovalAccount.State.ATTENTION)
            .copy(removed = state.removed + (removed.total - left.size).coerceAtLeast(0), leftovers = known + left)
    }

    private fun WebhookLeftover.of(provider: ProviderType) = RemovalLeftover(provider.raw, name, settingsUrl, isDisconnected, itemId)

    private fun RemovalLeftover.isSame(other: RemovalLeftover) =
        providerName == other.providerName && if (itemId == null) name == other.name else itemId == other.itemId

    private fun RemovalProgress.with(row: RemovalAccount, state: RemovalAccount.State) =
        copy(accounts = accounts.map { if (it.id == row.id) it.copy(state = state) else it })

    private suspend fun save(progress: RemovalProgress) =
        preferences.set(PreferenceKeys.pushWebhookRemoval, StackJson.encodeToString(progress))

    private companion object {
        val sending = setOf(
            ProviderType.APPLE,
            ProviderType.GOOGLE_PLAY,
            ProviderType.GITHUB,
            ProviderType.GITLAB,
            ProviderType.AZURE_DEV_OPS,
        )
    }
}
