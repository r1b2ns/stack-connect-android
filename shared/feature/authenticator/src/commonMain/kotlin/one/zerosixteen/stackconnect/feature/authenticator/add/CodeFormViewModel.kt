package one.zerosixteen.stackconnect.feature.authenticator.add

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.AuthenticatorAccount
import one.zerosixteen.stackconnect.core.model.OtpAlgorithm
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_not_found
import one.zerosixteen.stackconnect.core.resources.required
import one.zerosixteen.stackconnect.core.resources.the_code_couldnt_be_saved_to_the
import one.zerosixteen.stackconnect.core.resources.the_key_can_only_contain_the_letters_a_z
import one.zerosixteen.stackconnect.core.resources.this_key_is_too_short
import one.zerosixteen.stackconnect.core.secrets.AuthenticatorRepository
import one.zerosixteen.stackconnect.core.secrets.Base32
import one.zerosixteen.stackconnect.core.secrets.NewAuthenticatorCode
import one.zerosixteen.stackconnect.feature.authenticator.data.LinkableAccount
import one.zerosixteen.stackconnect.feature.authenticator.data.LinkableAccounts

/** What the form is for. */
internal sealed interface FormMode {
    /** Everything is typed, the setup key too. */
    data object Typed : FormMode

    /** A QR code gave the key and its settings. */
    data class Scanned(val code: NewAuthenticatorCode) : FormMode

    /** Only the names and the link of a stored code. */
    data class Edit(val id: String) : FormMode
}

@Immutable
internal data class CodeFormState(
    val isLoading: Boolean = false,
    val accounts: List<LinkableAccount> = emptyList(),
    val linkedAccountId: String? = null,
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = 6,
    val period: Int = 30,
    val serviceError: UiText? = null,
    val keyError: UiText? = null,
    val hasChanges: Boolean = false,
    val isSaving: Boolean = false,
    val problem: UiText? = null,
    /** The code to edit is gone. */
    val isMissing: Boolean = false,
    val isDone: Boolean = false,
) {
    val linkedAccount: LinkableAccount? get() = accounts.firstOrNull { it.id == linkedAccountId }
}

/** The text of the fields stays in here: the key must not end up in the saved state of the screen. */
internal class CodeFormViewModel(
    private val mode: FormMode,
    private val repository: AuthenticatorRepository,
    private val linkableAccounts: LinkableAccounts,
) : ViewModel() {
    private data class Choices(val linkedAccountId: String?, val algorithm: OtpAlgorithm, val digits: Int, val period: Int)

    private data class Fields(val service: String, val account: String, val key: String)

    private data class Progress(
        val isLoading: Boolean = false,
        val wasChecked: Boolean = false,
        val isSaving: Boolean = false,
        val problem: UiText? = null,
        val isMissing: Boolean = false,
        val isDone: Boolean = false,
    ) {
        val canSave: Boolean get() = !isSaving && !isLoading && !isMissing && !isDone
    }

    private val scanned = (mode as? FormMode.Scanned)?.code
    private var stored: AuthenticatorAccount? = null

    val service = TextFieldState(scanned?.issuer.orEmpty())
    val account = TextFieldState(scanned?.accountName.orEmpty())
    val key = TextFieldState()

    private val choices = MutableStateFlow(
        Choices(null, scanned?.algorithm ?: OtpAlgorithm.SHA1, scanned?.digits ?: DEFAULT_DIGITS, scanned?.period ?: DEFAULT_PERIOD),
    )
    private val progress = MutableStateFlow(Progress(isLoading = mode is FormMode.Edit))

    /** What closing without saving loses nothing of. */
    private val original = MutableStateFlow(fields() to choices.value)

    val state: StateFlow<CodeFormState> =
        combine(snapshotFlow(::fields), choices, progress, original, linkableAccounts.accounts) { _, chosen, now, before, accounts ->
            // Not the ones that came with the flow: they can be older than what was just loaded.
            val fields = fields()
            CodeFormState(
                isLoading = now.isLoading,
                accounts = accounts,
                // Of an account that was deleted since: there is no link anymore.
                linkedAccountId = chosen.linkedAccountId?.takeIf { id -> accounts.any { it.id == id } },
                algorithm = chosen.algorithm,
                digits = chosen.digits,
                period = chosen.period,
                serviceError = if (now.wasChecked) serviceError(fields) else null,
                keyError = keyError(fields.key, now.wasChecked),
                // A scanned code is lost when the form closes, even if nothing was typed.
                hasChanges = !now.isDone && (scanned != null || fields to chosen != before),
                isSaving = now.isSaving,
                problem = now.problem,
                isMissing = now.isMissing,
                isDone = now.isDone,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, CodeFormState(isLoading = mode is FormMode.Edit))

    init {
        if (mode is FormMode.Edit) viewModelScope.launch { load(mode.id) }
    }

    private suspend fun load(id: String) {
        val code = repository.all().getOrNull()?.firstOrNull { it.id == id }
        if (code == null) {
            progress.update { it.copy(isLoading = false, isMissing = true, problem = UiText.of(Res.string.code_not_found)) }
            return
        }
        stored = code
        service.setTextAndPlaceCursorAtEnd(code.issuer)
        account.setTextAndPlaceCursorAtEnd(code.accountName)
        choices.value = Choices(code.linkedAccountId, code.algorithm, code.digits, code.period)
        original.value = fields() to choices.value
        progress.update { it.copy(isLoading = false) }
    }

    fun link(accountId: String?) = choices.update { it.copy(linkedAccountId = accountId) }

    fun setAlgorithm(algorithm: OtpAlgorithm) = choices.update { it.copy(algorithm = algorithm) }

    fun setDigits(digits: Int) = choices.update { it.copy(digits = digits) }

    fun setPeriod(period: Int) = choices.update { it.copy(period = period) }

    fun onProblemClosed() = progress.update { it.copy(problem = null) }

    fun save() {
        val fields = fields()
        progress.update { it.copy(wasChecked = true) }
        if (!progress.value.canSave) return
        if (serviceError(fields) != null || keyError(fields.key, isFinished = true) != null) return
        progress.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val outcome = store(fields)
            val problem = if (outcome is Outcome.Failure) UiText.of(Res.string.the_code_couldnt_be_saved_to_the) else null
            progress.update { it.copy(isSaving = false, isDone = problem == null, problem = problem) }
        }
    }

    private suspend fun store(fields: Fields): Outcome<Unit> {
        val link = choices.value.linkedAccountId?.takeIf { id -> linkableAccounts.accounts.first().any { it.id == id } }
        val edited = stored
        if (edited != null) {
            return repository.save(listOf(edited.copy(issuer = fields.service, accountName = fields.account, linkedAccountId = link)))
        }
        val chosen = choices.value
        val code = NewAuthenticatorCode(
            fields.service,
            fields.account,
            scanned?.secret ?: Base32.normalized(fields.key),
            chosen.algorithm,
            chosen.digits,
            chosen.period,
            link,
        )
        return repository.add(listOf(code))
    }

    private fun fields() = Fields(service.text.toString().trim(), account.text.toString().trim(), key.text.toString())

    /** A typed code needs a service. Another one only needs a name of some kind. */
    private fun serviceError(fields: Fields): UiText? {
        val isNamed = fields.service.isNotEmpty() || (mode != FormMode.Typed && fields.account.isNotEmpty())
        return if (isNamed) null else UiText.of(Res.string.required)
    }

    /** A wrong character shows at once. What is only missing waits until [isFinished]. */
    private fun keyError(text: String, isFinished: Boolean): UiText? {
        if (mode != FormMode.Typed) return null
        val key = Base32.normalized(text)
        val bytes = Base32.decodeOrNull(key)
        return when {
            key.isEmpty() -> if (isFinished) UiText.of(Res.string.required) else null
            key.any { it !in 'A'..'Z' && it !in '2'..'7' } -> UiText.of(Res.string.the_key_can_only_contain_the_letters_a_z)
            !isFinished -> null
            key.length < MIN_KEY_LENGTH -> UiText.of(Res.string.this_key_is_too_short)
            bytes == null -> UiText.of(Res.string.the_key_can_only_contain_the_letters_a_z)
            else -> null
        }
    }

    companion object {
        val periods = listOf(30, 60)

        private const val DEFAULT_DIGITS = 6
        private const val DEFAULT_PERIOD = 30

        /** 10 bytes. */
        private const val MIN_KEY_LENGTH = 16
    }
}
