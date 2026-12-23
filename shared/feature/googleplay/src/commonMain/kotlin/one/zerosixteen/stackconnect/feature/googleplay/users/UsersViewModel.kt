package one.zerosixteen.stackconnect.feature.googleplay.users

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.GooglePlayDeveloperId
import one.zerosixteen.stackconnect.core.model.GooglePlayUserModel
import one.zerosixteen.stackconnect.core.model.accessState
import one.zerosixteen.stackconnect.core.providers.errors.PlayCaller
import one.zerosixteen.stackconnect.core.providers.errors.PlayErrors
import one.zerosixteen.stackconnect.core.providers.errors.PlayOperation
import one.zerosixteen.stackconnect.core.providers.googleplay.PlayUsersAccess
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.cant_make_this_change
import one.zerosixteen.stackconnect.core.resources.google_cant_tell_which_developer_account
import one.zerosixteen.stackconnect.core.resources.google_doesnt_tell_stackconnect_which
import one.zerosixteen.stackconnect.core.resources.google_doesnt_tell_stackconnect_which_afaa
import one.zerosixteen.stackconnect.core.resources.invitation_cancelled
import one.zerosixteen.stackconnect.core.resources.invitation_sent_again_to
import one.zerosixteen.stackconnect.core.resources.the_developer_id_couldnt_be_saved_try
import one.zerosixteen.stackconnect.core.resources.the_developer_id_must_be_the_number_from
import one.zerosixteen.stackconnect.core.resources.the_expired_invitation_was_removed_but
import one.zerosixteen.stackconnect.core.resources.user_removed
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayUserRepository
import one.zerosixteen.stackconnect.core.sync.play.PlayUserWriter
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayAccess
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayFailure
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayViewModel
import kotlin.time.Clock

/** The form for the number of the developer account, which Google does not tell. */
@Immutable
internal data class DeveloperIdState(
    /** Google refused the number that is stored. */
    val failure: PlayFailure? = null,
    val fieldError: UiText? = null,
    val hint: UiText? = null,
    val isBusy: Boolean = false,
)

@Immutable
internal data class UsersState(
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    val users: List<UserRow> = emptyList(),
    val canInvite: Boolean = false,
    val failure: PlayFailure? = null,
    /** The list needs the number of the developer account first. */
    val developerId: DeveloperIdState? = null,
)

internal class UsersDependencies(
    val access: PlayAccess,
    val users: PlayUserRepository,
    val writer: PlayUserWriter,
    val apps: PlayAppRepository,
    val clock: Clock,
)

/** Who can open the Play Console of the account. */
internal class UsersViewModel(accountId: String, private val dependencies: UsersDependencies, tracker: AnalyticsTracker) :
    PlayViewModel(accountId, dependencies.access, tracker, AnalyticsScreen.GOOGLE_PLAY_USERS) {
    @Immutable
    private data class Progress(
        val isReading: Boolean = false,
        val hasRead: Boolean = false,
        val failure: PlayFailure? = null,
        val asksForId: Boolean = false,
        val fieldError: UiText? = null,
        val busyEmail: String? = null,
    )

    private val progress = MutableStateFlow(Progress())

    /** The number of the developer account, typed or pasted with its address. */
    val developerId = TextFieldState()

    val state: StateFlow<UsersState> =
        combine(account.filterNotNull(), dependencies.users.observe(accountId), progress) { account, stored, progress ->
            val rights = access.caller.usersAccess(account)
            val needsId = account.googlePlayDeveloperId == null || progress.asksForId
            UsersState(
                isLoading = stored == null && !progress.hasRead && !needsId,
                isSyncing = progress.isReading,
                users = stored
                    ?.users
                    .orEmpty()
                    .inOrder()
                    .map { it.toRow(rights, progress.busyEmail) },
                canInvite = rights.canInvite && !needsId,
                failure = progress.failure,
                developerId = if (needsId) {
                    DeveloperIdState(progress.failure, progress.fieldError, hint(access.caller.of(account)), progress.isReading)
                } else {
                    null
                },
            )
        }.stateIn(viewModelScope, whileShown, UsersState())

    init {
        read(action = null)
    }

    private fun hint(caller: PlayCaller): UiText = when (caller) {
        PlayCaller.ServiceAccount -> UiText.of(Res.string.google_cant_tell_which_developer_account)

        is PlayCaller.GoogleLogin -> caller.email?.let { UiText.of(Res.string.google_doesnt_tell_stackconnect_which, it) }
            ?: UiText.of(Res.string.google_doesnt_tell_stackconnect_which_afaa)
    }

    fun refresh() = read(AnalyticsAction.REFRESH)

    private fun read(action: AnalyticsAction?) {
        if (progress.value.isReading) return
        progress.update { it.copy(isReading = true) }
        viewModelScope.launch {
            val id = access.accounts.find(accountId)?.googlePlayDeveloperId
            if (id == null) {
                progress.update { it.copy(isReading = false) }
                return@launch
            }
            val outcome = withAccount(dependencies.users::refresh)
            if (action != null) track(action, outcome)
            val error = outcome.errorOrNull()
            val asksForId = error != null && PlayErrors.asksForDeveloperId(error)
            if (asksForId && developerId.text.isEmpty()) developerId.setTextAndPlaceCursorAtEnd(id)
            val isSilent = error is AppError.Offline && state.value.users.isNotEmpty()
            progress.update {
                it.copy(
                    isReading = false,
                    hasRead = true,
                    failure = error?.takeUnless { isSilent }?.let { refused -> explain(refused, PlayOperation.USERS) },
                    asksForId = asksForId,
                )
            }
        }
    }

    fun saveDeveloperId() {
        tap(AnalyticsButton.SAVE_DEVELOPER_ID)
        val id = GooglePlayDeveloperId.normalized(developerId.text.toString())
        val error = UiText.of(Res.string.the_developer_id_must_be_the_number_from).takeIf { id == null }
        progress.update { it.copy(fieldError = error) }
        if (id == null) return
        write(
            AnalyticsAction.SAVE_DEVELOPER_ID,
            onFailure = {
                val failed = UiText.of(Res.string.the_developer_id_couldnt_be_saved_try)
                progress.update { it.copy(fieldError = failed) }
            },
            change = {
                withAccount { account ->
                    // The people of another developer account are not these.
                    if (account.googlePlayDeveloperId != id) dependencies.users.clear(accountId)
                    access.accounts.update(account.copy(googlePlayDeveloperId = id))
                }
            },
        ) {
            progress.value = Progress()
            read(action = null)
        }
    }

    /** Says why this account may not, or `false` when it may and a question comes first. */
    fun refuses(refusal: PlayUsersAccess.(GooglePlayUserModel) -> PlayUsersAccess.Refusal?, row: UserRow, onAllowed: () -> Unit) {
        viewModelScope.launch {
            val account = access.accounts.find(accountId) ?: return@launch
            val reason = access.caller.usersAccess(account).refusal(row.user)
            if (reason == null) onAllowed() else show(Problem(reason.text, title = UiText.of(Res.string.cant_make_this_change)))
        }
    }

    fun remove(row: UserRow) {
        tap(AnalyticsButton.CONFIRM_DELETE)
        val wasInvited = row.user.accessState.isPendingInvitation
        change(row, AnalyticsAction.DELETE_USER, { dependencies.writer.remove(it, row.user) }) {
            tell(if (wasInvited) Res.string.invitation_cancelled else Res.string.user_removed)
        }
    }

    fun resend(row: UserRow) {
        tap(AnalyticsButton.CONFIRM_RESEND_INVITE)
        change(row, AnalyticsAction.RESEND_INVITE, { dependencies.writer.resend(it, row.user) }) { resent ->
            val error = resent.inviteError
            if (error == null) {
                tell(UiText.of(Res.string.invitation_sent_again_to, row.email))
            } else {
                val failure = explain(error, PlayOperation.INVITE_USER)
                val text = UiText.of(Res.string.the_expired_invitation_was_removed_but, row.email, failure.text)
                show(failure.copy(text = text).toProblem())
            }
        }
    }

    private fun <T> change(
        row: UserRow,
        action: AnalyticsAction,
        send: suspend (AccountModel) -> Outcome<T>,
        onDone: suspend (T) -> Unit,
    ) {
        if (isWriting.value) return
        progress.update { it.copy(busyEmail = row.email) }
        write(
            action,
            onFailure = { error ->
                progress.update { it.copy(busyEmail = null) }
                viewModelScope.launch { show(explain(error, PlayOperation.USER_CHANGE).toProblem()) }
            },
            change = { withAccount(send) },
        ) {
            progress.update { progress -> progress.copy(busyEmail = null) }
            onDone(it)
        }
    }
}
