package one.zerosixteen.stackconnect.feature.accounts.wizard

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.FirebaseCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayCredentials
import one.zerosixteen.stackconnect.core.model.GooglePlayDeveloperId
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.ConnectionFactory
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.providers.errors.PlayCaller
import one.zerosixteen.stackconnect.core.providers.errors.PlayErrors
import one.zerosixteen.stackconnect.core.providers.errors.joined
import one.zerosixteen.stackconnect.core.providers.errors.text
import one.zerosixteen.stackconnect.core.providers.google.GoogleAccountSignIn
import one.zerosixteen.stackconnect.core.providers.google.GoogleLogin
import one.zerosixteen.stackconnect.core.providers.google.GoogleSignInResult
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.all
import one.zerosixteen.stackconnect.core.resources.apps_89dd
import one.zerosixteen.stackconnect.core.resources.backup_export_data_projects
import one.zerosixteen.stackconnect.core.resources.connection
import one.zerosixteen.stackconnect.core.resources.google_account
import one.zerosixteen.stackconnect.core.resources.google_didnt_grant_the_access
import one.zerosixteen.stackconnect.core.resources.google_didnt_grant_the_access_61a6
import one.zerosixteen.stackconnect.core.resources.looking_for_your_firebase_projects
import one.zerosixteen.stackconnect.core.resources.looking_for_your_google_play_apps
import one.zerosixteen.stackconnect.core.resources.selected
import one.zerosixteen.stackconnect.core.resources.sign_in_with_google_first
import one.zerosixteen.stackconnect.core.resources.stored
import one.zerosixteen.stackconnect.core.resources.the_developer_id_must_be_the_number_from
import one.zerosixteen.stackconnect.core.resources.the_sign_in_in_this_devices_keychain
import one.zerosixteen.stackconnect.core.resources.this_google_account_cant_open_this
import one.zerosixteen.stackconnect.core.resources.this_google_account_cant_see_any
import one.zerosixteen.stackconnect.core.resources.this_google_account_cant_see_any_google
import one.zerosixteen.stackconnect.core.resources.this_google_account_cant_see_this
import one.zerosixteen.stackconnect.core.resources.this_google_account_is_already_added_as
import one.zerosixteen.stackconnect.core.resources.waiting_for_google
import one.zerosixteen.stackconnect.core.secrets.SecretRead
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.add
import one.zerosixteen.stackconnect.core.sync.data.credentials
import kotlin.time.Clock

/** What the step shows of the Google login. */
@Immutable
internal data class GoogleState(
    val email: String? = null,
    val isSignedIn: Boolean = false,
    val missingFeatures: List<UiText> = emptyList(),
    /** The accounts that already use this login work again. */
    val revivesAccounts: Boolean = false,
)

/** An account of Google Play or Firebase through a Google login. The page of Google is behind [GoogleAccountSignIn]. */
internal class GoogleConnector(
    private val provider: ProviderType,
    private val accounts: AccountRepository,
    private val connections: ConnectionFactory,
    private val google: GoogleAccountSignIn,
    private val clock: Clock,
    private val reconnecting: AccountModel? = null,
) : AccountConnector {
    private val current = MutableStateFlow(GoogleState())
    val state: StateFlow<GoogleState> = current.asStateFlow()

    private var login: GoogleLogin? = null
    private var read: List<WizardItem> = emptyList()
    private val isPlay = provider == ProviderType.GOOGLE_PLAY

    /** Signed in for the first time here: they go again if nothing is added with them. */
    private val newLogins = mutableSetOf<String>()

    /** Hears what happens while a step runs. */
    var listener: Listener? = null

    /** "Continue" goes on with the login, without the page of Google. */
    val isReady: Boolean get() = login?.isMissingRequiredAccess == false

    interface Listener {
        fun onSignInStarted()

        /** Not told about a failure: that is the result of the step. */
        fun onSignInEnded(result: GoogleSignInResult)

        /** The page of Google is closed and the app asks the service. */
        fun onListing(activity: UiText)
    }

    override val items: List<WizardItem> get() = read
    override val hasInput: Boolean get() = login != null
    override val activity: UiText get() = UiText.of(Res.string.waiting_for_google)
    override val suggestedName: String? get() = login?.email

    override suspend fun check(): StepResult {
        // Without the access to list anything, the way on is the page of Google.
        val known = login?.takeUnless { it.isMissingRequiredAccess } ?: return signIn(choosesAccount = false)
        return use(known)
    }

    suspend fun signIn(choosesAccount: Boolean): StepResult {
        val expected = reconnecting?.let { storedLogin(it) }
        return ask { google.signIn(provider, expected, choosesAccount) }
    }

    suspend fun grantAccess(): StepResult {
        val known = login ?: return signIn(choosesAccount = false)
        return ask { google.grantMissingAccess(known, provider) }
    }

    private suspend fun ask(page: suspend () -> GoogleSignInResult): StepResult {
        listener?.onSignInStarted()
        val result = page()
        if (result !is GoogleSignInResult.Failed) listener?.onSignInEnded(result)
        return after(result)
    }

    private suspend fun after(result: GoogleSignInResult): StepResult = when (result) {
        GoogleSignInResult.Cancelled -> {
            StepResult.Stay
        }

        is GoogleSignInResult.Failed -> {
            problem(result.message, category = result.error.errorCategory)
        }

        is GoogleSignInResult.SignedIn -> {
            val before = login
            val signedIn = result.login
            if (signedIn.isNew) newLogins += signedIn.loginId
            login = signedIn
            current.value = GoogleState(signedIn.email, isSignedIn = true, signedIn.missingFeatures, revives(signedIn))
            when {
                signedIn.isMissingRequiredAccess -> refusedAccess()

                // Said once, here: the user can allow it now or go on without it.
                signedIn.missingFeatures.isNotEmpty() && before?.missingFeatures != signedIn.missingFeatures -> StepResult.Stay

                else -> use(signedIn)
            }
        }
    }

    private suspend fun revives(login: GoogleLogin) = reconnecting == null && !login.isNew && accountsUsing(login.loginId).isNotEmpty()

    private fun refusedAccess(): StepResult {
        val text = if (reconnecting == null) {
            UiText.of(Res.string.google_didnt_grant_the_access, provider.style.name)
        } else {
            UiText.of(Res.string.google_didnt_grant_the_access_61a6)
        }
        return problem(text, category = AnalyticsErrorCategory.SCOPE_DENIED)
    }

    private suspend fun use(login: GoogleLogin): StepResult {
        if (reconnecting != null) return link(reconnecting, login)
        val existing = accountsUsing(login.loginId)
        if (isPlay) existing.firstOrNull()?.let { return alreadyAdded(it.name) }
        return when (val answer = list(login.loginId)) {
            is Outcome.Failure -> {
                refusal(answer.error)
            }

            is Outcome.Success -> {
                val added = existing.flatMapTo(mutableSetOf()) { it.appsBundles.orEmpty() }
                read = answer.value.map { it.copy(isAlreadyAdded = !isPlay && it.id in added) }
                if (read.isEmpty()) nothingToAdd() else StepResult.Next
            }
        }
    }

    private suspend fun list(loginId: String): Outcome<List<WizardItem>> = if (isPlay) {
        listener?.onListing(UiText.of(Res.string.looking_for_your_google_play_apps))
        connections.play(GooglePlayCredentials("", loginId)).use { play ->
            play.apps().map { apps -> apps.map { WizardItem(it.packageName, it.displayName, it.packageName) } }
        }
    } else {
        listener?.onListing(UiText.of(Res.string.looking_for_your_firebase_projects))
        connections.firebase(FirebaseCredentials("", loginId)).use { firebase ->
            firebase.projects().map { all -> all.map { WizardItem(it.projectId, it.displayName, it.projectId) } }
        }
    }

    /** The account keeps its scope: the login has to reach it. */
    private suspend fun link(account: AccountModel, login: GoogleLogin): StepResult {
        val reached = when (val answer = list(login.loginId)) {
            is Outcome.Failure -> return refusal(answer.error)
            is Outcome.Success -> answer.value.mapTo(mutableSetOf()) { it.id }
        }
        val scope = account.appsBundles.orEmpty()
        val isReached = if (scope.isEmpty()) reached.isNotEmpty() else scope.any { it in reached }
        if (!isReached) {
            // Another person may have the access: the next try asks who.
            forget()
            val text = if (isPlay) Res.string.this_google_account_cant_see_this else Res.string.this_google_account_cant_open_this
            return problem(UiText.of(text), category = AnalyticsErrorCategory.FORBIDDEN)
        }
        val saved = if (isPlay) {
            accounts.add(account, GooglePlayCredentials("", login.loginId))
        } else {
            accounts.add(account, FirebaseCredentials("", login.loginId))
        }
        return if (saved is Outcome.Success) StepResult.Saved(listOf(account.name)) else notSaved
    }

    private suspend fun accountsUsing(loginId: String, anyProvider: Boolean = false): List<AccountModel> = accounts.all().filter {
        it.authMethod == AccountAuthMethod.GOOGLE_SIGN_IN && (anyProvider || it.providerType == provider) && storedLogin(it) == loginId
    }

    // Both services store the same.
    private suspend fun storedLogin(account: AccountModel): String? =
        (accounts.credentials<GooglePlayCredentials>(account.id) as? SecretRead.Found)?.value?.googleLoginId

    private fun alreadyAdded(name: String) =
        problem(UiText.of(Res.string.this_google_account_is_already_added_as, name), category = AnalyticsErrorCategory.DUPLICATE)

    private fun nothingToAdd() = problem(
        UiText.of(
            if (isPlay) Res.string.this_google_account_cant_see_any_google else Res.string.this_google_account_cant_see_any,
        ),
        category = AnalyticsErrorCategory.FORBIDDEN,
    )

    private fun refusal(error: AppError): StepResult {
        val text = if (isPlay) PlayErrors.text(error, caller = PlayCaller.GoogleLogin(login?.email)) else error.text
        return problem(text.joined, category = error.errorCategory)
    }

    override suspend fun save(input: ReviewInput): StepResult {
        val loginId = login?.loginId ?: return problem(UiText.of(Res.string.sign_in_with_google_first))
        return if (isPlay) savePlay(loginId, input) else saveProjects(loginId, input)
    }

    /** One account for the login. */
    private suspend fun savePlay(loginId: String, input: ReviewInput): StepResult {
        if (!GooglePlayDeveloperId.isAcceptable(input.developerId)) {
            return problem(UiText.of(Res.string.the_developer_id_must_be_the_number_from), WizardField.DEVELOPER_ID)
        }
        val account = newAccount(input.name, provider, AccountAuthMethod.GOOGLE_SIGN_IN, clock.now()).copy(
            googlePlayDeveloperId = GooglePlayDeveloperId.normalized(input.developerId),
            appsBundles = input.selected.sorted().takeIf { it.size < read.size },
        )
        val saved = accounts.add(account, GooglePlayCredentials("", loginId))
        return if (saved is Outcome.Success) StepResult.Saved(listOf(account.name)) else notSaved
    }

    /** One account for each project. */
    private suspend fun saveProjects(loginId: String, input: ReviewInput): StepResult {
        val names = read.filter { it.id in input.selected }.map { project ->
            val account = newAccount(project.title, provider, AccountAuthMethod.GOOGLE_SIGN_IN, clock.now())
                .copy(appsBundles = listOf(project.id))
            if (accounts.add(account, FirebaseCredentials("", loginId)) is Outcome.Failure) return notSaved
            account.name
        }
        return StepResult.Saved(names)
    }

    override fun review(selected: Set<String>): List<ReviewRow> = listOf(
        ReviewRow(UiText.of(Res.string.connection), UiText.of(Res.string.google_account)),
        ReviewRow(
            UiText.of(if (isPlay) Res.string.apps_89dd else Res.string.backup_export_data_projects),
            if (isPlay && selected.size == read.size) UiText.of(Res.string.all) else UiText.of(Res.string.selected, selected.size),
        ),
        ReviewRow(UiText.of(Res.string.stored), UiText.of(Res.string.the_sign_in_in_this_devices_keychain)),
    )

    /** Ends the logins that this wizard made and no account uses. Call it when the wizard is gone. */
    suspend fun release() {
        val unused = newLogins.filter { id -> accountsUsing(id, anyProvider = true).isEmpty() }
        newLogins.clear()
        unused.forEach { google.signOut(it) }
    }

    override fun clear() = forget()

    private fun forget() {
        login = null
        read = emptyList()
        current.value = GoogleState()
    }
}
