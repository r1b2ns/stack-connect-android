package one.zerosixteen.stackconnect.feature.accounts.wizard

import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.analyticsValue
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.analytics.smallCountBucket
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.providers.category
import one.zerosixteen.stackconnect.core.providers.google.GoogleSignInResult

/** What the wizard tells analytics: never what was typed, the name of a file or the text of an error. */
internal class WizardReport(private val route: ConnectAccountRoute, private val analytics: AnalyticsTracker) {
    private var screen = AnalyticsScreen.ACCOUNT_WIZARD_TYPE
    private var provider: String? = route.provider?.analyticsName
    private var attempts = 0
    private var isFinished = false
    private var lastProblem: WizardProblem? = null

    /** Goes with everything of the wizard. */
    val details: Map<String, AnalyticsValue>
        get() = buildMap {
            put(AnalyticsParameterKey.SOURCE, route.source.value.analytics)
            provider?.let { put(AnalyticsParameterKey.PROVIDER, it.analytics) }
        }

    fun onStep(state: WizardState) {
        screen = state.step.analytics
        provider = (state.kind?.provider ?: state.reconnecting?.providerType)?.analyticsName
    }

    fun tap(button: AnalyticsButton) = analytics.track(AnalyticsEvent.buttonTap(button, screen))

    fun act(action: AnalyticsAction, result: AnalyticsResult? = null) = analytics.track(AnalyticsEvent.action(action, result, screen))

    fun onProblem(state: WizardState, problem: WizardProblem) {
        attempts++
        lastProblem = problem
        val action = when {
            state.step == WizardStep.REVIEW -> if (state.kind ==
                WizardKind.IMPORT
            ) {
                AnalyticsAction.IMPORT_ACCOUNT
            } else {
                AnalyticsAction.CREATE_ACCOUNT
            }

            state.isReconnect && state.method == WizardMethod.ACCESS_TOKEN -> AnalyticsAction.UPDATE_TOKEN

            state.isReconnect && state.method == WizardMethod.EXPORT_FILE -> AnalyticsAction.REIMPORT_ACCOUNT

            state.method == WizardMethod.APPLE_ID -> AnalyticsAction.APPLE_ID_SIGN_IN

            state.method == WizardMethod.GOOGLE -> AnalyticsAction.GOOGLE_SIGN_IN

            else -> null
        }
        if (action != null) analytics.track(AnalyticsEvent.action(action, AnalyticsResult.FAILURE, screen, kind(state) + error(problem)))
    }

    fun onGoogleStarted(state: WizardState) =
        analytics.track(AnalyticsEvent.action(AnalyticsAction.GOOGLE_SIGN_IN_STARTED, null, screen, kind(state)))

    /** A failure is a problem of the step, and a repair counts when it is saved. */
    fun onGoogleEnded(state: WizardState, result: GoogleSignInResult) {
        val (outcome, details) = when (result) {
            GoogleSignInResult.Cancelled -> {
                AnalyticsResult.CANCELLED to emptyMap()
            }

            is GoogleSignInResult.SignedIn -> {
                val left = AnalyticsParameterKey.MISSING_SCOPE_COUNT to result.login.missingFeatures.size.analytics
                AnalyticsResult.SUCCESS to mapOf(left)
            }

            is GoogleSignInResult.Failed -> {
                return
            }
        }
        if (outcome == AnalyticsResult.SUCCESS && state.isReconnect) return
        analytics.track(AnalyticsEvent.action(AnalyticsAction.GOOGLE_SIGN_IN, outcome, screen, kind(state) + details))
    }

    fun onSaved(state: WizardState, count: Int) {
        val action = when {
            state.method == WizardMethod.EXPORT_FILE -> {
                if (state.isReconnect) AnalyticsAction.REIMPORT_ACCOUNT else AnalyticsAction.IMPORT_ACCOUNT
            }

            !state.isReconnect -> {
                AnalyticsAction.CREATE_ACCOUNT
            }

            state.method == WizardMethod.ACCESS_TOKEN -> {
                AnalyticsAction.UPDATE_TOKEN
            }

            state.method == WizardMethod.APPLE_ID -> {
                AnalyticsAction.APPLE_ID_SIGN_IN
            }

            else -> {
                AnalyticsAction.GOOGLE_SIGN_IN
            }
        }
        val counted = kind(state) + (AnalyticsParameterKey.COUNT to count.analytics)
        analytics.track(AnalyticsEvent.action(action, AnalyticsResult.SUCCESS, screen, counted))
        lastProblem = null
        finish(state, AnalyticsResult.SUCCESS)
    }

    fun onCancel(hasInput: Boolean) = analytics.track(
        AnalyticsEvent.buttonTap(
            AnalyticsButton.CANCEL,
            screen,
            mapOf(
                AnalyticsParameterKey.HAS_INPUT to hasInput.analytics,
                AnalyticsParameterKey.ATTEMPTS to smallCountBucket(attempts).analytics,
            ),
        ),
    )

    fun onClosed(state: WizardState) = finish(state, AnalyticsResult.CANCELLED)

    /** Another account in the same wizard counts by itself. */
    fun restart() {
        attempts = 0
        isFinished = false
        lastProblem = null
    }

    /** Once. A repair is not a new connection. */
    private fun finish(state: WizardState, result: AnalyticsResult) {
        if (isFinished || state.isReconnect || state.isUnavailable) return
        isFinished = true
        val all = kind(state) + lastProblem?.let(::error).orEmpty() + mapOf(
            AnalyticsParameterKey.ATTEMPTS to smallCountBucket(attempts).analytics,
            AnalyticsParameterKey.LAST_STEP to state.step.name
                .lowercase()
                .analytics,
        )
        analytics.track(AnalyticsEvent.action(AnalyticsAction.ACCOUNT_WIZARD_FINISHED, result, screen, all))
    }

    private fun kind(state: WizardState): Map<String, AnalyticsValue> = details + buildMap {
        state.kind?.let { put(AnalyticsParameterKey.KIND, (it.provider?.raw ?: "import").analytics) }
        state.method?.authMethod?.let { put(AnalyticsParameterKey.AUTH_METHOD, it.analytics) }
        when (state.method) {
            WizardMethod.TEAM_KEY -> put(AnalyticsParameterKey.KEY_TYPE, "team".analytics)
            WizardMethod.INDIVIDUAL_KEY -> put(AnalyticsParameterKey.KEY_TYPE, "individual".analytics)
            else -> Unit
        }
    }

    private fun error(problem: WizardProblem): Map<String, AnalyticsValue> = buildMap {
        put(AnalyticsParameterKey.ERROR_CATEGORY, problem.category.value.analytics)
        problem.analyticsField?.let { put(AnalyticsParameterKey.ERROR_FIELD, it.analytics) }
    }

    private val WizardMethod.authMethod: String?
        get() = when (this) {
            WizardMethod.APPLE_ID -> AccountAuthMethod.APPLE_ID_SIGN_IN
            WizardMethod.GOOGLE -> AccountAuthMethod.GOOGLE_SIGN_IN
            WizardMethod.ACCESS_TOKEN -> AccountAuthMethod.ACCESS_TOKEN
            WizardMethod.TEAM_KEY, WizardMethod.INDIVIDUAL_KEY, WizardMethod.SERVICE_ACCOUNT -> AccountAuthMethod.KEY_FILE
            WizardMethod.EXPORT_FILE -> null
        }?.analyticsValue

    private val ProviderType.analyticsName: String?
        get() = when (this) {
            ProviderType.APPLE -> "app_store_connect"
            ProviderType.GOOGLE_PLAY -> "google_play"
            ProviderType.AZURE_DEV_OPS -> "azure_devops"
            ProviderType.UNKNOWN -> null
            else -> raw
        }
}
