package one.zerosixteen.stackconnect.feature.accounts.wizard

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import io.github.r1b2ns.stackcore.AppleCodeDelivery
import io.github.r1b2ns.stackcore.AppleCodeMethod
import io.github.r1b2ns.stackcore.AppleIdSignInInterface
import io.github.r1b2ns.stackcore.AppleSignInStep
import io.github.r1b2ns.stackcore.AppleTeam
import io.github.r1b2ns.stackcore.AppleTrustedPhone
import io.github.r1b2ns.stackcore.StackException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.toAppError
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppleCredentials
import one.zerosixteen.stackconnect.core.model.AppleWebSessionReference
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.ConnectionFactory
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignIn
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignInOutcome
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionReferences
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionRenewal
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSignInChallenge
import one.zerosixteen.stackconnect.core.providers.appstore.normalizeAppleId
import one.zerosixteen.stackconnect.core.providers.appstore.roleOf
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.providers.errors.ErrorText
import one.zerosixteen.stackconnect.core.providers.errors.joined
import one.zerosixteen.stackconnect.core.providers.errors.text
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_enter_the_code
import one.zerosixteen.stackconnect.core.resources.app_store_connect_didnt_accept_the_new
import one.zerosixteen.stackconnect.core.resources.apple_didnt_complete_the_sign_in
import one.zerosixteen.stackconnect.core.resources.apple_didnt_send_a_code_yet_choose_a
import one.zerosixteen.stackconnect.core.resources.apple_is_limiting_sign_in_attempts_wait
import one.zerosixteen.stackconnect.core.resources.apple_returned_an_unexpected_response
import one.zerosixteen.stackconnect.core.resources.apples_sign_in_service_isnt_responding
import one.zerosixteen.stackconnect.core.resources.checking_with_apple
import one.zerosixteen.stackconnect.core.resources.connection
import one.zerosixteen.stackconnect.core.resources.couldnt_reach_apple_check_your
import one.zerosixteen.stackconnect.core.resources.email_and_password_5b29
import one.zerosixteen.stackconnect.core.resources.enter_the_code_sent_to
import one.zerosixteen.stackconnect.core.resources.enter_the_code_sent_to_your_phone
import one.zerosixteen.stackconnect.core.resources.enter_the_code_shown_on_your_apple
import one.zerosixteen.stackconnect.core.resources.enter_your_apple_id_and_password
import one.zerosixteen.stackconnect.core.resources.only_the_session_in_this_devices
import one.zerosixteen.stackconnect.core.resources.read_from_app_store_connect
import one.zerosixteen.stackconnect.core.resources.renew_the_sign_in
import one.zerosixteen.stackconnect.core.resources.role
import one.zerosixteen.stackconnect.core.resources.selected
import one.zerosixteen.stackconnect.core.resources.signed_in_but_this_accounts_team_wasnt
import one.zerosixteen.stackconnect.core.resources.stored
import one.zerosixteen.stackconnect.core.resources.teams
import one.zerosixteen.stackconnect.core.resources.that_code_isnt_right_check_it_and_try
import one.zerosixteen.stackconnect.core.resources.the_apple_id_or_password_is_incorrect
import one.zerosixteen.stackconnect.core.resources.the_saved_password_didnt_work_it_may
import one.zerosixteen.stackconnect.core.resources.the_session_and_the_password_in_this
import one.zerosixteen.stackconnect.core.resources.this_apple_id_isnt_a_member_of_any_app
import one.zerosixteen.stackconnect.core.resources.this_apple_id_needs_your_attention
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.add
import one.zerosixteen.stackconnect.core.sync.data.credentials
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock

/** What the steps of the Apple ID show. */
@Immutable
internal data class AppleIdState(
    val savesPassword: Boolean = true,
    /** The password is on the device: it is not asked. */
    val usesSavedPassword: Boolean = false,
    /** Signing in again: it has to be the same Apple ID. */
    val isEmailFixed: Boolean = false,
    /** Apple wants something read or accepted on its website first. */
    val needsAttention: Boolean = false,
    val code: CodeRequest? = null,
)

/** @param phoneId where the code was sent, `null` for the Apple devices. Without [canEnter] no code was sent yet. */
@Immutable
internal data class CodeRequest(
    val length: Int,
    val phones: List<AppleTrustedPhone>,
    val phoneId: ULong?,
    val canEnter: Boolean,
    val notice: UiText,
)

internal class AppleIdDependencies(
    val accounts: AccountRepository,
    val renewal: AppleSessionRenewal,
    val references: AppleSessionReferences,
    val automatic: AppleAutoSignIn,
    val connections: ConnectionFactory,
    val clock: Clock,
)

/**
 * Signs in to App Store Connect with an Apple ID: password, code, teams. The password goes to the core once and out of the
 * field before the call.
 */
@Suppress("TooManyFunctions")
internal class AppleIdConnector(private val dependencies: AppleIdDependencies, private val reconnecting: AccountModel? = null) :
    AccountConnector {
    val email = TextFieldState()
    val password = TextFieldState()
    val code = TextFieldState()

    private val current = MutableStateFlow(AppleIdState())
    val state: StateFlow<AppleIdState> = current.asStateFlow()

    private val accounts get() = dependencies.accounts
    private val passwords get() = dependencies.renewal.passwords
    private val automatic get() = dependencies.automatic

    private var signIn: AppleIdSignInInterface? = null
    private var pendingPassword: String? = null
    private var teams: List<AppleTeam> = emptyList()
    private var addedTeams: Set<Long> = emptySet()

    /** The saved passwords the user does not want to use. */
    private val declined = mutableSetOf<String>()

    /** The code belongs to a sign-in the app started by itself. */
    private var isResumed = false
    private var heldId: String? = null

    private val appleId: String get() = normalizeAppleId(email.text.toString())

    /** Whether an account that signs in with this Apple ID was here before. */
    val renewsOthers: Boolean get() = addedTeams.isNotEmpty()

    override val hasInput: Boolean
        get() = (email.text.isNotEmpty() && !current.value.isEmailFixed) || password.text.isNotEmpty() || signIn != null

    override val activity: UiText get() = UiText.of(Res.string.checking_with_apple)

    override val items: List<WizardItem>
        get() = teams.map { WizardItem(it.providerId.toString(), it.name, it.publicProviderId, it.providerId.toLong() in addedTeams) }

    /** Reads what is known of the account to sign in again. @return the step to open with: the code, when Apple already sent one. */
    suspend fun prepare(): StepResult {
        val account = reconnecting ?: return StepResult.Stay
        val known = dependencies.references.appleId(account.id)
        val suggested = known ?: dependencies.references.suggested(account.id, accounts.all().map { it.id })
        suggested?.let(email::setTextAndPlaceCursorAtEnd)
        current.update { it.copy(isEmailFixed = known != null) }
        onEmailChanged()
        val challenge = known?.let { automatic.challenge(it) } ?: return StepResult.Stay
        return resume(challenge)
    }

    private suspend fun resume(challenge: AppleSignInChallenge): StepResult {
        hold()
        signIn = challenge.signIn
        pendingPassword = passwords.read(challenge.appleId)
        isResumed = true
        current.update { it.copy(usesSavedPassword = true) }
        return after(challenge.step)
    }

    suspend fun onEmailChanged() {
        val id = appleId
        val isSaved = id.isNotEmpty() && id !in declined && passwords.has(id)
        current.update { it.copy(usesSavedPassword = isSaved) }
    }

    fun setSavesPassword(saves: Boolean) = current.update { it.copy(savesPassword = saves) }

    suspend fun useAnotherPassword() {
        declined += appleId
        startOver()
        current.update { it.copy(usesSavedPassword = false) }
    }

    /** Back from the code: Apple takes a code only for the sign-in it was sent for. */
    suspend fun startOver() {
        if (isResumed) automatic.dismissChallenge(appleId)
        isResumed = false
        release()
        end()
        code.clearText()
        current.update { it.copy(code = null, needsAttention = false) }
    }

    override suspend fun check(): StepResult {
        val usesSaved = current.value.usesSavedPassword
        val secret = if (usesSaved) passwords.read(appleId).orEmpty() else password.text.toString()
        password.clearText()
        if (usesSaved && secret.isEmpty()) current.update { it.copy(usesSavedPassword = false) }
        if (appleId.isEmpty() || secret.isEmpty()) {
            val field = if (appleId.isEmpty()) WizardField.APPLE_ID else WizardField.APPLE_PASSWORD
            return problem(UiText.of(Res.string.enter_your_apple_id_and_password), field)
        }
        current.update { it.copy(needsAttention = false) }
        // The app may be signing in with this very password: a second try would only send a second code.
        if (usesSaved && reconnecting != null) join()?.let { return it }
        hold()
        return call(atCode = false, usedSavedPassword = usesSaved) {
            val flow = dependencies.renewal.begin(reusingSessionOf = appleId.takeIf { reconnecting != null })
            signIn = flow
            pendingPassword = secret
            flow.start(appleId, secret)
        }
    }

    private suspend fun join(): StepResult? = when (automatic.awaitRunning(appleId)) {
        null -> null
        AppleAutoSignInOutcome.DONE -> finishRenewed()
        AppleAutoSignInOutcome.NEEDS_CODE -> automatic.challenge(appleId)?.let { resume(it) }
        AppleAutoSignInOutcome.INVALID_CREDENTIALS -> savedPasswordRefused()
        AppleAutoSignInOutcome.FAILED -> automatic.lastFailure(appleId)?.let { failure(it, atCode = false) }
    }

    /** The app renewed the session while this waited. An account that lost its team still needs to find it. */
    private suspend fun finishRenewed(): StepResult? {
        val account = checkNotNull(reconnecting)
        return if (dependencies.references.appleId(account.id) != null) StepResult.Saved(listOf(account.name)) else null
    }

    suspend fun submitCode(): StepResult {
        val request = current.value.code
        val flow = signIn
        val typed = code.text.toString()
        if (request == null || flow == null) return StepResult.Stay
        if (!request.canEnter) return problem(request.notice, WizardField.CODE)
        if (typed.length != request.length) return problem(UiText.of(Res.string.android_enter_the_code), WizardField.CODE)
        code.clearText()
        return call(atCode = true) { flow.submitCode(typed, request.phoneId?.let(AppleCodeMethod::Phone) ?: AppleCodeMethod.TrustedDevice) }
    }

    /** Apple sends a code to a phone, by text message or with a call. */
    suspend fun sendTo(phone: AppleTrustedPhone): StepResult {
        val flow = signIn ?: return StepResult.Stay
        val result = call(atCode = true) { flow.requestSms(phone.id) }
        code.clearText()
        // It goes there now, whatever the answer says.
        if (result == StepResult.Stay) {
            current.update { it.copy(code = it.code?.copy(phoneId = phone.id, canEnter = true, notice = sentTo(phone))) }
        }
        return result
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun call(atCode: Boolean, usedSavedPassword: Boolean = false, block: suspend () -> AppleSignInStep): StepResult = try {
        after(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        val failure = AppleSessionRenewal.failureOf(error)
        val appError = (error as? StackException)?.toAppError() ?: error.toAppError()
        when {
            atCode && failure == AppleSessionRenewal.Failure.WRONG_PASSWORD -> {
                problem(
                    UiText.of(Res.string.that_code_isnt_right_check_it_and_try),
                    WizardField.CODE,
                    AnalyticsErrorCategory.INVALID_CREDENTIALS,
                )
            }

            // The code came too late for a sign-in the app started: only a new one helps.
            atCode && isResumed && failure == AppleSessionRenewal.Failure.OTHER -> {
                startOver()
                onEmailChanged()
                failure(appError, atCode = false)
            }

            atCode -> {
                failure(appError, atCode = true)
            }

            else -> {
                end()
                release()
                if (usedSavedPassword && failure == AppleSessionRenewal.Failure.WRONG_PASSWORD) {
                    savedPasswordRefused()
                } else {
                    failure(appError, atCode = false)
                }
            }
        }
    }

    /** The only failure that says the saved password is of no use. */
    private suspend fun savedPasswordRefused(): StepResult {
        passwords.delete(appleId)
        current.update { it.copy(usesSavedPassword = false) }
        return problem(
            UiText.of(Res.string.the_saved_password_didnt_work_it_may),
            WizardField.APPLE_PASSWORD,
            AnalyticsErrorCategory.INVALID_CREDENTIALS,
        )
    }

    private fun failure(error: AppError, atCode: Boolean): StepResult {
        val isPassword = !atCode && error is AppError.Unauthorized && error.isUnusable
        return problem(appleSignInText(error), WizardField.APPLE_PASSWORD.takeIf { isPassword }, error.errorCategory)
    }

    private suspend fun after(step: AppleSignInStep): StepResult = when (step) {
        is AppleSignInStep.NeedsCode -> {
            val isAlreadyThere = current.value.code != null
            current.update { it.copy(code = request(step)) }
            if (isAlreadyThere) StepResult.Stay else StepResult.Next
        }

        is AppleSignInStep.NeedsAcknowledgement -> {
            end()
            release()
            current.update { it.copy(needsAttention = true, code = null) }
            StepResult.Refused(
                WizardProblem(
                    UiText.of(Res.string.this_apple_id_needs_your_attention),
                    AnalyticsErrorCategory.FORBIDDEN,
                    WizardField.APPLE_ATTENTION,
                ),
            )
        }

        is AppleSignInStep.Done -> {
            signedIn(step.teams)
        }
    }

    private fun request(step: AppleSignInStep.NeedsCode): CodeRequest {
        val length = step.codeLength.toInt().takeIf { it in CODE_LENGTHS } ?: DEFAULT_CODE_LENGTH

        fun request(phoneId: ULong?, canEnter: Boolean, notice: UiText) = CodeRequest(length, step.phones, phoneId, canEnter, notice)
        return when (val delivery = step.delivery) {
            is AppleCodeDelivery.TrustedDevices -> {
                request(null, canEnter = true, UiText.of(Res.string.enter_the_code_shown_on_your_apple))
            }

            is AppleCodeDelivery.Phone -> {
                val phone = step.phones.firstOrNull { it.id == delivery.phoneId }
                request(delivery.phoneId, canEnter = true, phone?.let(::sentTo) ?: UiText.of(Res.string.enter_the_code_sent_to_your_phone))
            }

            is AppleCodeDelivery.NotSent -> {
                val hasDevices = AppleCodeMethod.TrustedDevice in step.methods
                request(null, hasDevices, UiText.of(Res.string.apple_didnt_send_a_code_yet_choose_a))
            }
        }
    }

    private fun sentTo(phone: AppleTrustedPhone) = UiText.of(Res.string.enter_the_code_sent_to, phone.maskedNumber)

    private suspend fun signedIn(found: List<AppleTeam>): StepResult {
        if (reconnecting != null) return renew(reconnecting, found)
        teams = found
        addedTeams = teamsOf(others = accounts.all())
        return if (found.isEmpty()) {
            problem(UiText.of(Res.string.this_apple_id_isnt_a_member_of_any_app), category = AnalyticsErrorCategory.FORBIDDEN)
        } else {
            StepResult.Next
        }
    }

    private suspend fun teamsOf(others: List<AccountModel>): Set<Long> {
        val using = dependencies.references.accountsUsing(appleId, others.map { it.id })
        return using.mapNotNullTo(mutableSetOf()) {
            (accounts.credentials<AppleCredentials>(it) as? SecretRead.Found)?.value?.webSession?.teamId
        }
    }

    private suspend fun renew(account: AccountModel, found: List<AppleTeam>): StepResult {
        storeSession()?.let { return it }
        automatic.dismissChallenge(appleId)
        isResumed = false
        // It still knows its team: the new session is all it needs.
        if (current.value.isEmailFixed) return StepResult.Saved(listOf(account.name))
        val taken = teamsOf(accounts.all().filter { it.id != account.id })
        val team = matchingTeam(account.name, found, taken) ?: return problem(
            UiText.of(Res.string.signed_in_but_this_accounts_team_wasnt),
            category = AnalyticsErrorCategory.UNKNOWN,
        )
        return if (accounts.add(account, reference(team)) is Outcome.Success) StepResult.Saved(listOf(account.name)) else notSaved
    }

    /** `null` when it is stored. */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun storeSession(): StepResult? {
        val flow = signIn ?: return StepResult.Stay
        return try {
            dependencies.renewal.store(flow, appleId, pendingPassword, current.value.savesPassword)
            end()
            release()
            null
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            failure((error as? StackException)?.toAppError() ?: error.toAppError(), atCode = false)
        }
    }

    private fun reference(team: AppleTeam) =
        AppleCredentials("", "", "", AppleWebSessionReference(appleId, team.providerId.toLong(), team.name))

    /** One account for each team. With none new, only the session is renewed. */
    override suspend fun save(input: ReviewInput): StepResult {
        // Already stored when an earlier try saved only some of the teams.
        if (signIn != null) storeSession()?.let { return it }
        val selected = teams.filter { it.providerId.toString() in input.selected }
        selected.forEach { team ->
            val credentials = reference(team)
            val role = dependencies.connections.appStore(credentials).use { it.roleOf(appleId) }
            val account = newAccount(team.name, ProviderType.APPLE, AccountAuthMethod.APPLE_ID_SIGN_IN, dependencies.clock.now())
                .copy(role = role)
            if (accounts.add(account, credentials) is Outcome.Failure) return notSaved
            addedTeams = addedTeams + team.providerId.toLong()
        }
        return StepResult.Saved(selected.map { it.name }.ifEmpty { teams.map { it.name } })
    }

    override fun review(selected: Set<String>): List<ReviewRow> = listOf(
        ReviewRow(UiText.of(Res.string.connection), UiText.of(Res.string.email_and_password_5b29)),
        ReviewRow(
            UiText.of(Res.string.teams),
            if (selected.isEmpty()) UiText.of(Res.string.renew_the_sign_in) else UiText.of(Res.string.selected, selected.size),
        ),
        ReviewRow(UiText.of(Res.string.role), UiText.of(Res.string.read_from_app_store_connect)),
        ReviewRow(
            UiText.of(Res.string.stored),
            UiText.of(
                if (current.value.savesPassword) {
                    Res.string.the_session_and_the_password_in_this
                } else {
                    Res.string.only_the_session_in_this_devices
                },
            ),
        ),
    )

    private suspend fun hold() {
        if (reconnecting == null || heldId == appleId) return
        release()
        automatic.manualSignInOpened(appleId)
        heldId = appleId
    }

    /** The automatic sign-in can work again. */
    suspend fun release() {
        heldId?.let { automatic.manualSignInClosed(it) }
        heldId = null
    }

    private fun end() {
        signIn = null
        pendingPassword = null
    }

    override fun clear() {
        listOf(email, password, code).forEach { it.clearText() }
        end()
        teams = emptyList()
        addedTeams = emptySet()
        current.value = AppleIdState()
    }

    companion object {
        private val CODE_LENGTHS = 4..10
        private const val DEFAULT_CODE_LENGTH = 6

        /** The team an account was for, by its name, or the only one that no other account uses. */
        fun matchingTeam(accountName: String, teams: List<AppleTeam>, taken: Set<Long>): AppleTeam? {
            val named = teams.filter { it.name.trim().equals(accountName.trim(), ignoreCase = true) }
            val free = teams.filter { it.providerId.toLong() !in taken }
            return named.filter { it in free }.singleOrNull()
                ?: named.singleOrNull()
                ?: free.singleOrNull().takeIf { named.isEmpty() }
        }
    }
}

/** What Apple answered, in the words of the sign-in. */
internal fun appleSignInText(error: AppError): UiText = when (error) {
    is AppError.Offline, is AppError.Network -> {
        UiText.of(Res.string.couldnt_reach_apple_check_your)
    }

    is AppError.Unauthorized -> {
        val lead = UiText.of(Res.string.apple_didnt_complete_the_sign_in)
        val detail = error.detail?.trim().orEmpty()
        when {
            error.isUnusable -> UiText.of(Res.string.the_apple_id_or_password_is_incorrect)
            detail.isEmpty() -> lead
            else -> ErrorText(lead, detail).joined
        }
    }

    is AppError.RateLimited -> {
        UiText.of(Res.string.apple_is_limiting_sign_in_attempts_wait)
    }

    is AppError.Refused -> {
        if (error.reason == AppError.Refused.Reason.APPLE_SESSION_EXPIRED) {
            UiText.of(Res.string.app_store_connect_didnt_accept_the_new)
        } else {
            error.text.joined
        }
    }

    is AppError.InvalidResponse -> {
        UiText.of(Res.string.apple_returned_an_unexpected_response)
    }

    is AppError.Server, is AppError.Forbidden, is AppError.NotFound -> {
        UiText.of(Res.string.apples_sign_in_service_isnt_responding)
    }

    else -> {
        error.text.joined
    }
}
