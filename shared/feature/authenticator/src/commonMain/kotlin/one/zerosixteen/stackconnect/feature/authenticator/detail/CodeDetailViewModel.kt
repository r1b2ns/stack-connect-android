package one.zerosixteen.stackconnect.feature.authenticator.detail

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.AuthenticatorAccount
import one.zerosixteen.stackconnect.core.model.OtpAlgorithm
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_copied
import one.zerosixteen.stackconnect.core.resources.the_code_couldnt_be_deleted
import one.zerosixteen.stackconnect.core.resources.your_codes_couldnt_be_read_from_the
import one.zerosixteen.stackconnect.core.secrets.AuthenticatorRepository
import one.zerosixteen.stackconnect.core.security.SecretClipboard
import one.zerosixteen.stackconnect.feature.authenticator.data.LinkableAccount
import one.zerosixteen.stackconnect.feature.authenticator.data.LinkableAccounts
import one.zerosixteen.stackconnect.feature.authenticator.otp.LiveCode
import one.zerosixteen.stackconnect.feature.authenticator.otp.code
import one.zerosixteen.stackconnect.feature.authenticator.otp.everySecond
import one.zerosixteen.stackconnect.feature.authenticator.otp.live
import kotlin.time.Clock
import kotlin.time.Instant

@Immutable
data class CodeDetails(
    val service: String,
    val account: String,
    val algorithm: OtpAlgorithm,
    val digits: Int,
    val period: Int,
    val createdAt: Instant,
    val linked: LinkableAccount?,
) {
    val name: String get() = service.ifEmpty { account }
}

sealed interface CodeDetailContent {
    data object Loading : CodeDetailContent

    /** Deleted, here or somewhere else. */
    data object Missing : CodeDetailContent

    data class Failed(val message: UiText) : CodeDetailContent

    data class Loaded(val details: CodeDetails) : CodeDetailContent
}

@Immutable
data class CodeDetailState(
    val content: CodeDetailContent = CodeDetailContent.Loading,
    val isLocked: Boolean = false,
    val isDeleting: Boolean = false,
    /** The user deleted it here: leave the screen. */
    val isDeleted: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class CodeDetailViewModel(
    private val id: String,
    private val repository: AuthenticatorRepository,
    linkableAccounts: LinkableAccounts,
    private val clipboard: SecretClipboard,
    private val isAppLocked: StateFlow<Boolean>,
    private val clock: Clock,
    dispatchers: AppDispatchers,
) : ViewModel() {
    private enum class Deletion { NONE, RUNNING, DONE }

    private val attempts = MutableStateFlow(0)
    private val deletion = MutableStateFlow(Deletion.NONE)
    private val messageQueue = Channel<UiText>(Channel.BUFFERED)
    private val stored: StateFlow<Outcome<AuthenticatorAccount?>?> = attempts
        .flatMapLatest { repository.accounts }
        .let { all -> combine(all, attempts) { outcome, _ -> outcome.map { accounts -> accounts.firstOrNull { it.id == id } } } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val messages: Flow<UiText> = messageQueue.receiveAsFlow()

    val state: StateFlow<CodeDetailState> =
        combine(stored, linkableAccounts.accounts, isAppLocked, deletion) { outcome, linkable, isLocked, deleting ->
            CodeDetailState(content(outcome, linkable), isLocked, deleting == Deletion.RUNNING, deleting == Deletion.DONE)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), CodeDetailState())

    /** Never hidden by the setting: opening the code is asking for it. Only the app lock masks it. */
    val live: StateFlow<LiveCode?> = combine(clock.everySecond(), stored, isAppLocked) { now, outcome, isLocked ->
        outcome?.getOrNull()?.live(now, isHidden = isLocked)
    }.flowOn(dispatchers.default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    fun retry() = attempts.update { it + 1 }

    fun copy() {
        val code = stored.value?.getOrNull()?.code(clock.now())
        if (isAppLocked.value || code == null) return
        clipboard.copy(code, SecretClipboard.CODE_LIFETIME)
        if (!clipboard.confirmsCopies) messageQueue.trySend(UiText.of(Res.string.code_copied))
    }

    fun delete() {
        if (!deletion.compareAndSet(Deletion.NONE, Deletion.RUNNING)) return
        viewModelScope.launch {
            val outcome = repository.delete(id).onFailure { messageQueue.trySend(UiText.of(Res.string.the_code_couldnt_be_deleted)) }
            deletion.value = if (outcome is Outcome.Success) Deletion.DONE else Deletion.NONE
        }
    }

    private companion object {
        const val KEEP_MILLIS = 5_000L

        fun content(outcome: Outcome<AuthenticatorAccount?>?, linkable: List<LinkableAccount>): CodeDetailContent = when (outcome) {
            null -> CodeDetailContent.Loading

            is Outcome.Failure -> CodeDetailContent.Failed(UiText.of(Res.string.your_codes_couldnt_be_read_from_the))

            is Outcome.Success -> outcome.value?.let { code ->
                CodeDetailContent.Loaded(
                    CodeDetails(
                        code.issuer,
                        code.accountName,
                        code.algorithm,
                        code.digits,
                        code.period,
                        code.createdAt,
                        linkable.firstOrNull { it.id == code.linkedAccountId },
                    ),
                )
            } ?: CodeDetailContent.Missing
        }
    }
}
