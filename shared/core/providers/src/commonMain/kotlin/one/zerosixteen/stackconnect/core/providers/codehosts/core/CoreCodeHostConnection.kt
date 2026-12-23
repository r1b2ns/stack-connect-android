package one.zerosixteen.stackconnect.core.providers.codehosts.core

import io.github.r1b2ns.stackcore.CodeHostProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.providers.CoreSession
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostContents
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostDeployments
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostFeed
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostHistory
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostIssues
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostPipelines
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostPullRequests
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostReleases
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRepositories
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRepositorySettings
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWebhooks
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite

/** A code host through the Rust core. */
internal class CoreCodeHostConnection(override val host: CodeHostKind, session: CoreSession<CodeHostProvider>) : CodeHostConnection {
    private val session = CodeHostSession(session)

    override val deniedWrites: StateFlow<Set<CodeHostWrite>> get() = session.deniedWrites

    override suspend fun currentUser(): Outcome<CodeHostUser> = session.user()

    override val repositories: CodeHostRepositories = CoreCodeHostRepositories(this.session)
    override val history: CodeHostHistory = CoreCodeHostHistory(this.session)
    override val contents: CodeHostContents = CoreCodeHostContents(this.session)
    override val pipelines: CodeHostPipelines = CoreCodeHostPipelines(this.session)
    override val deployments: CodeHostDeployments = CoreCodeHostDeployments(this.session)
    override val pullRequests: CodeHostPullRequests = CoreCodeHostPullRequests(this.session)
    override val issues: CodeHostIssues = CoreCodeHostIssues(this.session)
    override val releases: CodeHostReleases = CoreCodeHostReleases(this.session)
    override val feed: CodeHostFeed = CoreCodeHostFeed(this.session)
    override val settings: CodeHostRepositorySettings = CoreCodeHostRepositorySettings(this.session)
    override val webhooks: CodeHostWebhooks = CoreCodeHostWebhooks(this.session)

    override fun close() = session.close()
}

/** The one provider of a connection. Its areas are small handles: they are opened for a call and closed after it. */
internal class CodeHostSession(private val session: CoreSession<CodeHostProvider>) : AutoCloseable {
    private val denied = MutableStateFlow(emptySet<CodeHostWrite>())
    val deniedWrites: StateFlow<Set<CodeHostWrite>> = denied.asStateFlow()

    suspend fun user(): Outcome<CodeHostUser> = session.read { it.currentUser().toModel() }

    suspend fun <A : AutoCloseable, T> read(area: (CodeHostProvider) -> A, call: suspend (A) -> T): Outcome<T> =
        session.read { provider -> area(provider).use { call(it) } }

    /** Remembers what the token was refused, so that a screen can say it before the next try. */
    suspend fun <A : AutoCloseable, T> write(write: CodeHostWrite, area: (CodeHostProvider) -> A, call: suspend (A) -> T): Outcome<T> =
        session
            .write { provider -> area(provider).use { call(it) } }
            .onSuccess { denied.update { it - write } }
            .onFailure { error -> if (error is AppError.Forbidden) denied.update { it + write } }

    override fun close() = session.close()
}
