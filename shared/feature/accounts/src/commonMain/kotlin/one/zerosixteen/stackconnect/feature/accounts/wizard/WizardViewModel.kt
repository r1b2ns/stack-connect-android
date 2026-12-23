package one.zerosixteen.stackconnect.feature.accounts.wizard

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.r1b2ns.stackcore.AppleTrustedPhone
import io.ktor.client.call.save
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.navigation.AccountFileInbox
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.ConnectStart
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreKeyType
import one.zerosixteen.stackconnect.core.providers.google.GoogleSignInResult
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.account_name_is_required
import one.zerosixteen.stackconnect.core.resources.android_select_one_repository
import one.zerosixteen.stackconnect.core.resources.android_select_one_team
import one.zerosixteen.stackconnect.core.resources.failed_to_read_file
import one.zerosixteen.stackconnect.core.resources.select_at_least_one_app
import one.zerosixteen.stackconnect.core.resources.select_at_least_one_project
import one.zerosixteen.stackconnect.core.resources.type
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.feature.accounts.data.CurrentPolicies
import one.zerosixteen.stackconnect.feature.accounts.list.AccountGroup
import one.zerosixteen.stackconnect.feature.accounts.platform.ChosenFile

@Immutable
internal data class WizardDone(
    val names: List<String>,
    val group: AccountGroup?,
    val isReconnect: Boolean = false,
    /** The setup of the app goes on after it. */
    val isOnboarding: Boolean = false,
)

@Immutable
internal data class WizardState(
    /** The account to repair is being read. */
    val isLoading: Boolean = false,
    /** The account to repair is gone, or nothing repairs it. */
    val isUnavailable: Boolean = false,
    val kinds: List<WizardKind> = emptyList(),
    val methodsOf: Map<WizardKind, List<WizardMethod>> = emptyMap(),
    val kind: WizardKind? = null,
    val method: WizardMethod? = null,
    val steps: List<WizardStep> = listOf(WizardStep.KIND),
    val step: WizardStep = WizardStep.KIND,
    val reconnecting: AccountModel? = null,
    val isWorking: Boolean = false,
    val activity: UiText? = null,
    val problem: WizardProblem? = null,
    /** The name of the key file is of another Key ID. */
    val keyHint: UiText? = null,
    val items: List<WizardItem> = emptyList(),
    val selected: Set<String> = emptySet(),
    val review: List<ReviewRow> = emptyList(),
    val role: AccountRole = AccountRole.UNSPECIFIED,
    /** Google was asked and gave enough to go on. */
    val isGoogleReady: Boolean = false,
    val asksRescue: Boolean = false,
    /** Closing loses what was typed. */
    val asksDiscard: Boolean = false,
    val offersGuide: Boolean = false,
    /** `true` when it opened by itself. `null` while closed. */
    val guideIsFirst: Boolean? = null,
    val showsFeedPermission: Boolean = false,
    val done: WizardDone? = null,
) {
    val index: Int get() = steps.indexOf(step)
    val isReconnect: Boolean get() = reconnecting != null
    val methods: List<WizardMethod> get() = methodsOf[kind].orEmpty()
    val selectable: List<WizardItem> get() = items.filter { !it.isAlreadyAdded }
    val isEverythingSelected: Boolean get() = selectable.isNotEmpty() && selectable.all { it.id in selected }

    /** The accounts take the names of what they are for. */
    val asksName: Boolean
        get() = method != WizardMethod.APPLE_ID && !(method == WizardMethod.GOOGLE && kind == WizardKind.FIREBASE)
    val asksRole: Boolean get() = method in listOf(WizardMethod.TEAM_KEY, WizardMethod.INDIVIDUAL_KEY) ||
        (kind == WizardKind.FIREBASE && method == WizardMethod.SERVICE_ACCOUNT)
    val asksDeveloperId: Boolean get() = kind == WizardKind.GOOGLE_PLAY
    val offersAppleId: Boolean get() = WizardMethod.APPLE_ID in methods

    /** A new key of App Store Connect, while there is an easier way. */
    val canSwitchToAppleId: Boolean
        get() = step == WizardStep.CREDENTIALS && !isReconnect && offersAppleId &&
            (method == WizardMethod.TEAM_KEY || method == WizardMethod.INDIVIDUAL_KEY)
}

/** Everything the wizard connects with. */
internal class WizardConnectors(
    val appStoreKey: AppStoreKeyConnector,
    val appleId: (AccountModel?) -> AppleIdConnector,
    val serviceAccount: (ProviderType) -> ServiceAccountConnector,
    val google: (ProviderType, AccountModel?) -> GoogleConnector,
    val token: (ProviderType, AccountModel?) -> TokenConnector,
    val file: (AccountModel?) -> FileConnector,
)

private class WaitingFile(private val file: AccountFileInbox.AccountFile) : ChosenFile {
    override suspend fun name() = file.name

    override suspend fun read(limit: Int) = file.content.takeIf { it.size <= limit }
}

internal class WizardDependencies(
    val accounts: AccountRepository,
    val connectors: WizardConnectors,
    val policies: CurrentPolicies,
    val flags: FeatureFlags,
    val preferences: PreferenceStore,
    val analytics: AnalyticsTracker,
    /** A file that another screen already has. */
    val inbox: AccountFileInbox,
    /** For what is left to do when the wizard is gone. */
    val scope: CoroutineScope,
    /** For the user's audit: that a file was read, never what it says. */
    val onKeyFileRead: (name: String, size: Long) -> Unit,
    /** Something was added or works again: read it now. */
    val sync: () -> Unit,
)

/**
 * Adds an account, or repairs one, step by step. It decides which step comes next; how each service connects is in its
 * [AccountConnector].
 */
@Suppress("TooManyFunctions")
internal class WizardViewModel(
    private val route: ConnectAccountRoute,
    private val saved: SavedStateHandle,
    private val dependencies: WizardDependencies,
) : ViewModel() {
    private val offer get() = WizardOffer(dependencies.policies.now())
    private val report = WizardReport(route, dependencies.analytics)

    private val current = MutableStateFlow(WizardState(isLoading = route.start == ConnectStart.RECONNECT))
    val state: StateFlow<WizardState> = current.asStateFlow()

    private val closing = Channel<Unit>(Channel.CONFLATED)

    /** The wizard is over. */
    val closed: Flow<Unit> = closing.receiveAsFlow()

    val name = TextFieldState(saved[NAME] ?: "")
    val developerId = TextFieldState(saved[DEVELOPER_ID] ?: "")

    /** Of the way that was chosen. Each keeps what was typed until another service is chosen. */
    private val connectors = mutableMapOf<Pair<WizardKind?, WizardMethod>, AccountConnector>()
    val connector: AccountConnector? get() = current.value.run { method?.let { connector(kind, it) } }

    private var hasRescued = saved[RESCUED] ?: false
    private var wasNameTyped = name.text.isNotEmpty()

    /** Also `true` once another account is added in the same wizard. */
    private var choosesKind = route.start == ConnectStart.KIND

    init {
        onFlagsChanged()
        viewModelScope.launch { open() }
        viewModelScope.launch { dependencies.flags.changes.collect { onFlagsChanged() } }
        keep(NAME, name)
        keep(DEVELOPER_ID, developerId)
    }

    private fun keep(key: String, field: TextFieldState) {
        viewModelScope.launch { snapshotFlow { field.text.toString() }.collect { saved[key] = it } }
    }

    // Opening

    private suspend fun open() {
        if (route.start == ConnectStart.RECONNECT) return openReconnect()
        val kind = saved.get<String>(KIND)?.let(WizardKind::valueOf) ?: when (route.start) {
            ConnectStart.IMPORT -> WizardKind.IMPORT
            ConnectStart.APP_STORE_KEY -> WizardKind.APP_STORE_CONNECT
            ConnectStart.PROVIDER -> route.provider?.let(WizardKind::of)?.takeIf { it in offer.kinds() }
            ConnectStart.KIND, ConnectStart.RECONNECT -> null
        }
        val methods = kind?.let(::methods).orEmpty()
        val method = saved.get<String>(METHOD)?.let(WizardMethod::valueOf)?.takeIf { it in methods }
            ?: WizardMethod.TEAM_KEY.takeIf { route.start == ConnectStart.APP_STORE_KEY }
            ?: methods.singleOrNull()
        change { it.copy(kind = kind, method = method) }
        // What was past the credentials is gone with the process: they were not kept.
        val step = when {
            kind == null -> WizardStep.KIND
            method == null -> WizardStep.METHOD
            else -> WizardStep.CREDENTIALS
        }
        go(step)
        if (route.start == ConnectStart.IMPORT) dependencies.inbox.take()?.let { chooseExport(WaitingFile(it)) }
    }

    private suspend fun openReconnect() {
        val account = route.reconnectAccountId?.let { dependencies.accounts.find(it) }
        val method = account?.let(WizardPlan::reconnection)
        if (account == null || method == null) {
            change { it.copy(isLoading = false, isUnavailable = true) }
            return
        }
        change {
            it.copy(
                isLoading = false,
                reconnecting = account,
                kind = if (method == WizardMethod.EXPORT_FILE) WizardKind.IMPORT else WizardKind.of(account.providerType),
                method = method,
            )
        }
        go(WizardStep.CREDENTIALS)
        val appleId = connector as? AppleIdConnector ?: return
        val isAwaitingCode = appleId.prepare() == StepResult.Next
        // As on iOS: with a saved password there is nothing to type, so nothing to wait for.
        if (isAwaitingCode) {
            go(WizardStep.CODE)
        } else if (appleId.state.value.usesSavedPassword && appleId.state.value.isEmailFixed) {
            next()
        }
    }

    private fun methods(kind: WizardKind) = offer.methods(kind, onlyKeys = route.start == ConnectStart.APP_STORE_KEY && !choosesKind)

    /** The first steps follow the flags at once. A form that is open stays. */
    private fun onFlagsChanged() {
        val flags = dependencies.flags
        change { state ->
            val kinds = offer.kinds()
            state.copy(
                kinds = kinds,
                methodsOf = kinds.associateWith(::methods) + (state.kind?.let { mapOf(it to methods(it)) }.orEmpty()),
                offersGuide = flags.isEnabled(FeatureFlag.ACCOUNT_CONNECTION_GUIDE),
                guideIsFirst = state.guideIsFirst.takeIf { flags.isEnabled(FeatureFlag.ACCOUNT_CONNECTION_GUIDE) },
                showsFeedPermission = flags.isEnabled(FeatureFlag.CODE_FEED),
            )
        }
    }

    private fun change(transform: (WizardState) -> WizardState) = current.update { old ->
        val new = transform(old)
        val steps = WizardPlan.steps(
            choosesKind = choosesKind,
            // The chosen way stays in the plan when its flag goes off meanwhile.
            methods = new.methods.ifEmpty { listOfNotNull(new.method) },
            method = new.method,
            isReconnect = new.isReconnect,
        )
        new.copy(steps = steps)
    }

    // Steps

    private fun go(step: WizardStep) {
        change { it.copy(step = step, problem = null, activity = null) }
        saved[KIND] = current.value.kind?.name
        saved[METHOD] = current.value.method?.name
        report.onStep(current.value)
        if (step == WizardStep.CREDENTIALS) viewModelScope.launch { showGuideOnce() }
    }

    fun choose(kind: WizardKind) {
        if (kind != current.value.kind) forgetEverything()
        val methods = methods(kind)
        change { it.copy(kind = kind, method = methods.singleOrNull()) }
        go(if (methods.size > 1) WizardStep.METHOD else WizardStep.CREDENTIALS)
    }

    fun choose(method: WizardMethod) {
        change { it.copy(method = method) }
        go(WizardStep.CREDENTIALS)
    }

    private fun forgetEverything() {
        connectors.values.forEach { it.clear() }
        name.clearText()
        developerId.clearText()
        wasNameTyped = false
        change {
            it.copy(role = AccountRole.UNSPECIFIED, items = emptyList(), selected = emptySet(), keyHint = null, isGoogleReady = false)
        }
    }

    /** From the first step it closes the wizard. */
    fun back() {
        val now = current.value
        if (now.isWorking) return
        report.tap(AnalyticsButton.BACK)
        val previous = when {
            now.step == WizardStep.DONE -> return finish()

            // A code or a list of teams is of one sign-in: it starts over.
            now.method == WizardMethod.APPLE_ID && (now.step == WizardStep.CODE || now.step == WizardStep.ITEMS) -> WizardStep.CREDENTIALS

            else -> now.steps.getOrNull(now.index - 1)
        }
        if (previous == null) return cancel()
        if (previous == WizardStep.CREDENTIALS) startAppleIdOver()
        go(previous)
    }

    private fun startAppleIdOver() {
        val appleId = connector as? AppleIdConnector ?: return
        viewModelScope.launch {
            appleId.startOver()
            appleId.onEmailChanged()
        }
    }

    fun next() {
        val now = current.value
        val connector = connector
        if (now.isWorking || connector == null) return
        report.tap(AnalyticsButton.CONTINUE)
        when (now.step) {
            WizardStep.KIND, WizardStep.METHOD, WizardStep.DONE -> Unit
            WizardStep.CREDENTIALS -> work(connector.activity) { connector.check() }
            WizardStep.CODE -> work(connector.activity) { (connector as AppleIdConnector).submitCode() }
            WizardStep.ITEMS -> leaveItems(now, connector)
            WizardStep.REVIEW -> add(now, connector)
        }
    }

    /** Runs what the step does and goes where it leads. Also for what a step does besides going on. */
    private fun work(activity: UiText? = null, block: suspend () -> StepResult) {
        if (current.value.isWorking) return
        change { it.copy(isWorking = true, activity = activity, problem = null) }
        viewModelScope.launch {
            val result = block()
            change { it.copy(isWorking = false, activity = null, isGoogleReady = (connector as? GoogleConnector)?.isReady == true) }
            handle(result)
        }
    }

    private fun handle(result: StepResult) {
        when (result) {
            StepResult.Stay -> {
                return
            }

            StepResult.Next -> {
                onward()
            }

            is StepResult.Refused -> {
                report.onProblem(current.value, result.problem)
                // The sign-in is over: there is no code to type any more.
                val isAtCode = current.value.step == WizardStep.CODE
                if (isAtCode && result.problem.field == WizardField.APPLE_ATTENTION) go(WizardStep.CREDENTIALS)
                change { it.copy(problem = result.problem) }
            }

            is StepResult.Saved -> {
                finished(result.names)
            }
        }
    }

    private fun onward() {
        val now = current.value
        val connector = connector ?: return
        val next = when {
            // Apple does not ask everyone for a code.
            now.method == WizardMethod.APPLE_ID && now.step == WizardStep.CREDENTIALS && isSignedIn(connector) -> WizardStep.ITEMS

            else -> now.steps.getOrNull(now.index + 1)
        } ?: return
        if (next == WizardStep.ITEMS) {
            val items = connector.items
            val chosen = if (connector.startsWithAll) items.filter { !it.isAlreadyAdded }.map { it.id } else emptyList()
            change { it.copy(items = items, selected = chosen.toSet()) }
        }
        if (next == WizardStep.REVIEW) prepareReview(connector)
        go(next)
    }

    private fun isSignedIn(connector: AccountConnector) = (connector as? AppleIdConnector)?.state?.value?.code == null

    private fun prepareReview(connector: AccountConnector) {
        if (!wasNameTyped) connector.suggestedName?.let(name::setTextAndPlaceCursorAtEnd)
        val now = current.value
        val type = ReviewRow(
            UiText.of(Res.string.type),
            UiText.Plain((now.kind?.provider ?: (connector as? FileConnector)?.provider)?.style?.name.orEmpty()),
        )
        change { it.copy(review = listOf(type) + connector.review(now.selected)) }
    }

    fun toggle(item: WizardItem) {
        if (item.isAlreadyAdded) return
        change { it.copy(selected = if (item.id in it.selected) it.selected - item.id else it.selected + item.id, problem = null) }
        report.tap(
            when (current.value.kind) {
                WizardKind.APP_STORE_CONNECT -> AnalyticsButton.TOGGLE_TEAM
                WizardKind.GOOGLE_PLAY, WizardKind.FIREBASE -> AnalyticsButton.TOGGLE_APP
                else -> AnalyticsButton.TOGGLE_REPOSITORY
            },
        )
    }

    fun toggleAll() {
        val selectsAll = !current.value.isEverythingSelected
        report.tap(if (selectsAll) AnalyticsButton.SELECT_ALL else AnalyticsButton.SELECT_NONE)
        change { state ->
            state.copy(selected = if (selectsAll) state.selectable.mapTo(mutableSetOf()) { it.id } else emptySet(), problem = null)
        }
    }

    private fun leaveItems(now: WizardState, connector: AccountConnector) {
        // An empty list can be added, and so can teams that are all here: that renews their sign-in.
        if (now.selected.isEmpty() && (now.selectable.isNotEmpty() || now.method == WizardMethod.GOOGLE)) {
            val text = when {
                now.method == WizardMethod.APPLE_ID -> Res.string.android_select_one_team
                now.kind == WizardKind.GOOGLE_PLAY -> Res.string.select_at_least_one_app
                now.kind == WizardKind.FIREBASE -> Res.string.select_at_least_one_project
                else -> Res.string.android_select_one_repository
            }
            handle(problem(UiText.of(text), WizardField.ITEMS))
        } else {
            prepareReview(connector)
            go(WizardStep.REVIEW)
        }
    }

    fun onNameTyped() {
        wasNameTyped = true
    }

    fun setRole(role: AccountRole) = change { it.copy(role = role) }

    private fun add(now: WizardState, connector: AccountConnector) {
        if (now.asksName && name.text.isBlank()) {
            handle(problem(UiText.of(Res.string.account_name_is_required), WizardField.NAME))
            return
        }
        val input = ReviewInput(
            name.text.toString(),
            if (now.asksRole) now.role else AccountRole.UNSPECIFIED,
            if (now.asksDeveloperId) developerId.text.toString() else "",
            now.selected,
        )
        work { connector.save(input) }
    }

    private fun finished(names: List<String>) {
        val now = current.value
        val provider = now.reconnecting?.providerType ?: now.kind?.provider ?: (connector as? FileConnector)?.provider
        report.onSaved(now, names.size)
        forgetEverything()
        dependencies.sync()
        change {
            it.copy(
                done = WizardDone(names, provider?.let(AccountGroup::of), now.isReconnect, route.source == ConnectSource.ONBOARDING),
            )
        }
        saved[KIND] = null
        saved[METHOD] = null
        change { it.copy(step = WizardStep.DONE, problem = null) }
        report.onStep(current.value)
    }

    fun addAnother() {
        report.tap(AnalyticsButton.ADD_ANOTHER_ACCOUNT)
        report.restart()
        choosesKind = true
        onFlagsChanged()
        change { it.copy(kind = null, method = null, done = null) }
        go(WizardStep.KIND)
    }

    /** From the last step. */
    fun finish() {
        report.tap(if (current.value.isReconnect) AnalyticsButton.DONE else AnalyticsButton.VIEW_IN_LIST)
        closing.trySend(Unit)
    }

    // Leaving

    /** Closes, after offering a way that needs no computer, or asking about what was typed. */
    fun cancel() {
        val now = current.value
        if (now.isWorking) return
        val hasInput = connectors.values.any { it.hasInput }
        report.onCancel(hasInput)
        when {
            now.canSwitchToAppleId && !hasRescued -> {
                hasRescued = true
                saved[RESCUED] = true
                report.act(AnalyticsAction.RESCUE_SHOWN)
                change { it.copy(asksRescue = true) }
            }

            hasInput -> {
                change { it.copy(asksDiscard = true) }
            }

            else -> {
                close()
            }
        }
    }

    fun acceptRescue() {
        report.tap(AnalyticsButton.RESCUE_ACCEPTED)
        change { it.copy(asksRescue = false) }
        choose(WizardMethod.APPLE_ID)
    }

    /** The user said twice what they want. */
    fun declineRescue() {
        report.act(AnalyticsAction.RESCUE_DISMISSED)
        close()
    }

    fun onDialogClosed() = change { it.copy(asksRescue = false, asksDiscard = false) }

    fun close() {
        report.onClosed(current.value)
        closing.trySend(Unit)
    }

    fun switchToAppleId() {
        report.tap(AnalyticsButton.SWITCH_TO_EMAIL_PASSWORD)
        choose(WizardMethod.APPLE_ID)
    }

    // Guide

    private suspend fun showGuideOnce() {
        val now = current.value
        val kind = now.kind
        if (!now.offersGuide || now.isReconnect) return
        if (kind == null || kind.isCodeHost || kind == WizardKind.IMPORT) return
        if (dependencies.preferences.get(PreferenceKeys.connectionGuideShownAutomatically)) return
        dependencies.preferences.set(PreferenceKeys.connectionGuideShownAutomatically, true)
        change { it.copy(guideIsFirst = true) }
    }

    fun openGuide() {
        report.tap(AnalyticsButton.HOW_IT_WORKS)
        change { it.copy(guideIsFirst = false) }
    }

    fun closeGuide() = change { it.copy(guideIsFirst = null) }

    // What only some of the steps do

    /** For the view of the step that shows. */
    val viewDetails: Map<String, AnalyticsValue> get() = report.details

    fun tap(button: AnalyticsButton) = report.tap(button)

    fun importKey(file: ChosenFile) = import(file) { name, content ->
        val hint = (connector as? AppStoreKeyConnector)?.import(name, content)
        change { it.copy(keyHint = hint) }
    }

    fun importServiceAccount(file: ChosenFile) = import(file) { _, content -> (connector as? ServiceAccountConnector)?.import(content) }

    private fun import(file: ChosenFile, use: (name: String, content: String) -> Unit) {
        report.tap(AnalyticsButton.IMPORT_FILE)
        viewModelScope.launch {
            val content = file.read(MAX_KEY_BYTES)
            if (content == null) {
                val field = if (connector is AppStoreKeyConnector) WizardField.PRIVATE_KEY else WizardField.SERVICE_ACCOUNT
                handle(problem(UiText.of(Res.string.failed_to_read_file), field, AnalyticsErrorCategory.INVALID_FILE))
            } else {
                change { it.copy(problem = null, keyHint = null) }
                val name = file.name()
                dependencies.onKeyFileRead(name, content.size.toLong())
                use(name, content.decodeToString())
            }
        }
    }

    fun chooseExport(file: ChosenFile) {
        val connector = connector as? FileConnector ?: return
        viewModelScope.launch {
            val refusal = connector.choose(file)
            report.act(AnalyticsAction.PICK_IMPORT_FILE, if (refusal == null) AnalyticsResult.SUCCESS else AnalyticsResult.FAILURE)
            change { it.copy(problem = null) }
            refusal?.let(::handle)
        }
    }

    fun googleSignIn(choosesAccount: Boolean) {
        val google = connector as? GoogleConnector ?: return
        report.tap(AnalyticsButton.SIGN_IN_WITH_GOOGLE)
        work(google.activity) { google.signIn(choosesAccount) }
    }

    fun grantGoogleAccess() {
        val google = connector as? GoogleConnector ?: return
        report.tap(AnalyticsButton.GRANT_MISSING_ACCESS)
        work(google.activity) { google.grantAccess() }
    }

    private val googleListener = object : GoogleConnector.Listener {
        override fun onSignInStarted() = report.onGoogleStarted(current.value)

        override fun onSignInEnded(result: GoogleSignInResult) = report.onGoogleEnded(current.value, result)

        override fun onListing(activity: UiText) = change { it.copy(activity = activity) }
    }

    fun onAppleIdTyped() {
        val appleId = connector as? AppleIdConnector ?: return
        viewModelScope.launch { appleId.onEmailChanged() }
    }

    fun setSavesPassword(saves: Boolean) {
        report.tap(if (saves) AnalyticsButton.SAVE_PASSWORD_ON else AnalyticsButton.SAVE_PASSWORD_OFF)
        (connector as? AppleIdConnector)?.setSavesPassword(saves)
    }

    fun useAnotherPassword() {
        val appleId = connector as? AppleIdConnector ?: return
        report.tap(AnalyticsButton.USE_DIFFERENT_PASSWORD)
        viewModelScope.launch {
            appleId.useAnotherPassword()
            go(WizardStep.CREDENTIALS)
        }
    }

    fun sendCodeTo(phone: AppleTrustedPhone) {
        val appleId = connector as? AppleIdConnector ?: return
        report.tap(AnalyticsButton.SEND_SMS)
        work(appleId.activity) { appleId.sendTo(phone) }
    }

    private fun connector(kind: WizardKind?, method: WizardMethod): AccountConnector {
        val now = current.value
        val all = dependencies.connectors
        val provider = kind?.provider
        // The two keys share what was typed.
        val key = kind to if (method == WizardMethod.INDIVIDUAL_KEY) WizardMethod.TEAM_KEY else method
        val connector = connectors.getOrPut(key) {
            when (method) {
                WizardMethod.APPLE_ID -> all.appleId(now.reconnecting)
                WizardMethod.TEAM_KEY, WizardMethod.INDIVIDUAL_KEY -> all.appStoreKey
                WizardMethod.SERVICE_ACCOUNT -> all.serviceAccount(checkNotNull(provider))
                WizardMethod.GOOGLE -> all.google(checkNotNull(provider), now.reconnecting).also { it.listener = googleListener }
                WizardMethod.ACCESS_TOKEN -> all.token(checkNotNull(provider), now.reconnecting)
                WizardMethod.EXPORT_FILE -> all.file(now.reconnecting)
            }
        }
        if (connector is AppStoreKeyConnector) {
            connector.type = if (method == WizardMethod.INDIVIDUAL_KEY) AppStoreKeyType.INDIVIDUAL else AppStoreKeyType.TEAM
        }
        return connector
    }

    /** The secrets go with the screen. */
    override fun onCleared() {
        connectors.values.forEach { it.clear() }
        val appleIds = connectors.values.filterIsInstance<AppleIdConnector>()
        val googleLogins = connectors.values.filterIsInstance<GoogleConnector>()
        dependencies.scope.launch {
            appleIds.forEach { it.release() }
            googleLogins.forEach { it.release() }
        }
    }

    private companion object {
        const val KIND = "kind"
        const val METHOD = "method"
        const val NAME = "name"
        const val DEVELOPER_ID = "developerId"
        const val RESCUED = "rescued"

        /** A key file has a few kilobytes. */
        const val MAX_KEY_BYTES = 1024 * 1024
    }
}
