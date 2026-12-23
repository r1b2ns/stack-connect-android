package one.zerosixteen.stackconnect.feature.authenticator.list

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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.model.AuthenticatorAccount
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_copied
import one.zerosixteen.stackconnect.core.resources.the_code_couldnt_be_deleted
import one.zerosixteen.stackconnect.core.resources.the_code_couldnt_be_saved_to_the
import one.zerosixteen.stackconnect.core.resources.the_new_order_couldnt_be_saved
import one.zerosixteen.stackconnect.core.resources.your_codes_couldnt_be_read_from_the
import one.zerosixteen.stackconnect.core.secrets.AuthenticatorRepository
import one.zerosixteen.stackconnect.core.security.SecretClipboard
import one.zerosixteen.stackconnect.feature.authenticator.data.LinkableAccount
import one.zerosixteen.stackconnect.feature.authenticator.data.LinkableAccounts
import one.zerosixteen.stackconnect.feature.authenticator.otp.Countdown
import one.zerosixteen.stackconnect.feature.authenticator.otp.LiveCode
import one.zerosixteen.stackconnect.feature.authenticator.otp.OneTimePassword
import one.zerosixteen.stackconnect.feature.authenticator.otp.code
import one.zerosixteen.stackconnect.feature.authenticator.otp.counter
import one.zerosixteen.stackconnect.feature.authenticator.otp.everySecond
import one.zerosixteen.stackconnect.feature.authenticator.otp.live
import kotlin.time.Clock

/** A row of the list, without its code. @param linkedName the connected account it belongs to, if that still exists. */
@Immutable
data class CodeRow(val id: String, val service: String, val account: String, val linkedName: String?, val period: Int) {
    /** What the code is called everywhere. */
    val name: String get() = service.ifEmpty { account }

    /** The account, unless it is the name already. */
    val detail: String? get() = account.takeIf { service.isNotEmpty() && it.isNotEmpty() }
}

@Immutable
data class CodesState(
    val isLoading: Boolean = true,
    /** The stored codes cannot be read: that is not an empty list. */
    val cannotRead: UiText? = null,
    val rows: List<CodeRow> = emptyList(),
    /** Codes of a connected account come first, under their own title. */
    val isGrouped: Boolean = true,
    val isLocked: Boolean = false,
    val showsIntro: Boolean = false,
) {
    val linked: List<CodeRow> get() = if (isGrouped) rows.filter { it.linkedName != null } else emptyList()
    val others: List<CodeRow> get() = if (isGrouped) rows.filter { it.linkedName == null } else rows

    /** Rows only change places inside their section. */
    fun canSwap(from: String, to: String): Boolean {
        val pair = rows.filter { it.id == from || it.id == to }
        return pair.size == 2 && (!isGrouped || (pair[0].linkedName == null) == (pair[1].linkedName == null))
    }

    /** The row above ([step] -1) or below (1) in the same section. */
    fun neighbour(id: String, step: Int): String? {
        val section = listOf(linked, others).firstOrNull { rows -> rows.any { it.id == id } } ?: return null
        return section.getOrNull(section.indexOfFirst { it.id == id } + step)?.id
    }
}

/** The codes at this second. @param shared the countdown of most of them, shown once above the list. */
@Immutable
data class LiveCodes(val codes: Map<String, LiveCode> = emptyMap(), val shared: Countdown? = null)

@OptIn(ExperimentalCoroutinesApi::class)
class CodesViewModel(
    private val repository: AuthenticatorRepository,
    linkableAccounts: LinkableAccounts,
    private val preferences: PreferenceStore,
    private val clipboard: SecretClipboard,
    private val isAppLocked: StateFlow<Boolean>,
    private val clock: Clock,
    dispatchers: AppDispatchers,
) : ViewModel() {
    private val attempts = MutableStateFlow(0)
    private val accounts: StateFlow<Outcome<List<AuthenticatorAccount>>?> = attempts
        .flatMapLatest { repository.accounts }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The order while a row is dragged and until it is saved. */
    private val draftOrder = MutableStateFlow<List<String>?>(null)

    /** Which code of an account the user asked to see: the next one is hidden again. */
    private val revealed = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val currentProblem = MutableStateFlow<UiText?>(null)
    private val messageQueue = Channel<UiText>(Channel.BUFFERED)

    val messages: Flow<UiText> = messageQueue.receiveAsFlow()

    /** Something the user asked for that failed. */
    val problem: StateFlow<UiText?> = currentProblem

    val state: StateFlow<CodesState> = combine(
        combine(accounts, linkableAccounts.accounts, ::Pair),
        draftOrder,
        preferences.observe(PreferenceKeys.authenticatorGroupByLinkedAccount),
        preferences.observe(PreferenceKeys.authenticatorIntroSeen),
        isAppLocked,
    ) { (stored, linkable), order, isGrouped, isIntroSeen, isLocked ->
        when (stored) {
            null -> CodesState(isLocked = isLocked)

            is Outcome.Failure -> CodesState(
                isLoading = false,
                cannotRead = UiText.of(Res.string.your_codes_couldnt_be_read_from_the),
                isLocked = isLocked,
            )

            is Outcome.Success -> CodesState(
                isLoading = false,
                rows = rows(stored.value, linkable, order),
                isGrouped = isGrouped,
                isLocked = isLocked,
                showsIntro = !isIntroSeen && !isLocked,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MILLIS), CodesState())

    /** Changes every second, while the list is visible. */
    val live: StateFlow<LiveCodes> = combine(
        clock.everySecond(),
        accounts.map { it?.getOrNull().orEmpty() },
        preferences.observe(PreferenceKeys.authenticatorHideCodes),
        revealed,
        isAppLocked,
    ) { now, all, hidesCodes, shown, isLocked ->
        LiveCodes(
            codes = all.associate { it.id to it.live(now, isHidden = isLocked || (hidesCodes && shown[it.id] != it.counter(now))) },
            shared = sharedPeriod(all)?.let { Countdown(OneTimePassword.secondsLeft(now, it), it) },
        )
    }.flowOn(dispatchers.default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(), LiveCodes())

    init {
        // Unlocking does not bring back what was revealed before.
        viewModelScope.launch { isAppLocked.collect { if (it) revealed.value = emptyMap() } }
    }

    private fun account(id: String): AuthenticatorAccount? = accounts.value?.getOrNull()?.firstOrNull { it.id == id }

    fun retry() = attempts.update { it + 1 }

    /** Copies the code of this moment, and shows it when codes are hidden. */
    fun copy(id: String) {
        val account = account(id)
        val now = clock.now()
        val code = account?.code(now)
        if (isAppLocked.value || account == null || code == null) return
        clipboard.copy(code, SecretClipboard.CODE_LIFETIME)
        revealed.update { it + (id to account.counter(now)) }
        if (!clipboard.confirmsCopies) messageQueue.trySend(UiText.of(Res.string.code_copied))
    }

    fun rename(id: String, service: String, account: String) {
        val stored = account(id) ?: return
        change(UiText.of(Res.string.the_code_couldnt_be_saved_to_the)) {
            repository.save(listOf(stored.copy(issuer = service.trim(), accountName = account.trim())))
        }
    }

    fun delete(id: String) = change(UiText.of(Res.string.the_code_couldnt_be_deleted)) { repository.delete(id) }

    /** Puts a row where another one is. Nothing is saved until [saveOrder]. */
    fun move(from: String, to: String) {
        val current = state.value
        if (!current.canSwap(from, to)) return
        val order = (current.linked + current.others).mapTo(mutableListOf()) { it.id }
        val target = order.indexOf(to)
        order.remove(from)
        order.add(target, from)
        draftOrder.value = order
    }

    /** Every code gets its place from 0, in the order of the screen. */
    fun saveOrder() {
        val order = draftOrder.value ?: return
        val moved = accounts.value?.getOrNull().orEmpty().mapNotNull { account ->
            val place = order.indexOf(account.id)
            if (place < 0 || place == account.sortOrder) null else account.copy(sortOrder = place)
        }
        viewModelScope.launch {
            repository
                .save(moved)
                .onFailure { currentProblem.value = UiText.of(Res.string.the_new_order_couldnt_be_saved) }
                // Else the old order would show for a moment, until the saved one was read.
                .onSuccess { withTimeoutOrNull(SAVED_ORDER_MILLIS) { accounts.first { it.hasOrder(order) } } }
            // Unless another row moved meanwhile.
            draftOrder.compareAndSet(order, null)
        }
    }

    fun onIntroClosed() {
        viewModelScope.launch { preferences.set(PreferenceKeys.authenticatorIntroSeen, true) }
    }

    fun onProblemClosed() {
        currentProblem.value = null
    }

    fun show(message: UiText) {
        messageQueue.trySend(message)
    }

    private fun change(failure: UiText, block: suspend () -> Outcome<Unit>) {
        viewModelScope.launch { block().onFailure { currentProblem.value = failure } }
    }

    private companion object {
        const val KEEP_MILLIS = 5_000L
        const val SAVED_ORDER_MILLIS = 2_000L

        fun Outcome<List<AuthenticatorAccount>>?.hasOrder(order: List<String>): Boolean {
            val ids = this?.getOrNull().orEmpty().map { it.id }
            return ids.filter { it in order } == order.filter { it in ids }
        }

        fun rows(stored: List<AuthenticatorAccount>, linkable: List<LinkableAccount>, order: List<String>?): List<CodeRow> {
            val names = linkable.associate { it.id to it.name }
            val sorted = if (order == null) stored else stored.sortedBy { order.indexOf(it.id).takeIf { at -> at >= 0 } ?: Int.MAX_VALUE }
            return sorted.map { CodeRow(it.id, it.issuer, it.accountName, it.linkedAccountId?.let(names::get), it.period) }
        }

        /** The most common one. Of two equally common, the shorter. */
        fun sharedPeriod(accounts: List<AuthenticatorAccount>): Int? = accounts
            .groupingBy { it.period }
            .eachCount()
            .entries
            .maxWithOrNull(compareBy({ it.value }, { -it.key }))
            ?.key
    }
}
