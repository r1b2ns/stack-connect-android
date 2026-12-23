package one.zerosixteen.stackconnect.feature.code.common

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.codeHost
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.providers.codehosts.codeRepositoryIdsMatch
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.SecretStore
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryItem
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryRepository
import one.zerosixteen.stackconnect.feature.code.feed.mark

/** Each time the account got another token. */
internal fun SecretStore.changesOfToken(accountId: String): Flow<Unit> = versions(SecretKeys.credentials(accountId)).drop(1).map { }

/** A repository of an account, as the routes name it. [id] is "github:owner/name". */
@Immutable
data class RepositoryRef(val accountId: String, val id: String) {
    val host: CodeHostKind get() = CodeHostKind.fromRaw(id.substringBefore(':'))
    val path: String get() = id.substringAfter(':')
}

/**
 * The repositories of the screens. One that the account imports comes from the device; any other, from a search or a fork,
 * is asked for once and remembered while the app runs.
 */
class CodeHosts(
    private val connections: CodeHostConnections,
    private val repositories: CodeRepositoryRepository,
    private val secrets: SecretStore,
) {
    private val read = MutableStateFlow<Map<RepositoryRef, CodeRepository>>(emptyMap())

    /** After a rename the routes that are open keep the old id. */
    private val renamed = MutableStateFlow<Map<RepositoryRef, RepositoryRef>>(emptyMap())

    private val discovery = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** The account that just starred or watched something: its list has to be read again. */
    val discoveryChanges: SharedFlow<String> = discovery.asSharedFlow()

    fun discoveryChanged(accountId: String) {
        val _ = discovery.tryEmit(accountId)
    }

    fun current(target: RepositoryRef): RepositoryRef = renamed.value[target] ?: target

    /** `null` until it was read. */
    fun observe(target: RepositoryRef): Flow<CodeRepositoryItem?> = combine(
        repositories.observe(target.accountId),
        repositories.observeMarks(target.accountId),
        read,
        renamed,
    ) { items, marks, known, moved ->
        val now = moved[target] ?: target
        items.firstOrNull { codeRepositoryIdsMatch(it.repository.id, now.id) } ?: known[now]?.let {
            val mark = marks[now.id]
            CodeRepositoryItem(now.accountId, it, isFavorite = mark?.isFavorite == true, isArchived = mark?.isArchived == true)
        }
    }.distinctUntilChanged()

    suspend fun repository(target: RepositoryRef): Outcome<CodeRepository> {
        observe(target).first()?.let { return Outcome.Success(it.repository) }
        val now = current(target)
        return when (val connection = connections.codeHost(now.accountId)) {
            is Outcome.Success -> {
                connection.value.repositories
                    .find(now.path)
                    .onSuccess { remember(target.accountId, it) }
            }

            is Outcome.Failure -> {
                connection
            }
        }
    }

    /** What another request already told of a repository, so that its screen opens at once. */
    fun remember(
        accountId: String,
        repository: CodeRepository,
    ) = read.update { it + (RepositoryRef(accountId, repository.id) to repository) }

    /** The host has it with other settings, maybe with another name. */
    suspend fun changed(target: RepositoryRef, current: CodeRepository): Outcome<Unit> {
        val now = current(target)
        val previous = observe(target).first() ?: return Outcome.Success(Unit)
        remember(target.accountId, current)
        if (now.id != current.id) {
            val next = RepositoryRef(target.accountId, current.id)
            renamed.update { known -> known.mapValues { (_, to) -> if (to == now) next else to } + (now to next) + (target to next) }
        }
        return repositories.repositoryChanged(target.accountId, previous.repository, current)
    }

    suspend fun connection(accountId: String): Outcome<CodeHostConnection> = connections.codeHost(accountId)

    /** Each time the account got another token: what the old one was refused has to be asked again. */
    fun newTokens(accountId: String): Flow<Unit> = secrets.changesOfToken(accountId)

    /** The changes the token was already refused. Another token starts without any. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun deniedWrites(accountId: String): Flow<Set<CodeHostWrite>> = secrets.versions(SecretKeys.credentials(accountId)).flatMapLatest {
        connection(accountId).getOrNull()?.deniedWrites ?: flowOf(emptySet())
    }

    suspend fun <T> ask(accountId: String, question: suspend CodeHostConnection.() -> Outcome<T>): Outcome<T> =
        when (val connection = connections.codeHost(accountId)) {
            is Outcome.Success -> connection.value.question()
            is Outcome.Failure -> connection
        }

    suspend fun <T> ask(target: RepositoryRef, question: suspend CodeHostConnection.(CodeRepository) -> Outcome<T>): Outcome<T> =
        when (val repository = repository(target)) {
            is Outcome.Success -> ask(target.accountId) { question(repository.value) }
            is Outcome.Failure -> repository
        }
}
