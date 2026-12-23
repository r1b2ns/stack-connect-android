package one.zerosixteen.stackconnect.feature.authenticator

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AuthenticatorAccount
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.secrets.AuthenticatorRepository
import one.zerosixteen.stackconnect.core.secrets.NewAuthenticatorCode
import one.zerosixteen.stackconnect.core.security.SecretClipboard
import one.zerosixteen.stackconnect.feature.authenticator.data.LinkableAccount
import one.zerosixteen.stackconnect.feature.authenticator.data.LinkableAccounts
import one.zerosixteen.stackconnect.feature.authenticator.platform.PickedFile
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

const val KEY = "JBSWY3DPEHPK3PXP"

fun code(id: String, sortOrder: Int, linkedTo: String? = null, period: Int = 30, issuer: String = "Service $id") = AuthenticatorAccount(
    id = id,
    issuer = issuer,
    accountName = "dana+$id@example.com",
    secret = KEY,
    period = period,
    sortOrder = sortOrder,
    linkedAccountId = linkedTo,
    createdAt = Instant.fromEpochSeconds(0),
)

class FakeAuthenticatorRepository(vararg codes: AuthenticatorAccount) : AuthenticatorRepository {
    val stored = MutableStateFlow(codes.toList())
    val cannotRead = MutableStateFlow(false)
    var failsToWrite = false

    override val accounts: Flow<Outcome<List<AuthenticatorAccount>>> = combine(stored, cannotRead) { all, isBroken ->
        if (isBroken) Outcome.Failure(AppError.Storage()) else Outcome.Success(all.sortedBy { it.sortOrder })
    }

    override suspend fun add(codes: List<NewAuthenticatorCode>) = writing { all ->
        all + codes.mapIndexed { index, new ->
            code("new$index", all.size + index, new.linkedAccountId, new.period).copy(
                issuer = new.issuer,
                accountName = new.accountName,
                secret = new.secret,
                algorithm = new.algorithm,
                digits = new.digits,
            )
        }
    }

    override suspend fun save(accounts: List<AuthenticatorAccount>) =
        writing { all -> all.filter { old -> accounts.none { it.id == old.id } } + accounts }

    override suspend fun delete(id: String) = writing { all -> all.filter { it.id != id } }

    private fun writing(change: (List<AuthenticatorAccount>) -> List<AuthenticatorAccount>): Outcome<Unit> {
        if (failsToWrite) return Outcome.Failure(AppError.Storage())
        stored.update(change)
        return Outcome.Success(Unit)
    }
}

class FakeLinkableAccounts(vararg accounts: LinkableAccount) : LinkableAccounts {
    override val accounts = MutableStateFlow(accounts.toList())
}

val studio = LinkableAccount("studio", "Northwind Studio", ProviderType.APPLE)

class FakeClipboard(override val confirmsCopies: Boolean = false) : SecretClipboard {
    val copied = mutableListOf<Pair<String, Duration>>()

    override fun copy(text: String, clearAfter: Duration) {
        copied += text to clearAfter
    }
}

class FakeTracker : AnalyticsTracker {
    val events = mutableListOf<AnalyticsEvent>()

    override fun track(event: AnalyticsEvent) {
        events += event
    }
}

class FakeFile(private val content: ByteArray? = null, private vararg val codes: String) : PickedFile {
    constructor(text: String) : this(text.encodeToByteArray())

    override suspend fun read(limit: Int): ByteArray? = content?.takeIf { it.size <= limit }

    override suspend fun qrCodes(): List<String> = codes.asList()
}

/** The clock follows the virtual time of the test. */
@OptIn(ExperimentalCoroutinesApi::class)
val TestScope.clock: Clock
    get() = object : Clock {
        override fun now() = Instant.fromEpochMilliseconds(testScheduler.currentTime)
    }

/** Runs ViewModels on the time of the test, and clears them at the end: their tickers never stop on their own. */
class ViewModelScope(val test: TestScope) {
    private val store = ViewModelStore()

    fun <T : ViewModel> T.kept(): T = also { store.put(it.toString(), it) }

    fun clear() = store.clear()
}

@OptIn(ExperimentalCoroutinesApi::class)
fun viewModelTest(block: suspend ViewModelScope.() -> Unit) {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try {
        runTest {
            val scope = ViewModelScope(this)
            try {
                scope.block()
            } finally {
                scope.clear()
            }
        }
    } finally {
        Dispatchers.resetMain()
    }
}
