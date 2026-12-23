package one.zerosixteen.stackconnect.core.providers.codehosts

import io.github.r1b2ns.stackcore.CodeHostException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.AppError.Refused.Reason
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.CodeHostCredentials
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeIssueDraft
import one.zerosixteen.stackconnect.core.model.CodeMergeMethod
import one.zerosixteen.stackconnect.core.model.CodeMergeOptions
import one.zerosixteen.stackconnect.core.model.CodeMergeability
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.core.model.CodePullRequestState
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.providers.CoreConnectionDependencies
import one.zerosixteen.stackconnect.core.providers.CoreConnectionFactory
import one.zerosixteen.stackconnect.core.providers.ScriptedConnector
import one.zerosixteen.stackconnect.core.providers.ScriptedProvider
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.providers.google.NoGoogleSignIn
import one.zerosixteen.stackconnect.core.rustcore.AppleSessionStore
import one.zerosixteen.stackconnect.core.secrets.SecretKeys
import one.zerosixteen.stackconnect.core.secrets.writeObject
import one.zerosixteen.stackconnect.core.testing.FakeConnectivity
import one.zerosixteen.stackconnect.core.testing.FakePreferenceStore
import one.zerosixteen.stackconnect.core.testing.FakeSecretStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CodeHostConnectionTest {
    private val connectivity = FakeConnectivity()
    private val secrets = FakeSecretStore()
    private val connector = ScriptedConnector(ScriptedProvider())
    private val host = ScriptedCodeHost().also { connector.codeHost = it }
    private val credentials = CodeHostCredentials(CodeHostKind.GITHUB, "fictional-token")
    private val repository =
        CodeRepository(CodeHostKind.GITHUB, "1", "northwind/skylight", "skylight", "main", null, CodeRepositoryVisibility.PRIVATE)
    private val pullRequest =
        CodePullRequestDetail(
            7,
            "T",
            "",
            state = CodePullRequestState.OPEN,
            sourceBranch = "a",
            targetBranch = "b",
            mergeability = CodeMergeability(),
        )

    private fun TestScope.factory() = CoreConnectionFactory(
        CoreConnectionDependencies(
            connector,
            connectivity,
            AppleSessionStore(secrets),
            AppleSessionStatus(FakePreferenceStore()),
            NoGoogleSignIn,
            StandardTestDispatcher(testScheduler),
        ),
    )

    private fun Outcome<*>.reason() = assertIs<AppError.Refused>(errorOrNull()).reason

    @Test
    fun aTokenIsCheckedBeforeTheAccountExists() = runTest {
        val connection = factory().codeHost(credentials.copy(host = CodeHostKind.GITLAB, instanceUrl = "https://git.example.com"))
        assertEquals("dana", connection.currentUser().getOrNull()?.login)
        assertEquals(listOf("GIT_LAB gitlab"), connector.connections)
        val given = assertNotNull(connector.credentials)
        assertEquals("fictional-token", given.secret("", "token"))
        assertEquals("https://git.example.com", given.secret("", "instanceUrl"))
        assertNull(given.secret("", "baseUrl"))

        host.failure = CodeHostException.InvalidToken()
        assertIs<AppError.Unauthorized>(connection.currentUser().errorOrNull())
    }

    @Test
    fun eachHostGetsWhatItNeeds() = runTest {
        factory().codeHost(credentials.copy(host = CodeHostKind.AZURE_DEV_OPS, organization = "Northwind")).currentUser()
        assertEquals("Northwind", connector.credentials?.secret("", "organization"))
        factory().codeHost(credentials.copy(instanceUrl = "https://github.example.com/api/v3")).currentUser()
        assertEquals("https://github.example.com/api/v3", connector.credentials?.secret("", "baseUrl"))
    }

    @Test
    fun aHostOfANewerVersionCannotBeConnected() = runTest {
        assertEquals(Reason.HOST_NOT_AVAILABLE, factory().codeHost(credentials.copy(host = CodeHostKind.UNKNOWN)).currentUser().reason())
        assertEquals(emptyList(), connector.connections)
    }

    @Test
    fun aServerWhoseNameDoesNotResolveIsNotAPhoneWithoutConnection() = runTest {
        host.failure = CodeHostException.Offline()
        val gitLab = credentials.copy(host = CodeHostKind.GITLAB, instanceUrl = "https://git.example.com")
        val ownServer = factory().codeHost(gitLab)
        assertEquals(Reason.HOST_NOT_FOUND, ownServer.currentUser().reason())
        assertIs<AppError.Network>(ownServer.history.commits(repository, CodeRef("main", CodeRefKind.BRANCH), null).errorOrNull())
        assertIs<AppError.Network>(factory().codeHost(gitLab.copy(instanceUrl = "https://gitlab.com")).currentUser().errorOrNull())

        connectivity.isOnline.value = false
        assertIs<AppError.Offline>(ownServer.currentUser().errorOrNull())
    }

    @Test
    fun pagesAreMappedAndTheAreaIsClosed() = runTest {
        val connection = factory().codeHost(credentials, "account")
        val page = assertNotNull(connection.history.commits(repository, CodeRef("main", CodeRefKind.BRANCH), "1").getOrNull())
        assertEquals("abc" to "2", page.items.single().sha to page.nextPageToken)
        assertEquals(listOf("commits northwind/skylight main 1"), host.calls)
        assertEquals(listOf("GIT_HUB account"), connector.connections)
        assertEquals(0, host.openAreas)
    }

    @Test
    fun aRefusedChangeIsRememberedUntilOneWorks() = runTest {
        val connection = factory().codeHost(credentials)
        host.failure = CodeHostException.MissingScope()
        val options = CodeMergeOptions(CodeMergeMethod.SQUASH)
        assertIs<AppError.Forbidden>(connection.pullRequests.merge(repository, pullRequest, options).errorOrNull())
        connection.issues.create(repository, CodeIssueDraft("Crash", ""))
        assertEquals(setOf(CodeHostWrite.MERGE, CodeHostWrite.ISSUES), connection.deniedWrites.value)

        host.failure = CodeHostException.HeadChanged()
        assertEquals(Reason.HEAD_CHANGED, connection.pullRequests.merge(repository, pullRequest, options).reason())
        assertTrue(CodeHostWrite.MERGE in connection.deniedWrites.value)
        host.failure = null
        connection.pullRequests.merge(repository, pullRequest, options)
        assertEquals(setOf(CodeHostWrite.ISSUES), connection.deniedWrites.value)
        assertEquals(0, host.openAreas)
    }

    @Test
    fun changesAreRefusedOffline() = runTest {
        connectivity.isOnline.value = false
        val connection = factory().codeHost(credentials)
        assertIs<AppError.Offline>(
            connection.pullRequests.merge(repository, pullRequest, CodeMergeOptions(CodeMergeMethod.MERGE)).errorOrNull(),
        )
        assertEquals(emptyList(), host.calls)
        assertIs<Outcome.Success<*>>(connection.currentUser())
    }

    @Test
    fun aClosedConnectionStaysClosed() = runTest {
        val connection = factory().codeHost(credentials)
        connection.currentUser()
        connection.close()
        assertTrue(host.isClosed)
        assertEquals(Reason.MISSING_CREDENTIALS, connection.currentUser().reason())
        assertEquals(1, connector.connections.size)
    }

    @Test
    fun anAccountHasOneConnectionUntilItsTokenChanges() = runTest {
        val connections = StoredCodeHostConnections(secrets, factory(), backgroundScope)
        assertEquals(Reason.MISSING_CREDENTIALS, connections.codeHost("a").reason())

        secrets.writeObject(SecretKeys.credentials("a"), credentials)
        val first = assertNotNull(connections.codeHost("a").getOrNull())
        first.currentUser()
        runCurrent()
        assertSame(first, connections.codeHost("a").getOrNull())
        assertFalse(host.isClosed)

        secrets.writeObject(SecretKeys.credentials("a"), credentials.copy(token = "another"))
        runCurrent()
        assertTrue(host.isClosed)
        assertNotSame(first, connections.codeHost("a").getOrNull())
    }

    @Test
    fun aDeletedAccountLeavesNoOpenConnection() = runTest {
        val connections = StoredCodeHostConnections(secrets, factory(), backgroundScope)
        secrets.writeObject(SecretKeys.credentials("a"), credentials)
        assertNotNull(connections.codeHost("a").getOrNull()).currentUser()
        runCurrent()
        secrets.delete(SecretKeys.credentials("a"))
        runCurrent()
        assertTrue(host.isClosed)
        assertEquals(Reason.MISSING_CREDENTIALS, connections.codeHost("a").reason())
    }
}
